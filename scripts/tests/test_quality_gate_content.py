"""Unit tests for v5.3 json-data strict content checks in scripts/quality_gate.py."""
from __future__ import annotations

import json
import sys
from pathlib import Path

SCRIPTS_DIR = Path(__file__).resolve().parents[1]
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

import quality_gate as qg  # noqa: E402


def test_detect_ocr_noise_flags_gibberish_caps():
    assert qg.detect_ocr_noise("植入支架者还需联 RELEASES FERC") is not None


def test_detect_ocr_noise_allows_cs_and_medical_terms():
    assert qg.detect_ocr_noise("TCP 连接从 ESTABLISHED 到 CLOSED，使用 FCFS / SSTF / LOOK 调度。") is None
    assert qg.detect_ocr_noise("p[j] == p[next[j]] 且 Max[][] 为二维数组。") is None
    assert qg.detect_ocr_noise("PTCA 术后监测 ECG 与 BNP。") is None


def test_detect_ocr_noise_flags_spaced_letters():
    assert qg.detect_ocr_noise("年龄>75 S e R V R 选择溶栓治疗") is not None


def test_strict_content_catches_duplicate_back_content(tmp_path: Path, monkeypatch):
    all_dir = tmp_path / "all"
    all_dir.mkdir(parents=True)
    sample = [
        {
            "chapter": "C1",
            "tags": ["t"],
            "front_content": "问题一",
            "back_content": "完全相同的错误答案文本",
            "difficulty_level": 3,
        },
        {
            "chapter": "C1",
            "tags": ["t"],
            "front_content": "问题二",
            "back_content": "完全相同的错误答案文本",
            "difficulty_level": 3,
        },
    ]
    (all_dir / "dup.json").write_text(json.dumps(sample, ensure_ascii=False), encoding="utf-8")
    monkeypatch.setattr(qg, "JSON_DATA_DIR", tmp_path)
    res_loose = qg.check_json_data(min_per_chapter=0, strict_content=False)
    assert res_loose.passed
    res_strict = qg.check_json_data(min_per_chapter=0, strict_content=True)
    assert not res_strict.passed
    assert any("[dup-back]" in d for d in res_strict.details)
