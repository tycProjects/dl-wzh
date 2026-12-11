#!/bin/bash
set -e
SDK=/opt/deepbot-toolchain/android-sdk
BT=$SDK/build-tools/34.0.0
AJ=$SDK/platforms/android-34/android.jar
JAVAC=/opt/deepbot-toolchain/jdk-17.0.21+9/bin/javac
OUT=${1:-MyAutoDraw-v35-noel.apk}

rm -rf bld && mkdir -p bld/gen bld/classes bld/dex

echo "[1/6] compile res"
$BT/aapt2 compile --dir app/src/main/res -o bld/res.zip

echo "[2/6] link"
$BT/aapt2 link -o bld/base.apk -I $AJ \
  --manifest app/src/main/AndroidManifest.xml \
  --java bld/gen -R bld/res.zip --auto-add-overlay \
  --min-sdk-version 19 --target-sdk-version 28

echo "[3/6] javac"
find app/src/main/java bld/gen -name "*.java" > bld/srcs.txt
$JAVAC -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $AJ -cp $AJ \
  -d bld/classes @bld/srcs.txt 2>&1 | grep -v "^warning:" || true

echo "[4/6] dex"
find bld/classes -name "*.class" > bld/classes.txt
$BT/d8 --lib $AJ --release --min-api 19 --output bld/dex $(cat bld/classes.txt)

echo "[4b] native C++ (tuy chon)"
NDK=${ANDROID_NDK_HOME:-$(ls -d $SDK/ndk/* 2>/dev/null | tail -1)}
if [ -n "$NDK" ] && [ -d "$NDK" ]; then
  CLANG=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin
  mkdir -p bld/lib/arm64-v8a bld/lib/armeabi-v7a bld/lib/x86_64
  $CLANG/aarch64-linux-android21-clang++ -O3 -std=c++14 -shared -fPIC -fno-exceptions -fno-rtti -static-libstdc++ \
      app/src/main/cpp/xmasdraw.cpp -o bld/lib/arm64-v8a/libxmasdraw.so
  $CLANG/armv7a-linux-androideabi21-clang++ -O3 -std=c++14 -shared -fPIC -fno-exceptions -fno-rtti -static-libstdc++ \
      app/src/main/cpp/xmasdraw.cpp -o bld/lib/armeabi-v7a/libxmasdraw.so
  $CLANG/x86_64-linux-android21-clang++ -O3 -std=c++14 -shared -fPIC -fno-exceptions -fno-rtti -static-libstdc++ \
      app/src/main/cpp/xmasdraw.cpp -o bld/lib/x86_64/libxmasdraw.so
  NATIVE=1
else
  echo "   (khong thay NDK -> bo qua, app dung ban Java)"
  NATIVE=0
fi

echo "[5/6] pack"
cd bld/dex && zip -q -u ../base.apk classes.dex && cd ../..
if [ "$NATIVE" = "1" ]; then (cd bld && zip -q -r -u base.apk lib); fi
$BT/zipalign -f 4 bld/base.apk bld/aligned.apk

echo "[6/6] sign"
$BT/apksigner sign --ks myautodraw.keystore --ks-pass pass:myautodraw \
  --ks-key-alias myautodraw --key-pass pass:myautodraw \
  --out "$OUT" bld/aligned.apk

ls -la "$OUT"
echo BUILD_OK
