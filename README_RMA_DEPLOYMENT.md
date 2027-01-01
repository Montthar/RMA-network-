# RMA NETWORK + RMA HOSTING — دليل التشغيل والنشر على VPS

هذا التطبيق يوفّر لوحة تحكم **RMA NETWORK + RMA HOSTING** بنظام Offline-First (الواجهة تعمل بدون إنترنت من الذاكرة المؤقتة بعد تسجيل الدخول الأول، بينما تشغيل السيرفر ومساعد **RMA AI** والمزامنة السحابية تتطلب اتصالاً بالإنترنت)، مع ميزة **تثبيت الاختصار على الشاشة الرئيسية** وجدولة **التشغيل والإطفاء التلقائي**.

## ما الذي يتطلب خادماً خارجياً أو مفاتيح؟
1. **RMA Engine (بديل مستقل بدون Pterodactyl)**:
   - شغّل `docker-compose.yml` المصدّر من تبويب **الاستضافة > ملفات Docker** على خادم **Ubuntu 22.04/24.04 VPS**.
   - ثم اربط رابط الـ HTTPS من تبويب **الإدارة > ربط محرك RMA Engine**.
2. **Discord Bots (`RMA NETWORK BOT`, `RMA HOSTING BOT`, `RMA MANAGER BOT`)**:
   - الرابط الرسمي للمجتمع: https://discord.gg/pucc3pZV9
   - أضف `DISCORD_BOT_TOKEN` في ملف `.env` على خادم VPS (لا تضعه أبداً داخل تطبيق Android).
3. **RMA AI**:
   - يعمل مباشرةً داخل التطبيق عبر **Firebase AI Logic** وحماية **App Check** دون الحاجة لمفتاح API.
