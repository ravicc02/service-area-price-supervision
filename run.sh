#!/usr/bin/env bash
# 无 Docker 本地启动：构建前端 → 打包后端（离线环境自动降级 classpath 启动）→ 启动
# 演示种子由 SEED_DEMO 控制，本地演示用 SEED_DEMO=true ./run.sh；正式部署走 Docker Compose（见 README）
set -e
cd "$(dirname "$0")"
[ -f "$HOME/workspace/26-shixun-transfer/env.sh" ] && source "$HOME/workspace/26-shixun-transfer/env.sh"
export PORT="${PORT:-8080}"

if [ ! -f frontend/dist/index.html ]; then
  (cd frontend && npm ci && npm run build)
fi

cd backend
if mvn -B -ntp -DskipTests package >/tmp/spm-package.log 2>&1 && ls target/*.jar >/dev/null 2>&1; then
  exec java -jar target/price-supervision.jar
fi

# 离线降级：本机 Maven 中央仓库不可达时，用本地仓库缓存 jar 直接启动
echo "mvn package 不可用（离线环境），降级为 classpath 启动，日志见 /tmp/spm-package.log"
mvn -o -B -ntp test-compile >/dev/null
M2="$HOME/.m2/repository"
CP="target/classes:$(find "$M2" -name '*.jar' | grep -E '/(spring-boot|spring-boot-autoconfigure|spring-boot-starter|spring-boot-starter-web|spring-boot-starter-jdbc|spring-boot-starter-json|spring-boot-starter-logging|spring-boot-starter-tomcat|spring-core|spring-context|spring-beans|spring-aop|aspectjweaver|spring-expression|spring-web|spring-webmvc|spring-jdbc|spring-tx|spring-jcl|tomcat-embed-core|tomcat-embed-el|tomcat-embed-websocket|jackson-core|jackson-databind|jackson-annotations|jackson-datatype-jdk8|jackson-datatype-jsr310|jackson-module-parameter-names|snakeyaml|logback-classic|logback-core|log4j-to-slf4j|log4j-api|jul-to-slf4j|spring-security-crypto|jjwt-api|jjwt-impl|jjwt-jackson|h2|mysql-connector-j|jakarta.annotation-api|micrometer-observation|micrometer-commons|HikariCP|protobuf-java)/' | sort | paste -sd:):$M2/org/slf4j/slf4j-api/2.0.17/slf4j-api-2.0.17.jar"
exec java -cp "$CP" cn.supervision.SupervisionApplication
