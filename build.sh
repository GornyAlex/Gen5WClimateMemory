#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export PATH="${JAVA_HOME:?}/bin:$PATH"
bt="${BUILD_TOOLS:?}"
api="${ANDROID_JAR:?}"
umask 077
mkdir -p build private
tmp=$(mktemp -d "$PWD/build/tmp.XXXXXXXX")
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/classes" "$tmp/dex" "$tmp/tests"
javac --release 8 -encoding UTF-8 -d "$tmp/tests" src/{Climate,Restore}.java tests/*.java
java -ea -cp "$tmp/tests" com.gornyalex.climate.Tests
python3 tests/integration.py
javac --release 8 -encoding UTF-8 -cp "$api" -d "$tmp/classes" src/*.java
jar cf "$tmp/input.jar" -C "$tmp/classes" .
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 19 --lib "$api" --output "$tmp/dex" "$tmp/input.jar"
"$bt/aapt" package -f -M AndroidManifest.xml -I "$api" -F "$tmp/base.apk"
(cd "$tmp/dex"; zip -q ../base.apk classes.dex)
"$bt/zipalign" -f 4 "$tmp/base.apk" "$tmp/aligned.apk"
if [ ! -e private/release.p12 ]; then
    openssl rand -hex 24 > private/password
    keytool -genkeypair -storetype PKCS12 -alias climate -keyalg RSA -keysize 3072 -validity 10000 \
        -keystore private/release.p12 -storepass:file private/password -dname "CN=Gen5W Climate Memory"
fi
signer="$bt/lib/apksigner.jar"
java -jar "$signer" sign --ks private/release.p12 --ks-pass file:private/password --min-sdk-version 19 \
    --v1-signing-enabled true --v2-signing-enabled false --v3-signing-enabled false --v4-signing-enabled false \
    --out "$tmp/ClimateMemory.apk" "$tmp/aligned.apk"
java -jar "$signer" verify --verbose --min-sdk-version 19 --max-sdk-version 19 "$tmp/ClimateMemory.apk"
"$bt/zipalign" -c 4 "$tmp/ClimateMemory.apk"
"$bt/aapt" dump badging "$tmp/ClimateMemory.apk" > "$tmp/badging"
grep '^package:' "$tmp/badging"
if grep -q '^launchable-activity:' "$tmp/badging"; then exit 1; fi
python3 package.py "$tmp/ClimateMemory.apk"
