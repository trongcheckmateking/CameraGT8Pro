#!/usr/bin/env bash
# Offline build with SDK 35 and either a JDK or Eclipse ECJ (optional).
set -eu
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME}"
BT="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.0}"
API="${ANDROID_JAR:-$ANDROID_HOME/platforms/android-35/android.jar}"
SRC=app/src/main
OUT="$(mktemp -d "$PWD/build.XXXXXXXX")"
mkdir -p "$OUT"/{classes,dex}
"$BT/aapt2" compile --dir "$SRC/res" -o "$OUT/res.zip"
sed 's|<manifest |<manifest package="vn.netgt.lab" android:versionCode="11" android:versionName="0.11.0" |' "$SRC/AndroidManifest.xml" > "$OUT/AndroidManifest.xml"
"$BT/aapt2" link -A "$SRC/assets" -o "$OUT/app.apk" --manifest "$OUT/AndroidManifest.xml" -I "$API" --min-sdk-version 31 --target-sdk-version 35 "$OUT/res.zip"
if [[ -n "${ECJ_JAR:-}" ]]; then
    java -jar "$ECJ_JAR" -source 1.8 -target 1.8 -encoding UTF-8 -proc:none -bootclasspath "$API:$BT/core-lambda-stubs.jar" -d "$OUT/classes" "$SRC"/java/vn/netgt/camera/*.java
else
    java com.sun.tools.javac.Main -source 8 -target 8 -encoding UTF-8 -bootclasspath "$API:$BT/core-lambda-stubs.jar" -d "$OUT/classes" "$SRC"/java/vn/netgt/camera/*.java
fi
"$BT/d8" --lib "$API" --min-api 31 --output "$OUT/dex" "$OUT"/classes/vn/netgt/camera/*.class
(cd "$OUT/dex"; zip -q -0 "$OUT/app.apk" classes.dex)
"$BT/zipalign" -f 4 "$OUT/app.apk" "$OUT/aligned.apk"
KS="${KEYSTORE:-$HOME/.android/netgt-dev.p12}"
if [ ! -f "$KS" ]; then
    mkdir -p "$(dirname "$KS")"
    (umask 077; keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias netgt -dname "CN=Net GT Test" -keyalg RSA -keysize 3072 -validity 3650)
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --out "$OUT/NetGT.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose "$OUT/NetGT.apk"
echo "$OUT/NetGT.apk"
