package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import java.util.List;

/** Отдельное окно «оплата от пассажира»: открывается виджетом. */
public class QuickPayActivity extends Activity {

    private Store store;
    private Shift shift;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.activeShift();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        box = Ui.screen(this, "Оплата от пассажира", -1);

        if (shift == null) {
            box.addView(Ui.muted(this, "Смена не начата. Приход записывается внутрь смены, "
                    + "чтобы он вошёл в доход."));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(box, start);
            return;
        }

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Сколько заплатил пассажир"));

        c.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amount = Ui.number(this, "0");
        c.addView(amount);

        c.addView(Ui.muted(this, "Куда пришли деньги"));
        final RadioGroup rg = new RadioGroup(this);
        final List<Card> cards = store.settings.enabledCards();

        RadioButton cash = new RadioButton(this);
        cash.setId(101);
        cash.setText("Наличные");
        cash.setTextColor(Ui.textColor);
        cash.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        rg.addView(cash);

        for (int i = 0; i < cards.size(); i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(200 + i);
            rb.setText("Карта " + cards.get(i).name);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            rg.addView(rb);
        }
        rg.check(101);
        c.addView(rg);
        c.addView(Ui.muted(this, "Для наличных с купюрами удобнее окно «Наличные» "
                + "внутри смены: там вводится состав купюр и монет."));
        box.addView(c);

        Button save = Ui.button(this, "Записать", v -> save(amount, rg, cards));
        Ui.addButton(box, save);

        Button open = Ui.ghost(this, "Открыть программу",
                v -> startActivity(new Intent(this, MainActivity.class)));
        Ui.addButton(box, open);
    }

    private void save(EditText amount, RadioGroup rg, List<Card> cards) {
        double sum = Fmt.parse(amount.getText().toString());
        if (sum <= 0) {
            Ui.toast(this, "Введите сумму");
            return;
        }
        Payment p = new Payment();
        p.at = System.currentTimeMillis();
        p.amount = sum;

        int checked = rg.getCheckedRadioButtonId();
        if (checked >= 200) {
            int idx = checked - 200;
            p.source = C.CARD;
            p.cardId = idx < cards.size() ? cards.get(idx).id : "";
        } else {
            p.source = C.CASH;
            p.currency = "KZT";
        }

        shift.addPayment(p);
        store.save();
        Widgets.refresh(this);

        Ui.toast(this, "Записано: " + Fmt.money(sum));
        finish();
    }
}
