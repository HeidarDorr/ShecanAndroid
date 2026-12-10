package ir.personal.shecan;

import ir.personal.shecan.core.UpdateEngine.Phase;

final class Messages {
    private Messages() {}
    static String title(Phase p) {
        return switch(p) {
            case DISABLED -> "پایش خاموش است";
            case STARTING -> "در حال آماده‌سازی";
            case NO_NETWORK -> "منتظر شبکه";
            case VPN_PAUSED -> "مکث هنگام استفاده از VPN";
            case CAPTIVE -> "شبکه نیاز به ورود دارد";
            case BLOCKED -> "دسترسی شبکه محدود است";
            case SLEEPING -> "مکث برای خواب دستگاه";
            case WAITING -> "منتظر تثبیت شبکه";
            case UPDATING -> "در حال ثبت IP";
            case CONFIRMED -> "آخرین ثبت تأیید شد";
            case RETRY_WAIT -> "منتظر تلاش بعدی";
            case RETRY_EXHAUSTED -> "ثبت هنوز تأیید نشده";
            case AUTH_ERROR -> "لینک یا دسترسی رد شد";
            case CONFIG_ERROR -> "تنظیمات نیاز به بررسی دارد";
            case RESPONSE_ERROR -> "پاسخ سرور تأیید نشد";
            case MONITOR_ERROR -> "پایش سیستم شروع نشد";
            case STOPPED -> "سرویس در حال اجرا نیست";
        };
    }
    static String detail(Phase p) {
        return switch(p) {
            case DISABLED -> "هیچ پایش یا درخواست تازه‌ای انجام نمی‌شود. DNS تغییری نمی‌کند.";
            case STARTING -> "لینک ذخیره‌شده خوانده می‌شود و رویدادهای شبکه ثبت می‌شوند.";
            case NO_NETWORK -> "با آماده‌شدن شبکه، سیستم به برنامه خبر می‌دهد؛ چک دوره‌ای نداریم.";
            case VPN_PAUSED -> "برای جلوگیری از ثبت IP خروجی VPN، آپدیت موقتاً متوقف است؛ VPN قطع نمی‌شود.";
            case CAPTIVE -> "ابتدا صفحهٔ ورود یا تأیید شبکهٔ وای‌فای را تکمیل کنید.";
            case BLOCKED -> "اندروید دسترسی این برنامه به شبکه را محدود کرده است؛ تغییر وضعیت از سیستم دریافت می‌شود.";
            case SLEEPING -> "برای حفظ باتری دستگاه بیدار نگه داشته نمی‌شود؛ کارِ لازم پس از خروج از خواب ادامه می‌یابد.";
            case WAITING -> "رویدادهای پیاپی تجمیع می‌شوند. فاصلهٔ درخواست‌ها حداقل ۳۰ ثانیه است.";
            case UPDATING -> "فقط درخواست کوچک ثبت IP ارسال می‌شود؛ ترافیک برنامه‌های دیگر از این اپ عبور نمی‌کند.";
            case CONFIRMED -> "سرور پاسخ موفق داد. این وضعیت، تأیید کارکرد DNS، VPN یا همهٔ سایت‌ها نیست.";
            case RETRY_WAIT -> "تلاش مجدد محدود و با فاصله است. مهلت اعلام‌شدهٔ سرور هم رعایت می‌شود.";
            case RETRY_EXHAUSTED -> "تلاش‌های خودکار این نوبت تمام شد؛ منتظر تغییر شبکه، بازشدن قفل پس از فاصلهٔ کافی یا دکمهٔ ثبت دوباره می‌مانیم.";
            case AUTH_ERROR -> "لینک شخصی و اعتبار اشتراک را بررسی کنید. برای این خطا تلاش دوره‌ای انجام نمی‌شود.";
            case CONFIG_ERROR -> "لینک ذخیره نشده یا رمزگشایی آن ممکن نیست. لینک را دوباره از پنل خود وارد و ذخیره کنید.";
            case RESPONSE_ERROR -> "سرور پاسخ داد، اما پاسخ تأییدشدهٔ ثبت IP دریافت نشد. HTTP 200 به‌تنهایی موفقیت نیست؛ گزارش عیب‌یابی را ذخیره کنید.";
            case MONITOR_ERROR -> "ثبت مشاهده‌گر شبکه یا سرویس مجاز نشد. برنامه را دوباره باز کنید و محدودیت‌های سیستم را بررسی کنید.";
            case STOPPED -> "حالت فعال ذخیره شده، اما اجرای سرویس تأیید نشده است. بازکردن اپ می‌تواند آن را دوباره شروع کند.";
        };
    }
    static String resultDescription(String result) {
        return switch(result) {
            case "SUCCESS" -> "ثبت IP تأیید شد";
            case "IPV4_LITERAL" -> "نشانی IPv4 معتبر دریافت شد";
            case "TOKEN_OK" -> "پاسخ OK دریافت شد";
            case "HTML_UNRECOGNIZED" -> "صفحهٔ HTML؛ نه پاسخ شناخته‌شدهٔ ثبت IP";
            case "JSON_UNRECOGNIZED" -> "پاسخ JSON ناشناخته";
            case "TEXT_UNRECOGNIZED" -> "قالب پاسخ متنی شناخته نشد";
            case "EMPTY" -> "پاسخ خالی";
            case "TOO_LARGE", "BODY_TOO_LARGE" -> "پاسخ بزرگ‌تر از حد مجاز";
            case "HTTP_AUTH", "TOKEN_AUTH", "AUTH" -> "دسترسی از طرف سرور رد شد";
            case "HTTP_RETRY", "TOKEN_RETRY", "SERVER_RETRY" -> "خطای موقت یا محدودیت سرور";
            case "HTTP_UNEXPECTED", "HTTP_STATUS" -> "کد HTTP غیرمنتظره";
            case "DNS" -> "نام سرور در این شبکه پیدا نشد";
            case "TIMEOUT" -> "مهلت دریافت پاسخ تمام شد";
            case "TLS" -> "ارتباط امن TLS برقرار نشد";
            case "NETWORK_IO" -> "خطای انتقال داده";
            case "NO_NETWORK" -> "شبکهٔ قابل استفاده موجود نیست";
            case "VPN_PAUSED" -> "مکث به‌دلیل VPN";
            case "VAULT_ERROR", "URL_INVALID" -> "لینک ذخیره‌شده قابل استفاده نیست";
            case "COOLDOWN" -> "رعایت فاصلهٔ درخواست‌ها";
            case "INTERNAL_ERROR" -> "خطای داخلی؛ گزارش را ذخیره کنید";
            default -> "هنوز نتیجهٔ تازه‌ای ثبت نشده";
        };
    }

}
