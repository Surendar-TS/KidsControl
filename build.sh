#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-/workspace/android}
bt="$sdk/build-tools/35.0.0"
if [[ ! -d "$bt" ]]; then bt="$sdk/android-15"; fi
jar="$sdk/platforms/android-35/android.jar"
if [[ ! -f "$jar" ]]; then jar="$sdk/android-35/android.jar"; fi
export PATH="$bt:$PATH"
mkdir -p build
key=build/debug.keystore
if [[ ! -e "$key" ]]; then
 keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias debug -keyalg RSA -validity 3650 -dname CN=KidsControlDebug
fi
tmp=$(mktemp -d build/run.XXXXXX)
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/classes"
aapt2 compile --dir res -o "$tmp/resources.zip"
java com.sun.tools.javac.Main -source 8 -target 8 -bootclasspath "$jar:$bt/core-lambda-stubs.jar" -d "$tmp/classes" src/family/kidscontrol/*.java
d8 --min-api 28 --lib "$jar" --output "$tmp" "$tmp"/classes/family/kidscontrol/*.class
for target in phone tv; do
 mkdir "$tmp/$target"
 aapt2 link --manifest "$target/AndroidManifest.xml" -I "$jar" -A assets -o "$tmp/$target/base.apk" "$tmp/resources.zip"
 zip -qj "$tmp/$target/base.apk" "$tmp/classes.dex"
 zipalign -f 4 "$tmp/$target/base.apk" "$tmp/$target/app.apk"
 apk="build/KidsControl-$target.apk"
 apksigner sign --ks "$key" --ks-pass pass:android --out "$apk" "$tmp/$target/app.apk"
 apksigner verify "$apk"
 echo "Verified $apk"
done
