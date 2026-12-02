# دليل الاستخدام والبناء والتشغيل — UNIVERSAL REMOTE GLOBAL CONTROL

## 1. نظرة عامة على المشروع
تطبيق Android شامل للتحكم في التلفزيونات والشاشات والرسيفرات عبر ثلاث تقنيات:
1. **الأشعة تحت الحمراء (IR Blaster):** يعمل دون إنترنت بعد تنزيل قاعدة الأكواد، ويدعم بروتوكولات NEC وNEC Extended وSamsung32 وSony SIRC (12/15/20-bit) وPhilips RC5/RC6 وPanasonic Kaseikyo وJVC ومحول Pronto Hex.
2. **الشبكة المحلية (Wi-Fi):** اكتشاف تلقائي عبر mDNS وSSDP مع Drivers مستقلة لكل من: Samsung Tizen (WebSocket)، LG webOS (SSAP)، Roku / TCL / Hisense (ECP)، Sony Bravia (IRCC-IP)، ورسيفرات Linux Enigma2 مثل Dreambox وVu+ عبر OpenWebif.
3. **البلوتوث (Bluetooth HID):** للتحكم في أجهزة Android TV وGoogle TV والشاشات المتوافقة مع لوحات مفاتيح/ريموتات Bluetooth (بدءًا من Android 9 / API 28+).

## 2. طريقتان للحصول على ملف APK جاهز للتثبيت

### الطريقة الأولى: عبر Android Studio (على جهازك)
1. فك ضغط ملف `UniversalRemote_GlobalControl_FullProject.zip`.
2. افتح برنامج **Android Studio** واختر **Open** ثم حدد مجلد `universal-remote-global-control`.
3. انتظر انتهاء مزامنة Gradle (تتطلب اتصال إنترنت لأول مرة فقط لتحميل المكتبات الرسمية).
4. من القائمة العلوية اختر: **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. ستجد ملف الـ APK الجاهز للتثبيت في المسار: `app/build/outputs/apk/debug/app-debug.apk`.

### الطريقة الثانية: تلقائيًا عبر GitHub Actions (بدون تثبيت Android Studio)
1. أنشئ مستودعًا مجانيًا (Repository) على حسابك في GitHub وارفع ملفات المشروع إليه.
2. افتح تبويب **Actions** داخل المستودع واضغط **Run workflow** على مهمة **Build Android APK**.
3. بعد دقيقتين تقريبًا، ستجد ملف **UniversalRemote-Debug-APK** جاهزًا للتحميل المباشر وتثبيته على هاتفك.

## 3. تجهيز نسخة Release موقّعة
1. أنشئ مفتاح التوقيع (Keystore) عبر الأمر التالي في Terminal:
   `keytool -genkey -v -keystore release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias universal_remote_key`
2. انسخ ملف `keystore.properties.example` إلى `keystore.properties` وأدخل مسار المفتاح وكلمات المرور.
3. شغّل أمر البناء: `./gradlew assembleRelease` للحصول على نسخة `app-release.apk` موقعة ومضغوطة بـ R8/ProGuard.

## 4. خطوات الاستخدام للمبتدئين داخل التطبيق
1. **إضافة جهاز عبر IR (تلفزيون أو رسيفر):** اضغط **إضافة جهاز** ← اختر النوع (تلفزيون / رسيفر) ← اختر الماركة ← استخدم معالج **Smart Device Finder** لتجربة زر **Power** أو **الصوت** ← عند استجابة الجهاز اضغط **نعم، استجاب الجهاز (حفظ)**.
2. **إضافة شاشة ذكية عبر Wi-Fi:** تأكد أن هاتفك والشاشة متصلان بنفس شبكة الواي فاي ← اضغط أيقونة **Wi-Fi Discovery** في الشاشة الرئيسية ← اختر شاشتك من القائمة ووافق على رسالة الإقران التي تظهر على الشاشة.
3. **إضافة ماركات أو أكواد جديدة مستقبلًا دون تحديث APK:** عدّل ملف `core_verified_codepack_v1.json` وحدّث قيمة `sha256` في ملف `manifest.json` على خادم HTTPS، وسيقوم `OtaCodepackSyncManager` بتحديث قاعدة البيانات المحلية تلقائيًا.

## 5. قائمة الاختبار الميداني الموصى بها قبل الإطلاق
- **اختبار IR:** جرّب التطبيق على هاتف يحتوي على IR Blaster (مثل Xiaomi/Redmi) أمام شاشات Samsung وLG وSony ورسيفر NEC، وتأكد من ظهور رسالة التنبيه الواضحة على هاتف لا يحتوي على IR.
- **اختبار Wi-Fi:** جرّب الاكتشاف التلقائي على شبكة منزلية مع شاشة Smart TV أو رسيفر Enigma2 مفعّل عليه OpenWebif.
- **اختبار Bluetooth:** جرّب الإقران مع جهاز Android TV / Google TV على هاتف يعمل بـ Android 9 أو أحدث.
