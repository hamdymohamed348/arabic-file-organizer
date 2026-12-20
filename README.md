# منظّم الملفات بالمحتوى | Arabic File Organizer

تطبيق أندرويد عربي بيقرأ محتوى ملفاتك على الجهاز نفسه ويقترح تنظيمها في مجلدات حسب الموضوع، وانت تراجع وتوافق قبل أي نسخ.

An offline Android app (Arabic RTL UI) that reads document content on-device and proposes how to organize files into topic folders. Nothing is copied until you review and approve it.

## بيعمل إيه؟

- يقرأ نص PDF من طبقة النص الأصلية، وDOCX/XLSX من محتواها.
- لو النص مش موجود أو ضعيف، يستخدم OCR عربي (Tesseract) كحل احتياطي.
- يصنّف الملف حسب موضوعه وعنوانه الحقيقي، ويقترح اسمًا ومجلدًا رئيسيًا وفرعيًا.
- الملفات غير الواضحة تروح «يحتاج مراجعة» بدل التخمين.
- بعد موافقتك، ينسخ الملفات المعتمدة للمجلد اللي اخترته. الأصول لا تُنقل ولا يُعاد تسميتها ولا تُحذف.
- بدون صلاحية إنترنت: كل القراءة والتصنيف على الجهاز.

## Tech

- Kotlin + Jetpack Compose, Arabic RTL
- minSdk 26, targetSdk 34
- PDFBox-Android for PDF text, Tesseract4Android for Arabic OCR

## Build notes

Binary assets are not included in this repository:

- Arabic OCR data: put Tesseract `ara.traineddata` in `app/src/main/assets/tessdata/`
  (from https://github.com/tesseract-ocr/tessdata).
- Gradle wrapper jar: regenerate it with `gradle wrapper`, or open the project in Android Studio.

Then build a debug APK with Android Studio or `./gradlew assembleDebug`.

## Status

Version 1.0 (v2 rebuild). Working build; broader device testing is still welcome. Legacy `.doc`/`.xls` files have no text extractor yet and land in the review bucket.
