package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Настройки — плитками: каждая плитка открывает свой раздел. */
public class SettingsActivity extends Activity {

    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        box = Ui.screen(this, "Настройки", Ui.TAB_SETTINGS);

        List<LinearLayout> tiles = new ArrayList<>();
        tiles.add(tile("Гараж", "автомобили", SettingsGarageActivity.class, "garage"));
        tiles.add(tile("Виды топлива", "бензин, газ, заряд", SettingsGarageActivity.class, "fuel"));
        tiles.add(tile("Себестоимость км", "ТО, шины, амортизация", SettingsGarageActivity.class, "perkm"));
        tiles.add(tile("Таксопарки", "названия и проценты", SettingsMoneyActivity.class, "parks"));
        tiles.add(tile("Яндекс Про", "ставки удержаний", SettingsMoneyActivity.class, "agg"));
        tiles.add(tile("Банковские карты", "куда приходят деньги", SettingsMoneyActivity.class, "cards"));
        tiles.add(tile("Валюты кассы", "тенге, рубли, сомы", SettingsMoneyActivity.class, "currency"));
        tiles.add(tile("Касса", "номиналы или сдача", SettingsMoneyActivity.class, "cash"));
        tiles.add(tile("Статьи расходов", "мойка, аренда, штраф", SettingsExpensesActivity.class, "expenses"));
        tiles.add(tile("Номиналы", "купюры и монеты", SettingsExpensesActivity.class, "denoms"));
        tiles.add(tile("Главная страница", "что видно на главной", SettingsLookActivity.class, "main"));
        tiles.add(tile("QR-код", "для оплаты пассажиром", QrSettingsActivity.class, null));
        tiles.add(tile("Оформление", "тема, масштаб, меню", SettingsLookActivity.class, null));
        tiles.add(tile("Данные", "выгрузить, загрузить", SettingsDataActivity.class, null));
        tiles.add(tile("Соцсети", "ссылки сообщества", SettingsAboutActivity.class, "social"));
        tiles.add(tile("О программе", "версия, ошибки, обновление", SettingsAboutActivity.class, null));

        for (int i = 0; i < tiles.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout left = tiles.get(i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 12);
            row.addView(left, lp);

            if (i + 1 < tiles.size()) {
                row.addView(tiles.get(i + 1), new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            } else {
                LinearLayout stub = new LinearLayout(this);
                row.addView(stub, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }

            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rl.bottomMargin = Ui.dp(this, 12);
            box.addView(row, rl);
        }
    }

    private LinearLayout tile(String title, String subtitle, final Class<?> target,
                              final String section) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.pad(this), Ui.dp(this, 16), Ui.pad(this), Ui.dp(this, 16));
        t.setBackground(Ui.rounded(Ui.cardBg, 0, Design.R_TILE, this));
        t.setMinimumHeight(Ui.car ? Ui.dp(this, 140) : Ui.dp(this, 100));

        t.addView(Ui.h2(this, title));
        TextView s = Ui.muted(this, subtitle);
        s.setPadding(0, Ui.dp(this, 4), 0, 0);
        t.addView(s);

        t.setOnClickListener(v -> {
            Intent i = new Intent(this, target);
            if (section != null) i.putExtra("section", section);
            startActivity(i);
        });
        return t;
    }
}
