package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Настройки — плитками: каждая плитка открывает свой раздел. */
public class SettingsActivity extends Activity {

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
        box = Ui.screen(this, "Настройки", Ui.TAB_SETTINGS);
        row(tile("Автомобиль", "гараж, топливо, цена километра", SettingsGarageActivity.class),
                tile("Деньги", "ставки, парки, карты", SettingsMoneyActivity.class));
        row(tile("Оформление", "тема, масштаб, ориентация", SettingsLookActivity.class),
                tile("Расходы и номиналы", "статьи, купюры, монеты", SettingsExpensesActivity.class));
        row(tile("Данные", "выгрузить, загрузить, удалить", SettingsDataActivity.class),
                tile("О программе", "версия, ссылки, PIN", SettingsAboutActivity.class));

        LinearLayout c = Ui.card(this);
        c.addView(Ui.muted(this, "Обновления проверяются автоматически при запуске. "
                + "Версия " + Updater.currentName(this) + "."));
        box.addView(c);
    }

    private void row(LinearLayout a, LinearLayout b) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.rightMargin = Ui.dp(this, 12);
        r.addView(a, lp);
        r.addView(b, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.bottomMargin = Ui.dp(this, 12);
        r.setLayoutParams(rl);
        box.addView(r);
    }

    private LinearLayout tile(String title, String subtitle, final Class<?> target) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.pad(this), Ui.dp(this, 18), Ui.pad(this), Ui.dp(this, 18));
        t.setBackground(Ui.rounded(Ui.cardBg, 0, 16, this));
        t.setMinimumHeight(Ui.car ? Ui.dp(this, 140) : Ui.dp(this, 104));

        TextView h = Ui.h2(this, title);
        t.addView(h);
        TextView s = Ui.muted(this, subtitle);
        s.setPadding(0, Ui.dp(this, 4), 0, 0);
        t.addView(s);

        t.setOnClickListener(v -> startActivity(new Intent(this, target)));
        return t;
    }
}
