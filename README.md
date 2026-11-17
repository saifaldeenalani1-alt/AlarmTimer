# المنبه والمؤقت — AlarmTimer

تطبيق منبه ومؤقت عربي بالكامل لأندرويد، يعمل دون إنترنت ولا يجمع أي بيانات.

- **الحد الأدنى:** أندرويد 8.0 (API 26)
- **الهدف:** أندرويد 16 (API 36)
- **الإصدار الحالي:** 2.6.0 (versionCode 10)

## المزايا

- منبهات دقيقة مع تكرار أسبوعي، فترة زمنية، ونغمة مخصّصة من الجهاز.
- تأجيل (Snooze) يبقى محفوظًا حتى بعد إعادة تشغيل الجهاز.
- تحدي رياضيات لإيقاف المنبه، وتدرّج في الصوت، واهتزاز.
- مؤقت تنازلي/تصاعدي، ومؤقت عائم، ومؤقت تلقائي من إشعارات التطبيقات.
- عدّاد مناسبات (شهري/سنوي) وودجت للشاشة الرئيسية.
- جدول وقت النوم مع وضع عدم الإزعاج.
- واجهة عربية وإنجليزية كاملة، خط IBM Plex Sans Arabic، وسمة فاتحة/داكنة.

## البناء

```bash
# يتطلب JDK 17 (أو JBR المرفق مع Android Studio)
export JAVA_HOME="/path/to/android-studio/jbr"   # Windows: $env:JAVA_HOME='...'

./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

### توقيع الإصدار

إمّا `keystore.properties` في جذر المشروع (انسخ `keystore.properties.example`)، أو متغيرات بيئة:

| المتغير | القيمة |
|---|---|
| `ALARMTIMER_STORE_FILE` | مسار ملف الـ keystore |
| `ALARMTIMER_STORE_PASSWORD` | كلمة مرور المخزن |
| `ALARMTIMER_KEY_ALIAS` | اسم المفتاح |
| `ALARMTIMER_KEY_PASSWORD` | كلمة مرور المفتاح |

بدون أي منهما يُبنى الإصدار غير موقّع.

## الاختبارات والفحص

```bash
./gradlew :app:testDebugUnitTest   # 39 اختبار وحدة
./gradlew :app:lintDebug           # تقرير Lint
./gradlew :app:assembleDebugAndroidTest   # تجميع اختبارات الواجهة
./gradlew :app:connectedDebugAndroidTest  # يتطلب جهازًا أو محاكيًا متصلًا
```

اختبارات الواجهة (4 اختبارات Compose) تحتاج جهازًا؛ تُجمَّع دائمًا لكن لا تُشغَّل إلا عند توفّره.

## الخصوصية

لا صلاحية إنترنت ولا تحليلات ولا إعلانات. التفاصيل في [PRIVACY.md](PRIVACY.md).

## الترخيص

كود التطبيق خاص. خط IBM Plex Sans Arabic مستخدم تحت SIL Open Font License 1.1 — النص في `licenses/IBMPlex-OFL.txt`.
