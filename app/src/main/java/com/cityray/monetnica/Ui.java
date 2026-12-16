package com.cityray.monetnica;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Внешний вид: темы, масштаб, два режима (телефон и автомобиль), верхняя панель и нижнее меню.
 * Размеры — по docs/agent/MOBILE-DESIGN.md: телефон 48 dp / 16 sp, ГУ 76 dp / 24 sp.
 */
final class Ui {

    static final int TAB_HOME = 0;
    static final int TAB_SHIFT = 1;
    static final int TAB_STATS = 2;
    static final int TAB_FUEL = 3;
    static final int TAB_SETTINGS = 4;

    static int bg, cardBg, textColor, mutedColor, accentColor, onAccent, dangerColor, strokeColor, fieldBg;
    static boolean dark;
    static boolean car;
    static float scale = 1f;

    private Ui() {
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v * scale,
                c.getResources().getDisplayMetrics()));
    }

    /** Размер текста: телефонный или автомобильный, с учётом пользовательского масштаба. */
    static float text(float phone, float auto) {
        return (car ? auto : phone) * scale;
    }

    /** Отступы экрана и карточки: 16 dp телефон, 24 dp ГУ. */
    static int pad(Context c) {
        return dp(c, car ? 24 : 16);
    }

    static int tap(Context c) {
        return dp(c, car ? 76 : 48);
    }

    // ---------- тема ----------

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE);
    }

    static String themeName(Context c) {
        return prefs(c).getString("theme", "system");
    }

    static void setTheme(Context c, String name) {
        prefs(c).edit().putString("theme", name).apply();
    }

    static void applyTheme(Activity a) {
        Settings st = Store.get(a).settings;
        scale = st.uiScale <= 0 ? 1f : st.uiScale;

        // Масштаб из настроек действует и на диалоги: у них свои размеры шрифта,
        // которые иначе не подчиняются ползунку.
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        dm.scaledDensity = dm.density * scale;

        applyCutout(a, st.fullscreenEdges);

        UiModeManager um = (UiModeManager) a.getSystemService(Context.UI_MODE_SERVICE);
        car = um != null && um.getCurrentModeType() == Configuration.UI_MODE_TYPE_CAR;
        if (!car) car = a.getPackageManager().hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE);

        // Ориентацию меняем только если экран это умеет: на автомобильном дисплее
        // она фиксированная, и жёсткий запрос даёт полосы и мигание (правило DO-1).
        boolean canPortrait = a.getPackageManager().hasSystemFeature(
                PackageManager.FEATURE_SCREEN_PORTRAIT);
        boolean canLandscape = a.getPackageManager().hasSystemFeature(
                PackageManager.FEATURE_SCREEN_LANDSCAPE);

        if ("portrait".equals(st.orientation) && (canPortrait || !canLandscape)) {
            a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else if ("landscape".equals(st.orientation) && (canLandscape || !canPortrait)) {
            a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        } else if ("portrait".equals(st.orientation) || "landscape".equals(st.orientation)) {
            // Экран это не умеет — оставляем как есть, без принудительного поворота.
            a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        } else {
            a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }

        String t = themeName(a);
        int mode = a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        dark = "dark".equals(t) || ("system".equals(t) && mode == Configuration.UI_MODE_NIGHT_YES);

        if (dark) {
            bg = Color.parseColor("#FF121212");
            cardBg = Color.parseColor("#FF1D1D1D");
            textColor = Color.parseColor("#FFF2F2F2");
            mutedColor = Color.parseColor("#FFA0A0A0");
            accentColor = Color.parseColor("#FF25C08A");
            onAccent = Color.parseColor("#FF08281C");
            dangerColor = Color.parseColor("#FFEF5350");
            strokeColor = Color.parseColor("#FF4A4A4A");
            fieldBg = Color.parseColor("#FF242424");
        } else {
            bg = Color.parseColor("#FFF5F5F3");
            cardBg = Color.parseColor("#FFFFFFFF");
            textColor = Color.parseColor("#FF161616");
            mutedColor = Color.parseColor("#FF6B6B6B");
            accentColor = Color.parseColor("#FF0E7C4A");
            onAccent = Color.parseColor("#FFFFFFFF");
            dangerColor = Color.parseColor("#FFC62828");
            strokeColor = Color.parseColor("#FFE2E2DE");
            fieldBg = Color.parseColor("#FFFBFBFA");
        }

        // Цветовая схема: фон и текст общие, акцент меняется.
        if (st.colorScheme == 1) {
            accentColor = Color.parseColor(dark ? "#FF64B5F6" : "#FF1565C0");
            onAccent = Color.parseColor(dark ? "#FF06131F" : "#FFFFFFFF");
        } else if (st.colorScheme == 2) {
            accentColor = Color.parseColor(dark ? "#FFCE93D8" : "#FF6A1B9A");
            onAccent = Color.parseColor(dark ? "#FF1A0A20" : "#FFFFFFFF");
        } else if (st.colorScheme == 3) {
            accentColor = Color.parseColor(dark ? "#FFFFB74D" : "#FFC75B00");
            onAccent = Color.parseColor(dark ? "#FF201505" : "#FFFFFFFF");
        }

        // Акцент темы — чтобы радиокнопки, флажки и кнопки диалогов тоже меняли цвет.
        int accentStyle;
        if (st.colorScheme == 1) accentStyle = dark ? R.style.AccentBlueDark : R.style.AccentBlue;
        else if (st.colorScheme == 2) accentStyle = dark ? R.style.AccentPurpleDark : R.style.AccentPurple;
        else if (st.colorScheme == 3) accentStyle = dark ? R.style.AccentOrangeDark : R.style.AccentOrange;
        else accentStyle = dark ? R.style.AccentGreenDark : R.style.AccentGreen;
        a.getTheme().applyStyle(accentStyle, true);

        Window w = a.getWindow();
        w.setStatusBarColor(bg);
        w.setNavigationBarColor(bg);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (dark) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    // ---------- каркас экрана ----------

    static LinearLayout screen(Activity a) {
        return screen(a, null, -1);
    }

    static LinearLayout screen(Activity a, String title, int tab) {
        return screen(a, title, tab, null);
    }

    /** Добавляет место под клавиатуру: на ГУ она перекрывает низ экрана. */
    static void imePadding(final android.view.View content) {
        final int base = content.getPaddingBottom();
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            int ime = 0;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                ime = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
            } else {
                ime = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), base + ime);
            return insets;
        });
        content.requestApplyInsets();
    }

    static LinearLayout screen(Activity a, String title, int tab, String right) {
        return screen(a, title, tab, right, null);
    }

    /** screen + необязательная кнопка-шестерёнка перед кнопкой справки. */
    static LinearLayout screen(Activity a, String title, int tab, String right,
                               View.OnClickListener homeSettings) {
        return screen(a, title, tab, right, homeSettings, null);
    }

    /** screen + своя кнопка в правом верхнем углу шапки (например, переключатель валюты). */
    static LinearLayout screenWithRight(Activity a, String title, int tab, View rightView) {
        return screen(a, title, tab, null, null, rightView);
    }

    /** Полный вариант: текст справа, шестерёнка и своя кнопка в шапке. */
    static LinearLayout screen(Activity a, String title, int tab, String right,
                               View.OnClickListener homeSettings, View rightView) {
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);

        if (title != null) root.addView(topBar(a, title, tab < 0, right, homeSettings, rightView));

        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(true);
        final LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        // На широком экране ГУ колонка не растягивается на всю ширину: текст читается легче.
        int side = pad(a);
        float wdp = a.getResources().getDisplayMetrics().widthPixels
                / a.getResources().getDisplayMetrics().density;
        int maxContent = 1040;
        if (wdp > maxContent + 2 * side) side = Math.round((wdp - maxContent) / 2f);
        box.setPadding(side, pad(a), side, pad(a));
        sv.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Нижняя панель есть на каждом экране: с любой страницы можно вернуться на главную.
        root.addView(bottomBar(a, tab));

        fitSystemBars(a, root);
        a.setContentView(root);
        return box;
    }

    private static View topBar(Activity a, String title, boolean back, String right,
                               View.OnClickListener homeSettings, View rightView) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(cardBg);
        bar.setPadding(dp(a, 8), dp(a, 8), dp(a, 8), dp(a, 8));
        bar.setMinimumHeight(dp(a, car ? 76 : 56));

        if (back) {
            TextView b = new TextView(a);
            b.setText("←");
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(26, 32));
            b.setTextColor(textColor);
            b.setGravity(Gravity.CENTER);
            b.setContentDescription("Назад");
            b.setLayoutParams(new LinearLayout.LayoutParams(tap(a), dp(a, car ? 76 : 48)));
            b.setOnClickListener(v -> a.finish());
            bar.addView(b);
        }

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(20, 32));
        t.setTextColor(textColor);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(a, 8);
        bar.addView(t, tlp);

        // Шестерёнка настроек главной — только там, где её передал экран.
        if (homeSettings != null) {
            ImageView gear = new ImageView(a);
            gear.setImageResource(R.drawable.ic_tab_settings);
            gear.setColorFilter(onAccent);
            gear.setContentDescription("Настройки главной");
            gear.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            gear.setPadding(dp(a, 8), dp(a, 8), dp(a, 8), dp(a, 8));
            gear.setBackground(rounded(accentColor, 0, 40, a));
            gear.setOnClickListener(homeSettings);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    dp(a, car ? 44 : 32), dp(a, car ? 44 : 32));
            glp.rightMargin = dp(a, 8);
            bar.addView(gear, glp);
        }

        // Кнопка «i» — инструкция, одинаковая на всех вкладках.
        if (!back) {
            TextView info = new TextView(a);
            info.setText("i");
            info.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(15, 22));
            info.setTextColor(onAccent);
            info.setGravity(Gravity.CENTER);
            info.setTypeface(info.getTypeface(), android.graphics.Typeface.BOLD);
            info.setBackground(rounded(accentColor, 0, 40, a));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    dp(a, car ? 44 : 32), dp(a, car ? 44 : 32));
            ilp.rightMargin = dp(a, 8);
            info.setOnClickListener(v -> a.startActivity(
                    new android.content.Intent(a, HelpActivity.class)));
            bar.addView(info, ilp);
        }

        if (rightView != null) {
            bar.addView(rightView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        if (right != null) {
            TextView r = new TextView(a);
            r.setText(right);
            r.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(13, 20));
            r.setTextColor(mutedColor);
            r.setPadding(dp(a, 8), 0, dp(a, 4), 0);
            bar.addView(r);
        }

        View line = new View(a);
        line.setBackgroundColor(strokeColor);
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1)));
        return wrap;
    }

    private static View bottomBar(Activity a, int active) {
        boolean labels = Store.get(a).settings.showTabLabels;
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(cardBg);

        String[] names = {"Главная", "Смена", "Статистика", "Журналы", "Настройки"};
        int[] icons = {R.drawable.ic_tab_home, R.drawable.ic_tab_shift,
                R.drawable.ic_tab_stats, R.drawable.ic_tab_journals,
                R.drawable.ic_tab_settings};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            LinearLayout col = new LinearLayout(a);
            col.setOrientation(LinearLayout.VERTICAL);
            // Без подписей иконка по центру панели; с подписями — сверху, подпись снизу.
            col.setGravity(labels ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER);
            col.setMinimumHeight(tap(a));
            col.setContentDescription(names[i]);

            android.widget.ImageView icon = new android.widget.ImageView(a);
            icon.setImageResource(icons[i]);
            icon.setColorFilter(idx == active ? accentColor : mutedColor);
            int iconDp = car ? 44 : 30;
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, iconDp), dp(a, iconDp));
            ilp.topMargin = dp(a, 8);
            ilp.gravity = Gravity.CENTER_HORIZONTAL;
            col.addView(icon, ilp);

            if (labels) {
                TextView label = new TextView(a);
                label.setText(names[i]);
                label.setGravity(Gravity.CENTER);
                // SP-размер: масштаб уже применён через scaledDensity в applyTheme.
                // Не умножаем ещё раз, иначе подписи растут быстрее иконок.
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, car ? 18 : 11);
                label.setTextColor(idx == active ? accentColor : mutedColor);
                // На ГУ нижняя системная полоска перекрывает край панели:
                // оставляем запас, чтобы подписи не упирались в неё.
                label.setPadding(0, dp(a, 2), 0, dp(a, car ? 24 : 4));
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                llp.gravity = Gravity.CENTER_HORIZONTAL;
                col.addView(label, llp);
            } else {
                View gap = new View(a);
                col.addView(gap, new LinearLayout.LayoutParams(1, dp(a, 8)));
            }

            if (idx == active) {
                GradientDrawable d = new GradientDrawable();
                d.setColor(Color.TRANSPARENT);
                d.setStroke(dp(a, 2), accentColor);
                col.setBackground(d);
            }
            col.setOnClickListener(v -> openTab(a, idx));
            bar.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        View line = new View(a);
        line.setBackgroundColor(strokeColor);
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1)));
        wrap.addView(bar);
        return wrap;
    }

    private static void openTab(Activity a, int tab) {
        if (tab == TAB_HOME) {
            if (a instanceof MainActivity) return;
            start(a, new Intent(a, MainActivity.class));
            return;
        }
        if (tab == TAB_STATS) {
            if (a instanceof StatisticsActivity) return;
            start(a, new Intent(a, StatisticsActivity.class));
            return;
        }
        if (tab == TAB_FUEL) {
            if (a instanceof JournalsActivity) return;
            start(a, new Intent(a, JournalsActivity.class));
            return;
        }
        if (tab == TAB_SETTINGS) {
            if (a instanceof SettingsActivity) return;
            start(a, new Intent(a, SettingsActivity.class));
            return;
        }
        Shift active = Store.get(a).activeShift();
        if (active == null) {
            if (a instanceof ShiftStartActivity || a instanceof ShiftActivity) return;
            start(a, new Intent(a, ShiftStartActivity.class));
            return;
        }
        Intent i = new Intent(a, ShiftActivity.class);
        i.putExtra("shiftId", active.id);
        if (a instanceof ShiftActivity) {
            Shift cur = a.getIntent() == null ? null
                    : Store.get(a).findShift(a.getIntent().getStringExtra("shiftId"));
            if (active != null && cur != null && cur.id.equals(active.id)) return;
        }
        start(a, i);
    }

    private static void start(Activity a, Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        a.startActivity(i);
        if (!(a instanceof MainActivity)) a.finish();
    }

    /**
     * Android 15 при targetSdk 35 рисует окно под строкой состояния и клавиатурой.
     * Без этих отступов заголовок уезжает под часы.
     */
    private static void fitSystemBars(final Activity a, final LinearLayout root) {
        if (Build.VERSION.SDK_INT < 30) return;
        a.getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars()
                            | android.view.WindowInsets.Type.displayCutout());
            android.graphics.Insets ime = insets.getInsets(android.view.WindowInsets.Type.ime());
            root.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });
    }

    /**
     * Вырез и скруглённые углы. false — окно целиком внутри прямоугольника (NEVER):
     * ничего не обрежется, но по краям останутся поля. true — окно на весь экран (ALWAYS):
     * от системных панелей и выреза отступает уже содержимое, см. fitSystemBars.
     */
    private static void applyCutout(Activity a, boolean full) {
        try {
            android.view.WindowManager.LayoutParams lp = a.getWindow().getAttributes();
            if (Build.VERSION.SDK_INT >= 30) {
                lp.layoutInDisplayCutoutMode = full
                        ? android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        : android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
            } else if (Build.VERSION.SDK_INT >= 28) {
                lp.layoutInDisplayCutoutMode =
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
            }
            a.getWindow().setAttributes(lp);
        } catch (Exception e) {
            Diag.info(a, "вырез: не удалось применить режим");
        }
    }

    // ---------- контейнеры ----------

    static GradientDrawable rounded(int fill, int stroke, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) d.setStroke(dp(c, 1), stroke);
        return d;
    }

    static LinearLayout card(Activity a) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(pad(a), dp(a, Design.S4), pad(a), dp(a, Design.S4));
        c.setBackground(rounded(cardBg, 0, Design.R_CARD, a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(a, Design.S3);
        c.setLayoutParams(lp);
        return c;
    }

    static void add(LinearLayout parent, View child) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(parent.getContext(), 8);
        parent.addView(child, lp);
    }

    // ---------- текст ----------

    private static TextView tv(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setLineSpacing(dp(c, 2), 1f);
        return t;
    }

    static TextView title(Context c, String s) {
        TextView t = tv(c, s, text(24, 40), textColor, true);
        heading(t);
        return t;
    }

    static TextView h2(Context c, String s) {
        TextView t = tv(c, s, text(Design.T_CARD_TITLE, Design.T_CARD_TITLE_CAR), textColor, true);
        heading(t);
        return t;
    }

    /** Заголовок для TalkBack: пользователь может переходить между разделами. */
    private static void heading(TextView t) {
        if (android.os.Build.VERSION.SDK_INT < 28) return;
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setHeading(true);
            }
        });
    }

    static TextView body(Context c, String s) {
        return tv(c, s, text(Design.T_BODY, Design.T_BODY_CAR), textColor, false);
    }

    static TextView muted(Context c, String s) {
        return tv(c, s, text(Design.T_MUTED, Design.T_MUTED_CAR), mutedColor, false);
    }

    static TextView big(Context c, String s) {
        return tv(c, s, text(Design.T_BIG, Design.T_BIG_CAR), textColor, true);
    }

    static TextView bigAccent(Context c, String s) {
        return tv(c, s, text(Design.T_BIG, Design.T_BIG_CAR), accentColor, true);
    }

    static TextView bigDanger(Context c, String s) {
        return tv(c, s, text(Design.T_BIG, Design.T_BIG_CAR), dangerColor, true);
    }

    static LinearLayout row(Activity a, String label, String value) {
        return row(a, label, value, textColor);
    }

    static LinearLayout row(Activity a, String label, String value, int valueColor) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        TextView l = tv(a, label, text(16, 24), mutedColor, false);
        TextView v = tv(a, value, text(16, 24), valueColor, true);
        v.setGravity(Gravity.END);
        r.addView(l, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        r.setPadding(0, dp(a, 5), 0, dp(a, 5));
        return r;
    }

    static View divider(Activity a) {
        View v = new View(a);
        v.setBackgroundColor(strokeColor);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1));
        lp.topMargin = dp(a, 8);
        lp.bottomMargin = dp(a, 8);
        v.setLayoutParams(lp);
        return v;
    }

    // ---------- кнопки ----------

    static Button button(Activity a, String text, View.OnClickListener l) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(Design.T_BUTTON, Design.T_BUTTON_CAR));
        b.setTextColor(onAccent);
        b.setBackground(rounded(accentColor, 0, Design.R_BUTTON, a));
        b.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 12));
        b.setMinHeight(tap(a));
        b.setOnClickListener(l);
        return b;
    }

    static Button ghost(Activity a, String text, View.OnClickListener l) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(Design.T_BUTTON, Design.T_BUTTON_CAR));
        b.setTextColor(textColor);
        b.setBackground(rounded(fieldBg, strokeColor, Design.R_BUTTON, a));
        b.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 12));
        b.setMinHeight(tap(a));
        b.setOnClickListener(l);
        return b;
    }

    static Button danger(Activity a, String text, View.OnClickListener l) {
        Button b = ghost(a, text, l);
        b.setTextColor(dangerColor);
        return b;
    }

    /** Небольшая ссылка-действие. Цель нажатия не меньше 48 dp (ГУ — 76 dp). */
    static Button link(Activity a, String text, View.OnClickListener l) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(15, 24));
        b.setTextColor(accentColor);
        b.setBackground(null);
        b.setPadding(dp(a, 8), 0, dp(a, 8), 0);
        b.setMinHeight(tap(a));
        b.setMinimumHeight(tap(a));
        b.setMinWidth(tap(a));
        b.setOnClickListener(l);
        return b;
    }

    /** Компактная кнопка строки списка: контурная, цель касания как у всех, справа в строке. */
    static Button small(Activity a, String text, View.OnClickListener l) {
        Button b = ghost(a, text, l);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(14, 24));
        b.setPadding(dp(a, 14), 0, dp(a, 14), 0);
        b.setMinWidth(dp(a, 72));
        return b;
    }

    static void addButton(LinearLayout box, Button b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(box.getContext(), 6);
        lp.bottomMargin = dp(box.getContext(), 6);
        box.addView(b, lp);
    }

    static LinearLayout buttonRow(Activity a, Button left, Button right) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(a, 8);
        r.addView(left, lp);
        r.addView(right, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.topMargin = dp(a, 8);
        rl.bottomMargin = dp(a, 8);
        r.setLayoutParams(rl);
        return r;
    }

    // ---------- поля ввода ----------

    static EditText field(Activity a, String hint, int inputType) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setHintTextColor(mutedColor);
        e.setTextColor(textColor);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, text(18, 24));
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setBackground(rounded(fieldBg, strokeColor, 12, a));
        e.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
        e.setMinHeight(dp(a, car ? 76 : 52));
        return e;
    }

    static EditText number(Activity a, String hint) {
        return field(a, hint, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }

    static EditText text(Activity a, String hint) {
        return field(a, hint, InputType.TYPE_CLASS_TEXT);
    }

    // ---------- диалоги ----------

    static AlertDialog.Builder dialog(Activity a) {
        int theme = dark
                ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
        return new AlertDialog.Builder(a, theme);
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    static void info(Activity a, String title, String message) {
        dialog(a)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Понятно", null)
                .show();
    }

    static void confirm(Activity a, String title, String message, String ok,
                        final Runnable action) {
        dialog(a)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton("Отмена", null)
                .setPositiveButton(ok, (d, w) -> action.run())
                .show();
    }
}
