#!/usr/bin/env bash
# Linux x86_64 build prerequisites for cloud workspaces without an existing SDK.
set -eu
sdk=${ANDROID_HOME:-/workspace/android}
mkdir -p "$sdk"
cd "$sdk"
fetch_package() {
  local name=$1 checksum=$2 path=$3
  if [[ ! -f "$name.zip" ]]; then
    curl -fsSL --retry 2 "https://dl.google.com/android/repository/$name.zip" -o "$name.zip.part"
    mv "$name.zip.part" "$name.zip"
  fi
  echo "$checksum  $name.zip" | sha256sum -c -
  if [[ ! -e "$path" ]]; then unzip -qn "$name.zip"; fi
  test -e "$path"
}
if [[ ! -f platforms/android-35/android.jar ]]; then
  fetch_package platform-35_r02 0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0 android-35/android.jar
fi
if [[ ! -d build-tools/35.0.0 ]]; then
  fetch_package build-tools_r35_linux bd3a4966912eb8b30ed0d00b0cda6b6543b949d5ffe00bea54c04c81e1561d88 android-15/aapt2
fi
java com.sun.tools.javac.Main -version
