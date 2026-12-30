#!/usr/bin/env bash

# ============================================================================
# Card Learn 一键停止脚本（关闭后台运行的后端 + 前端服务）
#
# 用法：
#   ./stop-all.sh                # 同时停止后端与前端
#   ./stop-all.sh --backend-only # 仅停止后端
#   ./stop-all.sh --web-only     # 仅停止前端
# ============================================================================

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
BACKEND_DIR="${SCRIPT_DIR}/card-learn-boot"
WEB_DIR="${SCRIPT_DIR}/card-ui"
WEB_PID_FILE="${WEB_DIR}/dev.pid"
STOP_TIMEOUT="${STOP_TIMEOUT:-10}"

STOP_BACKEND=1
STOP_WEB=1

for arg in "$@"; do
    case "$arg" in
        --backend-only) STOP_WEB=0 ;;
        --web-only)     STOP_BACKEND=0 ;;
        -h|--help)
            sed -n '3,10p' "$0"
            exit 0
            ;;
        *)
            echo "未知参数: $arg (支持 --backend-only / --web-only)" >&2
            exit 1
            ;;
    esac
done

if [ -t 1 ]; then
    RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; NC='\033[0m'
else
    RED=''; GREEN=''; YELLOW=''; BLUE=''; NC=''
fi

print_info()    { echo -e "${BLUE}[INFO]${NC} $*"; }
print_success() { echo -e "${GREEN}[OK]${NC}   $*"; }
print_warning() { echo -e "${YELLOW}[WARN]${NC} $*"; }

stop_pid() {
    local pid=$1 i=0
    kill "$pid" 2>/dev/null || return 0
    while kill -0 "$pid" 2>/dev/null && [ "$i" -lt "$STOP_TIMEOUT" ]; do
        sleep 1
        i=$((i + 1))
    done
    if kill -0 "$pid" 2>/dev/null; then
        kill -9 "$pid" 2>/dev/null || true
        sleep 1
    fi
    return 0
}

stop_web() {
    local stopped=0
    if [ -f "$WEB_PID_FILE" ]; then
        local pid
        pid=$(tr -dc '0-9' < "$WEB_PID_FILE")
        if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
            print_info "正在停止前端 (card-ui, PID: ${pid})..."
            stop_pid "$pid"
            stopped=1
        fi
        rm -f "$WEB_PID_FILE"
    fi

    if command -v pgrep >/dev/null 2>&1; then
        local pids p
        pids=$(pgrep -f "${WEB_DIR}/node_modules/.*vite" 2>/dev/null || true)
        if [ -n "$pids" ]; then
            print_warning "发现前端残留进程: $(echo "$pids")，正在清理..."
            for p in $pids; do
                stop_pid "$p"
                stopped=1
            done
        fi
    fi

    if [ "$stopped" -eq 1 ]; then
        print_success "前端 (card-ui) 已停止"
    else
        print_warning "前端 (card-ui) 未在运行"
    fi
}

echo ""
echo "=========================================================="
echo "   Card Learn 一键停止后台服务"
echo "=========================================================="
echo ""

if [ "$STOP_WEB" -eq 1 ]; then
    stop_web
fi

if [ "$STOP_BACKEND" -eq 1 ]; then
    bash "${BACKEND_DIR}/card-learn.sh" stop
fi

echo ""
print_success "停止流程执行完毕。"
echo ""
