# moai 1.0

تطبيق أندرويد (APK) باسم **moai**، وفيه نموذج **moai 1.0**.

- واجهة ترحيب تسأل عن الاسم والعمر.
- محادثة مع النموذج، برد صوتي وإدخال صوتي.
- مؤثرات بصرية (جزيئات متحركة، توهج، حركات دخول).
- إعدادات معاملات النموذج: `temperature` و `top_p` و `max_tokens` و `system prompt`.

## النموذج

النموذج عبارة عن كائن JSON واحد:

```
app/src/main/assets/moai_base.json
```

وهو **فارغ حالياً** — لا يحتوي أي دروس أو بيانات. التطبيق يقرأ هذا الملف عند التشغيل
ويجيبه مباشرة على الجهاز، دون إنترنت ودون أي تدريب داخل التطبيق.

حقول النموذج:

| الحقل | المعنى |
| --- | --- |
| `qa` | قائمة دروس `{q, a, w}` — السؤال والجواب والوزن |
| `keywords` | كلمات مفتاحية → جواب أو أكثر |
| `ngrams` | سياقات الكلمات → توزيع الكلمة التالية |
| `starters` | الكلمات التي تبدأ بها الجمل |
| `facts` | حقائق عن المستخدم |
| `temperature` / `top_p` / `max_tokens` | معاملات التوليد |
| `system_prompt` | شخصية النموذج |

## بناء الـ APK

المستودع يبني الـ APK تلقائياً عبر GitHub Actions عند كل `push`:

```
.github/workflows/build-apk.yml
```

1. ادفع أي تعديل على الفرع.
2. افتح تبويب **Actions** وانتظر نهاية عملية `Build APK`.
3. من نتيجة العملية، حمّل  Artifact باسم `moai-1.0-apks` — فيه:
   - `app-debug.apk` (للتجربة السريعة)
   - `app-release.apk` (للاستخدام)

أو وسّم إصداراً `v1.0` ليظهر الـ APK في صفحة **Releases**.

### البناء محلياً

```
./gradlew :app:assembleDebug
```

ثم ابحث في `app/build/outputs/apk/debug/app-debug.apk`.

## بنية المشروع

```
app/src/main/
  java/com/moai/app/
    Brain.java         النموذج + الاستدلال (inference)
    Store.java         قراءة/حفظ النموذج والملف الشخصي
    MainActivity.java  شاشة المحادثة
    WelcomeActivity.java شاشة الترحيب
    SettingsActivity.java الإعدادات
    ParticleView.java  خلفية الجزيئات
  res/layout/          الواجهات
  assets/moai_base.json النموذج (فارغ)
```
