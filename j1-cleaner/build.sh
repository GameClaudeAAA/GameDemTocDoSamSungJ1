set -e
KS_PASS="${KS_PASS:?Đặt biến KS_PASS (mật khẩu keystore) trước khi build}"
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out && mkdir -p out/classes out/gen
aapt package -f -M AndroidManifest.xml -S res -I $SDK -J out/gen -F out/app.unsigned.apk
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath $SDK -d out/classes $(find src out/gen -name '*.java')
# Remove our compile-time stub so the framework's real class is used at runtime
rm -f out/classes/android/content/pm/IPackageStatsObserver*.class
dalvik-exchange --dex --min-sdk-version=16 --output=out/classes.dex out/classes
cd out && aapt add app.unsigned.apk classes.dex >/dev/null && cd ..
zipalign -f 4 out/app.unsigned.apk out/app.aligned.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass $KS_PASS -keypass $KS_PASS -alias dondep -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=DonDep" >/dev/null 2>&1
apksigner sign --ks key.jks --ks-pass pass:$KS_PASS --key-pass pass:$KS_PASS --v1-signing-enabled true --v2-signing-enabled true --min-sdk-version 16 --out out/DonDepJ1.apk out/app.aligned.apk
apksigner verify --verbose out/DonDepJ1.apk | head -4
ls -la out/DonDepJ1.apk
