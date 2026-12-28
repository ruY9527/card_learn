#!/usr/bin/env bash

# ============================================================================
# 编译并后台运行 card-learn-boot
# 流程：停止旧进程 -> Maven 编译 -> 后台启动并等待启动完成
#
# 具体逻辑复用 card-learn.sh（启停/JVM 参数）与 build.sh（JDK 选择/编译），
# 支持相同的环境变量：JDK_VERSION / JDK8_HOME / JDK17_HOME / JVM_XMX / JAVA_OPTS 等。
# ============================================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

echo ""
echo "=========================================="
echo "  card-learn-boot 编译并运行"
echo "=========================================="
echo ""

bash "${SCRIPT_DIR}/card-learn.sh" stop
bash "${SCRIPT_DIR}/build.sh" auto -q
bash "${SCRIPT_DIR}/card-learn.sh" start

echo ""
echo "查看日志: ${SCRIPT_DIR}/card-learn.sh tail"
