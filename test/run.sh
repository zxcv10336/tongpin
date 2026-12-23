#!/bin/bash
# 桌面上跑全链路自测：真 Crypto + 真 State + 真后端，模拟他上传、她拉取。
set -e
ROOT=$(cd "$(dirname "$0")/.." && pwd)
JDK=${JDK:-$HOME/jdk}
T=$ROOT/test
OUT=$T/out
PORT=${PORT:-8799}
DATA=$(mktemp /tmp/tongpin-test-XXXX.json)
rm -f "$DATA"

rm -rf "$OUT"
mkdir -p "$OUT"

echo "› 起后端 :$PORT"
PORT=$PORT DATA=$DATA TOKEN= node "$ROOT/backend/server.js" >"$OUT/server.log" 2>&1 &
SRV=$!
trap 'kill $SRV 2>/dev/null || true; rm -f "$DATA"' EXIT
for i in $(seq 1 40); do curl -s "http://127.0.0.1:$PORT/health" >/dev/null && break; sleep 0.2; done

# 注入密钥（同 build.sh 规则）
if [ -f "$ROOT/secrets.txt" ]; then
  [ -z "$KEY" ]   && KEY=$(grep -E '^KEY='   "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
  [ -z "$TOKEN" ] && TOKEN=$(grep -E '^TOKEN=' "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
  [ -z "$SUPA_URL" ] && SUPA_URL=$(grep -E '^SUPA_URL=' "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
  [ -z "$SUPA_KEY" ] && SUPA_KEY=$(grep -E '^SUPA_KEY=' "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
fi
KEY=${KEY:-demo-key-please-change-2026}
TOKEN=${TOKEN:-demo-cfg-token}
mkdir -p "$OUT/gen/com/shengqing/couple"
cat > "$OUT/gen/com/shengqing/couple/Secrets.java" <<EOF
package com.shengqing.couple;
public final class Secrets {
    public static final String KEY = "$KEY";
    public static final String TOKEN = "$TOKEN";
    public static final String SUPA_URL = "$SUPA_URL";
    public static final String SUPA_KEY = "$SUPA_KEY";
    private Secrets() {}
}
EOF

echo "› 编译（真实源码：Crypto / State / Fmt / Cfg + 桌面替身）"
"$JDK/bin/javac" -encoding UTF-8 -nowarn -d "$OUT/classes" \
  -cp "$T/json.jar" \
  "$ROOT"/shared/src/com/shengqing/couple/{Crypto,State,Fmt}.java \
  "$ROOT"/flavor/him/Cfg.java \
  "$OUT"/gen/com/shengqing/couple/Secrets.java \
  "$T"/stub/android/util/Base64.java \
  "$T"/stub/com/shengqing/couple/Store.java \
  "$T"/Harness.java

echo "› 跑"
BASE="http://127.0.0.1:$PORT" "$JDK/bin/java" -cp "$OUT/classes:$T/json.jar" com.shengqing.couple.Harness
