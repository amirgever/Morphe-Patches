#!/usr/bin/env bash
# Build using the patcher bundled in Morphe Desktop. No private registry credentials.
set -euo pipefail
sdk=${ANDROID_HOME:-$HOME/Library/Android/sdk}
b=$(mktemp -d)
trap 'rm -rf "$b"' EXIT
version=$(awk '/^version = /{print $3}' gradle.properties)
android=$sdk/platforms/android-36/android.jar
d8=$sdk/build-tools/36.0.0/d8
mkdir -p "$b"/{res/extensions,classes,dex,catalog/build/libs,tests}
fetch() {
    if [[ -n "$1" ]]; then cp "$1" "$b/$2"; else curl --fail -LsS --retry 3 "$3" -o "$b/$2"; fi
    echo "$4  $b/$2" | shasum -a 256 -c -
}
fetch "${MORPHE_JAR:-}" cli.jar https://github.com/MorpheApp/morphe-desktop/releases/download/v2.7.0/morphe-desktop-2.7.0-all.jar 7d6a28a58bd772f80646f6c4aa3bf5fae7836ded0702705750a5bd5d6144b583
fetch "${DEFIT_FIXTURE:-}" input.apk https://github.com/Dan1elTheMan1el/Morphe-Patches/releases/download/v1.0.0/DeFit_-v0.8.2a-patches-v1.0.0.apk d9cd4ab8981280dc1a8f940854862faf63bd32ec46cfedbcea63a23d6eac9ebc
./gradlew --version >/dev/null
lib=$(echo "${GRADLE_USER_HOME:-$HOME/.gradle}"/wrapper/dists/gradle-9.7.1-bin/*/gradle-9.7.1/lib)
gson=$(echo "$lib"/gson-*.jar)
compile() {
    java -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -language-version 2.2 -no-stdlib -no-reflect \
        -classpath "$b/cli.jar:$gson" -jvm-target 17 -d "$@"
}
dir=patches/src/extension/java/app/amirgever/patches/defit/extension
javac --release 11 -d "$b/tests" "$dir/Recurrence.java" tests/RecurrenceTest.java
java -ea -cp "$b/tests" app.amirgever.patches.defit.extension.RecurrenceTest
compile "$b/defit.jar" $(find patches/src/main/kotlin/app/amirgever/patches/defit -name '*.kt')
compile "$b/gen.jar" patches/src/main/kotlin/util/*.kt
javac --release 11 -classpath "$android" -d "$b/classes" $(find "$dir" -name '*.java')
jar cf "$b/ext.jar" -C "$b/classes" .
"$d8" --release --min-api 21 --lib "$android" --output "$b/dex" "$b/ext.jar"
mv "$b/dex/classes.dex" "$b/res/extensions/defit.dex"
"$d8" --release --min-api 26 --lib "$android" --classpath "$b/cli.jar" --output "$b/res" "$b/defit.jar"
cat >"$b/mf" <<MANIFEST
Name: amirgever - DeFit
Description: DeFit patches with scheduled sync
Version: $version
Timestamp: $(date +%s)000
Source: github
Author: amirgever
Contact: https://github.com/amirgever
Website: https://github.com/amirgever/Morphe-Patches
License: GPLv3
Patcher-Version: 2.7.0

MANIFEST
out="$b/catalog/build/libs/defit.mpp"
cp "$b/defit.jar" "$out"
jar ufm "$out" "$b/mf" -C "$b/res" . -C patches/src/main/resources defit
(cd "$b/catalog" && java -cp "$b/gen.jar:$b/cli.jar:$gson" util.PatchListGeneratorKt)
python3 - "$b/patches-list.json" "$version" <<'PY'
import json,sys
data=json.load(open(sys.argv[1]))
assert data['version']==sys.argv[2]
assert 'Scheduled Sync' in [p['name'] for p in data['patches']]
assert all([x['packageName'] for x in p['compatiblePackages']]==['com.fitness.debugger'] for p in data['patches'])
PY
# The upstream smoke-test APK has a modified versionCode.
java -jar "$b/cli.jar" patch "$b/input.apk" -p "$out" --exclusive -e 'Scheduled Sync' -o "$b/output.apk" -f --unsigned 2>&1 | tee "$b/log"
grep -q 'Applied: Scheduled Sync' "$b/log"
"$sdk/build-tools/36.0.0/aapt2" dump xmltree "$b/output.apk" --file AndroidManifest.xml >"$b/manifest"
grep -q 'app.amirgever.patches.defit.extension.SyncSchedule' "$b/manifest"
cp "$out" defit.mpp
cp "$b/patches-list.json" .
python3 .github/scripts/generate_patches_readme.py amirgever/Morphe-Patches main patches-list.json README.md
