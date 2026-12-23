#!/bin/bash
# 同频三件套 · 手动打包（不需要 gradle）
#
# 用法：
#   ./build.sh him|her|admin [版本名] [版本号]
#   KEY=你的密钥 TOKEN=你的口令 ./build.sh him 1.0.0 1
#
# 依赖：JDK 11+、Android SDK（build-tools 34.x、platforms/android-34）、zip
# 路径可用环境变量覆盖：JDK=... SDK=... BT=... PLAT=...
set -e
TARGET=${1:-him}
VER_NAME=${2:-1.0.0}
VER_CODE=${3:-1}
case "$TARGET" in
  him|her|admin) ;;
  *) echo "用法: ./build.sh him|her|admin [版本名] [版本号]"; exit 1 ;;
esac

JDK=${JDK:-$HOME/jdk}
SDK=${SDK:-$HOME/android-sdk}
BT=${BT:-$SDK/build-tools/34.0.0}
PLAT=${PLAT:-$SDK/platforms/android-34}
ROOT=$(cd "$(dirname "$0")" && pwd)
OUT=$ROOT/dist/tongpin-$TARGET-v$VER_NAME.apk
GEN=$ROOT/build/$TARGET/gen

# ---------------------------------------------------------------- 密钥
# 优先用环境变量，其次 secrets.txt（不进仓库），最后用公开演示密钥。
if [ -f "$ROOT/secrets.txt" ]; then
  [ -z "$KEY" ]   && KEY=$(grep -E '^KEY='   "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
  [ -z "$TOKEN" ] && TOKEN=$(grep -E '^TOKEN=' "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
  [ -z "$KS_PASS" ]  && KS_PASS=$(grep -E '^KS_PASS='  "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
  [ -z "$KEY_PASS" ] && KEY_PASS=$(grep -E '^KEY_PASS=' "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
  [ -z "$SUPA_URL" ] && SUPA_URL=$(grep -E '^SUPA_URL=' "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
  [ -z "$SUPA_KEY" ] && SUPA_KEY=$(grep -E '^SUPA_KEY=' "$ROOT/secrets.txt" | head -1 | cut -d= -f2-)
fi
KEY=${KEY:-demo-key-please-change-2026}
TOKEN=${TOKEN:-demo-cfg-token}
SUPA_URL=${SUPA_URL:-}
SUPA_KEY=${SUPA_KEY:-}

rm -rf $ROOT/build/$TARGET
mkdir -p $GEN $ROOT/build/$TARGET/classes $ROOT/build/$TARGET/dex $ROOT/dist

echo "› [$TARGET] 注入密钥"
mkdir -p $GEN/com/shengqing/couple
cat > $GEN/com/shengqing/couple/Secrets.java <<EOF
package com.shengqing.couple;

/** 构建时生成，不要手改。密钥来自环境变量 KEY / TOKEN，或项目根的 secrets.txt。 */
public final class Secrets {
    public static final String KEY = "$KEY";
    public static final String TOKEN = "$TOKEN";
    public static final String SUPA_URL = "$SUPA_URL";
    public static final String SUPA_KEY = "$SUPA_KEY";
    private Secrets() {}
}
EOF

cat > $GEN/com/shengqing/couple/Ver.java <<EOF
package com.shengqing.couple;

/** 构建时写入，界面显示用。 */
public final class Ver {
    public static final String NAME = "$VER_NAME";
    private Ver() {}
}
EOF

echo "› [$TARGET] 编译资源"
$BT/aapt2 compile --dir $ROOT/res -o $ROOT/build/$TARGET/res.zip

echo "› [$TARGET] 链接资源"
$BT/aapt2 link -o $ROOT/build/$TARGET/base.apk \
  -I $PLAT/android.jar \
  --manifest $ROOT/manifest/$TARGET.xml \
  -R $ROOT/build/$TARGET/res.zip \
  --java $GEN \
  --custom-package com.shengqing.couple \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code $VER_CODE --version-name "$VER_NAME" \
  --auto-add-overlay

echo "› [$TARGET] javac"
$JDK/bin/javac -source 8 -target 8 -nowarn -encoding UTF-8 -XDignore.symbol.file \
  -classpath $PLAT/android.jar \
  -d $ROOT/build/$TARGET/classes \
  $(find $ROOT/shared/src $ROOT/flavor/$TARGET $GEN -name '*.java')

echo "› [$TARGET] d8"
$BT/d8 --lib $PLAT/android.jar --min-api 26 --release \
  --output $ROOT/build/$TARGET/dex \
  $(find $ROOT/build/$TARGET/classes -name '*.class')

echo "› [$TARGET] 打包"
cd $ROOT/build/$TARGET/dex && zip -q -j $ROOT/build/$TARGET/base.apk classes.dex && cd $ROOT
$BT/zipalign -f 4 $ROOT/build/$TARGET/base.apk $ROOT/build/$TARGET/aligned.apk

# ---------------------------------------------------------------- 签名
KS=${KEYSTORE:-$ROOT/signing/tongpin.jks}
if [ -f "$KS" ]; then
  echo "› [$TARGET] 签名"
  $BT/apksigner sign --ks "$KS" \
    --ks-pass "pass:${KS_PASS:-changeit}" --key-pass "pass:${KEY_PASS:-changeit}" \
    --v1-signing-enabled true --v2-signing-enabled true \
    --out "$OUT" $ROOT/build/$TARGET/aligned.apk
  ls -lh "$OUT"
else
  # 没有 keystore 就出未签名包，方便别人 clone 下来直接编
  cp $ROOT/build/$TARGET/aligned.apk "$OUT.unsigned"
  echo "› [$TARGET] 没找到 keystore，已输出未签名包：$OUT.unsigned"
  echo "  自己做签名：keytool -genkeypair -keystore signing/tongpin.jks -alias tongpin -keyalg RSA -keysize 2048 -validity 10000"
  echo "  签名口令用环境变量 KS_PASS / KEY_PASS 传，或写进 secrets.txt"
fi
