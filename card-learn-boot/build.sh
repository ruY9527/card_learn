#!/usr/bin/env bash

# ============================================================================
# card-learn-boot 编译脚本
# 支持 JDK 8 和 JDK 17（pom.xml 中的 jdk8 / jdk17 profile），以 JDK 17 为主
#
# 使用方法:
#   ./build.sh [命令] [额外 mvn 参数...]
#   ./build.sh            # 自动检测 JDK 版本编译（默认）
#   ./build.sh jdk17      # 编译 JDK17 版本
#   ./build.sh jdk8       # 编译 JDK8 版本
#   ./build.sh auto -q    # 额外参数会透传给 mvn
#   ./build.sh clean      # 清理
#   ./build.sh help       # 显示帮助
# ============================================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
APP_NAME="card-learn-boot"

JDK_VERSION="${JDK_VERSION:-auto}"
JDK8_HOME="${JDK8_HOME:-}"
JDK17_HOME="${JDK17_HOME:-}"

if [ -t 1 ]; then
    RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; CYAN='\033[0;36m'; NC='\033[0m'
else
    RED=''; GREEN=''; YELLOW=''; BLUE=''; CYAN=''; NC=''
fi

print_info()    { echo -e "${BLUE}[INFO]${NC} $*"; }
print_success() { echo -e "${GREEN}[SUCCESS]${NC} $*"; }
print_warning() { echo -e "${YELLOW}[WARNING]${NC} $*"; }
print_error()   { echo -e "${RED}[ERROR]${NC} $*" >&2; }
print_header()  { echo -e "${CYAN}==>${NC} $*"; }

# ==================== Java 环境 ====================

find_java() {
    if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/java" ]; then
        echo "${JAVA_HOME}/bin/java"
        return 0
    fi
    command -v java 2>/dev/null
}

# 1.8.0_352 -> 8，17.0.2 -> 17，21 -> 21
java_major_version() {
    local raw
    raw=$("$1" -version 2>&1 | awk -F'"' '/version "/ {print $2; exit}')
    case "$raw" in
        "")  return 1 ;;
        1.*) raw="${raw#1.}"; echo "${raw%%[._]*}" ;;
        *)   echo "${raw%%[.+-]*}" ;;
    esac
}

# 根据期望版本 (8/17/auto) 设置 JAVA_HOME、JAVA_CMD、JDK_VER
# Maven 使用 JAVA_HOME（未设置时使用 PATH 中的 java），与这里检测到的 java 保持一致
resolve_java() {
    local want=$1 home=""
    if [ "$want" = "8" ]; then
        home="$JDK8_HOME"
    elif [ "$want" = "17" ]; then
        home="$JDK17_HOME"
    fi
    if [ -n "$home" ]; then
        if [ ! -x "${home}/bin/java" ]; then
            print_error "指定的 JDK${want}_HOME 不可用: ${home}"
            exit 1
        fi
        export JAVA_HOME="$home"
    fi

    JAVA_CMD=$(find_java || true)
    if [ -z "$JAVA_CMD" ]; then
        print_error "未找到可用的 java，请安装 JDK 或设置 JAVA_HOME / JDK8_HOME / JDK17_HOME"
        exit 1
    fi

    JDK_VER=$(java_major_version "$JAVA_CMD" || true)
    case "$JDK_VER" in
        ''|*[!0-9]*) print_error "无法识别 Java 版本: ${JAVA_CMD}"; exit 1 ;;
    esac
}

# ==================== 编译 ====================

# $1 = 8 | 17，其余参数透传给 mvn
do_build() {
    local profile=$1
    shift

    resolve_java "$profile"

    if [ "$profile" = "17" ] && [ "$JDK_VER" -lt 17 ]; then
        print_error "jdk17 profile 需要 JDK 17+，当前为 JDK ${JDK_VER} (${JAVA_CMD})，请设置 JDK17_HOME"
        exit 1
    fi
    if [ "$profile" = "8" ] && [ "$JDK_VER" != "8" ]; then
        print_warning "未使用 JDK 8（当前 JDK ${JDK_VER}），将以 Java 8 字节码目标编译；如需严格 JDK 8 请设置 JDK8_HOME"
    fi

    if ! command -v mvn >/dev/null 2>&1; then
        print_error "未找到 mvn 命令，请安装 Maven 并加入 PATH"
        exit 1
    fi

    print_header "使用 jdk${profile} profile 编译..."
    print_info "Java: ${JAVA_CMD} (JDK ${JDK_VER})"
    print_info "JAVA_HOME: ${JAVA_HOME:-(未设置，Maven 使用 PATH 中的 java)}"

    cd "$SCRIPT_DIR"
    mvn clean package -DskipTests "-Djdk.version=${profile}" "$@"

    print_success "jdk${profile} 编译完成!"
}

# 自动模式：JDK_VERSION 指定时按指定版本，否则按检测到的 java 版本（>=17 用 jdk17，否则 jdk8）
build_auto() {
    case "$JDK_VERSION" in
        8|17)
            print_info "按 JDK_VERSION=${JDK_VERSION} 编译"
            do_build "$JDK_VERSION" "$@"
            ;;
        auto)
            resolve_java auto
            print_info "自动检测到 JDK 版本: ${JDK_VER}"
            if [ "$JDK_VER" -ge 17 ]; then
                do_build 17 "$@"
            else
                do_build 8 "$@"
            fi
            ;;
        *)
            print_error "JDK_VERSION 仅支持 auto / 8 / 17，当前: ${JDK_VERSION}"
            exit 1
            ;;
    esac
}

show_jar() {
    print_header "构建产物:"
    local f
    for f in "${SCRIPT_DIR}/target/${APP_NAME}"*.jar; do
        if [ -f "$f" ]; then
            print_success "JAR: $f ($(du -h "$f" | cut -f1))"
            return 0
        fi
    done
    print_warning "未找到构建产物，请先编译"
}

# 打印某个 JDK 的探测结果：$1=标签 $2=显式 HOME，其后为候选 HOME 路径（可含通配符展开结果）
probe_jdk() {
    local label=$1 home=$2 d
    shift 2
    for d in "$home" "$@"; do
        [ -n "$d" ] && [ -x "$d/bin/java" ] || continue
        print_success "${label}: $d ($("$d/bin/java" -version 2>&1 | awk -F'"' '/version "/ {print $2; exit}'))"
        return 0
    done
    print_warning "${label}: 未配置或未找到"
}

show_java_versions() {
    print_header "可用 JDK 版本检测"
    probe_jdk "JDK 17" "$JDK17_HOME" \
        /Library/Java/JavaVirtualMachines/jdk-17*/Contents/Home \
        /Library/Java/JavaVirtualMachines/*17*/Contents/Home \
        /usr/lib/jvm/java-17* /usr/lib/jvm/jdk-17*
    probe_jdk "JDK 8" "$JDK8_HOME" \
        /Library/Java/JavaVirtualMachines/jdk1.8*/Contents/Home \
        /Library/Java/JavaVirtualMachines/*8*/Contents/Home \
        /usr/lib/jvm/java-8* /usr/lib/jvm/java-1.8*

    local sys_java
    if sys_java=$(find_java); then
        print_info "系统默认: ${sys_java} ($(java_major_version "$sys_java" || echo 未知))"
    else
        print_warning "系统默认: 未找到 java"
    fi
}

usage() {
    cat <<EOF

==========================================
  ${APP_NAME} 编译脚本
==========================================

用法: $0 [命令] [额外 mvn 参数...]

命令:
  auto        自动检测 JDK 版本编译 (默认)
  jdk17       使用 JDK 17 编译
  jdk8        使用 JDK 8 编译
  clean       清理构建产物
  show        显示构建产物
  versions    显示可用 JDK 版本
  help        显示帮助信息

环境变量:
  JDK_VERSION   指定 JDK 版本 (8 或 17, 默认: auto)
  JDK8_HOME     JDK 8 安装路径
  JDK17_HOME    JDK 17 安装路径

示例:
  $0                          # 自动检测
  $0 jdk17 -q                 # 使用 JDK17 静默编译
  JDK17_HOME=/opt/jdk17 $0    # 指定 JDK17 路径

EOF
}

cmd="${1:-auto}"
[ $# -eq 0 ] || shift

case "$cmd" in
    jdk17)
        do_build 17 "$@"
        show_jar
        ;;
    jdk8)
        do_build 8 "$@"
        show_jar
        ;;
    auto)
        build_auto "$@"
        show_jar
        ;;
    clean)
        print_info "清理构建产物..."
        cd "$SCRIPT_DIR"
        mvn clean -q "$@"
        print_success "清理完成"
        ;;
    show)
        show_jar
        ;;
    versions)
        show_java_versions
        ;;
    help|-h|--help)
        usage
        ;;
    *)
        print_error "未知命令: $cmd"
        echo "使用 '$0 help' 查看帮助"
        exit 1
        ;;
esac
