#!/usr/bin/env bash
# 青年教师数字画像评价系统 —— 一键部署到目标服务器
#
# 用法：
#   1) 在能访问目标服务器的机器上执行：      ./deploy.sh
#   2) 已经在目标服务器上（项目目录内）执行： ./deploy.sh --local
#
# 可选环境变量：
#   SSH_HOST=192.168.4.39  SSH_USER=root  REMOTE_DIR=/opt/teacher-photo
#   MYSQL_ROOT_PASSWORD=root
set -euo pipefail

SSH_HOST="${SSH_HOST:-192.168.4.39}"
SSH_USER="${SSH_USER:-root}"
REMOTE_DIR="${REMOTE_DIR:-/opt/teacher-photo}"
MYSQL_ROOT_PASSWORD="${MYSQL_ROOT_PASSWORD:-root}"
APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MODE="${1:-remote}"

# ---------------- 服务器上执行的部署逻辑 ----------------
REMOTE_SCRIPT="$(mktemp)"
trap 'rm -f "$REMOTE_SCRIPT"' EXIT

cat >"$REMOTE_SCRIPT" <<'REMOTE'
set -euo pipefail
cd "$REMOTE_DIR"

echo "==> 环境检查"
command -v docker >/dev/null 2>&1 || {
    echo "ERROR: 未安装 Docker。请先安装 docker-ce + compose 插件后重试"; exit 1; }
docker info >/dev/null 2>&1 || {
    echo "ERROR: Docker 守护进程未运行，执行 systemctl start docker 后重试"; exit 1; }
if docker compose version >/dev/null 2>&1; then
    COMPOSE="docker compose"
elif command -v docker-compose >/dev/null 2>&1; then
    COMPOSE="docker-compose"
else
    echo "ERROR: 缺少 compose（docker compose 插件或 docker-compose）"; exit 1;
fi
docker --version
$COMPOSE version | head -1

if ss -lnt 2>/dev/null | awk '{print $4}' | grep -qE '(:|\.)80$'; then
    echo "WARN: 80 端口已被占用，若不是本项目容器请先释放："
    ss -lntp 2>/dev/null | grep -E ':80 ' || true
fi

echo "==> 构建后端 jar（backend.Dockerfile 只拷贝 target/*.jar）"
if ls backend/target/*.jar >/dev/null 2>&1; then
    echo "已存在 jar，跳过构建"
elif command -v mvn >/dev/null 2>&1 && java -version 2>&1 | grep -q 'version "17'; then
    ( cd backend && mvn -B -DskipTests package )
else
    echo "本机无 Maven/JDK17，使用 maven 镜像构建（首次会下载依赖）"
    docker run --rm -v "$PWD/backend:/app" -v teacher_photo_m2:/root/.m2 -w /app \
        maven:3.9-eclipse-temurin-17 mvn -B -DskipTests package
fi
ls -lh backend/target/*.jar

echo "==> 构建镜像并启动服务"
$COMPOSE up -d --build

echo "==> 等待服务就绪"
for _ in $(seq 1 60); do
    if curl -fsS -o /dev/null http://127.0.0.1/ 2>/dev/null; then break; fi
    sleep 3
done

echo "==> 健康检查"
curl -s -o /dev/null -w "前端首页  HTTP %{http_code}\n" http://127.0.0.1/ || true
curl -s -X POST http://127.0.0.1/api/auth/login \
    -H 'Content-Type: application/json' \
    -d '{"userId":"teacher01","password":"123456"}' \
    -o /tmp/_login.json -w "登录接口  HTTP %{http_code}\n" || true
head -c 300 /tmp/_login.json 2>/dev/null; echo
$COMPOSE ps
REMOTE

if [ "$MODE" = "--local" ]; then
    echo "==> 本地模式，直接在 $APP_DIR 部署"
    REMOTE_DIR="$APP_DIR" bash "$REMOTE_SCRIPT"
    exit $?
fi

# ---------------- 远程模式：上传 + 远端执行 ----------------
CTL_DIR="$(mktemp -d)"
trap 'rm -f "$REMOTE_SCRIPT"; rm -rf "$CTL_DIR"' EXIT
SSH_OPTS=(-o StrictHostKeyChecking=accept-new
          -o ControlMaster=auto
          -o ControlPath="$CTL_DIR/ctl"
          -o ControlPersist=900
          -o ConnectTimeout=10)

echo "==> [1/3] 创建目录 ${SSH_USER}@${SSH_HOST}:${REMOTE_DIR}"
ssh "${SSH_OPTS[@]}" "${SSH_USER}@${SSH_HOST}" "mkdir -p '$REMOTE_DIR'"

echo "==> [2/3] 上传项目（排除 node_modules / .git / dist / backend/target）"
tar -czf - -C "$APP_DIR" \
    --exclude=./node_modules --exclude=./.git --exclude=./dist \
    --exclude='./backend/target' --exclude='./.uploads' \
    . | ssh "${SSH_OPTS[@]}" "${SSH_USER}@${SSH_HOST}" "tar -xzf - -C '$REMOTE_DIR'"

echo "==> [3/3] 远程构建与启动"
ssh "${SSH_OPTS[@]}" "${SSH_USER}@${SSH_HOST}" \
    "REMOTE_DIR='$REMOTE_DIR' MYSQL_ROOT_PASSWORD='$MYSQL_ROOT_PASSWORD' bash -s" <"$REMOTE_SCRIPT"

echo "==> 部署完成：http://${SSH_HOST}/"
