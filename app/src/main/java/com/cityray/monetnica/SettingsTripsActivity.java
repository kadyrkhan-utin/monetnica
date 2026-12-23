package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.LinearLayout;

/** Настройки расчёта поездки: одометр, километраж и фактическое топливо. */
public class SettingsTripsActivity extends Activity {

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
        box = Ui.screen(this, "Поездки", -1);
        LinearLayout card = Ui.card(this);
        card.addView(Ui.h2(this, "Расчёт по заявке"));
        final CheckBox on = new CheckBox(this);
        on.setText("Показывать одометр и расчёт по заявке");
        on.setTextColor(Ui.textColor);
        on.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        on.setChecked(store.settings.tripCalcEnabled);
        on.setOnCheckedChangeListener((buttonView, checked) -> {
            store.settings.tripCalcEnabled = checked;
            store.save();
        });
        card.addView(on);
        card.addView(Ui.muted(this, "Поле одометра и расчёт появляются при приёме оплаты "
                + "наличными, картой и на баланс Яндекс Про. Если выключить, они скрываются "
                + "в формах и в истории. Сохранённые данные не удаляются."));
        card.addView(Ui.muted(this, "Километраж считается от предыдущего сохранённого "
                + "показания, топливо — по последнему фактическому участку «до полного»."));
        box.addView(card);
    }
}
