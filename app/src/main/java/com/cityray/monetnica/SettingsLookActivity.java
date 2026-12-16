package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;

/** Оформление: тема, масштаб, ориентация, меню, цветовые схемы, что показывать. */
public class SettingsLookActivity extends Activity {

    private Store store;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        String section = getIntent().getStringExtra("section");
        if ("main".equals(section)) {
            box = Ui.screen(this, "Главная страница", -1);
            mainCard();
            return;
        }
        box = Ui.screen(this, "Оформление", -1);
        themeCard();
        scaleCard();
        orientationCard();
        menuCard();
        colorsCard();
        displayCard();
    }

    private void mainCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Блок «Смена идёт»"));
        c.addView(Ui.muted(this, "Это суммы и остатки смены. Если экран видят пассажиры, "
                + "блок можно скрыть: останется только кнопка «Продолжить смену»."));
        final CheckBox show = new CheckBox(this);
        show.setText("Показывать блок «Смена идёт»");
        show.setTextColor(Ui.textColor);
        show.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        show.setChecked(store.settings.showMainShift);
        show.setOnCheckedChangeListener((b, v) -> {
            store.settings.showMainShift = v;
            store.save();
        });
        c.addView(show);
        box.addView(c);

        LinearLayout qr = Ui.card(this);
        qr.addView(Ui.h2(this, "Кнопки на главной"));
        qr.addView(Ui.muted(this, "Скройте то, чем не пользуетесь: главная станет короче."));

        final CheckBox showQr = new CheckBox(this);
        showQr.setText("Показывать кнопку QR");
        showQr.setTextColor(Ui.textColor);
        showQr.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        showQr.setChecked(store.settings.showMainQr);
        showQr.setOnCheckedChangeListener((b, v) -> {
            store.settings.showMainQr = v;
            store.save();
        });
        qr.addView(showQr);

        final CheckBox showWa = new CheckBox(this);
        showWa.setText("Показывать соцсети");
        showWa.setTextColor(Ui.textColor);
        showWa.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        showWa.setChecked(store.settings.showMainWhatsapp);
        showWa.setOnCheckedChangeListener((b, v) -> {
            store.settings.showMainWhatsapp = v;
            store.save();
        });
        qr.addView(showWa);

        final CheckBox showTotals = new CheckBox(this);
        showTotals.setText("Показывать блок «Итоги»");
        showTotals.setTextColor(Ui.textColor);
        showTotals.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        showTotals.setChecked(store.settings.showMainTotals);
        showTotals.setOnCheckedChangeListener((b, v) -> {
            store.settings.showMainTotals = v;
            store.save();
        });
        qr.addView(showTotals);

        final CheckBox showAmounts = new CheckBox(this);
        showAmounts.setText("Показывать суммы на кнопках прихода и расхода");
        showAmounts.setTextColor(Ui.textColor);
        showAmounts.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        showAmounts.setChecked(store.settings.showMainAmounts);
        showAmounts.setOnCheckedChangeListener((b, v) -> {
            store.settings.showMainAmounts = v;
            store.save();
        });
        qr.addView(showAmounts);

        Button order = Ui.ghost(this, "Порядок блоков",
                v -> startActivity(new android.content.Intent(this, MainOrderActivity.class)));
        Ui.addButton(qr, order);
        box.addView(qr);

        LinearLayout screenCard = Ui.card(this);
        screenCard.addView(Ui.h2(this, "Экран"));
        screenCard.addView(Ui.muted(this, "На головных устройствах углы часто скруглены, "
                + "а сверху бывает вырез под камеру. «С полями» — окно целиком внутри "
                + "прямоугольника, ничего не обрежется, но по краям останутся тёмные полосы. "
                + "«На весь экран» — картинка заполняет весь дисплей, а меню и шапка сами "
                + "отодвигаются от опасных краёв."));

        final CheckBox full = new CheckBox(this);
        full.setText("На весь экран, в скруглённые углы");
        full.setTextColor(Ui.textColor);
        full.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        full.setChecked(store.settings.fullscreenEdges);
        full.setOnCheckedChangeListener((b, v) -> {
            store.settings.fullscreenEdges = v;
            store.save();
            // Режим окна применяется при создании экрана, поэтому перерисовываем.
            recreate();
        });
        screenCard.addView(full);
        box.addView(screenCard);
    }

    private void themeCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Тема"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"Светлая", "Тёмная", "Как в системе"};
        String[] vals = {"light", "dark", "system"};
        String cur = Ui.themeName(this);
        for (int i = 0; i < vals.length; i++) {
            final String v = vals[i];
            Button b = chip(names[i], v.equals(cur));
            b.setOnClickListener(x -> {
                Ui.setTheme(this, v);
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 8);
            row.addView(b, lp);
        }
        c.addView(row);
        box.addView(c);
    }

    private void scaleCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Масштаб интерфейса"));
        c.addView(Ui.muted(this, "На планшете в авто удобнее крупнее, на телефоне — мельче."));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final float[] values = {0.85f, 1f, 1.15f, 1.3f, 1.5f};
        for (float v : values) {
            final float sc = v;
            Button b = chip(Math.round(sc * 100) + "%", Math.abs(store.settings.uiScale - sc) < 0.01f);
            b.setOnClickListener(x -> {
                store.settings.uiScale = sc;
                store.save();
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 4);
            row.addView(b, lp);
        }
        c.addView(row);
        box.addView(c);
    }

    private void orientationCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Ориентация"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"Авто", "Портрет", "Альбом"};
        String[] vals = {"auto", "portrait", "landscape"};
        for (int i = 0; i < vals.length; i++) {
            final String v = vals[i];
            Button b = chip(names[i], v.equals(store.settings.orientation));
            b.setOnClickListener(x -> {
                store.settings.orientation = v;
                store.save();
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 4);
            row.addView(b, lp);
        }
        c.addView(row);
        box.addView(c);
    }

    private void menuCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Нижнее меню"));
        final CheckBox labels = new CheckBox(this);
        labels.setText("Показывать подписи под иконками");
        labels.setTextColor(Ui.textColor);
        labels.setChecked(store.settings.showTabLabels);
        labels.setOnCheckedChangeListener((b, v) -> {
            store.settings.showTabLabels = v;
            store.save();
            recreate();
        });
        c.addView(labels);
        box.addView(c);
    }

    private void colorsCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Цветовая схема"));
        c.addView(Ui.muted(this, "Меняется только акцент: кнопки, иконки, выделение."));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"Зелёная", "Синяя", "Фиолетовая", "Оранжевая"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button b = chip(names[i], store.settings.colorScheme == i);
            b.setOnClickListener(x -> {
                store.settings.colorScheme = idx;
                store.save();
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 4);
            row.addView(b, lp);
        }
        c.addView(row);
        box.addView(c);
    }

    private void displayCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Что показывать"));

        final CheckBox cons = new CheckBox(this);
        cons.setText("Расход топлива, единиц на 100 км");
        cons.setTextColor(Ui.textColor);
        cons.setChecked(store.settings.showConsumption);
        cons.setOnCheckedChangeListener((b, v) -> {
            store.settings.showConsumption = v;
            store.save();
        });
        c.addView(cons);

        final CheckBox km = new CheckBox(this);
        km.setText("Стоимость километра, ₸/км");
        km.setTextColor(Ui.textColor);
        km.setChecked(store.settings.showCostPerKm);
        km.setOnCheckedChangeListener((b, v) -> {
            store.settings.showCostPerKm = v;
            store.save();
        });
        c.addView(km);
        box.addView(c);
    }

    private Button chip(String text, boolean selected) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 13);
        b.setTextColor(selected ? Ui.onAccent : Ui.textColor);
        b.setBackground(Ui.rounded(selected ? Ui.accentColor : Ui.fieldBg,
                selected ? 0 : Ui.strokeColor, Design.R_CHIP, this));
        b.setMinHeight(Ui.tap(this));
        b.setMinimumHeight(Ui.tap(this));
        b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        return b;
    }
}
