package ir.personal.shecan;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Date;
import ir.personal.shecan.core.Endpoint;
import ir.personal.shecan.core.UpdateEngine;

/** Native Persian RTL UI. No periodic refresh, animated spinner, WebView or bundled font. */
public final class MainActivity extends Activity {
    private static final int EXPORT=41;
    private static final int BG=0xff10151d, CARD=0xff1a222e, TEXT=0xffedf4f7,
        MUTED=0xffacb9c9, ACCENT=0xff75e2b1;
    private StateHub hub;
    private TextView statusTitle,statusDetail,history,stats,configured;
    private EditText link;
    private Switch boot,vpn,unlock;
    private Button toggle,update,save,eraseButton;
    private boolean saving;
    private String pendingDiagnostics;
    private final StateHub.Listener listener=this::render;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        // Protect the credential field from screenshots, recents previews and screen sharing.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setDecorFitsSystemWindows(false);
        hub=StateHub.get(this);
        buildUi(); render();
    }
    private int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    private void buildUi() {
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); root.setPadding(dp(20),dp(24),dp(20),dp(24));
        root.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());
            v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));
            return insets;
        });
        setContentView(scroll);
        addText(root,"شکن همراه",30,TEXT,true);
        addText(root,"ابزار شخصی و غیررسمی  ·  "+BuildConfig.VERSION_NAME,13,MUTED,false);
        addText(root,"ثبت IP با رویدادهای سیستم؛ نه چک‌کردن مداوم",15,MUTED,false);
        LinearLayout status=card(root);
        statusTitle=addText(status,"",22,ACCENT,true);
        statusTitle.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        statusDetail=addText(status,"",15,TEXT,false);
        history=addText(status,"",13,MUTED,false);
        stats=addText(status,"",12,MUTED,false);
        toggle=button(status,"فعال‌کردن پایش",true);
        toggle.setOnClickListener(v -> {
            if(hub.toggleOn()) {
                if(!Commands.disable(this)) toast("ذخیرهٔ حالت خاموش ممکن نشد.");
            } else if(!Store.configured(this)) {
                toast("ابتدا لینک شخصی را وارد و ذخیره کنید."); link.requestFocus();
            } else {
                if(!Commands.enable(this)) toast("فعال‌سازی انجام نشد؛ لینک را بررسی کنید.");
            }
            render();
        });
        update=button(status,"ثبت دوبارهٔ IP",false);
        update.setOnClickListener(v -> { if(!Commands.update(this)) toast("ابتدا پایش را فعال کنید."); });
        Button tile=button(root,"افزودن دکمه به تنظیمات سریع",false);
        tile.setOnClickListener(v -> addTile());
        LinearLayout settings=card(root);
        addText(settings,"لینک و تنظیمات",20,TEXT,true);
        configured=addText(settings,"",13,MUTED,false);
        addText(settings,"لینک کامل ثبت IP را از پنل شخصی شکن کپی کنید. لینک ذخیره‌شده دوباره نمایش داده نمی‌شود.",14,MUTED,false);
        link=new EditText(this);
        link.setTextColor(TEXT); link.setHintTextColor(MUTED); link.setTextSize(13);
        link.setHint("https://ddns.shecan.ir/update?password=...");
        link.setTextDirection(View.TEXT_DIRECTION_LTR); link.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        link.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        link.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        link.setTransformationMethod(PasswordTransformationMethod.getInstance());
        link.setSingleLine(true); link.setSaveEnabled(false);
        link.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        link.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        link.setContentDescription("لینک شخصی ثبت IP شکن؛ اطلاعات محرمانه");
        settings.addView(link,new LinearLayout.LayoutParams(-1,dp(56)));
        CheckBox show=new CheckBox(this); show.setText("نمایش همین متن واردشده"); show.setTextColor(MUTED);
        show.setOnCheckedChangeListener((b,checked) -> link.setTransformationMethod(checked?null:PasswordTransformationMethod.getInstance()));
        settings.addView(show);
        boot=option(settings,"ادامهٔ پایش پس از راه‌اندازی مجدد",Store.autoStart(this));
        addText(settings,"فقط اگر پایش قبلاً روشن بوده باشد، پس از اولین بازشدن قفل شروع می‌شود.",12,MUTED,false);
        vpn=option(settings,"مکث آپدیت هنگام فعال‌بودن VPN",Store.pauseVpn(this));
        addText(settings,"پیشنهاد: روشن بماند تا IP خروجی VPN روی حساب ثبت نشود. خود VPN دست‌کاری نمی‌شود.",12,MUTED,false);
        unlock=option(settings,"بازبینی هنگام بازشدن قفل",Store.unlockRefresh(this));
        addText(settings,"فقط اگر از آخرین تلاش دست‌کم ۱۵ دقیقه گذشته باشد؛ بدون تایمرِ ۱۵دقیقه‌ای. کمک به کشف تغییر IP مودم.",12,MUTED,false);
        save=button(settings,"ذخیره و فعال‌سازی",true);
        save.setOnClickListener(v -> saveSettings());
        eraseButton=button(settings,"توقف و حذف لینک ذخیره‌شده",false);
        eraseButton.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("حذف لینک؟")
            .setMessage("پایش متوقف و لینک از این دستگاه حذف می‌شود. حساب شکن یا DNS تغییر نمی‌کند.")
            .setNegativeButton("انصراف",null).setPositiveButton("حذف",(d,w) -> erase()).show());
        LinearLayout about=card(root);
        addText(about,"دقیقاً چه چیزی را روشن می‌کنید؟",19,TEXT,true);
        addText(about,"دکمهٔ این اپ و کاشی بالای گوشی، فقط آپدیت‌کنندهٔ IP حساب شکن را روشن و خاموش می‌کنند. این اپ DNS را تنظیم نمی‌کند، VPN نیست و گارد ویندوز را ندارد.",14,TEXT,false);
        addText(about,"حالت کم‌مصرف: بدون بیدارنگه‌داشتن دائمی دستگاه، تایمر تکرارشونده، پینگ، بررسی عمومی IP، آمارگیری یا تبلیغ. در حالت فعال درخواست‌ها فقط هنگام رویدادهای لازم زمان‌بندی می‌شوند.",13,MUTED,false);
        Button help=button(about,"راهنما و محدودیت‌ها",false); help.setOnClickListener(v -> showHelp());
        Button system=button(about,"تنظیمات سیستمِ این برنامه",false);
        system.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        Button export=button(about,"ذخیرهٔ گزارش عیب‌یابی امن",false); export.setOnClickListener(v -> export());
        addText(root,"وضعیت «ثبت تأیید شد» فقط پاسخ موفق سرور است؛ نه تضمین اتصال همهٔ سرویس‌ها.",12,MUTED,false);
    }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(18),dp(16),dp(18),dp(16));
        GradientDrawable bg=new GradientDrawable(); bg.setColor(CARD); bg.setCornerRadius(dp(22)); box.setBackground(bg);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(18); lp.bottomMargin=dp(6);
        parent.addView(box,lp); return box;
    }
    private TextView addText(LinearLayout parent,String text,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(text); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.START); t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLineSpacing(dp(3),1f); if(bold)t.setTypeface(null,Typeface.BOLD);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(5); lp.bottomMargin=dp(6);
        parent.addView(t,lp); return t;
    }
    private Button button(LinearLayout parent,String text,boolean prominent) {
        Button b=new Button(this); b.setText(text); b.setTextSize(15); b.setAllCaps(false);
        b.setMinHeight(dp(52)); b.setPadding(dp(12),dp(8),dp(12),dp(8));
        b.setTextColor(prominent?BG:TEXT);
        GradientDrawable bg=new GradientDrawable(); bg.setColor(prominent?ACCENT:0xff2a3545); bg.setCornerRadius(dp(14));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(10); parent.addView(b,lp); return b;
    }
    private Switch option(LinearLayout parent,String label,boolean checked) {
        Switch s=new Switch(this); s.setText(label); s.setTextColor(TEXT); s.setTextSize(14); s.setChecked(checked);
        s.setMinHeight(dp(52)); s.setPadding(0,dp(10),0,dp(5)); parent.addView(s,new LinearLayout.LayoutParams(-1,-2)); return s;
    }
    @Override protected void onStart() { super.onStart(); hub.add(listener); render(); }
    @Override protected void onResume() {
        super.onResume();
        NetworkEvents.INSTANCE.install(this);
        if(Store.enabled(this) && Store.configured(this)) NetworkEvents.INSTANCE.enqueue(this,"resume",false);
        hub.refresh(); render();
    }
    @Override protected void onStop() { hub.remove(listener); super.onStop(); }
    private void render() {
        if(statusTitle==null) return;
        boolean enabled=Store.enabled(this);
        UpdateEngine.Phase phase=enabled?hub.phase:UpdateEngine.Phase.DISABLED;
        statusTitle.setText(Messages.title(phase)); statusDetail.setText(Messages.detail(phase));
        int color=phase==UpdateEngine.Phase.CONFIRMED?ACCENT:
            (!enabled?0xffd5dde6:phase==UpdateEngine.Phase.AUTH_ERROR||phase==UpdateEngine.Phase.CONFIG_ERROR?0xffff9a9a:0xffffcd7b);
        statusTitle.setTextColor(color);
        history.setText("آخرین ثبت موفق: "+formatTime(hub.lastSuccessWall)
            +(hub.nextAttemptWall>0?"\nزودترین تلاش بعدی: "+formatTime(hub.nextAttemptWall):""));
        stats.setText("شبکه: "+hub.transport+"\nتلاش‌های ثبت‌شده: "+hub.attempts+"  ·  موفق: "+hub.successes
            +(hub.httpCode>0?"\nآخرین HTTP: "+hub.httpCode:"")
            +"\nنتیجهٔ آخر: "+Messages.resultDescription(Store.prefs(this).getString("worker_result","NOT_INSPECTED")));
        toggle.setText(hub.toggleOn()?"توقف پایش":(enabled?"ادامهٔ پایش":"فعال‌کردن پایش")); toggle.setEnabled(!saving);
        update.setEnabled(enabled&&!saving&&phase!=UpdateEngine.Phase.UPDATING);
        configured.setText(Store.configured(this)?"لینک رمزنگاری‌شده موجود است. برای حفظ آن، کادر را خالی بگذارید.":"هنوز لینکی ذخیره نشده است.");
        save.setEnabled(!saving); save.setText(saving?"در حال ذخیره…":"ذخیره و فعال‌سازی");
        eraseButton.setEnabled(!saving); link.setEnabled(!saving);
        boot.setEnabled(!saving); vpn.setEnabled(!saving); unlock.setEnabled(!saving);
    }
    private String formatTime(long ms) {
        if(ms<=0)return "هنوز ثبت نشده";
        if(ms==Long.MAX_VALUE)return "مهلت بسیار طولانی اعلام‌شدهٔ سرور";
        return DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(ms));
    }
    private void saveSettings() {
        if(saving) return;
        final long controlRevision=Commands.revision();
        String raw=link.getText().toString().trim();
        if(raw.isEmpty()&&!Store.configured(this)) { toast("لینک شخصی را وارد کنید."); return; }
        if(!raw.isEmpty()) {
            try { raw=Endpoint.normalize(raw); }
            catch(IllegalArgumentException ignored) { toast("فقط لینک کامل ddns.shecan.ir/update با یک password پذیرفته می‌شود."); return; }
        }
        final String normalized=raw;
        final boolean b=boot.isChecked(),v=vpn.isChecked(),u=unlock.isChecked();
        saving=true; render();
        android.content.Context app=getApplicationContext();
        Tasks.IO.execute(() -> {
            boolean ok;
            try {
                if(!normalized.isEmpty()) Vault.save(app,normalized);
                ok=Store.options(app,b,v,u);
            } catch(Exception ignored) { ok=false; }
            final boolean saved=ok;
            runOnUiThread(() -> {
                saving=false;
                if(saved) {
                    // A later explicit stop (for example from the tile) wins over an earlier save.
                    boolean shouldEnable=Commands.revision()==controlRevision || Store.enabled(app);
                    boolean started=shouldEnable && Commands.reload(app);
                    if(!isDestroyed()) {
                        link.setText(""); toast(started?"ذخیره شد؛ شروع پایش درخواست شد.":
                            (shouldEnable?"ذخیره شد؛ برای شروع دوبارهٔ کار برنامه را باز کنید.":"ذخیره شد؛ پایش طبق آخرین فرمان شما خاموش ماند."));
                                }
                } else if(!isDestroyed()) toast("ذخیرهٔ امن تنظیمات ممکن نشد؛ دوباره امتحان کنید.");
                if(!isDestroyed()) render();
            });
        });
    }
    private void erase() {
        if(saving) return;
        if(!Commands.disable(this)) { toast("توقف و ذخیرهٔ حالت ممکن نشد؛ لینک حذف نشد."); return; }
        android.content.Context app=getApplicationContext(); saving=true; render();
        Tasks.IO.execute(() -> {
            boolean ok; try { Vault.clear(app); ok=true; } catch(Exception ignored) { ok=false; }
            final boolean cleared=ok;
            runOnUiThread(() -> {
                saving=false;
                if(cleared) { Commands.disable(app); hub.lastSuccessWall=0; hub.refresh(); }
                if(!isDestroyed()) { link.setText(""); render(); toast(cleared?"لینک حذف شد.":"حذف کامل نشد؛ دوباره امتحان کنید."); }
            });
        });
    }
    private void addTile() {
        try {
            getSystemService(StatusBarManager.class).requestAddTileService(new ComponentName(this,ShecanTileService.class),
                getString(R.string.tile_label),Icon.createWithResource(this,R.drawable.ic_tile),getMainExecutor(),result -> {
                    if(result==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                        || result==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) toast("کاشی آپدیت شکن در تنظیمات سریع موجود است.");
                    else toast("از بخش ویرایش تنظیمات سریع، کاشی «آپدیت شکن» را اضافه کنید.");
                });
        } catch(RuntimeException ignored) { toast("از بخش ویرایش تنظیمات سریع، کاشی «آپدیت شکن» را اضافه کنید."); }
    }
    private void showHelp() {
        new AlertDialog.Builder(this).setTitle("راهنمای شکن همراه")
            .setMessage("۱. لینک ثبت IP را از پنل شخصی شکن وارد کنید و «ذخیره و فعال‌سازی» را بزنید. لینک یک راز است؛ آن را برای دیگران نفرستید.\n\n"
            +"۲. دکمهٔ افزودن کاشی را بزنید. هر بار لمس کاشی، پایش را روشن یا خاموش می‌کند. عنوان فرعی وضعیت واقعی ثبت را نشان می‌دهد؛ رنگ کاشی را اندروید تعیین می‌کند.\n\n"
            +"۳. DNS شکن باید جداگانه طبق راهنمای رسمی تنظیم شده باشد. این اپ نه DNS را تغییر می‌دهد، نه VPN می‌سازد و نه برنامه‌های دیگر را مسدود می‌کند.\n\n"
            +"۴. هنگام VPN، آپدیت به‌طور پیش‌فرض مکث می‌کند تا IP اشتباه ثبت نشود. خاموش‌کردن این گزینه یعنی درخواست از مسیر پیش‌فرض همین برنامه ارسال شود؛ مسیر VPN دور زده نمی‌شود.\n\n"
            +"۵. در شبکهٔ ثابت تایمرِ بررسی اینترنت نداریم. تغییر IP عمومی مودم بدون تغییر شبکهٔ محلی ممکن است رویدادی به گوشی ندهد؛ بازشدن قفل پس از ۱۵ دقیقه یا دکمهٔ ثبت دوباره کمک می‌کند، ولی تشخیص فوری تضمین نیست.\n\n"
            +"۶. پایش با NetworkCallback و کارهای یک‌بارهٔ WorkManager انجام می‌شود؛ سرویس دائمی و اعلان دائمی ندارد. در خواب عمیق، محدودیت باتری یا Force stop، اجرای فوری تضمین نمی‌شود. اپ معافیت باتری یا آلارم دقیق درخواست نمی‌کند؛ WorkManager ممکن است فقط هنگام اجرای کار قفل بیداری کوتاه‌مدت بگیرد.\n\n"
            +"۷. استفادهٔ هم‌زمان از لینک مشترک روی موبایل و کامپیوتر ممکن است ثبت IP یک دستگاه را جایگزین دیگری کند؛ محدودیت طرح شکن خود را بررسی کنید.\n\n"
            +"این نسخه در محیط تولید روی Pixel 7 آزمایش نشده؛ مصرف واقعی باتری نیاز به اندازه‌گیری روی گوشی دارد.")
            .setPositiveButton("متوجه شدم",null).show();
    }
    private void export() {
        pendingDiagnostics=Diagnostics.create(this);
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json").putExtra(Intent.EXTRA_TITLE,"ShecanAndroid-diagnostics-"+System.currentTimeMillis()+".json");
        try { startActivityForResult(i,EXPORT); } catch(RuntimeException ignored) { toast("انتخاب‌گر فایل در دسترس نیست."); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=EXPORT||result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        final String body=pendingDiagnostics==null?Diagnostics.create(this):pendingDiagnostics; pendingDiagnostics=null;
        android.content.Context app=getApplicationContext();
        Tasks.IO.execute(() -> {
            boolean ok;
            try(OutputStream out=app.getContentResolver().openOutputStream(uri,"wt")) {
                if(out==null) throw new java.io.IOException("No output stream");
                out.write(body.getBytes(StandardCharsets.UTF_8)); ok=true;
            } catch(Exception ignored) { ok=false; }
            final boolean written=ok;
            runOnUiThread(() -> { if(!isDestroyed()) toast(written?"گزارش ذخیره شد؛ لینک، توکن و IP داخل آن نیست.":"ذخیرهٔ گزارش ممکن نشد."); });
        });
    }
    private void toast(String text) { Toast.makeText(this,text,Toast.LENGTH_LONG).show(); }
}
