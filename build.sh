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

