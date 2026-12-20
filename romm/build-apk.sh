#!/bin/bash
# Builds NetherSX2 RomM from NetherSX2's release 2.2n, which it downloads.
#
# Usage: romm/build-apk.sh [output.apk]
#
# It needs Python 3, a JDK (17 or newer) and the Android SDK in ANDROID_HOME, with NDK 29.0.14206865 and
# CMake 3.31.6. Set KEYSTORE, KEYSTORE_PASSWORD and KEY_PASSWORD to sign with your own key instead of this
# computer's Android debug key. RELEASE (0 to 99) goes into the version.
set -euo pipefail
cd "$(dirname "$0")"

apk=NetherSX2-v2.2n-4248.apk
address=https://github.com/Trixarian/NetherSX2-patch/releases/download/2.2n/$apk
sha256=2029e30dcc1ba1ecb8d73313f18b429b40e6044c7785c52af08b948ef94b3ddf
output=$(realpath -m "${1:-build/NetherSX2-RomM.apk}")
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"

is_release() { sha256sum --status -c <<< "$sha256  download/$apk"; }

mkdir -p download "$(dirname "$output")"
if ! is_release 2> /dev/null; then
  curl -fL --retry 3 -o "download/$apk" "$address"
  is_release || { echo "$apk isn't the file this was made for" >&2; exit 1; }
fi

ROMM_KIT_BUILD="$PWD/build/engine" RomM-On-Demand/android/build-libromm.sh arm64-v8a sdk
./gradlew :part:testDebugUnitTest :part:assembleRelease :loader:dex

python3 ../patches/patch_romm.py "download/$apk" -o "$output" --release "${RELEASE:-0}" \
  --keystore "${KEYSTORE:-$HOME/.android/debug.keystore}" \
  --ks-pass "${KEYSTORE_PASSWORD:-android}" --key-pass "${KEY_PASSWORD:-${KEYSTORE_PASSWORD:-android}}"
echo "$output"
