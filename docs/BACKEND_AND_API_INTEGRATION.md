# دليل الربط الخلفي وواجهات API الإنتاجية – Earn Iraq

> **قاعدة أمنية أساسية:** لا تضع أبداً مفاتيح الإدارة أو مفاتيح الموزعين الرسميين لشركات الاتصالات أو ملفات حساب خدمة Firebase داخل تطبيق Android (`APK`). يجب أن تبقى جميع المفاتيح السرية حصراً على خادم `HTTPS` خلفي آمن.

---

## 1. واجهة API المضمنة في التطبيق (`EarnIraqRemoteApi.kt`)

يحتوي التطبيق على عميل `Retrofit + Moshi` جاهز يتواصل مع خادمك الخلفي عبر `HTTPS` فقط (مع حظر عناوين `localhost` والشبكات الخاصة لمنع SSRF).

| المسار | الطريقة | الوظيفة |
|---|---|---|
| `/v1/topup/submit` | `POST` | إرسال طلب شحن رصيد إلى الموزع المعتمد (آسياسيل / زين / كورك) |
| `/v1/topup/status/{referenceNumber}` | `GET` | الاستعلام عن حالة طلب الشحن (`Pending`, `Processing`, `Completed`, `Rejected`) |
| `/v1/ads/verify-ssv` | `POST` | التحقق من صحة توقيع مشاهدة إعلان AdMob / Unity Ads (SSV) قبل إضافة النقاط |
| `/v1/notifications/register-token` | `POST` | تسجيل رمز FCM لجهاز المستخدم |

### طريقة تفعيل رابط الخادم:
- من **لوحة تحكم الإدارة** داخل التطبيق ← **14. الإعدادات** ← أدخل `رابط الخادم الرسمي للشحن (HTTPS)`.
- أو عبر تعديل `buildConfigField("String", "BACKEND_API_BASE_URL", "\"https://api.yourdomain.iq/\"")` في `app/build.gradle.kts`.

---

## 2. ربط شحن الرصيد العراقي (آسياسيل، زين العراق، كورك)

1. تعاقد مع مزود/موزع معتمد رسمياً (مثل بوابات الشحن العراقية المرخصة أو موزعي Asiacell / Zain Iraq / Korek أو مزودين دوليين مثل Reloadly / Ding).
2. خزّن مفاتيح API السرية في متغيرات البيئة على خادمك فقط (`.env` على الخادم — ليس في التطبيق).
3. عند استلام `POST /v1/topup/submit`:
   - تحقق من جلسة المستخدم ورصيده ذرياً على الخادم.
   - أرسل طلب الشحن لمزود الخدمة مع مفتاح منع التكرار `Idempotency-Key: referenceNumber`.
   - أعد الاستجابة:
     ```json
     {
       "accepted": true,
       "status": "Processing",
       "providerTransactionId": "PROV-123456",
       "message": "تم إرسال الطلب إلى مزود الخدمة"
     }
     ```
4. **عند عدم توفر API رسمي:** يترك التطبيق كل طلب تلقائياً في حالة `Pending` مع إشعار صريح للمستخدم بأن الطلب قيد المراجعة اليدوية، ويقوم المدير بتنفيذ الشحن الفعلي ثم تحويل الحالة إلى `Completed` مع إدخال رقم الإيصال، أو `Rejected` لاسترجاع النقاط تلقائياً.

---

## 3. ربط الإعلانات المدفوعة والتحقق الخادمي (AdMob / Unity SSV)

- **لا تُضاف نقاط الإعلانات محلياً أبداً** لمنع المشاهدات والنقرات المصطنعة.
- فعّل **Server-Side Verification (SSV)** في لوحة Google AdMob ووجّه callback URL إلى خادمك.
- يتحقق خادمك من توقيع ECDSA باستخدام المفاتيح العامة الرسمية لـ Google:
  `https://gstatic.com/admob/reward/verifier-keys.json`
- فعّل `تفعيل التحقق الخادمي (SSV)` وأدخل رابط الخادم في **لوحة الإدارة ← 4. الإعلانات**.

---

## 4. ربط استطلاعات الرأي وعروض الشركاء

- المزودون الموثوقون: **BitLabs**, **Pollfish**, **CPX Research**.
- اضبط Webhook (Postback) على خادمك للتحقق من توقيع `HMAC-SHA256` قبل تحويل النقاط من `pendingPoints` إلى `availablePoints`.
- بدون Webhook نشط، تبقى النقاط في خانة `النقاط المعلّقة` حتى مراجعة الإدارة واعتمادها أو رفضها.

---

## 5. تفعيل Firebase (Firestore + Auth + FCM) اختيارياً

لترقية التخزين المحلي إلى سحابي عبر Firebase:
1. أنشئ مشروعاً في [Firebase Console](https://console.firebase.google.com/).
2. أضف تطبيق Android بمعرّف الحزمة `com.aistudio.earniraq.qtxmvr` وضع `google-services.json` داخل `app/`.
3. فعّل **Cloud Firestore**، **Authentication**، و**Cloud Messaging (FCM)**.
4. أزل التعليق عن حزم Firebase في `app/build.gradle.kts`.
5. فعّل قواعد أمان صارمة تمنع تعديل حقل `wallets` و`admins` من تطبيق العميل مباشرة (يُسمح بها فقط عبر Cloud Functions موثّقة).

---

## 6. توقيع Release APK في GitHub Actions

أضف الأسرار التالية في **GitHub Repository Settings → Secrets and variables → Actions**:

| اسم السر | الوصف |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | ملف `my-upload-key.jks` محوّلاً إلى Base64 |
| `ANDROID_STORE_PASSWORD` | كلمة مرور الـ Keystore |
| `ANDROID_KEY_PASSWORD` | كلمة مرور مفتاح `upload` |

يقوم ملف `.github/workflows/android-build.yml` تلقائياً بـ:
1. تشغيل اختبارات الوحدة وRobolectric (`:app:testDebugUnitTest`).
2. بناء ورفع **Debug APK** للتجربة.
3. بناء ورفع **Release APK موقّع** عند توفر أسرار التوقيع.
