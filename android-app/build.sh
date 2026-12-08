#!/bin/bash
set -e
TC=/home/hatch/workspace/kompres400/tools/tc
export JAVA_HOME=$TC/jdk PATH=$TC/jdk/bin:$PATH
BT=$TC/sdk/build-tools/34.0.0
AJAR=$TC/sdk/platforms/android-34/android.jar
cd "$(dirname "$0")"
rm -rf build/out && mkdir -p build/out/classes build/out/dex build/out/gen
$BT/aapt2 compile --dir res -o build/out/res.zip
$BT/aapt2 link -I $AJAR --manifest AndroidManifest.xml --java build/out/gen -o build/out/unsigned.apk build/out/res.zip
javac -encoding UTF-8 --release 11 -classpath $AJAR -d build/out/classes $(find src build/out/gen -name "*.java")
$BT/d8 --min-api 26 --lib $AJAR --output build/out/dex $(find build/out/classes -name "*.class")
cp build/out/dex/classes.dex build/out/classes.dex && cd build/out && zip -q unsigned.apk classes.dex && rm classes.dex && cd ../..
# bundle the standard list as an asset inside the APK
cd build/out && mkdir -p assets && cp ../../assets/blocklist-standard.txt assets/ && zip -q unsigned.apk assets/blocklist-standard.txt && rm -rf assets && cd ../..
$BT/zipalign -p -f 4 build/out/unsigned.apk build/out/aligned.apk
if [ ! -f build/dnshaven.keystore ]; then
  keytool -genkeypair -keystore build/dnshaven.keystore -alias dnshaven -keyalg RSA -keysize 2048 -validity 10950 -storepass dnshaven -keypass dnshaven -dname "CN=DNSHaven,O=Jawaadalah,C=ID" >/dev/null 2>&1
fi
$BT/apksigner sign --ks build/dnshaven.keystore --ks-pass pass:dnshaven --key-pass pass:dnshaven --out "dnshaven (v1.0.1).apk" build/out/aligned.apk
$BT/apksigner verify --print-certs "dnshaven (v1.0.1).apk" | head -2
$BT/aapt2 dump badging "dnshaven (v1.0.1).apk" | head -4
ls -la "dnshaven (v1.0.1).apk"
