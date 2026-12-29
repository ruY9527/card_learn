#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Card Learn 统一质量门禁与巡检脚本（纯标准库、跨平台、零硬编码路径）。

整合原分散在 scripts/ 下的多项静态检查与冒烟脚本：
  - jdk8            : JDK 8 兼容性扫描（原 check_jdk8.py）
  - mini-ui         : 小程序 UI 静态验收 5 项检查（原 verify_mini_ui.py）
  - api-parity      : 跨端 /learning/* 接口覆盖率只读巡检（原 check_api_parity.py）
  - module-boundary : 跨模块 Mapper 注入检查（原 check_module_boundary.py）
  - select-star     : Mapper XML 的 Base_Column_List 与 SELECT * 检查（原 check_select_star.py）
  - mojibake        : Java/XML 中文乱码与替换字符扫描（原 scan_mojibake.py）
  - ops-integrity   : 运维脚本完整性、BOM、旧包名残留、XML namespace 检查（原 final_check.py）
  - json-data       : sql/json/ 数据集质量门禁（空字段/重复/乱码/LaTeX/Schema 一致性）
  - smoke           : 上线后轻量 HTTP 冒烟检查（原 smoke_check.py，需显式调用或传 --include-smoke）

用法示例:
    python scripts/quality_gate.py                  # 运行全部静态门禁（默认）
    python scripts/quality_gate.py all --json       # 以 JSON 格式输出报告
    python scripts/quality_gate.py jdk8 mini-ui     # 仅运行指定检查
    python scripts/quality_gate.py smoke --base-url http://127.0.0.1:8080
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request
from dataclasses import dataclass, field
from pathlib import Path
from typing import Callable, List, Sequence

if hasattr(sys.stdout, "reconfigure"):
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:  # noqa: BLE001
        pass

REPO_ROOT = Path(__file__).resolve().parent.parent
BOOT_DIR = REPO_ROOT / "card-learn-boot"
JAVA_DIR = BOOT_DIR / "src" / "main" / "java"
JAVA_PKG_DIR = JAVA_DIR / "com" / "card" / "learn"
MAPPER_XML_DIR = BOOT_DIR / "src" / "main" / "resources" / "mapper"
MINI_DIR = REPO_ROOT / "card-mini"
BASELINE_FILE = REPO_ROOT / "plan" / "routes_baseline.txt"


@dataclass
class CheckResult:
    name: str
    passed: bool
    summary: str
    details: List[str] = field(default_factory=list)
    advisory: bool = False


def _read_text_and_bom(path: Path) -> tuple[str, bool]:
    raw = path.read_bytes()
    bom = raw.startswith(b"\xef\xbb\xbf")
    if bom:
        raw = raw[3:]
    return raw.decode("utf-8", errors="replace"), bom


def _iter_files(base: Path, exts: Sequence[str], skip_dirs: Sequence[str] = ()) -> List[Path]:
    if not base.exists():
        return []
    ext_set = {e.lower() for e in exts}
    skip_set = set(skip_dirs)
    found: List[Path] = []
    for dirpath, dirnames, filenames in os.walk(base):
        if skip_set:
            dirnames[:] = [d for d in dirnames if d not in skip_set]
        for fn in filenames:
            if os.path.splitext(fn)[1].lower() in ext_set:
                found.append(Path(dirpath) / fn)
    return sorted(found)


def _rel(path: Path, base: Path = REPO_ROOT) -> str:
    try:
        return path.relative_to(base).as_posix()
    except ValueError:
        return str(path)


# ---------------------------------------------------------------------------
# 1. JDK 8 compatibility
# ---------------------------------------------------------------------------
JDK9_PATTERNS = [
    ("Stream.toList() [Java16+]", re.compile(r"(?<!Collectors)\.toList\(\)")),
    ("String.isBlank() [Java11+]", re.compile(r"\.isBlank\(\)")),
    ("List/Set/Map.of() [Java9+]", re.compile(r"\b(?:List|Set|Map)\.of\(")),
    ("var decl [Java10+]", re.compile(r"^\s*var\s+\w+\s*=", re.M)),
    ("record [Java16+]", re.compile(r"^\s*(?:public\s+)?record\s+\w+\s*\(", re.M)),
    ("switch expr [Java14+]", re.compile(r"case\s+[^:]+->")),
    ("String.strip() [Java11+]", re.compile(r"\.strip\(\)|\.stripLeading\(\)|\.stripTrailing\(\)")),
    ("String.repeat() [Java11+]", re.compile(r"\.repeat\(\s*\d")),
]


def check_jdk8() -> CheckResult:
    if not JAVA_DIR.exists():
        return CheckResult("jdk8", False, f"Java directory missing: {_rel(JAVA_DIR)}")
    hits: List[str] = []
    for path in _iter_files(JAVA_DIR, (".java",)):
        text, _ = _read_text_and_bom(path)
        lines = text.split("\n")
        rel_path = _rel(path, JAVA_DIR)
        for rule_name, pat in JDK9_PATTERNS:
            for m in pat.finditer(text):
                lineno = text.count("\n", 0, m.start()) + 1
                hits.append(f"{rel_path}:{lineno} [{rule_name}] {lines[lineno - 1].strip()[:120]}")
        for m in re.finditer(r"\.isEmpty\(\)", text):
            lineno = text.count("\n", 0, m.start()) + 1
            line = lines[lineno - 1].strip()
            if "Optional" in line or re.search(r"opt\w*\.isEmpty\(\)", line):
                hits.append(f"{rel_path}:{lineno} [Optional.isEmpty() Java11+] {line[:120]}")
    return CheckResult(
        name="jdk8",
        passed=len(hits) == 0,
        summary=f"JDK9+ violations: {len(hits)}",
        details=hits,
    )


# ---------------------------------------------------------------------------
# 2. Mini Program UI static checks
# ---------------------------------------------------------------------------
OLD_COLORS = re.compile(r"#409EFF|#667eea|#764ba2|#43e97b", re.I)
EMOJI_RE = re.compile(
    "[\U0001F000-\U0001FAFF]"
    "|[\u2190-\u21FF]"
    "|[\u2300-\u23FF]"
    "|[\u25A0-\u25FF]"
    "|[\u2600-\u27BF]"
    "|[\u2B00-\u2BFF]"
    "|[\uFE0F\u20E3]"
)
HANDLER_RE = re.compile(
    r'(?:bind|catch)(?:tap|longpress|longtap|input|change|confirm|focus|blur|submit|reset|'
    r'scroll|scrolltolower|scrolltoupper|touchstart|touchmove|touchend|touchcancel|load|error|'
    r'columnchange|linechange|play|pause|ended|timeupdate|waiting|progress|update|ready|'
    r'begindrag|tapdrag|drag|dragend)\s*=\s*"([^"{}]+)"'
)
REQUIRED_SAFE_AREA = [
    "custom-tab-bar/index.wxss",
    "pages/index/index.wxss",
    "pages/study/study.wxss",
    "pages/card/card.wxss",
    "pages/profile/profile.wxss",
    "pages/progress-cards/progress-cards.wxss",
    "pages/my-cards/my-cards.wxss",
    "pages/add-card/add-card.wxss",
    "pages/comment-list/comment-list.wxss",
    "pages/note-list/note-list.wxss",
    "pages/feedback/feedback.wxss",
    "pages/feedback-list/feedback-list.wxss",
]


def check_mini_ui() -> CheckResult:
    if not MINI_DIR.exists():
        return CheckResult("mini-ui", False, f"Mini Program directory missing: {_rel(MINI_DIR)}")
    skip = (".git", "node_modules", "miniprogram_npm")
    issues: List[str] = []
    failed_groups: List[str] = []

    # 1. old colors
    color_hits = []
    for path in _iter_files(MINI_DIR, (".wxss", ".wxml", ".json", ".js", ".wxs"), skip):
        text, _ = _read_text_and_bom(path)
        for num, line in enumerate(text.splitlines(), 1):
            if OLD_COLORS.search(line):
                color_hits.append(f"[old-color] {_rel(path, MINI_DIR)}:{num} {line.strip()}")
    if color_hits:
        failed_groups.append("old-color")
        issues.extend(color_hits)

    # 2. safe-area-inset-bottom
    safe_missing = []
    for item in REQUIRED_SAFE_AREA:
        p = MINI_DIR / item
        if not p.exists():
            safe_missing.append(f"[safe-area] {item} (file missing)")
        else:
            text, _ = _read_text_and_bom(p)
            if "safe-area-inset-bottom" not in text:
                safe_missing.append(f"[safe-area] {item}")
    if safe_missing:
        failed_groups.append("safe-area")
        issues.extend(safe_missing)

    # 3. emoji in wxml
    emoji_hits = []
    for path in _iter_files(MINI_DIR, (".wxml",), skip):
        text, _ = _read_text_and_bom(path)
        for num, line in enumerate(text.splitlines(), 1):
            found = EMOJI_RE.findall(line)
            if found:
                codes = ", ".join(f"U+{ord(c):04X}" for c in found)
                emoji_hits.append(f"[emoji] {_rel(path, MINI_DIR)}:{num} [{codes}] {line.strip()}")
    if emoji_hits:
        failed_groups.append("emoji")
        issues.extend(emoji_hits)

    # 4. event handlers exist in js
    handler_missing = []
    for path in _iter_files(MINI_DIR, (".wxml",), skip):
        js_path = path.with_suffix(".js")
        if not js_path.exists():
            continue
        js_text, _ = _read_text_and_bom(js_path)
        wxml_text, _ = _read_text_and_bom(path)
        for m in HANDLER_RE.finditer(wxml_text):
            fn = m.group(1).strip()
            if not fn:
                continue
            simple = fn.split(".")[-1]
            camel = re.sub(r"-([a-z])", lambda x: x.group(1).upper(), simple)
            p1 = re.compile(r"(?:^|[\s,{;])" + re.escape(simple) + r"\s*(?:\(|:)", re.M)
            p2 = re.compile(r"(?:^|[\s,{;])" + re.escape(camel) + r"\s*(?:\(|:)", re.M)
            if not p1.search(js_text) and not p2.search(js_text):
                handler_missing.append(f"[handler] {_rel(path, MINI_DIR)} -> {simple}")
    if handler_missing:
        failed_groups.append("handler")
        issues.extend(handler_missing)

    # 5. JSON syntax
    json_bad = []
    for path in _iter_files(MINI_DIR, (".json",), skip):
        text, _ = _read_text_and_bom(path)
        try:
            json.loads(text)
        except Exception as exc:  # noqa: BLE001
            json_bad.append(f"[json] {_rel(path, MINI_DIR)} -> {exc}")
    if json_bad:
        failed_groups.append("json")
        issues.extend(json_bad)

    if failed_groups:
        summary = f"failed groups: {', '.join(failed_groups)} ({len(issues)} issue(s))"
    else:
        summary = "all 5 UI check groups passed (0 issues)"
    return CheckResult("mini-ui", len(failed_groups) == 0, summary, issues)


# ---------------------------------------------------------------------------
# 3. Cross-platform API parity (advisory read-only audit)
# ---------------------------------------------------------------------------
API_CLIENTS = {
    "web-all-api": REPO_ROOT / "card-ui" / "src" / "api",
    "mini-all-api": REPO_ROOT / "card-mini" / "utils" / "api",
    "ios-all-api": REPO_ROOT / "card-ios" / "CardLearn" / "Services",
    "android-all-api": (
        REPO_ROOT / "card-android" / "app" / "src" / "main" / "java" / "com" / "card" / "learn"
        / "android" / "network"
    ),
    "harmony-all-api": REPO_ROOT / "card-next" / "entry" / "src" / "main" / "ets" / "services",
}
API_CLIENT_EXTS = (".ts", ".js", ".swift", ".kt", ".ets")


def _normalize_route(route: str) -> str:
    s = route.strip().split("?", 1)[0].lstrip("/")
    s = re.sub(r"\\\(\s*[^)]+\s*\)", "{}", s)
    s = re.sub(r"\$\{[^}]+\}", "{}", s)
    s = re.sub(r"\{[^}]+\}", "{}", s)
    return s


def _read_client_text(target: Path) -> str:
    if target.is_dir():
        chunks = []
        for p in sorted(target.rglob("*")):
            if p.is_file() and p.suffix in API_CLIENT_EXTS:
                chunks.append(p.read_text(encoding="utf-8", errors="ignore"))
        return "\n".join(chunks)
    return target.read_text(encoding="utf-8", errors="ignore")


def check_api_parity() -> CheckResult:
    if not BASELINE_FILE.exists():
        return CheckResult("api-parity", True, f"baseline missing: {_rel(BASELINE_FILE)}", advisory=True)
    routes = set()
    for line in BASELINE_FILE.read_text(encoding="utf-8").splitlines():
        parts = line.strip().split("\t")
        if len(parts) == 2 and parts[1].strip().startswith("/learning/"):
            routes.add(_normalize_route(parts[1]))
    backend_routes = sorted(routes)
    details: List[str] = []
    for name, fpath in API_CLIENTS.items():
        if not fpath.exists():
            details.append(f"{name:16s} path missing ({_rel(fpath)})")
            continue
        text = _read_client_text(fpath)
        found = set()
        for m in re.finditer(r"['\"`](/learning/[^'\"`]+)['\"`]", text):
            found.add(_normalize_route(m.group(1)))
        for m in re.finditer(r'["\'](learning/[^"\']+)["\']', text):
            found.add(_normalize_route(m.group(1)))
        covered = sum(1 for r in backend_routes if r in found)
        missing = len(backend_routes) - covered
        pct = (covered * 100.0 / len(backend_routes)) if backend_routes else 0.0
        details.append(f"{name:16s} covered {covered:2d}/{len(backend_routes)} ({pct:5.1f}%) | missing {missing}")
    return CheckResult(
        name="api-parity",
        passed=True,
        summary=f"advisory audit across {len(backend_routes)} /learning/* baseline routes",
        details=details,
        advisory=True,
    )


# ---------------------------------------------------------------------------
# 4. Module boundary (cross-module Mapper injection)
# ---------------------------------------------------------------------------
def check_module_boundary() -> CheckResult:
    module_dir = JAVA_PKG_DIR / "module"
    if not module_dir.exists():
        return CheckResult("module-boundary", False, f"module dir missing: {_rel(module_dir)}")
    mapper_domain = {}
    for domain in sorted(os.listdir(module_dir)):
        mdir = module_dir / domain / "mapper"
        if mdir.is_dir():
            for fn in os.listdir(mdir):
                if fn.endswith("Mapper.java"):
                    mapper_domain[fn[:-5]] = domain
    field_re = re.compile(r"private\s+final\s+(\w+Mapper)\s+\w+\s*;")
    violations: List[str] = []
    for domain in sorted(os.listdir(module_dir)):
        ddir = module_dir / domain
        if not ddir.is_dir():
            continue
        for path in _iter_files(ddir, (".java",)):
            text, _ = _read_text_and_bom(path)
            for m in field_re.finditer(text):
                cls = m.group(1)
                owner = mapper_domain.get(cls)
                if owner and owner != domain:
                    lineno = text[:m.start()].count("\n") + 1
                    violations.append(
                        f"{_rel(path, JAVA_PKG_DIR)}:{lineno} injected {cls} (owner={owner}, current={domain})"
                    )
    return CheckResult(
        name="module-boundary",
        passed=len(violations) == 0,
        summary=f"indexed {len(mapper_domain)} mappers, violations: {len(violations)}",
        details=violations,
    )


# ---------------------------------------------------------------------------
# 5. Mapper XML SELECT * check
# ---------------------------------------------------------------------------
def check_select_star() -> CheckResult:
    if not MAPPER_XML_DIR.exists():
        return CheckResult("select-star", False, f"mapper dir missing: {_rel(MAPPER_XML_DIR)}")
    hits: List[str] = []
    total_files = 0
    for path in _iter_files(MAPPER_XML_DIR, (".xml",)):
        total_files += 1
        text, _ = _read_text_and_bom(path)
        for num, line in enumerate(text.splitlines(), 1):
            if re.search(r"SELECT\s+\*", line, re.I):
                hits.append(f"{_rel(path, MAPPER_XML_DIR)}:{num} {line.strip()[:120]}")
    return CheckResult(
        name="select-star",
        passed=len(hits) == 0,
        summary=f"scanned {total_files} mapper XML files, SELECT * hits: {len(hits)}",
        details=hits,
    )


# ---------------------------------------------------------------------------
# 6. Mojibake & replacement char scan
# ---------------------------------------------------------------------------
GBK_MARKERS = set("锛銆鐨璇鏌鍒鑾闂灏鏂浠瀵缂鍔鏄涓鍗鐐妫鏁瀹鐢鍙绋璁瘎鏃鏈澶瀛鍜鎴闁閻缁寮")


def _is_suspicious_char(ch: str) -> bool:
    code = ord(ch)
    if code == 0xFFFD:
        return True
    if 0x0590 <= code <= 0x05FF:
        return True
    if 0x0400 <= code <= 0x04FF:
        return True
    if 0xE000 <= code <= 0xF8FF:
        return True
    return False


def check_mojibake() -> CheckResult:
    src_dir = BOOT_DIR / "src"
    if not src_dir.exists():
        return CheckResult("mojibake", False, f"src dir missing: {_rel(src_dir)}")
    bad: List[str] = []
    for path in _iter_files(src_dir, (".java", ".xml")):
        raw = path.read_bytes()
        if raw.startswith(b"\xef\xbb\xbf"):
            raw = raw[3:]
        try:
            text = raw.decode("utf-8")
        except UnicodeDecodeError:
            bad.append(f"{_rel(path, src_dir)} | DECODE_ERROR")
            continue
        hits = sum(1 for ch in text if _is_suspicious_char(ch))
        gbk = sum(1 for ch in text if ch in GBK_MARKERS)
        if hits or gbk:
            bad.append(f"{_rel(path, src_dir)} | mojibake ({hits + gbk})")
    return CheckResult(
        name="mojibake",
        passed=len(bad) == 0,
        summary=f"bad files: {len(bad)}",
        details=bad,
    )


# ---------------------------------------------------------------------------
# 7. Operational files, BOM, old package residue, XML namespace check
# ---------------------------------------------------------------------------
OPS_FILES = [
    "conf/application.yml",
    "build.sh",
    "build-and-run.sh",
    "card-learn.sh",
]
OLD_PKG_RE = re.compile(
    r"com\.card\.learn\.(controller|service\.impl|mapper|entity|dto|vo|config|filter|util)\."
)
NS_RE = re.compile(r'<mapper\s+namespace="([^"]+)"')


def check_ops_integrity() -> CheckResult:
    issues: List[str] = []
    # Ops files
    for rel_file in OPS_FILES:
        if not (BOOT_DIR / rel_file).exists():
            issues.append(f"[ops-missing] card-learn-boot/{rel_file}")
    # BOM scan
    for path in _iter_files(BOOT_DIR, (".java", ".xml", ".yml")):
        if path.name.startswith("."):
            continue
        _, bom = _read_text_and_bom(path)
        if bom:
            issues.append(f"[bom] {_rel(path, BOOT_DIR)}")
    # Old package residue
    for path in _iter_files(BOOT_DIR, (".java", ".xml")):
        if "src/test/" in _rel(path, BOOT_DIR):
            continue
        text, _ = _read_text_and_bom(path)
        for m in OLD_PKG_RE.finditer(text):
            lineno = text.count("\n", 0, m.start()) + 1
            issues.append(f"[old-pkg] {_rel(path, BOOT_DIR)}:{lineno} {m.group(0)}")
    # XML namespace matches Java Mapper class
    for path in _iter_files(MAPPER_XML_DIR, (".xml",)):
        text, _ = _read_text_and_bom(path)
        m = NS_RE.search(text)
        if not m:
            issues.append(f"[xml-ns] {_rel(path, MAPPER_XML_DIR)} has no namespace")
            continue
        cls_path = JAVA_DIR / (m.group(1).replace(".", "/") + ".java")
        if not cls_path.exists():
            issues.append(f"[xml-ns] {_rel(path, MAPPER_XML_DIR)} -> missing class {m.group(1)}")
    return CheckResult(
        name="ops-integrity",
        passed=len(issues) == 0,
        summary=f"integrity issues: {len(issues)}",
        details=issues,
    )


# ---------------------------------------------------------------------------
# 8. JSON dataset quality gate (sql/json/)
# ---------------------------------------------------------------------------
JSON_DATA_DIR = REPO_ROOT / "sql" / "json"
REQUIRED_CARD_FIELDS = ("front_content", "back_content", "difficulty_level", "chapter", "tags")

# Common CS / medical uppercase tokens exempted from OCR-noise detection
KNOWN_ACRONYMS = {
    "TCP", "UDP", "HTTP", "HTTPS", "SMTP", "POP3", "IMAP", "DNS", "DHCP", "ICMP", "IGMP",
    "OSPF", "RIP", "BGP", "VLAN", "CSMA", "CDMA", "FDMA", "TDMA", "WDMA", "CIDR", "NAT",
    "ARP", "RARP", "PPP", "HDLC", "IEEE", "ISO", "OSI", "MIME", "TLS", "SSL", "MTU", "MSS",
    "RTT", "TTL", "TOS", "ACK", "SYN", "FIN", "RST", "TIME", "WAIT", "DIFS", "SIFS", "RTS",
    "CTS", "LPM", "CRC", "HTML", "JSON", "YAML", "REST", "API", "SQL", "ACID", "BASE",
    "CPU", "ALU", "RISC", "CISC", "VLIW", "SRAM", "DRAM", "EPROM", "EEPROM", "DDR", "SDRAM",
    "DMA", "IRQ", "ISR", "CPI", "IPC", "MIPS", "MFLOPS", "RAID", "BIOS", "UEFI", "MMU",
    "TLB", "LRU", "FIFO", "OPT", "NRU", "PCB", "TCB", "POSIX", "UNIX", "SPOOL", "NFS",
    "FAT", "NTFS", "EXT", "DAG", "KMP", "AVL", "BST", "BFS", "DFS", "MST", "ASL", "WPL",
    "LIFO", "NULL", "TRUE", "FALSE", "ASCII", "UTF", "ANSI", "CMOS", "USB",
    "SATA", "PCI", "PCIE", "NVME", "HDMI", "ISA", "SIMD", "MIMD", "SISD", "MISD",
    "CLOSED", "ESTABLISHED", "LISTEN", "LAST", "CLOSING", "PORT", "PASV", "GET", "POST",
    "PTCA", "STEMI", "NSTEMI", "COPD", "ARDS", "DIC", "SLE", "ECG", "EEG", "MRI", "CBC",
    "WBC", "RBC", "PLT", "AST", "ALT", "BUN", "GFR", "INR", "APTT", "CRP", "ESR", "PCT",
    "TSH", "BMI", "MAP", "CVP", "ICP", "GCS", "CPR", "AED", "ACLS", "ICU", "CCU", "PEEP",
    "AIDS", "HIV", "HBV", "HCV", "DNA", "RNA", "ATP", "ADH", "ACTH", "BNP", "ACEI", "ARB",
    "NSAID", "PPI", "WHO", "AHA", "TNM", "NYHA", "GOLD", "CHILD", "PUGH", "ASA", "APACHE",
    "MODS", "SIRS", "DVT", "PTE", "PAH", "CABG", "ABG", "UGI", "IBS", "IBD", "GERD",
    "PUD", "CKD", "AKI", "ESRD", "BPH", "UTI", "PID", "HPV", "AFP", "CEA", "PSA", "HLA",
    "TPN", "CLOCK", "SCAN", "CSCAN", "SRTF", "FCFS", "SSTF", "LOOK", "CLOOK", "HRRN",
    "WRITE", "BACK", "THROUGH", "BURST", "SWAP",
    "EXEC", "FORK", "KILL", "WAITPID", "STAT", "INODE", "BLOCK", "SIZE", "PAGE", "FAULT",
    "DEADLOCK", "MUTEX", "SEMAPHORE", "MONITOR", "LOCK", "FREE", "STACK", "HEAP", "QUEUE",
}


def detect_ocr_noise(text: str) -> str | None:
    """Return a short reason if text looks like OCR-corrupted noise, else None."""
    cleaned = re.sub(r"\$\$?.*?\$\$?", " ", text, flags=re.S)
    cleaned = re.sub(r"`[^`]*`", " ", cleaned)
    # 1. Suspicious all-caps words (>=4 chars) outside medical/CS whitelist
    caps = [
        w for w in re.findall(r"\b[A-Z]{4,}\b", cleaned)
        if w not in KNOWN_ACRONYMS
    ]
    if len(caps) >= 2:
        return f"suspicious caps tokens: {caps[:3]}"
    # 2. Spaced-out broken OCR words (e.g. "S e R V R", "R e l e a s e")
    if re.search(r"(?<![A-Za-z0-9_])(?:[A-Za-z]\s+){3,}[A-Za-z](?![A-Za-z0-9_])", cleaned):
        return "spaced single-letter OCR sequence"
    # 3. Repeated stray punctuation artifacts from OCR (exclude CS array syntax [] / ]])
    if re.search(r"[|<>~`]{2,}|\[\[", cleaned):
        return "stray OCR bracket/symbol sequence"
    # 4. Random mixed-case OCR garbage: >=3 standalone short English fragments (2-3 letters)
    #    adjacent to CJK punctuation with non-standard capitalization
    if re.search(r"\b(?:[A-Z]{2,3}\s+){3,}[A-Z]{2,3}\b", cleaned):
        seq = re.findall(r"\b(?:[A-Z]{2,3}\s+){3,}[A-Z]{2,3}\b", cleaned)[0]
        tokens = seq.split()
        if sum(1 for t in tokens if t not in KNOWN_ACRONYMS) >= 2:
            return f"garbled uppercase OCR sequence: '{seq[:30]}'"
    return None


def check_json_data(min_per_chapter: int = 0, strict_content: bool = False) -> CheckResult:
    if not JSON_DATA_DIR.exists():
        return CheckResult("json-data", False, f"json dir missing: {_rel(JSON_DATA_DIR)}")
    issues: List[str] = []
    targets: List[Path] = []
    for sub in ("all", "cn", "co", "ds", "os", "stages"):
        d = JSON_DATA_DIR / sub
        if d.is_dir():
            targets.extend(sorted(d.glob("*.json")))
    total_cards = 0
    for path in targets:
        rel_path = _rel(path, JSON_DATA_DIR)
        try:
            data = json.loads(path.read_text(encoding="utf-8-sig"))
        except Exception as exc:  # noqa: BLE001
            issues.append(f"[json-error] {rel_path}: {exc}")
            continue
        if not isinstance(data, list):
            issues.append(f"[schema] {rel_path}: expected JSON array")
            continue
        if min_per_chapter > 0 and path.parent.name in ("cn", "co", "ds", "os") and len(data) < min_per_chapter:
            issues.append(f"[min-cards] {rel_path}: {len(data)} < {min_per_chapter}")
        total_cards += len(data)
        seen = set()
        seen_backs = set()
        for idx, item in enumerate(data, 1):
            if not isinstance(item, dict):
                issues.append(f"[schema] {rel_path}#{idx}: item is not an object")
                continue
            for field_name in REQUIRED_CARD_FIELDS:
                if field_name not in item or not item[field_name]:
                    issues.append(f"[missing] {rel_path}#{idx}: missing/empty '{field_name}'")
            q = str(item.get("front_content") or "").strip()
            a = str(item.get("back_content") or "").strip()
            if "\ufffd" in q or "\ufffd" in a:
                issues.append(f"[mojibake] {rel_path}#{idx}: contains U+FFFD")
            if q.count("$") % 2 == 1 or a.count("$") % 2 == 1:
                issues.append(f"[latex] {rel_path}#{idx}: unmatched '$' delimiter")
            norm = re.sub(r"\s+", "", q.lower())
            if norm:
                if norm in seen:
                    issues.append(f"[dup] {rel_path}#{idx}: duplicate front_content")
                seen.add(norm)
            if strict_content:
                norm_back = re.sub(r"\s+", "", a.lower())
                if norm_back:
                    if norm_back in seen_backs:
                        issues.append(f"[dup-back] {rel_path}#{idx}: duplicate back_content")
                    seen_backs.add(norm_back)
                noise_reason = detect_ocr_noise(a)
                if noise_reason:
                    issues.append(f"[ocr-noise] {rel_path}#{idx}: {noise_reason}")
    return CheckResult(
        name="json-data",
        passed=len(issues) == 0,
        summary=f"checked {len(targets)} JSON files ({total_cards} entries), issues: {len(issues)}",
        details=issues,
    )


# ---------------------------------------------------------------------------
# 9. Post-deploy HTTP smoke check
# ---------------------------------------------------------------------------
def _http_probe(
    url: str,
    expected_statuses: set[int],
    token: str | None = None,
    body_contains: str | None = None,
) -> tuple[bool, str]:
    headers = {"Authorization": f"Bearer {token}"} if token else {}
    req = urllib.request.Request(url, method="GET", headers=headers)
    body = ""
    try:
        with urllib.request.urlopen(req, timeout=8) as resp:
            code = resp.getcode()
            if body_contains:
                body = resp.read().decode("utf-8", errors="ignore")
    except urllib.error.HTTPError as e:
        code = e.code
    except Exception as exc:  # noqa: BLE001
        return False, f"FAIL {url} -> {exc}"
    ok = code in expected_statuses
    if ok and body_contains and body_contains not in body:
        return False, f"FAIL {url} -> HTTP {code} missing expected body '{body_contains}'"
    tag = "OK  " if ok else "FAIL"
    extra = f" (contains '{body_contains}')" if (ok and body_contains) else ""
    return ok, f"{tag} {url} -> HTTP {code} (expected {sorted(expected_statuses)}){extra}"


def check_smoke(base_url: str, token: str | None = None) -> CheckResult:
    base = base_url.rstrip("/")
    probes = [
        (f"{base}/actuator/health", {200}, None, "UP"),
        (f"{base}/miniprogram/majors", {200}, None, None),
        (f"{base}/learning/exam/papers", {401, 403}, None, None),
        (f"{base}/learning/roadmap/active", {401, 403}, None, None),
        (f"{base}/learning/sprint/risk-report", {401, 403}, None, None),
    ]
    if token:
        probes.extend([
            (f"{base}/learning/briefing/today", {200}, token, None),
            (f"{base}/learning/stats/weak-tags", {200}, token, None),
            (f"{base}/learning/roadmap/active", {200}, token, None),
        ])
    details = []
    all_ok = True
    for url, expected, tok, body_contains in probes:
        ok, msg = _http_probe(url, expected, tok, body_contains)
        all_ok = all_ok and ok
        details.append(msg)
    return CheckResult(
        name="smoke",
        passed=all_ok,
        summary=f"probed {len(probes)} endpoints ({'passed' if all_ok else 'failed'})",
        details=details,
    )


UI_WIRING_TARGETS = (
    "mergeDecks",
    "pruneMasteredFromDeck",
    "createDeckFromExamAttempt",
    "previewDeckImport",
    "importDeckText",
    "weakTags",
)


def _scan_ui_refs(root: Path, suffixes: tuple[str, ...], skip_parts: tuple[str, ...], symbols: Sequence[str]) -> tuple[list[str], list[str]]:
    corpus_parts: list[str] = []
    if root.exists():
        for p in root.rglob("*"):
            if not p.is_file() or p.suffix not in suffixes:
                continue
            rel = p.relative_to(REPO_ROOT).as_posix()
            if any(sp in rel for sp in skip_parts):
                continue
            try:
                corpus_parts.append(p.read_text(encoding="utf-8", errors="ignore"))
            except OSError:
                continue
    corpus = "\n".join(corpus_parts)
    wired = [s for s in symbols if re.search(rf"\b{re.escape(s)}\b", corpus)]
    missing = [s for s in symbols if s not in wired]
    return wired, missing


def check_ui_wiring() -> CheckResult:
    """Advisory check: verify key v4.6-v5.3 APIs are actually called from UI views/pages, not only declared in services."""
    platforms = [
        ("mini", REPO_ROOT / "card-mini" / "pages", (".js", ".wxml"), ("utils/",)),
        ("ios", REPO_ROOT / "card-ios" / "CardLearn" / "Views", (".swift",), ("Services/",)),
        ("android", REPO_ROOT / "card-android" / "app" / "src" / "main" / "java", (".kt",), ("/network/",)),
        ("harmony", REPO_ROOT / "card-next" / "entry" / "src" / "main" / "ets", (".ets",), ("/services/",)),
    ]
    details: list[str] = []
    total_wired = 0
    total_slots = len(platforms) * len(UI_WIRING_TARGETS)
    for label, root, suffixes, skip_parts in platforms:
        # Mini-program names its weakTags client wrapper getWeakTags
        symbols = [("getWeakTags" if (label == "mini" and s == "weakTags") else s) for s in UI_WIRING_TARGETS]
        wired, missing = _scan_ui_refs(root, suffixes, skip_parts, symbols)
        total_wired += len(wired)
        miss_text = ", ".join(missing) if missing else "none"
        details.append(f"{label:8s} wired {len(wired)}/{len(symbols)} | missing: {miss_text}")
    return CheckResult(
        name="ui-wiring",
        passed=True,
        advisory=True,
        summary=f"advisory UI wiring audit: {total_wired}/{total_slots} key v4.6-v5.3 API slots called from UI",
        details=details,
    )


CHECK_REGISTRY: dict[str, Callable[[], CheckResult]] = {
    "jdk8": check_jdk8,
    "mini-ui": check_mini_ui,
    "api-parity": check_api_parity,
    "ui-wiring": check_ui_wiring,
    "module-boundary": check_module_boundary,
    "select-star": check_select_star,
    "mojibake": check_mojibake,
    "ops-integrity": check_ops_integrity,
    "json-data": check_json_data,
}
DEFAULT_STATIC_ORDER = list(CHECK_REGISTRY.keys())


def build_parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(
        description="Card Learn unified quality gate & audit CLI",
    )
    p.add_argument(
        "checks",
        nargs="*",
        default=["all"],
        help=f"Checks to run: all, smoke, or any of {', '.join(DEFAULT_STATIC_ORDER)}",
    )
    p.add_argument("--base-url", default="http://127.0.0.1:8080", help="Base URL for smoke check")
    p.add_argument("--token", default=None, help="Optional JWT token for authenticated smoke probes")
    p.add_argument("--min-per-chapter", type=int, default=0, help="Require >= N cards per 408 chapter JSON")
    p.add_argument("--strict-content", action="store_true", help="Also fail on duplicate back_content or OCR noise in json-data")
    p.add_argument("--include-smoke", action="store_true", help="Include smoke check when running 'all'")
    p.add_argument("--json", action="store_true", help="Print structured JSON output")
    p.add_argument("--fail-fast", action="store_true", help="Stop on first failed check")
    p.add_argument("-v", "--verbose", action="store_true", help="Show all detail lines without truncation")
    return p


def main(argv: Sequence[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    targets: List[str] = []
    valid = set(DEFAULT_STATIC_ORDER) | {"all", "smoke"}
    for item in args.checks:
        if item not in valid:
            print(f"ERROR: unknown check '{item}'. Choose from: {', '.join(sorted(valid))}", file=sys.stderr)
            return 2
        if item == "all":
            targets.extend(DEFAULT_STATIC_ORDER)
            if args.include_smoke:
                targets.append("smoke")
        else:
            targets.append(item)
    # Deduplicate preserving order
    seen = set()
    ordered = [t for t in targets if not (t in seen or seen.add(t))]

    results: List[CheckResult] = []
    for name in ordered:
        if name == "smoke":
            res = check_smoke(args.base_url, args.token)
        elif name == "json-data":
            res = check_json_data(args.min_per_chapter, args.strict_content)
        else:
            res = CHECK_REGISTRY[name]()
        results.append(res)
        if args.fail_fast and not res.passed and not res.advisory:
            break

    failed = [r for r in results if not r.passed and not r.advisory]
    if args.json:
        payload = {
            "passed": len(failed) == 0,
            "failed_checks": [r.name for r in failed],
            "results": [
                {
                    "name": r.name,
                    "passed": r.passed,
                    "advisory": r.advisory,
                    "summary": r.summary,
                    "details": r.details,
                }
                for r in results
            ],
        }
        print(json.dumps(payload, ensure_ascii=False, indent=2))
    else:
        max_lines = 10_000 if args.verbose else 25
        for r in results:
            badge = "INFO" if r.advisory else ("PASS" if r.passed else "FAIL")
            print(f"[{badge}] {r.name:16s} - {r.summary}")
            for line in r.details[:max_lines]:
                print(f"       {line}")
            if len(r.details) > max_lines:
                print(f"       ... ({len(r.details) - max_lines} more; use -v to show all)")
        print("-" * 64)
        if failed:
            print(f"RESULT: FAILED ({len(failed)}/{len(results)}) -> {', '.join(r.name for r in failed)}")
        else:
            print(f"RESULT: PASSED ({len(results)} check(s) completed)")

    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
