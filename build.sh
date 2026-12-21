set -eu
B="$ANDROID_HOME/build-tools/35.0.0"
J="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p build/classes build/ort
ORT_VERSION=1.23.1
ORT_PATH="com/microsoft/onnxruntime/onnxruntime-android/$ORT_VERSION/onnxruntime-android-$ORT_VERSION.aar"
if [ ! -f build/ort/runtime.aar ] || ! unzip -tq build/ort/runtime.aar >/dev/null 2>&1; then
  rm -f build/ort/runtime.aar
  for ORT_BASE in \
    "https://maven-central.storage-download.googleapis.com/maven2" \
    "https://repo.maven.apache.org/maven2" \
    "https://repo1.maven.org/maven2"; do
    echo "Fetching ONNX Runtime from $ORT_BASE"
    if curl --fail --location --retry 2 --retry-delay 2 --connect-timeout 20 --max-time 180 "$ORT_BASE/$ORT_PATH" -o build/ort/runtime.aar && unzip -tq build/ort/runtime.aar >/dev/null 2>&1; then
      break
    fi
    rm -f build/ort/runtime.aar
  done
fi
test -f build/ort/runtime.aar
unzip -qo build/ort/runtime.aar -d build/ort
 test -f build/ort/classes.jar
 test -f build/ort/jni/arm64-v8a/libonnxruntime.so
mkdir -p build/lib
cp -r build/ort/jni/arm64-v8a build/lib/
if [ -d build/ort/jni/x86_64 ]; then cp -r build/ort/jni/x86_64 build/lib/; fi
WHISPER_COMMIT=96ec4d9823e9d0211944172da35f9f29134af990
WHISPER_SRC="$PWD/build/whisper-src"
if [ ! -f "$WHISPER_SRC/include/whisper.h" ]; then
  mkdir -p "$WHISPER_SRC"
  git -C "$WHISPER_SRC" init -q
  git -C "$WHISPER_SRC" fetch --depth 1 https://github.com/ggml-org/whisper.cpp.git "$WHISPER_COMMIT"
  git -C "$WHISPER_SRC" checkout -q --detach FETCH_HEAD
fi
test "$(git -C "$WHISPER_SRC" rev-parse HEAD)" = "$WHISPER_COMMIT"
for ABI in arm64-v8a x86_64; do
  NATIVE_BUILD="$PWD/build/whisper-$ABI"
  "$ANDROID_HOME/cmake/3.22.1/bin/cmake" -S native -B "$NATIVE_BUILD" \
    -DCMAKE_TOOLCHAIN_FILE="$ANDROID_HOME/ndk/27.2.12479018/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$ABI" -DANDROID_PLATFORM=android-29 -DANDROID_STL=c++_static \
    -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DCMAKE_BUILD_TYPE=Release \
    -DWHISPER_SOURCE_DIR="$WHISPER_SRC"
  "$ANDROID_HOME/cmake/3.22.1/bin/cmake" --build "$NATIVE_BUILD" --target jogic_whisper -j 3
  mkdir -p "build/lib/$ABI"
  cp "$NATIVE_BUILD/libjogic_whisper.so" "build/lib/$ABI/"
done
"$B/aapt2" compile --dir res -o build/res.zip
"$B/aapt2" link -I "$J" --manifest AndroidManifest.xml -A assets -o build/base.apk build/res.zip
javac --release 8 -encoding UTF-8 -classpath "$J:build/ort/classes.jar" -d build/classes *.java
jar cf build/app.jar -C build/classes .
"$B/d8" --lib "$J" --min-api 29 --output build build/app.jar build/ort/classes.jar
(cd build; zip -q base.apk classes*.dex; zip -q -0 -r base.apk lib)
"$B/zipalign" -P 16 -f 4 build/base.apk build/aligned.apk
if [ -n "${SIGNING_KEY:-}" ]; then
  echo "$SIGNING_KEY" | base64 -d > build/key.jks
else
  export STORE_PASSWORD=android
  test -f build/key.jks || keytool -genkeypair -keystore build/key.jks -storepass android -keypass android -alias studio -keyalg RSA -validity 10000 -dname CN=JSPYT
fi
"$B/apksigner" sign --ks build/key.jks --ks-pass env:STORE_PASSWORD --out JSPYT-Studio.apk build/aligned.apk
"$B/apksigner" verify --verbose JSPYT-Studio.apk

