set -e
work=$(mktemp -d)
cp -R tests/android/. "$work"
cp $(dirname $(git ls-files '*DefitAutoStop.java'))/*.java "$work"
cd "$work"
sdk=${ANDROID_HOME:-$HOME/Library/Android/sdk}
export PATH=$sdk/build-tools/36.0.0:$sdk/platform-tools:$PATH ANDROID_SERIAL=${ANDROID_SERIAL:?Select a disposable emulator}
android=$sdk/platforms/android-36/android.jar
mkdir -p out
javac --release 11 -classpath $android -d out *.java
jar cf probe.jar -C out .
d8 --lib $android --min-api 28 probe.jar
aapt2 compile --dir res -o res.zip
aapt2 link -I $android --manifest AndroidManifest.xml -o test.apk res.zip
zip test.apk classes.dex
mkdir -p "$HOME/.android"
test -f "$HOME/.android/df-test.jks" || keytool -genkeypair -keystore "$HOME/.android/df-test.jks" -alias test -keyalg RSA -storepass test123 -dname CN=Test
apksigner sign --ks "$HOME/.android/df-test.jks" --ks-pass pass:test123 test.apk
adb install --no-incremental -r test.apk
adb shell appops set test.defit.schedule SCHEDULE_EXACT_ALARM allow
adb shell am start -W -S -n test.defit.schedule/app.amirgever.patches.defit.extension.${1:-Probe}
if [[ ${1:-Probe} == Probe ]]; then
    pid=$(adb shell pidof test.defit.schedule | tr -d '\r')
    adb shell input keyevent HOME
    sleep 20
    adb logcat --pid="$pid" -d -s DFTest:I AndroidRuntime:E | tee results
    grep -q 'Resume passed' results
fi
