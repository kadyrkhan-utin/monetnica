package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;

import java.util.ArrayList;

/** Оплата от пассажира: наличные мастером приёма или любая карта из настроек. */
public class PayActivity extends Activity {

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
        box = Ui.screen(this, "Оплата от пассажира", -1);
        Shift active = store.activeShift();
        if (active == null) {
            box.addView(Ui.muted(this, "Смена не начата. Оплата записывается внутрь смены."));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(box, start);
            return;
        }

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Чем платит пассажир"));
        Button cash = Ui.button(this, "Наличные", v -> {
            startActivity(new Intent(this, CashChangeActivity.class));
            finish();
        });
        Ui.addButton(c, cash);
        box.addView(c);

        ArrayList<Card> cards = store.settings.enabledCards();
        LinearLayout cc = Ui.card(this);
        cc.addView(Ui.h2(this, "Карты"));
        if (cards.isEmpty()) {
            cc.addView(Ui.muted(this, "Карты не заданы — добавьте в настройках: "
                    + "«Деньги → Банковские карты»."));
        }
        for (final Card card : cards) {
            Button b = Ui.ghost(this, card.name, v -> {
                startActivity(new Intent(this, QrActivity.class).putExtra("cardId", card.id));
                finish();
            });
            Ui.addButton(cc, b);
        }
        box.addView(cc);

        if (!active.paused) {
            LinearLayout yc = Ui.card(this);
            yc.addView(Ui.h2(this, "На баланс " + store.settings.aggName));
            yc.addView(Ui.muted(this, "Справочная поездка Яндекс Про: в доход и прибыль не входит."));
            Button yandex = Ui.button(this, "Поездка Яндекс",
                    v -> YandexTripForm.addAmountOnly(this, store, active, this::finish));
            Ui.addButton(yc, yandex);
            box.addView(yc);
        }
    }
}
