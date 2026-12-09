# شکن همراه 0.2.0

نسخهٔ کم‌مصرف با پایش رویدادمحور و WorkManager؛ بدون Foreground Service دائمی، اعلان دائمی، polling دوره‌ای، WakeLock یا تغییر DNS/VPN.

## ساخت
JDK 17، Android SDK Platform 37 و Build Tools 36.0.0 لازم است. سپس در ریشه پروژه:

```powershell
.\Build-Windows.cmd
```

یا Repository را به GitHub بفرستید و workflow موجود در `.github/workflows/build.yml` را اجرا کنید.

## محدودیت مهم
NetworkCallback فقط تا زمانی که process اپ زنده است ثبت می‌ماند. WorkManager اجرای پس‌زمینه را قابل‌بازیابی می‌کند، اما اجرای فوری در Doze یا پس از هر تغییر شبکه تضمین نمی‌شود. تغییر IP عمومی مودم ممکن است بدون تغییر شبکهٔ محلی هیچ eventی ایجاد نکند.

## امنیت
لینک Update محرمانه است. آن را در GitHub، issue، گزارش یا log قرار ندهید. نسخهٔ Debug برای آزمایش است؛ برای آپدیت روی نسخهٔ قبلی با حفظ داده‌ها باید کلید Release ثابت استفاده شود.
