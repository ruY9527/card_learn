#!/usr/bin/env bash

# ============================================================================
# 启动后端服务 (card-learn-boot)
# 前台运行：停止旧进程 -> 重新编译 -> 前台启动（Ctrl+C 退出）
#
# 具体逻辑复用 card-learn-boot/card-learn.sh 与 card-learn-boot/build.sh，
# 支持相同的环境变量：JDK_VERSION / JDK8_HOME / JDK17_HOME / JVM_XMX / JAVA_OPTS 等。
# ============================================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
APP_DIR="${SCRIPT_DIR}/card-learn-boot"

bash "${APP_DIR}/card-learn.sh" stop
bash "${APP_DIR}/build.sh" auto
exec bash "${APP_DIR}/card-learn.sh" run
