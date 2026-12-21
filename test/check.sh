set -eu
node test/sentences.test.js
node test/subtitles.test.js
node test/lyrics.test.js
node test/lyrics-align.test.js
node test/lyrics-timing.test.js
node test/lyrics-pairs.test.js
node test/lyrics-manual.test.js
node test/lyrics-auto.test.js
node test/lyrics-find.test.js
node test/lyrics-voice.test.js
node --check assets/sentences.js
B="$ANDROID_HOME/build-tools/35.0.0"
J="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p build/test/classes build/test/assets build/gif-test
javac --release 8 -d build/gif-test GifFrames.java test/GifFramesTest.java
java -cp build/gif-test kr.jspyt.studio.GifFramesTest
javac --release 8 -d build/gif-test SongEnvelope.java test/SongEnvelopeTest.java
java -cp build/gif-test kr.jspyt.studio.SongEnvelopeTest
base64 -d test/gif-colors.b64 > build/test/assets/backdrop.gif
curl --fail --location --retry 3 --connect-timeout 20 --max-time 240 \
  "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.en.bin?download=true" \
  -o build/test/assets/voice-model.bin
echo "137c40403d78fd54d454da0f9bd998f78703390c  build/test/assets/voice-model.bin" | sha1sum -c -
ffmpeg -hide_banner -loglevel error -y -i build/whisper-src/samples/jfk.wav -t 8 -ar 16000 -ac 1 -f s16le build/test/assets/voice.pcm
ffmpeg -hide_banner -loglevel error -y -f lavfi -i "color=c=red:s=160x90:r=15:d=0.8" -vf "drawbox=x=0:y=0:w=iw:h=ih:color=blue:t=fill:enable='gte(t,0.4)'" -c:v libx264 -pix_fmt yuv420p -movflags +faststart build/test/assets/backdrop.mp4
"$B/aapt2" link -I "$J" --manifest test/AndroidManifest.xml -A build/test/assets -o build/test/base.apk
javac --release 8 -classpath "$J" -d build/test/classes test/Smoke.java
jar cf build/test/test.jar -C build/test/classes .
"$B/d8" --lib "$J" --min-api 29 --output build/test build/test/test.jar
(cd build/test && zip -q base.apk classes.dex)
"$B/apksigner" sign --ks build/key.jks --ks-pass pass:android --out build/test.apk build/test/base.apk
# Isolate CI from Google Play Services auto-updates. The Android 33 Google
# APIs emulator can kill the instrumentation target when its FontsProvider
# process restarts. This is only applied to the disposable GitHub Actions AVD.
if [ "${GITHUB_ACTIONS:-}" = "true" ] && [ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = "1" ]; then
  adb shell pm path android >/dev/null
  if adb shell pm path com.google.android.gms | grep -q '^package:'; then
    adb shell pm disable-user --user 0 com.google.android.gms
  fi
  adb shell input keyevent 82
fi
adb install --no-incremental JSPYT-Studio.apk
adb install --no-incremental build/test.apk
adb shell pm grant kr.jspyt.studio.clean4914 android.permission.RECORD_AUDIO
adb logcat -c
adb shell am instrument -w kr.jspyt.test/.Smoke | tee build/result.txt
adb logcat -d -t 2000 | grep -E 'chromium|FATAL EXCEPTION|kr.jspyt|MediaCodec|CodecException|JogicSync' | tail -45 || true
adb logcat -d -s JogicFinder:I '*:S' || true
adb logcat -d -s JogicVoice:I '*:S' || true
grep verification=PASS build/result.txt
adb shell ls -l /sdcard/Movies/JSPYT/
adb pull /sdcard/Movies/JSPYT/ build/videos
for f in $(find build/videos -name '*.mp4'); do
 ffprobe -v error -show_entries stream=codec_name,width,height,duration,avg_frame_rate "$f"
 ffmpeg -v error -xerror -i "$f" -f null -
done
find build/videos -name '*.mp4' -exec ffprobe -v error -show_entries stream=codec_name {} \; | grep codec_name=aac
adb pull /sdcard/Android/data/kr.jspyt.studio.clean4914/files/jogic-sync-test.mp4 build/jogic-sync-test.mp4
python3 test/check_sync.py build/jogic-sync-test.mp4
