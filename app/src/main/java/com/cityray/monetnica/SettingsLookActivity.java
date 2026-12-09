package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;

/** Оформление: тема, масштаб, ориентация, что показывать. */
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
        box = Ui.screen(this, "Оформление", -1);

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Тема"));
        LinearLayout themes = new LinearLayout(this);
        themes.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"Светлая", "Тёмная", "Как в системе"};
        String[] vals = {"light", "dark", "system"};
        String cur = Ui.themeName(this);
        for (int i = 0; i < vals.length; i++) {
            final String v = vals[i];
            boolean sel = v.equals(cur);
            Button b = chip(names[i], sel);
            b.setOnClickListener(x -> {
                Ui.setTheme(this, v);
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 6);
            themes.addView(b, lp);
        }
        c.addView(themes);
        box.addView(c);

        LinearLayout s = Ui.card(this);
        s.addView(Ui.h2(this, "Масштаб интерфейса"));
        s.addView(Ui.muted(this, "На планшете в авто удобнее крупнее, на телефоне — мельче."));
        LinearLayout scales = new LinearLayout(this);
        scales.setOrientation(LinearLayout.HORIZONTAL);
        final float[] values = {0.85f, 1f, 1.15f, 1.3f, 1.5f};
        for (float v : values) {
            final float sc = v;
            boolean sel = Math.abs(store.settings.uiScale - sc) < 0.01f;
            Button b = chip(Math.round(sc * 100) + "%", sel);
            b.setOnClickListener(x -> {
                store.settings.uiScale = sc;
                store.save();
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 4);
            scales.addView(b, lp);
        }
        s.addView(scales);
        box.addView(s);

        LinearLayout o = Ui.card(this);
        o.addView(Ui.h2(this, "Ориентация"));
        LinearLayout orow = new LinearLayout(this);
        orow.setOrientation(LinearLayout.HORIZONTAL);
        String[] oNames = {"Авто", "Портрет", "Альбом"};
        String[] oVals = {"auto", "portrait", "landscape"};
        for (int i = 0; i < oVals.length; i++) {
            final String v = oVals[i];
            boolean sel = v.equals(store.settings.orientation);
            Button b = chip(oNames[i], sel);
            b.setOnClickListener(x -> {
                store.settings.orientation = v;
                store.save();
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 4);
            orow.addView(b, lp);
        }
        o.addView(orow);
        box.addView(o);

        LinearLayout d = Ui.card(this);
        d.addView(Ui.h2(this, "Нижнее меню"));
        final CheckBox labels = new CheckBox(this);
        labels.setText("Показывать подписи под иконками");
        labels.setTextColor(Ui.textColor);
        labels.setChecked(store.settings.showTabLabels);
        labels.setOnCheckedChangeListener((b, v) -> {
            store.settings.showTabLabels = v;
            store.save();
            recreate();
        });
        d.addView(labels);
        box.addView(d);

        LinearLayout colors = Ui.card(this);
        colors.addView(Ui.h2(this, "Цветовая схема"));
        colors.addView(Ui.muted(this, "Меняется только акцент: кнопки, иконки, выделение."));
        LinearLayout crow = new LinearLayout(this);
        crow.setOrientation(LinearLayout.HORIZONTAL);
        String[] schemeNames = {"Зелёная", "Синяя", "Фиолетовая", "Оранжевая"};
        for (int i = 0; i < schemeNames.length; i++) {
            final int idx = i;
            boolean sel = store.settings.colorScheme == i;
            Button b = chip(schemeNames[i], sel);
            b.setOnClickListener(x -> {
                store.settings.colorScheme = idx;
                store.save();
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 4);
            crow.addView(b, lp);
        }
        colors.addView(crow);
        box.addView(colors);

        LinearLayout disp = Ui.card(this);
        disp.addView(Ui.h2(this, "Что показывать"));
        final CheckBox cons = new CheckBox(this);
        cons.setText("Расход топлива, единиц на 100 км");
        cons.setTextColor(Ui.textColor);
        cons.setChecked(store.settings.showConsumption);
        cons.setOnCheckedChangeListener((b, v) -> {
            store.settings.showConsumption = v;
            store.save();
        });
        d.addView(cons);

        final CheckBox km = new CheckBox(this);
        km.setText("Стоимость километра, ₸/км");
        km.setTextColor(Ui.textColor);
        km.setChecked(store.settings.showCostPerKm);
        km.setOnCheckedChangeListener((b, v) -> {
            store.settings.showCostPerKm = v;
            store.save();
        });
        d.addView(km);
        box.addView(d);
    }

    private Button chip(String text, boolean selected) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 22 : 14);
        b.setTextColor(selected ? Ui.onAccent : Ui.textColor);
        b.setBackground(Ui.rounded(selected ? Ui.accentColor : Ui.fieldBg,
                selected ? 0 : Ui.strokeColor, 12, this));
        b.setMinHeight(Ui.tap(this));
        b.setMinimumHeight(Ui.tap(this));
        b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        return b;
    }
}
