package com.cityray.monetnica;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;

/** Главный экран: сообщество, текущая смена, итоги за период, последние смены. */
public class MainActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private int periodMode = 0;
    private Updater.Info update;
    private boolean checkStarted = false;
    private AlertDialog homeSettingsDialog;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        if (b != null) periodMode = b.getInt("period", 0);
        routeWidgetAction();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        routeWidgetAction();
    }

    /** Виджет просит открыть конкретное окно: заправка, расход или оплата. */
    private void routeWidgetAction() {
        Intent i = getIntent();
        if (i == null) return;
        String action = i.getStringExtra(Widgets.EXTRA_ACTION);
        if (action == null) return;
        i.removeExtra(Widgets.EXTRA_ACTION);

        Shift active = store.activeShift();
        if (active == null) {
            startActivity(new Intent(this, ShiftStartActivity.class));
            return;
        }
        startActivity(new Intent(this, ShiftActivity.class)
                .putExtra("shiftId", active.id)
                .putExtra(Widgets.EXTRA_ACTION, action));
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("period", periodMode);
    }

    private void render() {
        View.OnClickListener gear = null;
        if (!orderMode) gear = v -> showHomeSettings();
        box = Ui.screen(this, "Монетница", Ui.TAB_HOME,
                "v" + Updater.currentName(this), gear);
        updateCard();
        header();
        if (orderMode) {
            renderOrderMode();
        } else {
            for (String id : store.settings.mainOrder) drawBlock(id);
        }
        if (!checkStarted) {
            checkStarted = true;
            checkUpdates(false);
        }
    }

    // ---------- перестановка блоков на главной ----------

    private boolean orderMode;
    private final ArrayList<LinearLayout> dragBlocks = new ArrayList<>();

    private String orderTitle(String id) {
        if ("tiles".equals(id)) return "Оплата от пассажира, расходы, заправка";
        if ("qr".equals(id)) return "QR и соцсети";
        if ("shift".equals(id)) return "Смена идёт";
        if ("totals".equals(id)) return "Итоги";
        return id;
    }

    private String orderHint(String id) {
        Settings st = store.settings;
        if ("shift".equals(id) && !st.showMainShift) return "скрыт в настройках";
        if ("totals".equals(id) && !st.showMainTotals) return "скрыт в настройках";
        return "";
    }

    /** Режим перестановки: блоки становятся ручками, тапы по содержимому не работают. */
    private void renderOrderMode() {
        box.addView(Ui.muted(this, "Перетащите блоки за «⠿» вверх или вниз. "
                + "Порядок сохраняется сразу."));
        dragBlocks.clear();

        for (final String id : store.settings.mainOrder) {
            final LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
            row.setBackground(Ui.rounded(Ui.cardBg, Ui.accentColor, Design.R_TILE, this));

            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView handle = Ui.body(this, "⠿");
            handle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 30 : 22);
            handle.setPadding(0, 0, Ui.dp(this, 12), 0);
            head.addView(handle);
            head.addView(Ui.h2(this, orderTitle(id)));
            row.addView(head);

            String hint = orderHint(id);
            if (!hint.isEmpty()) row.addView(Ui.muted(this, hint));

            row.setOnTouchListener(new DragTouch(id, row));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 12);
            box.addView(row, lp);
            dragBlocks.add(row);
        }

        Button done = Ui.button(this, "Готово", v -> {
            orderMode = false;
            render();
        });
        Ui.addButton(box, done);
    }

    /** Номер позиции, куда встанет блок: сколько других блоков выше его середины. */
    private int dragTarget(View v) {
        float center = v.getTop() + v.getTranslationY() + v.getHeight() / 2f;
        int idx = 0;
        for (View b : dragBlocks) {
            if (b == v) continue;
            if (b.getTop() + b.getHeight() / 2f < center) idx++;
        }
        return idx;
    }

    private class DragTouch implements android.view.View.OnTouchListener {
        private final String id;
        private final LinearLayout view;
        private float startRawY;
        private int startIndex;
        private int target;

        DragTouch(String id, LinearLayout view) {
            this.id = id;
            this.view = view;
        }

        @Override
        public boolean onTouch(View v, android.view.MotionEvent e) {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    startRawY = e.getRawY();
                    startIndex = dragBlocks.indexOf(view);
                    target = startIndex;
                    view.setAlpha(0.85f);
                    if (box.getParent() != null) {
                        box.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    view.setTranslationY(e.getRawY() - startRawY);
                    target = dragTarget(view);
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    if (box.getParent() != null) {
                        box.getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    if (target != startIndex && startIndex >= 0) {
                        ArrayList<String> order = store.settings.mainOrder;
                        String moved = order.remove(startIndex);
                        int to = Math.max(0, Math.min(order.size(), target));
                        order.add(to, moved);
                        store.save();
                    }
                    orderMode = true;
                    render();
                    return true;
                default:
                    return true;
            }
        }
    }

    /** Один блок главной по его id — порядок задаётся в настройках. */
    private void drawBlock(String id) {
        if ("tiles".equals(id)) {
            quickDataRow();
        } else if ("qr".equals(id)) {
            actionsRow();
        } else if ("shift".equals(id)) {
            if (store.settings.showMainShift) activeShiftCard();
        } else if ("totals".equals(id)) {
            if (store.settings.showMainTotals) totalsCard();
        }
    }

    // ---------- обновление ----------

    private void updateCard() {
        if (update == null) return;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Доступно обновление " + update.versionName));
        if (!update.notes.isEmpty()) {
            c.addView(Ui.muted(this, update.notes));
        }
        Button b = Ui.button(this, "Обновить", v -> startUpdate());
        Ui.addButton(c, b);
        box.addView(c);
    }

    private void checkUpdates(final boolean showResult) {
        if (!Updater.hasUrl(this)) {
            if (showResult) {
                Ui.info(this, "Обновления не настроены",
                        "Адрес файла обновлений задаёт суперпользователь: «О программе» → 7 нажатий по версии → PIN → «Адрес обновлений».");
            }
            return;
        }
        Updater.check(this, new Updater.Callback() {
            @Override
            public void ok(final Updater.Info info) {
                runOnUiThread(() -> {
                    update = info;
                    if (showResult && info == null) {
                        Ui.info(MainActivity.this, "Обновлений нет",
                                "Установлена последняя версия " + Updater.currentName(MainActivity.this) + ".");
                    }
                    if (info != null) render();
                });
            }

            @Override
            public void fail(final String error) {
                runOnUiThread(() -> {
                    if (showResult) {
                        Ui.info(MainActivity.this, "Не удалось проверить обновления",
                                error.isEmpty() ? "Адрес обновлений не задан." : error);
                    }
                });
            }
        });
    }

    private void startUpdate() {
        if (update == null) return;
        if (Updater.needsInstallPermission(this)) {
            Ui.confirm(this, "Нужно разрешение",
                    "Чтобы установить обновление, разрешите программе установку приложений. "
                            + "Откроются настройки — включите «Разрешить установку из этого источника».",
                    "Открыть настройки", () -> Updater.openInstallPermission(this));
            return;
        }
        final android.app.AlertDialog progress = Ui.dialog(this)
                .setTitle("Обновление " + update.versionName)
                .setMessage("Скачиваем файл…")
                .setCancelable(false)
                .create();
        progress.show();

        final Updater.Info info = update;
        Updater.download(this, info, new Updater.DownloadCallback() {
            @Override
            public void done(final java.io.File apk) {
                runOnUiThread(() -> {
                    progress.dismiss();
                    Ui.confirm(MainActivity.this, "Установить обновление?",
                            "Файл скачан и проверен. Сейчас откроется системный установщик; "
                                    + "данные и настройки сохранятся.",
                            "Установить", () -> Updater.install(MainActivity.this, apk));
                });
            }

            @Override
            public void fail(final String error) {
                runOnUiThread(() -> {
                    progress.dismiss();
                    Ui.info(MainActivity.this, "Не удалось скачать", error);
                });
            }
        });
    }

    // ---------- шапка и сообщество ----------

    /** Шапка сообщества: без ссылок — они собраны в ряд иконок ниже. */
    private void header() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.muted(this, "10kz — Профсоюз Водителей Такси"));
        box.addView(c);
    }

    /** Шестерёнка в шапке: порядок блоков и те же настройки, что в «Настройки → Главная страница». */
    private void showHomeSettings() {
        if (homeSettingsDialog != null && homeSettingsDialog.isShowing()) return;

        final LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));

        Button order = Ui.ghost(this, "Изменить порядок блоков", v -> {
            if (homeSettingsDialog != null) homeSettingsDialog.dismiss();
            orderMode = true;
            render();
        });
        Ui.addButton(content, order);
        content.addView(Ui.divider(this));

        final Settings st = store.settings;
        CheckBox shift = homeCheck("Показывать блок «Смена идёт»", st.showMainShift);
        shift.setOnCheckedChangeListener((b, v) -> { st.showMainShift = v; store.save(); render(); });
        content.addView(shift);

        CheckBox qr = homeCheck("Показывать кнопку QR", st.showMainQr);
        qr.setOnCheckedChangeListener((b, v) -> { st.showMainQr = v; store.save(); render(); });
        content.addView(qr);

        CheckBox social = homeCheck("Показывать соцсети", st.showMainWhatsapp);
        social.setOnCheckedChangeListener((b, v) -> { st.showMainWhatsapp = v; store.save(); render(); });
        content.addView(social);

        CheckBox totals = homeCheck("Показывать блок «Итоги»", st.showMainTotals);
        totals.setOnCheckedChangeListener((b, v) -> { st.showMainTotals = v; store.save(); render(); });
        content.addView(totals);

        CheckBox amounts = homeCheck("Показывать суммы на кнопках прихода и расхода", st.showMainAmounts);
        amounts.setOnCheckedChangeListener((b, v) -> { st.showMainAmounts = v; store.save(); render(); });
        content.addView(amounts);

        content.addView(Ui.divider(this));
        CheckBox full = homeCheck("На весь экран, в скруглённые углы", st.fullscreenEdges);
        full.setOnCheckedChangeListener((b, v) -> {
            st.fullscreenEdges = v;
            store.save();
            if (homeSettingsDialog != null) homeSettingsDialog.dismiss();
            recreate();
        });
        content.addView(full);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);

        homeSettingsDialog = Ui.dialog(this)
                .setTitle("Настройки главной")
                .setView(scroll)
                .setNegativeButton("Готово", null)
                .create();
        homeSettingsDialog.setOnDismissListener(d -> homeSettingsDialog = null);
        homeSettingsDialog.show();
    }

    private CheckBox homeCheck(String text, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setTextColor(Ui.textColor);
        cb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        cb.setChecked(checked);
        return cb;
    }

    private void openLink(Link l) {
        String url = l.url == null ? "" : l.url.trim();
        if (url.isEmpty()) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Опция не реализована")
                    .setMessage(l.title + "\n\nСсылка пока не внедрена в программу.")
                    .setPositiveButton("Понятно", null)
                    .show();
            return;
        }
        try {
            Intent i;
            if (C.L_PHONE.equals(l.kind)) {
                i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + url.replace(" ", "")));
            } else {
                if (!url.startsWith("http")) url = "https://" + url;
                i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            }
            startActivity(i);
        } catch (Exception e) {
            Ui.toast(this, "Не нашёл приложение для ссылки: " + url);
        }
    }

    // ---------- текущая смена ----------

    private void activeShiftCard() {
        Shift active = store.activeShift();
        LinearLayout c = Ui.card(this);

        if (active == null) {
            Shift draft = store.draftShift();
            if (draft != null) {
                c.addView(Ui.h2(this, "Начало смены не закончено"));
                c.addView(Ui.muted(this, "Вы остановились на шаге мастера. Введённое сохранено — "
                        + "продолжите кнопкой «Начать смену»."));
                box.addView(c);
                return;
            }
            c.addView(Ui.h2(this, "Смена не начата"));
            c.addView(Ui.muted(this, "Одометр и наличные на руках — и можно работать."));
            box.addView(c);
            return;
        }

        Calc.Result r = Calc.shift(active, store.settings);
        Settings st = store.settings;
        c.addView(Ui.h2(this, "Смена идёт"));
        c.addView(Ui.row(this, "Дата начала смены", Fmt.dateTime(active.startedAt)));
        c.addView(Ui.row(this, "Наличных на начало", Fmt.money(Calc.cashKzt(active, false, st))));
        c.addView(Ui.row(this, "Одометр на начало", String.valueOf((long) active.odoStart)));
        c.addView(Ui.row(this, "Kaspi начало", Fmt.money(active.kaspiStart)));
        for (Card card : st.enabledCards()) {
            CardAmount ca = active.card(card.id);
            if (ca == null) continue;
            c.addView(Ui.row(this, card.name + " начало", Fmt.money(ca.start)));
        }

        c.addView(Ui.divider(this));
        c.addView(Ui.h2(this, "Оплачено за смену"));
        boolean any = false;
        for (Card card : st.enabledCards()) {
            double v = active.cardIncomeFor(card.id);
            if (v <= 0) continue;
            any = true;
            c.addView(Ui.row(this, card.name, Fmt.money(v)));
        }
        if (!any) c.addView(Ui.muted(this, "По картам пока пусто."));
        c.addView(Ui.row(this, "Оплачено наличными", Fmt.money(r.cashIncomeKzt)));

        box.addView(c);
    }

    /** QR для оплаты и WhatsApp сообщества — по центру главной. Можно скрыть в настройках. */
    /** QR для оплаты — по центру главной. Можно скрыть в настройках. */
    /**
     * Плитки главной: «Оплата от пассажира» появляется при начале смены, «Расходы» и «Заправка»
     * видны всегда — до начала, во время и после завершения смены.
     */
    private void quickDataRow() {
        final Shift active = store.activeShift();
        Settings st = store.settings;
        Calc.Result r = active == null ? null : Calc.shift(active, st);

        // Одной колонкой и одним стилем: смена, оплата, расходы, заправка, журналы.
        shiftTile(active);

        if (active != null) {
            addMainTile("Оплата от пассажира", Fmt.money(r.incomeByRecords),
                    v -> startActivity(new Intent(this, PayActivity.class)));
        }
        addMainTile("Расходы", active == null ? null : Fmt.money(r.expensesOther),
                v -> startActivity(new Intent(this, QuickExpenseActivity.class)));
        double fuel = 0;
        if (active != null) {
            for (FuelEntry f : store.fuelForShift(active.id)) fuel += f.amount;
        }
        addMainTile("Заправка", active == null ? null : Fmt.money(fuel),
                v -> startActivity(new Intent(this, QuickFuelActivity.class)));

        addMainTile("Журнал смен", null,
                v -> startActivity(new Intent(this, ShiftLogActivity.class)));
        addMainTile("Журнал доходов", null,
                v -> startActivity(new Intent(this, IncomeJournalActivity.class)));
        addMainTile("Журнал расходов", null,
                v -> startActivity(new Intent(this, ExpenseJournalActivity.class)));
        addMainTile("Журнал заправок", null,
                v -> startActivity(new Intent(this, FuelActivity.class)));
    }

    /** Плитка главной: один стиль для всех кнопок, во всю ширину, друг под другом. */
    private LinearLayout mainTile(String title) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(Ui.pad(this), Ui.dp(this, 14), Ui.pad(this), Ui.dp(this, 14));
        t.setBackground(Ui.rounded(Ui.cardBg, Ui.strokeColor, Design.R_TILE, this));
        t.setMinimumHeight(Ui.tap(this));
        t.addView(Ui.h2(this, title));
        return t;
    }

    private void addMainTile(String title, String sum, android.view.View.OnClickListener action) {
        LinearLayout t = mainTile(title);
        if (store.settings.showMainAmounts && sum != null && !sum.isEmpty()) {
            t.addView(Ui.muted(this, sum));
        }
        t.setOnClickListener(action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 12);
        box.addView(t, lp);
    }

    /** Кнопка смены на главной: начать → приостановить → «Смена приостановлена». */
    private void shiftTile(final Shift active) {
        if (active == null) {
            addMainTile("Начать смену", null,
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            return;
        }
        if (!active.paused) {
            addMainTile("Приостановить смену", null, v -> pauseShift(active));
            return;
        }
        final LinearLayout t = mainTile("Смена приостановлена");
        Pause p = active.pauses.isEmpty() ? null : active.pauses.get(active.pauses.size() - 1);
        if (p != null) {
            t.addView(Ui.muted(this, "с " + Fmt.dateTime(p.fromAt)));
            t.addView(Ui.muted(this, "одометр: " + Fmt.num1(p.fromOdo)));
        }
        t.setOnClickListener(v -> pausedShiftDialog(active));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 12);
        box.addView(t, lp);
    }

    /** «Приостановить смену»: ввод одометра и пауза. */
    private void pauseShift(final Shift active) {
        final android.widget.EditText odo = Ui.number(this, "одометр, км");
        double known = active.pauses.isEmpty() ? active.odoStart
                : active.pauses.get(active.pauses.size() - 1).fromOdo;
        if (known > 0) odo.setText(Fmt.num1(known));
        Ui.dialog(this).setTitle("Приостановить смену").setView(odo)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Приостановить", (d, w) -> {
                    double v = Fmt.parse(odo.getText().toString());
                    if (v <= 0) {
                        Ui.toast(this, "Введите одометр");
                        return;
                    }
                    if (v < active.odoStart) {
                        Ui.toast(this, "Одометр меньше, чем в начале смены");
                        return;
                    }
                    Pause p = new Pause();
                    p.fromAt = System.currentTimeMillis();
                    p.fromOdo = v;
                    active.pauses.add(p);
                    active.paused = true;
                    active.pauseOdo = v;
                    active.updatedAt = p.fromAt;
                    store.save();
                    Widgets.refresh(this);
                    render();
                }).show();
    }

    /** «Смена приостановлена»: одометр, «Продолжить смену» и «Завершить смену». */
    private void pausedShiftDialog(final Shift active) {
        final android.widget.EditText odo = Ui.number(this, "одометр, км");
        odo.setText(Fmt.num1(active.pauseOdo));
        Ui.dialog(this).setTitle("Смена приостановлена").setView(odo)
                .setNegativeButton("Отмена", null)
                .setNeutralButton("Завершить смену", (d, w) -> {
                    double v = Fmt.parse(odo.getText().toString());
                    if (!resumeShift(active, v)) return;
                    startActivity(new Intent(this, ShiftCloseActivity.class)
                            .putExtra("shiftId", active.id));
                    render();
                })
                .setPositiveButton("Продолжить смену", (d, w) -> {
                    double v = Fmt.parse(odo.getText().toString());
                    if (resumeShift(active, v)) render();
                }).show();
    }

    /** Закрывает текущую паузу на введённом одометре; при ошибке показывает подсказку. */
    private boolean resumeShift(Shift active, double odo) {
        if (odo < active.pauseOdo) {
            Ui.toast(this, "Одометр не может уменьшиться");
            return false;
        }
        if (!active.pauses.isEmpty()) {
            Pause p = active.pauses.get(active.pauses.size() - 1);
            p.toAt = System.currentTimeMillis();
            p.toOdo = odo;
        }
        active.paused = false;
        active.pauseOdo = 0;
        active.updatedAt = System.currentTimeMillis();
        store.save();
        Widgets.refresh(this);
        return true;
    }

    private LinearLayout dataTile(String title, String sum, android.view.View.OnClickListener action) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(Ui.pad(this), Ui.dp(this, 14), Ui.pad(this), Ui.dp(this, 14));
        t.setBackground(Ui.rounded(Ui.cardBg, Ui.strokeColor, Design.R_TILE, this));
        t.setMinimumHeight(Ui.dp(this, Ui.car ? 110 : 84));
        t.addView(Ui.h2(this, title));
        if (store.settings.showMainAmounts && sum != null && !sum.isEmpty()) {
            t.addView(Ui.muted(this, sum));
        }
        t.setOnClickListener(action);
        return t;
    }

    private void askAmount(String title, final AmountDone done) {
        final android.widget.EditText e = Ui.number(this, "сумма, ₸");
        Ui.dialog(this).setTitle(title).setView(e)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Записать", (d, w) -> {
                    double v = Fmt.parse(e.getText().toString());
                    if (v <= 0) return;
                    done.ok(v);
                }).show();
    }

    private interface AmountDone {
        void ok(double v);
    }

    private void openCash() {
        Shift active = store.activeShift();
        if (active == null) {
            startActivity(new Intent(this, ShiftStartActivity.class));
            return;
        }
        Intent i;
        if (store.settings.cashMode == 1) {
            i = new Intent(this, CashChangeActivity.class);
        } else {
            i = new Intent(this, CashActivity.class)
                    .putExtra("shiftId", active.id)
                    .putExtra("mode", "income")
                    .putExtra("part", "all");
        }
        startActivity(i);
    }

    /**
     * Один ряд на главной: QR и иконки сообщества вместе, по центру.
     * Раньше QR стоял отдельной строкой и выглядел оторванным.
     */
    private void actionsRow() {
        boolean showQr = store.settings.showMainQr;
        boolean showSocial = store.settings.showMainWhatsapp;
        if (!showQr && !showSocial) return;

        ArrayList<Link> links = new ArrayList<>();
        if (showSocial) {
            for (Link l : store.settings.links) if (l.visible) links.add(l);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 12));

        if (showQr) {
            android.widget.ImageView qr = new android.widget.ImageView(this);
            qr.setImageResource(R.drawable.ic_qr);
            qr.setColorFilter(Ui.accentColor);
            qr.setContentDescription("QR-код для оплаты");
            int sideQr = Ui.dp(this, Ui.car ? 52 : 42);
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(sideQr, sideQr);
            qlp.rightMargin = Ui.dp(this, 12);
            qr.setOnClickListener(v -> startActivity(new Intent(this, QrActivity.class)));
            row.addView(qr, qlp);
        }

        int side = Ui.dp(this, Ui.car ? 52 : 42);
        for (final Link l : links) {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageResource(iconFor(l.kind));
            iv.setColorFilter(Ui.accentColor);
            iv.setContentDescription(l.title);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(side, side);
            lp.leftMargin = Ui.dp(this, 8);
            lp.rightMargin = Ui.dp(this, 8);
            iv.setLayoutParams(lp);
            iv.setOnClickListener(v -> openLink(l));
            row.addView(iv);
        }

        box.addView(row);
    }

    private int iconFor(String kind) {
        if (C.L_WHATSAPP.equals(kind)) return R.drawable.ic_whatsapp;
        if (C.L_TELEGRAM.equals(kind)) return R.drawable.ic_telegram;
        if (C.L_INSTAGRAM.equals(kind)) return R.drawable.ic_instagram;
        if (C.L_YOUTUBE.equals(kind)) return R.drawable.ic_youtube;
        return R.drawable.ic_link_unknown;
    }

    private void compactShiftCard() {
        Shift active = store.activeShift();
        LinearLayout c = Ui.card(this);
        if (active == null) {
            c.addView(Ui.h2(this, "Смена не начата"));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(c, start);
        } else {
            c.addView(Ui.h2(this, "Смена идёт"));
            Button cont = Ui.button(this, "Продолжить смену", v -> {
                startActivity(new Intent(this, ShiftActivity.class)
                        .putExtra("shiftId", active.id));
            });
            Ui.addButton(c, cont);
        }
        box.addView(c);
    }

    // ---------- итоги за период ----------

    private void totalsCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Итоги"));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"День", "7 дней", "30 дней", "Всё"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(names[i]);
            b.setAllCaps(false);
            b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 14);
            b.setTextColor(idx == periodMode ? Ui.onAccent : Ui.textColor);
            b.setBackground(Ui.rounded(idx == periodMode ? Ui.accentColor : Ui.fieldBg,
                    idx == periodMode ? 0 : Ui.strokeColor, Design.R_CHIP, this));
            b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            b.setMinHeight(Ui.tap(this));
            b.setMinimumHeight(Ui.tap(this));
            b.setOnClickListener(v -> {
                periodMode = idx;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = i < names.length - 1 ? Ui.dp(this, 8) : 0;
            tabs.addView(b, lp);
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 8);
        tlp.bottomMargin = Ui.dp(this, 8);
        c.addView(tabs, tlp);

        Calc.Period p = Calc.period(store.shifts, store.settings, periodStart(periodMode), Long.MAX_VALUE);

        if (p.empty()) {
            c.addView(Ui.muted(this, "Смен за этот период нет."));
        } else {
            c.addView(Ui.row(this, "Смен", String.valueOf(p.shifts)));
            c.addView(Ui.row(this, "Доход", Fmt.money(p.revenue)));
            c.addView(Ui.row(this, "Наличными", Fmt.money(p.cash)));
            c.addView(Ui.row(this, "Kaspi", Fmt.money(p.kaspi)));
            c.addView(Ui.row(this, "Из " + store.settings.aggName, Fmt.money(p.appNet)));
            if (p.aggDeductions > 0) {
                c.addView(Ui.row(this, "Удержания агрегатора", "−" + Fmt.money(p.aggDeductions),
                        Ui.dangerColor));
            }
            c.addView(Ui.row(this, "Расходы", Fmt.money(p.expenses)));
            c.addView(Ui.divider(this));
            c.addView(Ui.row(this, "Прибыль", Fmt.money(p.profit),
                    p.profit >= 0 ? Ui.accentColor : Ui.dangerColor));
            c.addView(Ui.row(this, "Пробег", Fmt.km(p.distance)));
            if (p.distance > 0) {
                c.addView(Ui.row(this, "Доход на километр", Fmt.money1(p.revenue / p.distance)));
            }
        }
        box.addView(c);
    }

    private long periodStart(int mode) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long today = cal.getTimeInMillis();
        if (mode == 0) return today;
        if (mode == 1) return today - 6L * 24 * 3600 * 1000;
        if (mode == 2) return today - 29L * 24 * 3600 * 1000;
        return 0;
    }

}
