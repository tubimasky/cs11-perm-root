#!/usr/bin/env bash
# Root 助手 构建脚本（macOS / Linux；Windows 可在 WSL 中运行 /或自行构建）
# 产物：CS11PermRoot.apk（仅 v1 签名，兼容 Android 4.4.3 / API 19）
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
BT="${BUILD_TOOLS:-$SDK/build-tools/34.0.0}"
PLATFORM="${ANDROID_JAR:-$SDK/platforms/android-33/android.jar}"
BUILD="$DIR/build"
OUT_APK="${OUT_APK:-$DIR/CS11PermRoot.apk}"
KEYSTORE="${KEYSTORE:-$DIR/debug.keystore}"
KEYSTORE_PASS="${KEYSTORE_PASS:-android}"
KEY_ALIAS="${KEY_ALIAS:-cs11debug}"
KEY_PASS="${KEY_PASS:-$KEYSTORE_PASS}"

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

[ -d "$SDK" ] || fail "未找到 Android SDK：$SDK（可设置 ANDROID_HOME 或 ANDROID_SDK_ROOT）"
[ -f "$PLATFORM" ] || fail "未找到 android.jar：$PLATFORM（可设置 ANDROID_JAR，或安装 platforms;android-33）"
for tool in aapt2 d8 zipalign apksigner; do
  [ -x "$BT/$tool" ] || fail "未找到 $BT/$tool（可设置 BUILD_TOOLS，或安装 build-tools;34.0.0）"
done
command -v javac >/dev/null 2>&1 || fail "未找到 javac（需要 JDK 9+，推荐 JDK 17）"
command -v keytool >/dev/null 2>&1 || fail "未找到 keytool"
command -v zip >/dev/null 2>&1 || fail "未找到 zip"

rm -rf "$BUILD"
mkdir -p "$BUILD/obj" "$BUILD/dex"

# 1. 编译资源（图标），并把 manifest + assets 打包进 base APK
"$BT/aapt2" compile \
  --dir "$DIR/res" \
  -o "$BUILD/res.zip"

"$BT/aapt2" link \
  -o "$BUILD/base.apk" \
  -I "$PLATFORM" \
  --manifest "$DIR/AndroidManifest.xml" \
  -A "$DIR/assets" \
  --min-sdk-version 19 \
  --target-sdk-version 19 \
  "$BUILD/res.zip"

# 2. 编译 Java 源码（Java 8 语法 / Android 4.4 兼容）
javac --release 8 \
  -classpath "$PLATFORM" \
  -d "$BUILD/obj" \
  "$DIR/src/com/cs11/permroot/"*.java

# 3. 转 Dalvik DEX（min-api 19 -> DEX 035）
"$BT/d8" \
  --min-api 19 \
  --lib "$PLATFORM" \
  --output "$BUILD/dex" \
  "$BUILD/obj/com/cs11/permroot/"*.class

# 4. 把 classes.dex 加入 APK
(cd "$BUILD/dex" && zip -q "$BUILD/base.apk" classes.dex)

# 5. 4 字节对齐
"$BT/zipalign" -f -p 4 "$BUILD/base.apk" "$BUILD/aligned.apk"

# 6. 没有 keystore 时生成调试签名密钥（不要提交到仓库！）
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair \
    -keystore "$KEYSTORE" \
    -storepass "$KEYSTORE_PASS" \
    -keypass "$KEY_PASS" \
    -alias "$KEY_ALIAS" \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=CS11, OU=RootHelper, O=Local, L=CN, ST=CN, C=CN"
fi

# 7. 仅使用 v1 JAR 签名：Android 4.4.3 不认识 v2/v3
"$BT/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass "pass:$KEYSTORE_PASS" \
  --key-pass "pass:$KEY_PASS" \
  --ks-key-alias "$KEY_ALIAS" \
  --v1-signing-enabled true \
  --v2-signing-enabled false \
  --v3-signing-enabled false \
  --v4-signing-enabled false \
  --out "$OUT_APK" \
  "$BUILD/aligned.apk"

"$BT/apksigner" verify --min-sdk-version 19 --verbose "$OUT_APK"
ls -lh "$OUT_APK"
