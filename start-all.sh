#!/usr/bin/env bash

# ============================================================================
# Card Learn 一键启动脚本（前后端独立后台运行 + 单窗口实时合并日志）
#
# 用法：
#   ./start-all.sh               # 后台启动前后端，并在当前终端实时合并输出双方日志
#   ./start-all.sh --restart     # 先停止旧进程，再重新后台启动并查看日志
#   ./start-all.sh --rebuild     # 强制重新编译后端 jar 后启动
#   ./start-all.sh --logs-only   # 不重启服务，仅重新接入实时日志
#   ./start-all.sh --no-logs     # 仅后台启动，不阻塞查看日志
#
# 退出与停止：
#   - 按 Ctrl+C 仅退出日志查看，前后端继续在后台运行
#   - 需要停止服务时，请执行：./stop-all.sh
# ============================================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
BACKEND_DIR="${SCRIPT_DIR}/card-learn-boot"
WEB_DIR="${SCRIPT_DIR}/card-ui"

BACKEND_LOG="${BACKEND_DIR}/logs/console.log"
WEB_LOG="${WEB_DIR}/dev.log"
WEB_PID_FILE="${WEB_DIR}/dev.pid"

RESTART=0
REBUILD=0
LOGS_ONLY=0
NO_LOGS=0

for arg in "$@"; do
    case "$arg" in
        --restart)   RESTART=1 ;;
        --rebuild)   REBUILD=1 ;;
        --logs-only) LOGS_ONLY=1 ;;
        --no-logs)   NO_LOGS=1 ;;
        -h|--help)
            sed -n '3,16p' "$0"
            exit 0
            ;;
        *)
            echo "未知参数: $arg (支持 --restart / --rebuild / --logs-only / --no-logs)" >&2
            exit 1
            ;;
    esac
done

if [ -t 1 ]; then
    RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; CYAN='\033[0;36m'; GRAY='\033[0;90m'; NC='\033[0m'
else
    RED=''; GREEN=''; YELLOW=''; BLUE=''; CYAN=''; GRAY=''; NC=''
fi

print_info()    { echo -e "${BLUE}[INFO]${NC} $*"; }
print_success() { echo -e "${GREEN}[OK]${NC}   $*"; }
print_warning() { echo -e "${YELLOW}[WARN]${NC} $*"; }

has_backend_jar() {
    local f
    for f in "${BACKEND_DIR}/target/card-learn-boot"*.jar "${BACKEND_DIR}/card-learn-boot"*.jar; do
        [ -f "$f" ] || continue
        case "$f" in
            *-sources.jar|*-javadoc.jar) continue ;;
        esac
        return 0
    done
    return 1
}

web_is_running() {
    if [ -f "$WEB_PID_FILE" ]; then
        local pid
        pid=$(tr -dc '0-9' < "$WEB_PID_FILE")
        if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
            echo "$pid"
            return 0
        fi
    fi
    return 1
}

echo ""
echo "=========================================================="
echo "   Card Learn 一键启动（后台独立运行 + 单窗口实时日志）"
echo "=========================================================="
echo ""

if [ "$LOGS_ONLY" -eq 0 ]; then
    if [ "$RESTART" -eq 1 ]; then
        print_info "检测到 --restart，先停止已有服务..."
        bash "${SCRIPT_DIR}/stop-all.sh"
        echo ""
    fi

    # 1. 后台启动后端（复用 card-learn.sh start）
    if [ "$REBUILD" -eq 1 ] || ! has_backend_jar; then
        print_info "正在编译后端 (card-learn-boot)..."
        bash "${BACKEND_DIR}/build.sh" auto
    fi
    print_info "后台启动后端 (card-learn-boot)..."
    bash "${BACKEND_DIR}/card-learn.sh" start

    echo ""

    # 2. 后台启动前端（如已在运行且未 --restart 则复用）
    if [ "$RESTART" -eq 0 ] && web_pid=$(web_is_running); then
        print_success "前端 (card-ui) 已在后台运行 (PID: ${web_pid})，跳过重复启动"
    else
        print_info "后台启动前端 (card-ui)..."
        bash "${SCRIPT_DIR}/start-web.sh"
    fi
fi

mkdir -p "$(dirname "$BACKEND_LOG")" "$(dirname "$WEB_LOG")"
touch "$BACKEND_LOG" "$WEB_LOG"

echo ""
echo "访问地址与日志文件："
echo "  - Web 学习端 / 管理后台 : http://localhost:3000"
echo "  - 后端 API 服务         : http://localhost:18080"
echo "  - Knife4j 接口文档      : http://localhost:18080/doc.html"
echo "  - 后端日志              : ${BACKEND_LOG}"
echo "  - 前端日志              : ${WEB_LOG}"
echo ""

if [ "$NO_LOGS" -eq 1 ]; then
    print_success "前后端已在后台运行（--no-logs 模式）。"
    print_info "查看实时日志: ./start-all.sh --logs-only"
    print_info "停止全部服务: ./stop-all.sh"
    exit 0
fi

echo "----------------------------------------------------------"
echo "实时日志已开启（[BACKEND]=后端, [WEB]=前端，无需切换窗口）"
echo "提示：按 Ctrl+C 仅退出日志查看，前后端继续在后台运行。"
echo "      停止前后端请执行：./stop-all.sh"
echo "----------------------------------------------------------"
echo ""

# 仅记录日志 tail 子进程，退出时绝不触碰前后端后台服务
TAIL_PIDS=()

stream_log() {
    local file=$1 tag=$2 color=$3
    local tail_flag="-f"
    tail -F /dev/null >/dev/null 2>&1 &
    local probe_pid=$!
    sleep 0.05
    if kill -0 "$probe_pid" 2>/dev/null; then
        kill "$probe_pid" 2>/dev/null || true
        wait "$probe_pid" 2>/dev/null || true
        tail_flag="-F"
    fi

    (
        tail -n 50 "$tail_flag" "$file" 2>/dev/null | while IFS= read -r line; do
            printf '%b%s%b %s\n' "$color" "$tag" "$NC" "$line"
        done
    ) &
    TAIL_PIDS+=($!)
}

cleanup_tail() {
    trap - INT TERM EXIT
    local p
    for p in "${TAIL_PIDS[@]}"; do
        # 结束整个子 shell 及其 tail 管道进程
        pkill -P "$p" 2>/dev/null || true
        kill "$p" 2>/dev/null || true
    done
    echo ""
    echo "=========================================================="
    echo -e "${CYAN}[INFO]${NC} 已退出日志查看，前后端服务仍在后台运行。"
    echo -e "${GRAY}[INFO] 重新看日志: ./start-all.sh --logs-only${NC}"
    echo -e "${GRAY}[INFO] 停止服务  : ./stop-all.sh${NC}"
    echo "=========================================================="
}

trap cleanup_tail INT TERM EXIT

stream_log "$BACKEND_LOG" "[BACKEND]" "$CYAN"
stream_log "$WEB_LOG"     "[WEB]    " "$GREEN"

wait
