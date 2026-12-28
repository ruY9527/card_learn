#!/usr/bin/env bash

# ============================================================================
# 启动前端开发服务 (card-ui)
# 流程：停止旧进程 -> 按需安装依赖 -> 后台启动 vite 并等待就绪
# ============================================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
APP_DIR="${SCRIPT_DIR}/card-ui"
PID_FILE="${APP_DIR}/dev.pid"
LOG_FILE="${APP_DIR}/dev.log"
VITE_BIN="${APP_DIR}/node_modules/.bin/vite"

START_TIMEOUT="${START_TIMEOUT:-30}"
STOP_TIMEOUT="${STOP_TIMEOUT:-10}"

if [ -t 1 ]; then
    RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; NC='\033[0m'
else
    RED=''; GREEN=''; YELLOW=''; BLUE=''; NC=''
fi

print_info()    { echo -e "${BLUE}[INFO]${NC} $*"; }
print_success() { echo -e "${GREEN}[SUCCESS]${NC} $*"; }
print_warning() { echo -e "${YELLOW}[WARNING]${NC} $*"; }
print_error()   { echo -e "${RED}[ERROR]${NC} $*" >&2; }

# 优雅停止：SIGTERM -> 等待 -> SIGKILL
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

# 去掉日志中的 ANSI 颜色码
strip_ansi() {
    local esc
    esc=$(printf '\033')
    sed "s/${esc}\[[0-9;]*m//g" "$1" 2>/dev/null
}

# ==================== 停止旧进程 ====================
stop_old() {
    print_info "检查是否有正在运行的 card-ui 开发服务..."

    if [ -f "$PID_FILE" ]; then
        local pid
        pid=$(tr -dc '0-9' < "$PID_FILE")
        if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
            print_warning "发现旧进程 (PID: $pid)，正在停止..."
            stop_pid "$pid"
            print_success "旧进程已停止"
        fi
        rm -f "$PID_FILE"
    fi

    # 残留进程：匹配本项目 node_modules 下的 vite（兼容旧版通过 npx 启动的进程）
    if command -v pgrep >/dev/null 2>&1; then
        local pids p
        pids=$(pgrep -f "${APP_DIR}/node_modules/.*vite" 2>/dev/null || true)
        if [ -n "$pids" ]; then
            print_warning "发现残留进程: $(echo $pids)，正在清理..."
            for p in $pids; do
                stop_pid "$p"
            done
            print_success "残留进程已清理"
        fi
    fi
}

# ==================== 安装依赖 ====================
# node_modules 缺失，或 package.json / package-lock.json 比上次安装更新时执行 npm install
install_deps() {
    cd "$APP_DIR"
    local marker="node_modules/.package-lock.json"
    if [ ! -x "$VITE_BIN" ] || [ package.json -nt "$marker" ] || { [ -f package-lock.json ] && [ package-lock.json -nt "$marker" ]; }; then
        if ! command -v npm >/dev/null 2>&1; then
            print_error "未找到 npm，请先安装 Node.js"
            exit 1
        fi
        print_info "依赖缺失或已变更，执行 npm install --legacy-peer-deps..."
        npm install --legacy-peer-deps
        print_success "依赖安装完成"
    fi
}

# ==================== 启动服务 ====================
start() {
    print_info "启动 card-ui 开发服务..."
    cd "$APP_DIR"

    # 直接运行 vite（而非 npx），保证记录的 PID 就是 vite 进程本身，停止时不会遗留子进程
    : > "$LOG_FILE"
    nohup "$VITE_BIN" --host >> "$LOG_FILE" 2>&1 < /dev/null &
    local pid=$!
    echo "$pid" > "$PID_FILE"

    local i=0 ready=0
    while [ "$i" -lt "$START_TIMEOUT" ]; do
        if ! kill -0 "$pid" 2>/dev/null; then
            rm -f "$PID_FILE"
            print_error "card-ui 启动失败，最近日志如下："
            tail -n 30 "$LOG_FILE"
            exit 1
        fi
        if strip_ansi "$LOG_FILE" | grep -q 'Local:'; then
            ready=1
            break
        fi
        sleep 1
        i=$((i + 1))
    done

    local url
    url=$(strip_ansi "$LOG_FILE" | grep -o 'http://[^ ]*' | head -1)
    if [ "$ready" -eq 1 ]; then
        print_success "card-ui 启动成功!"
    else
        print_warning "${START_TIMEOUT}s 内未检测到就绪信息，但进程仍在运行，请检查日志"
    fi
    echo ""
    echo "  PID:  $pid"
    echo "  地址: ${url:-http://localhost:5173}"
    echo "  日志: $LOG_FILE"
    echo ""
    print_info "查看日志: tail -f $LOG_FILE"
}

# ==================== 主流程 ====================
echo ""
echo "=========================================="
echo "  card-ui 前端服务启动"
echo "=========================================="
echo ""

stop_old
install_deps
start

echo ""
print_success "完成!"
