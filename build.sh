set -eu
B="$ANDROID_HOME/build-tools/35.0.0"
J="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p build/classes
bash photos.sh
"$B/aapt2" compile --dir res -o build/res.zip
"$B/aapt2" link -I "$J" --manifest AndroidManifest.xml -A assets -o build/base.apk build/res.zip
javac --release 8 -encoding UTF-8 -classpath "$J" -d build/classes *.java
jar cf build/app.jar -C build/classes .
"$B/d8" --lib "$J" --min-api 29 --output build build/app.jar
(cd build; zip -q base.apk classes.dex)
"$B/zipalign" -f 4 build/base.apk build/aligned.apk
if [ -n "${SIGNING_KEY:-}" ]; then
  echo "$SIGNING_KEY" | base64 -d > build/key.jks
else
  export STORE_PASSWORD=android
  test -f build/key.jks || keytool -genkeypair -keystore build/key.jks -storepass android -keypass android -alias studio -keyalg RSA -validity 10000 -dname CN=JSPYT
fi
"$B/apksigner" sign --ks build/key.jks --ks-pass env:STORE_PASSWORD --out JSPYT-Studio.apk build/aligned.apk
"$B/apksigner" verify --verbose JSPYT-Studio.apk
