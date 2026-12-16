set -eu
B="$ANDROID_HOME/build-tools/35.0.0"
J="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p build/test/classes
"$B/aapt2" link -I "$J" --manifest test/AndroidManifest.xml -o build/test/base.apk
javac --release 8 -classpath "$J" -d build/test/classes test/Smoke.java
jar cf build/test/test.jar -C build/test/classes .
"$B/d8" --lib "$J" --min-api 29 --output build/test build/test/test.jar
(cd build/test && zip -q base.apk classes.dex)
"$B/apksigner" sign --ks build/key.jks --ks-pass pass:android --out build/test.apk build/test/base.apk
adb install JSPYT-Studio.apk
adb install build/test.apk
adb shell pm grant kr.jspyt.studio.auto41 android.permission.RECORD_AUDIO
adb shell am instrument -w kr.jspyt.test/.Smoke | tee build/result.txt
adb logcat -d -t 2000 | grep -E 'chromium|FATAL EXCEPTION|kr.jspyt|MediaCodec|CodecException' | tail -45 || true
grep verification=PASS build/result.txt
adb shell ls -l /sdcard/Movies/JSPYT/
adb pull /sdcard/Movies/JSPYT/ build/videos
for f in $(find build/videos -name '*.mp4'); do
 ffprobe -v error -show_entries stream=codec_name,width,height,duration,avg_frame_rate "$f"
 ffmpeg -v error -xerror -i "$f" -f null -
done
find build/videos -name '*.mp4' -exec ffprobe -v error -show_entries stream=codec_name {} \; | grep codec_name=aac
