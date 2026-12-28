#!/usr/bin/env bash

# ============================================================================
# card-learn-boot 日志清理脚本，可配合 crontab 定期执行
#
# 使用方法:
#   1. 直接执行: ./clean_logs.sh
#   2. 配置 crontab（脚本自身会写 logs/clean.log，无需再重定向到该文件）:
#      crontab -e
#      0 3 * * * /path/to/card-learn-boot/scripts/clean_logs.sh >/dev/null 2>&1
#
# 原则:
#   - 正在写入的日志（console.log、gc.log、应用主日志等）只做原地截断，不删除、不 mv，
#     否则写入进程仍持有旧文件句柄，导致日志丢失且磁盘空间不释放。
#   - 只使用 POSIX/通用命令（wc/du -k/ls -t），兼容 Linux 与 macOS。
# ============================================================================

APP_NAME="card-learn-boot"
APP_HOME="$(cd "$(dirname "$0")/.." && pwd)"
LOG_DIR="${CLEAN_LOG_DIR:-${APP_HOME}/logs}"

# 与 logback-spring.xml (maxHistory=30, totalSizeCap=500MB) 保持一致，避免提前误删
LOG_RETENTION_DAYS=${LOG_RETENTION_DAYS:-30}       # 历史日志保留天数
GC_LOG_RETENTION_DAYS=${GC_LOG_RETENTION_DAYS:-7}  # 历史 GC 日志保留天数
MAX_LOG_SIZE_MB=${MAX_LOG_SIZE_MB:-100}            # 单文件上限(MB)，超过后截断保留末尾一半
MAX_TOTAL_SIZE_MB=${MAX_TOTAL_SIZE_MB:-600}        # 目录总上限(MB)，超过后删除最旧的历史文件至 80%
KEEP_HEAP_DUMPS=${KEEP_HEAP_DUMPS:-2}              # 保留最新 heap dump 个数
KEEP_HS_ERR=${KEEP_HS_ERR:-5}                      # 保留最新 JVM 崩溃日志个数

CLEAN_LOG="${LOG_DIR}/clean.log"

# ==================== 工具函数 ====================

log() {
    local ts
    ts=$(date '+%Y-%m-%d %H:%M:%S')
    echo "[$ts] $*"
    if [ -d "$LOG_DIR" ]; then
        echo "[$ts] $*" >> "$CLEAN_LOG"
    fi
}

file_size() {
    local s
    s=$(wc -c < "$1" 2>/dev/null) || s=0
    echo $((s + 0))
}

human_size() {
    local b=$1
    if [ "$b" -ge 1073741824 ]; then
        echo "$((b / 1073741824))G"
    elif [ "$b" -ge 1048576 ]; then
        echo "$((b / 1048576))M"
    elif [ "$b" -ge 1024 ]; then
        echo "$((b / 1024))K"
    else
        echo "${b}B"
    fi
}

# 正在被写入的日志文件
is_active_log() {
    case "$(basename "$1")" in
        console.log|gc.log|clean.log|"${APP_NAME}.log"|"${APP_NAME}-error.log"|*.current) return 0 ;;
    esac
    return 1
}

# 原地截断（保持 inode），只保留末尾 keep 字节
truncate_keep_tail() {
    local f=$1 keep=$2 tmp="${1}.truncating.$$"
    tail -c "$keep" "$f" > "$tmp" && cat "$tmp" > "$f"
    rm -f "$tmp"
}

validate_config() {
    local name val
    for name in LOG_RETENTION_DAYS GC_LOG_RETENTION_DAYS MAX_LOG_SIZE_MB MAX_TOTAL_SIZE_MB KEEP_HEAP_DUMPS KEEP_HS_ERR; do
        val="${!name}"
        case "$val" in
            ''|*[!0-9]*) echo "配置 ${name} 必须为非负整数，当前: '${val}'" >&2; exit 1 ;;
        esac
    done
}

# ==================== 清理步骤 ====================

# 删除过期的历史日志（不含 GC 日志与活动日志）
clean_expired_logs() {
    log "删除超过 ${LOG_RETENTION_DAYS} 天的历史日志..."
    local f sz count=0 total=0
    while IFS= read -r -d '' f; do
        is_active_log "$f" && continue
        sz=$(file_size "$f")
        rm -f "$f"
        count=$((count + 1))
        total=$((total + sz))
        log "删除: $f ($(human_size "$sz"))"
    done < <(find "$LOG_DIR" -type f \( -name '*.log' -o -name '*.log.gz' -o -name '*.log.[0-9]*' \) \
                ! -name 'gc.log*' -mtime +"$LOG_RETENTION_DAYS" -print0)
    log "删除过期日志: ${count} 个文件，释放 $(human_size "$total")"
}

# 删除过期的 GC 历史日志（gc.log 本身由 JVM 滚动，不在此处理）
clean_gc_logs() {
    log "删除超过 ${GC_LOG_RETENTION_DAYS} 天的 GC 历史日志..."
    local f count=0
    while IFS= read -r -d '' f; do
        is_active_log "$f" && continue
        rm -f "$f"
        count=$((count + 1))
        log "删除 GC 日志: $f"
    done < <(find "$LOG_DIR" -type f \( -name 'gc.log.*' -o -name 'gc-*.log' \) -mtime +"$GC_LOG_RETENTION_DAYS" -print0)
    log "删除 GC 历史日志: ${count} 个文件"
}

# 截断超大日志（原地截断，保留末尾一半，避免下次很快又触发）
clean_large_logs() {
    log "检查超过 ${MAX_LOG_SIZE_MB}MB 的日志文件..."
    local f sz count=0 keep=$((MAX_LOG_SIZE_MB * 1024 * 1024 / 2))
    while IFS= read -r -d '' f; do
        sz=$(file_size "$f")
        truncate_keep_tail "$f" "$keep"
        count=$((count + 1))
        log "截断: $f (原大小 $(human_size "$sz"))"
    done < <(find "$LOG_DIR" -type f -name '*.log' ! -name 'clean.log' -size +"${MAX_LOG_SIZE_MB}"M -print0)
    log "截断超大日志: ${count} 个文件"
}

# 只保留最新的 N 个匹配文件
keep_latest() {
    local pattern=$1 keep=$2 label=$3 f files=()
    while IFS= read -r -d '' f; do
        files+=("$f")
    done < <(find "$LOG_DIR" -maxdepth 1 -type f -name "$pattern" -print0)
    [ "${#files[@]}" -gt "$keep" ] || return 0
    while IFS= read -r f; do
        rm -f "$f"
        log "删除${label}: $f"
    done < <(ls -1t "${files[@]}" | tail -n +"$((keep + 1))")
}

clean_debug_files() {
    log "清理 heap dump（保留 ${KEEP_HEAP_DUMPS} 个）和 JVM 错误日志（保留 ${KEEP_HS_ERR} 个）..."
    keep_latest '*.hprof' "$KEEP_HEAP_DUMPS" " heap dump"
    keep_latest 'hs_err_pid*.log' "$KEEP_HS_ERR" " JVM 错误日志"
}

# 目录总大小超限时，从最旧的历史文件开始删除，直到降至上限的 80%
check_total_size() {
    local total_kb limit_kb target_kb f sz files=()
    total_kb=$(du -sk "$LOG_DIR" 2>/dev/null | awk '{print $1}')
    total_kb=${total_kb:-0}
    limit_kb=$((MAX_TOTAL_SIZE_MB * 1024))
    log "当前日志目录总大小: $((total_kb / 1024))MB (上限 ${MAX_TOTAL_SIZE_MB}MB)"
    [ "$total_kb" -gt "$limit_kb" ] || return 0

    target_kb=$((limit_kb * 80 / 100))
    log "警告: 超过上限，开始删除最旧的历史文件，目标 $((target_kb / 1024))MB..."

    while IFS= read -r -d '' f; do
        is_active_log "$f" || files+=("$f")
    done < <(find "$LOG_DIR" -type f -print0)

    if [ "${#files[@]}" -gt 0 ]; then
        while IFS= read -r f; do
            [ "$total_kb" -gt "$target_kb" ] || break
            sz=$(file_size "$f")
            rm -f "$f"
            total_kb=$((total_kb - sz / 1024))
            log "强制删除最旧文件: $f ($(human_size "$sz"))"
        done < <(ls -1tr "${files[@]}")
    fi

    if [ "$total_kb" -gt "$target_kb" ]; then
        log "警告: 已无可删除的历史文件，活动日志仍过大，请检查日志级别或调低 MAX_LOG_SIZE_MB"
    fi
}

# 清理日志自身超过 1MB 时保留最后 1000 行
clean_clean_log() {
    [ -f "$CLEAN_LOG" ] || return 0
    if [ "$(file_size "$CLEAN_LOG")" -gt 1048576 ]; then
        tail -n 1000 "$CLEAN_LOG" > "${CLEAN_LOG}.tmp" && mv "${CLEAN_LOG}.tmp" "$CLEAN_LOG"
        log "截断清理日志"
    fi
}

# ==================== 主执行 ====================

validate_config
mkdir -p "$LOG_DIR" || exit 1

log "========== 开始日志清理任务 =========="
log "目录: ${LOG_DIR}"
log "配置: 保留天数=${LOG_RETENTION_DAYS}, GC保留=${GC_LOG_RETENTION_DAYS}, 单文件上限=${MAX_LOG_SIZE_MB}MB, 总上限=${MAX_TOTAL_SIZE_MB}MB"

clean_expired_logs
clean_gc_logs
clean_large_logs
clean_debug_files
check_total_size
clean_clean_log

log "清理后状态: 目录大小 $(du -sh "$LOG_DIR" 2>/dev/null | awk '{print $1}')，日志文件数 $(find "$LOG_DIR" -type f -name '*.log' | wc -l | tr -d ' ')"
log "========== 日志清理任务完成 =========="
exit 0
