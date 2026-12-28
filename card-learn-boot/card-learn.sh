#!/usr/bin/env bash

# ============================================================================
# card-learn-boot 服务管理脚本
# 功能：启动(后台/前台)、停止、重启、状态查看、日志查看与清理
#
# 本脚本可脱离源码单独部署（与 jar、conf/ 放在同一目录），因此不依赖其他脚本。
# 注意：不使用 set -e，所有错误显式处理，避免 kill/grep 等预期内的失败导致脚本中途退出。
# ============================================================================

# ==================== 基础配置（均可通过环境变量覆盖） ====================
APP_NAME="card-learn-boot"
APP_HOME="$(cd "$(dirname "$0")" && pwd)"

CONF_DIR="${APP_HOME}/conf"
LOG_DIR="${APP_HOME}/logs"
PID_FILE="${APP_HOME}/${APP_NAME}.pid"
CONSOLE_LOG="${LOG_DIR}/console.log"
APP_LOG="${LOG_DIR}/${APP_NAME}.log"
GC_LOG_FILE="${LOG_DIR}/gc.log"

# JVM
JVM_XMS="${JVM_XMS:-256m}"
JVM_XMX="${JVM_XMX:-512m}"
GC_TYPE="${GC_TYPE:-G1}"              # G1 / Parallel / CMS(仅 JDK 8~13)
EXTRA_JAVA_OPTS="${JAVA_OPTS:-}"      # 追加的 JVM 参数，例如 JAVA_OPTS="-Dserver.port=9090"

# JDK：auto 自动检测；8 / 17 时优先使用 JDK8_HOME / JDK17_HOME
JDK_VERSION="${JDK_VERSION:-auto}"
JDK8_HOME="${JDK8_HOME:-}"
JDK17_HOME="${JDK17_HOME:-}"

# 启停超时（秒）
START_TIMEOUT="${START_TIMEOUT:-90}"
STOP_TIMEOUT="${STOP_TIMEOUT:-30}"

# 日志清理（与 logback-spring.xml 的 maxHistory=30 保持一致）
LOG_RETENTION_DAYS="${LOG_RETENTION_DAYS:-30}"
LOG_MAX_SIZE_MB="${LOG_MAX_SIZE_MB:-100}"

# 健康检查地址（可通过 HEALTH_URL 或 SERVER_PORT 覆盖；留空时自动从 conf/application.yml 推断）
HEALTH_URL="${HEALTH_URL:-}"

# ==================== 输出 ====================
if [ -t 1 ]; then
    RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; NC='\033[0m'
else
    RED=''; GREEN=''; YELLOW=''; BLUE=''; NC=''
fi

print_info()    { echo -e "${BLUE}[INFO]${NC} $*"; }
print_success() { echo -e "${GREEN}[SUCCESS]${NC} $*"; }
print_warning() { echo -e "${YELLOW}[WARNING]${NC} $*"; }
print_error()   { echo -e "${RED}[ERROR]${NC} $*" >&2; }

# ==================== 文件查找 ====================

# 查找 jar：优先 target/（开发环境），其次脚本所在目录（部署环境）
find_jar() {
    local f
    for f in "${APP_HOME}/target/${APP_NAME}"*.jar "${APP_HOME}/${APP_NAME}"*.jar; do
        [ -f "$f" ] || continue
        case "$f" in
            *-sources.jar|*-javadoc.jar) continue ;;
        esac
        echo "$f"
        return 0
    done
    return 1
}

# 查找外部配置：优先 conf/application.yml
find_config() {
    local f
    for f in "${CONF_DIR}/application.yml" "${CONF_DIR}/application.yaml" "${CONF_DIR}"/*.yml "${CONF_DIR}"/*.yaml; do
        if [ -f "$f" ]; then
            echo "$f"
            return 0
        fi
    done
    return 1
}

# ==================== 进程管理 ====================

pid_alive() {
    kill -0 "$1" 2>/dev/null
}

# 进程存活且命令行包含应用名（防止 PID 被系统复用后误判、误杀）
pid_is_app() {
    pid_alive "$1" || return 1
    local args
    # ps 不支持 -o（如 Git Bash）时退化为仅判断存活
    args=$(ps -p "$1" -o args= 2>/dev/null) || return 0
    case "$args" in
        *"$APP_NAME"*) return 0 ;;
    esac
    return 1
}

read_pid() {
    [ -f "$PID_FILE" ] || return 1
    local pid
    pid=$(tr -dc '0-9' < "$PID_FILE")
    [ -n "$pid" ] || return 1
    echo "$pid"
}

# PID 文件对应的有效进程；PID 文件失效时顺手清理
get_running_pid() {
    local pid
    pid=$(read_pid) || return 1
    if pid_is_app "$pid"; then
        echo "$pid"
        return 0
    fi
    rm -f "$PID_FILE"
    return 1
}

# 未登记在 PID 文件中、但正在运行本目录 jar 的进程（PID 文件丢失时兜底）
# 只匹配本目录下的 jar（相对路径时校验 /proc/<pid>/cwd），不会误杀其他目录部署的实例
find_orphan_pids() {
    command -v pgrep >/dev/null 2>&1 || return 0
    pgrep -f -- "-jar ${APP_HOME}/(target/)?${APP_NAME}[^ ]*\.jar" 2>/dev/null
    local p cwd
    for p in $(pgrep -f -- "-jar (\./)?(target/)?${APP_NAME}[^ ]*\.jar" 2>/dev/null); do
        [ -r "/proc/${p}/cwd" ] || continue
        cwd=$(readlink "/proc/${p}/cwd" 2>/dev/null) || continue
        case "$cwd" in
            "${APP_HOME}"|"${APP_HOME}/target") echo "$p" ;;
        esac
    done
}

# 当前所有实例 PID（空格分隔）
current_pids() {
    local pids="" pid
    if pid=$(get_running_pid); then
        pids="$pid"
    fi
    for pid in $(find_orphan_pids); do
        case " $pids " in
            *" $pid "*) ;;
            *) pids="${pids:+$pids }$pid" ;;
        esac
    done
    echo "$pids"
}

# 优雅停止单个进程：SIGTERM -> 等待 -> SIGKILL
stop_pid() {
    local pid=$1 i=0
    print_info "发送 SIGTERM 到进程 ${pid}"
    kill "$pid" 2>/dev/null
    while pid_alive "$pid" && [ "$i" -lt "$STOP_TIMEOUT" ]; do
        sleep 1
        i=$((i + 1))
        if [ $((i % 5)) -eq 0 ]; then
            print_info "等待进程退出... (${i}/${STOP_TIMEOUT}s)"
        fi
    done
    if pid_alive "$pid"; then
        print_warning "进程 ${pid} 未在 ${STOP_TIMEOUT}s 内退出，强制终止"
        kill -9 "$pid" 2>/dev/null
        sleep 1
    fi
    if pid_alive "$pid"; then
        print_error "无法停止进程 ${pid}"
        return 1
    fi
    return 0
}

# ==================== Java 环境 ====================

# 查找 java 命令（兼容非交互式 shell PATH 不完整的情况）
find_java() {
    if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/java" ]; then
        echo "${JAVA_HOME}/bin/java"
        return 0
    fi
    local c
    if c=$(command -v java 2>/dev/null); then
        echo "$c"
        return 0
    fi
    for c in /usr/bin/java /usr/java/latest/bin/java /usr/local/java/bin/java \
             /usr/lib/jvm/java-17-openjdk*/bin/java /usr/lib/jvm/java-11-openjdk*/bin/java \
             /usr/lib/jvm/java-8-openjdk*/bin/java /usr/lib/jvm/*/bin/java; do
        if [ -x "$c" ]; then
            echo "$c"
            return 0
        fi
    done
    return 1
}

# 输出 java 主版本号：1.8.0_352 -> 8，17.0.2 -> 17，21 -> 21
java_major_version() {
    local raw
    # 只取包含 version "x" 的行，跳过 "Picked up JAVA_TOOL_OPTIONS" 之类的输出
    raw=$("$1" -version 2>&1 | awk -F'"' '/version "/ {print $2; exit}')
    case "$raw" in
        "")  return 1 ;;
        1.*) raw="${raw#1.}"; echo "${raw%%[._]*}" ;;
        *)   echo "${raw%%[.+-]*}" ;;
    esac
}

# 确定 JAVA_CMD 与 JDK_VER（在当前 shell 中设置，不要在 $(...) 中调用）
resolve_java() {
    JAVA_CMD=""
    case "$JDK_VERSION" in
        auto) ;;
        8)  [ -z "$JDK8_HOME" ]  || JAVA_CMD="${JDK8_HOME}/bin/java" ;;
        17) [ -z "$JDK17_HOME" ] || JAVA_CMD="${JDK17_HOME}/bin/java" ;;
        *)  print_error "JDK_VERSION 仅支持 auto / 8 / 17，当前: ${JDK_VERSION}"; return 1 ;;
    esac

    if [ -n "$JAVA_CMD" ] && [ ! -x "$JAVA_CMD" ]; then
        print_error "指定的 JDK 不可用: ${JAVA_CMD}"
        return 1
    fi
    [ -n "$JAVA_CMD" ] || JAVA_CMD=$(find_java)
    if [ -z "$JAVA_CMD" ]; then
        print_error "未找到 Java 命令，请安装 JDK 或设置 JAVA_HOME / JDK8_HOME / JDK17_HOME"
        return 1
    fi

    JDK_VER=$(java_major_version "$JAVA_CMD")
    case "$JDK_VER" in
        ''|*[!0-9]*) print_error "无法识别 Java 版本: ${JAVA_CMD}"; return 1 ;;
    esac

    if [ "$JDK_VERSION" != "auto" ] && [ "$JDK_VER" != "$JDK_VERSION" ]; then
        print_warning "JDK_VERSION=${JDK_VERSION}，但实际使用的 Java 版本为 ${JDK_VER} (${JAVA_CMD})"
    fi
    return 0
}

# 构建 JVM 参数数组 JVM_OPTS（依赖 resolve_java 设置的 JDK_VER）
build_jvm_opts() {
    JVM_OPTS=("-Xms${JVM_XMS}" "-Xmx${JVM_XMX}")

    local gc="$GC_TYPE"
    if [ "$gc" = "CMS" ] && [ "$JDK_VER" -ge 14 ]; then
        print_warning "JDK ${JDK_VER} 已移除 CMS，改用 G1" >&2
        gc="G1"
    fi
    case "$gc" in
        G1)
            JVM_OPTS+=(-XX:+UseG1GC -XX:MaxGCPauseMillis=200 -XX:InitiatingHeapOccupancyPercent=45 -XX:+UseStringDeduplication)
            ;;
        Parallel)
            JVM_OPTS+=(-XX:+UseParallelGC)
            ;;
        CMS)
            JVM_OPTS+=(-XX:+UseConcMarkSweepGC -XX:CMSInitiatingOccupancyFraction=70 -XX:+UseCMSInitiatingOccupancyOnly)
            ;;
        *)
            print_warning "未知 GC_TYPE=${gc}，使用 JVM 默认 GC" >&2
            ;;
    esac

    if [ "$JDK_VER" -ge 17 ]; then
        JVM_OPTS+=(-XX:+DisableExplicitGC)
    else
        JVM_OPTS+=(-XX:MetaspaceSize=128m -XX:MaxMetaspaceSize=256m)
    fi

    # GC 日志：都由 JVM 自行滚动，脚本不再截断正在写入的 gc.log
    if [ "$JDK_VER" -ge 9 ]; then
        JVM_OPTS+=("-Xlog:gc*:file=${GC_LOG_FILE}:time,level,tags:filecount=5,filesize=10m")
    else
        JVM_OPTS+=("-Xloggc:${GC_LOG_FILE}" -XX:+PrintGCDetails -XX:+PrintGCDateStamps
                   -XX:+PrintGCApplicationStoppedTime
                   -XX:+UseGCLogFileRotation -XX:NumberOfGCLogFiles=5 -XX:GCLogFileSize=10M)
    fi

    # HeapDumpPath 指向目录，JVM 自动生成 java_pid<pid>.hprof（固定文件名存在时 JVM 会放弃 dump）
    JVM_OPTS+=(-XX:+HeapDumpOnOutOfMemoryError
               "-XX:HeapDumpPath=${LOG_DIR}/"
               "-XX:ErrorFile=${LOG_DIR}/hs_err_pid%p.log"
               -Djava.security.egd=file:/dev/./urandom
               -Dfile.encoding=UTF-8
               -Dsun.jnu.encoding=UTF-8)

    if [ -n "$EXTRA_JAVA_OPTS" ]; then
        local extra=()
        read -r -a extra <<< "$EXTRA_JAVA_OPTS"
        JVM_OPTS+=("${extra[@]}")
    fi
}

# 准备启动所需的 JAR_FILE / JAVA_CMD / JVM_OPTS / APP_ARGS
prepare_launch() {
    mkdir -p "$LOG_DIR" "$CONF_DIR" || return 1

    if ! JAR_FILE=$(find_jar); then
        print_error "未找到 jar 文件（已查找 ${APP_HOME}/target 与 ${APP_HOME}）"
        return 1
    fi
    resolve_java || return 1
    build_jvm_opts

    APP_ARGS=()
    local cfg
    if cfg=$(find_config); then
        # additional-location：在 jar 内默认配置基础上追加覆盖，不会丢失 jar 内配置
        APP_ARGS+=("--spring.config.additional-location=file:${cfg}")
        print_info "配置文件: ${cfg} (追加模式)"
    else
        print_warning "未找到 ${CONF_DIR} 下的配置文件，使用 jar 内默认配置"
    fi

    print_info "JAR 文件: ${JAR_FILE}"
    print_info "Java: ${JAVA_CMD} (JDK ${JDK_VER})"
    return 0
}

# 解析健康检查 URL：HEALTH_URL > SERVER_PORT > conf/application.yml 中的 port > 8080
resolve_health_url() {
    if [ -n "$HEALTH_URL" ]; then
        echo "$HEALTH_URL"
        return 0
    fi
    local port="${SERVER_PORT:-}" cfg
    if [ -z "$port" ] && cfg=$(find_config); then
        port=$(awk '/^[[:space:]]*port:[[:space:]]*/ {
            val=$2; sub(/^.*\:/, "", val); gsub(/[^0-9]/, "", val);
            if (val != "") { print val; exit }
        }' "$cfg" 2>/dev/null)
    fi
    case "$port" in
        ''|*[!0-9]*) port=8080 ;;
    esac
    echo "http://127.0.0.1:${port}/actuator/health"
}

# 等待启动完成：0=成功，1=进程退出/启动失败，2=超时但进程仍存活
# 优先探测 /actuator/health，不可用时回退到启动日志关键字匹配
wait_for_started() {
    local pid=$1 app_log_from=$2 i=0 health_url
    health_url=$(resolve_health_url)
    while [ "$i" -lt "$START_TIMEOUT" ]; do
        pid_alive "$pid" || return 1
        if grep -q 'APPLICATION FAILED TO START' "$CONSOLE_LOG" 2>/dev/null; then
            kill "$pid" 2>/dev/null
            return 1
        fi
        if command -v curl >/dev/null 2>&1 && curl -fsS --max-time 2 "$health_url" >/dev/null 2>&1; then
            return 0
        fi
        if grep -qE 'Started [^ ]+ in [0-9.]+ seconds' "$CONSOLE_LOG" 2>/dev/null; then
            return 0
        fi
        # 生产 profile 可能关闭了控制台输出，再检查本次启动后新增的应用日志
        if [ -f "$APP_LOG" ] && tail -n +"$app_log_from" "$APP_LOG" 2>/dev/null | grep -qE 'Started [^ ]+ in [0-9.]+ seconds'; then
            return 0
        fi
        sleep 1
        i=$((i + 1))
        if [ $((i % 10)) -eq 0 ]; then
            print_info "启动中... (${i}/${START_TIMEOUT}s)"
        fi
    done
    pid_alive "$pid" && return 2
    return 1
}

# ==================== 命令实现 ====================

# 后台启动
start() {
    local pids
    pids=$(current_pids)
    if [ -n "$pids" ]; then
        print_warning "${APP_NAME} 已经在运行中，PID: ${pids}"
        return 0
    fi

    print_info "正在启动 ${APP_NAME}..."
    prepare_launch || return 1

    # logback 的 LOG_PATH 为相对路径 logs/，必须在应用目录下启动
    cd "$APP_HOME" || return 1

    local app_log_from=1
    if [ -f "$APP_LOG" ]; then
        app_log_from=$(( $(wc -l < "$APP_LOG") + 1 ))
    fi

    # 先清空再以追加方式写入：日志清理时可原地截断而不产生空洞/丢日志
    : > "$CONSOLE_LOG"
    nohup "$JAVA_CMD" "${JVM_OPTS[@]}" -jar "$JAR_FILE" "${APP_ARGS[@]}" >> "$CONSOLE_LOG" 2>&1 < /dev/null &
    local pid=$!
    echo "$pid" > "$PID_FILE"
    print_info "进程已拉起 (PID: ${pid})，等待启动完成（最长 ${START_TIMEOUT}s）..."

    wait_for_started "$pid" "$app_log_from"
    case $? in
        0)
            print_success "${APP_NAME} 启动成功，PID: ${pid}"
            ;;
        2)
            print_warning "${START_TIMEOUT}s 内未检测到启动完成日志，但进程仍在运行 (PID: ${pid})，请检查日志"
            ;;
        *)
            rm -f "$PID_FILE"
            print_error "${APP_NAME} 启动失败，最近日志如下："
            tail -n 50 "$CONSOLE_LOG"
            return 1
            ;;
    esac
    print_info "控制台日志: ${CONSOLE_LOG}"
    print_info "应用日志:   ${APP_LOG}"
    print_info "GC 日志:    ${GC_LOG_FILE}"
    return 0
}

# 前台启动（供 start-backend.sh 等开发场景使用，Ctrl+C 退出）
run() {
    local pids
    pids=$(current_pids)
    if [ -n "$pids" ]; then
        print_error "${APP_NAME} 已在运行 (PID: ${pids})，请先执行: $0 stop"
        return 1
    fi

    prepare_launch || return 1
    cd "$APP_HOME" || return 1

    # exec 后当前进程即为 java 进程，PID 不变，stop/status 依然可用
    echo "$$" > "$PID_FILE"
    print_info "前台启动 ${APP_NAME}（Ctrl+C 退出）..."
    echo ""
    exec "$JAVA_CMD" "${JVM_OPTS[@]}" -jar "$JAR_FILE" "${APP_ARGS[@]}"
}

stop() {
    local pids pid rc=0
    pids=$(current_pids)
    if [ -z "$pids" ]; then
        print_warning "${APP_NAME} 未运行"
        rm -f "$PID_FILE"
        return 0
    fi

    print_info "正在停止 ${APP_NAME} (PID: ${pids})..."
    for pid in $pids; do
        stop_pid "$pid" || rc=1
    done

    if [ "$rc" -eq 0 ]; then
        rm -f "$PID_FILE"
        print_success "${APP_NAME} 已停止"
    fi
    return "$rc"
}

restart() {
    print_info "正在重启 ${APP_NAME}..."
    stop || return 1
    start
}

status() {
    print_info "${APP_NAME} 服务状态:"
    echo ""

    local pids pid
    pids=$(current_pids)
    if [ -n "$pids" ]; then
        print_success "运行中 - PID: ${pids}"
        for pid in $pids; do
            echo ""
            echo "进程信息 (${pid}):"
            ps -p "$pid" -o pid,ppid,user,%cpu,%mem,rss,etime 2>/dev/null || ps -p "$pid"

            echo ""
            echo "端口监听:"
            if command -v lsof >/dev/null 2>&1; then
                lsof -nP -a -p "$pid" -iTCP -sTCP:LISTEN 2>/dev/null
            elif command -v ss >/dev/null 2>&1; then
                ss -ltnp 2>/dev/null | grep "pid=${pid},"
            else
                netstat -ltnp 2>/dev/null | grep "${pid}/"
            fi || print_warning "无法获取端口信息"

            if command -v jstat >/dev/null 2>&1; then
                echo ""
                echo "JVM 内存使用:"
                jstat -gc "$pid" 2>/dev/null || print_warning "无法获取 JVM 统计信息"
            fi
        done
    else
        print_warning "未运行"
    fi

    echo ""
    echo "日志目录: ${LOG_DIR}"
    if [ -d "$LOG_DIR" ]; then
        echo "日志文件数: $(find "$LOG_DIR" -type f -name '*.log' | wc -l | tr -d ' ')"
        echo "日志总大小: $(du -sh "$LOG_DIR" 2>/dev/null | awk '{print $1}')"
    fi

    echo ""
    echo "配置目录: ${CONF_DIR}"
    if [ -d "$CONF_DIR" ] && [ -n "$(ls -A "$CONF_DIR" 2>/dev/null)" ]; then
        ls -la "$CONF_DIR"
    else
        print_warning "配置目录为空或不存在"
    fi
}

# ---------- 日志清理 ----------

# 正在被写入的日志，只允许原地截断，不允许删除
is_active_log() {
    case "$(basename "$1")" in
        console.log|gc.log|clean.log|"${APP_NAME}.log"|"${APP_NAME}-error.log"|*.current) return 0 ;;
    esac
    return 1
}

# 原地截断（保持 inode），只保留末尾 keep_bytes 字节
truncate_keep_tail() {
    local f=$1 keep=$2 tmp="${1}.truncating.$$"
    tail -c "$keep" "$f" > "$tmp" && cat "$tmp" > "$f"
    rm -f "$tmp"
}

# 只保留最新的 N 个匹配文件
keep_latest() {
    local pattern=$1 keep=$2 f files=()
    while IFS= read -r -d '' f; do
        files+=("$f")
    done < <(find "$LOG_DIR" -maxdepth 1 -type f -name "$pattern" -print0)
    [ "${#files[@]}" -gt "$keep" ] || return 0
    ls -1t "${files[@]}" | tail -n +"$((keep + 1))" | while IFS= read -r f; do
        rm -f "$f"
        print_info "删除历史文件: $f"
    done
}

clean_logs() {
    # 存在独立清理脚本时直接复用，保证与 crontab 任务逻辑一致
    local script="${APP_HOME}/scripts/clean_logs.sh"
    if [ -f "$script" ]; then
        CLEAN_LOG_DIR="$LOG_DIR" LOG_RETENTION_DAYS="$LOG_RETENTION_DAYS" MAX_LOG_SIZE_MB="$LOG_MAX_SIZE_MB" \
            bash "$script"
        return $?
    fi

    # 部署目录中没有 scripts/ 时的内置精简版
    print_info "正在清理日志文件..."
    mkdir -p "$LOG_DIR"
    local f count=0 max_bytes=$((LOG_MAX_SIZE_MB * 1024 * 1024))

    print_info "删除超过 ${LOG_RETENTION_DAYS} 天的历史日志..."
    while IFS= read -r -d '' f; do
        is_active_log "$f" && continue
        rm -f "$f"
        count=$((count + 1))
        print_info "删除: $f"
    done < <(find "$LOG_DIR" -type f \( -name '*.log' -o -name '*.log.*' -o -name '*.gz' \) -mtime +"$LOG_RETENTION_DAYS" -print0)

    print_info "截断超过 ${LOG_MAX_SIZE_MB}MB 的日志（保留末尾一半）..."
    while IFS= read -r -d '' f; do
        truncate_keep_tail "$f" $((max_bytes / 2))
        print_info "截断: $f"
    done < <(find "$LOG_DIR" -type f -name '*.log' -size +"${LOG_MAX_SIZE_MB}"M -print0)

    keep_latest '*.hprof' 2
    keep_latest 'hs_err_pid*.log' 5

    print_success "清理完成，删除过期文件 ${count} 个"
    print_info "当前日志目录大小: $(du -sh "$LOG_DIR" 2>/dev/null | awk '{print $1}')"
}

# ---------- 日志查看 ----------

log_file_for() {
    case "${1:-console}" in
        console) echo "$CONSOLE_LOG" ;;
        gc)      echo "$GC_LOG_FILE" ;;
        app)     echo "$APP_LOG" ;;
        error)   echo "${LOG_DIR}/${APP_NAME}-error.log" ;;
        *)       echo "${LOG_DIR}/${1}.log" ;;
    esac
}

view_logs() {
    local f
    f=$(log_file_for "$1")
    if [ -f "$f" ]; then
        print_info "查看日志: $f"
        tail -n 100 "$f"
    else
        print_error "日志文件不存在: $f"
        return 1
    fi
}

tail_logs() {
    local f
    f=$(log_file_for "$1")
    if [ -f "$f" ]; then
        print_info "实时查看日志: $f (Ctrl+C 退出)"
        tail -f "$f"
    else
        print_error "日志文件不存在: $f"
        return 1
    fi
}

show_jvm() {
    print_info "当前 JVM 配置:"
    echo "  JDK_VERSION: ${JDK_VERSION}"
    echo "  XMS: ${JVM_XMS}"
    echo "  XMX: ${JVM_XMX}"
    echo "  GC Type: ${GC_TYPE}"
    echo "  JAVA_OPTS: ${EXTRA_JAVA_OPTS:-(无)}"
    if resolve_java; then
        build_jvm_opts
        echo "  Java: ${JAVA_CMD} (JDK ${JDK_VER})"
        echo "  最终参数: ${JVM_OPTS[*]}"
    fi
}

usage() {
    cat <<EOF
用法: $0 <命令> [参数]

命令:
  start       后台启动服务（等待启动完成日志）
  run         前台启动服务（Ctrl+C 退出）
  stop        停止服务（SIGTERM，超时后 SIGKILL）
  restart     重启服务
  status      查看服务状态
  clean       清理过期和超大日志文件
  logs [type] 查看最近日志 (console/app/error/gc/自定义名称)
  tail [type] 实时查看日志 (console/app/error/gc/自定义名称)
  jvm         显示 JVM 配置信息
  help        显示帮助信息

环境变量:
  JDK_VERSION         JDK 版本 (auto/8/17，默认 auto)
  JDK8_HOME           JDK 8 安装路径（JDK_VERSION=8 时使用）
  JDK17_HOME          JDK 17 安装路径（JDK_VERSION=17 时使用）
  JVM_XMS / JVM_XMX   堆内存 (默认 256m / 512m)
  GC_TYPE             G1/Parallel/CMS (默认 G1)
  JAVA_OPTS           追加的 JVM 参数
  START_TIMEOUT       启动等待秒数 (默认 90)
  STOP_TIMEOUT        优雅停机等待秒数 (默认 30)
  LOG_RETENTION_DAYS  日志保留天数 (默认 30，与 logback-spring.xml 一致)
  LOG_MAX_SIZE_MB     单个日志最大 MB (默认 100)
  HEALTH_URL          健康检查地址 (默认自动探测 http://127.0.0.1:<port>/actuator/health)

示例:
  JDK_VERSION=17 $0 start
  JVM_XMX=1024m JAVA_OPTS="-Dserver.port=9090" $0 restart

目录结构:
  ${APP_HOME}/
    ${APP_NAME}.jar     # jar 文件（或 target/ 下的构建产物）
    conf/application.yml # 外部配置（追加覆盖 jar 内配置）
    logs/                # 日志目录 (console.log / ${APP_NAME}.log / gc.log)
    ${APP_NAME}.pid      # PID 文件
EOF
}

# ==================== 主入口 ====================

case "${1:-}" in
    start)   start ;;
    run)     run ;;
    stop)    stop ;;
    restart) restart ;;
    status)  status ;;
    clean)   clean_logs ;;
    logs)    view_logs "$2" ;;
    tail)    tail_logs "$2" ;;
    jvm)     show_jvm ;;
    help|-h|--help) usage ;;
    *)
        print_error "未知命令: ${1:-(空)}"
        usage
        exit 1
        ;;
esac
exit $?
