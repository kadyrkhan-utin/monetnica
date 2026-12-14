package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Касса со сдачей: вводите сумму к оплате и сколько дал пассажир,
 * программа считает сдачу и подсказывает, какими купюрами её выдать.
 */
public class CashChangeActivity extends Activity {

    private Store store;
    private Shift shift;
    private LinearLayout box;
    private TextView changeView;
    private LinearLayout breakdown;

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
        box = Ui.screen(this, "Приём наличных", -1);
        Ui.imePadding(box);

        if (shift == null) {
            box.addView(Ui.muted(this, "Смена не начата. Приход записывается внутрь смены."));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(box, start);
            return;
        }

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Сколько к оплате"));
        c.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText due = Ui.number(this, "0");
        c.addView(due);

        c.addView(Ui.muted(this, "Пассажир дал, ₸ (можно пропустить)"));
        final EditText given = Ui.number(this, "0");
        c.addView(given);
        box.addView(c);

        LinearLayout res = Ui.card(this);
        res.addView(Ui.h2(this, "Сдача"));
        changeView = Ui.bigAccent(this, "0 ₸");
        res.addView(changeView);
        breakdown = new LinearLayout(this);
        breakdown.setOrientation(LinearLayout.VERTICAL);
        res.addView(breakdown);
        box.addView(res);

        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int cc) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int cc) {
            }

            public void afterTextChanged(Editable s) {
                recalc(due, given);
            }
        };
        due.addTextChangedListener(w);
        given.addTextChangedListener(w);

        Button save = Ui.button(this, "Записать приход", v -> save(due, given));
        Ui.addButton(box, save);

        Button byNotes = Ui.ghost(this, "Ввести по номиналам",
                v -> startActivity(new Intent(this, CashActivity.class)
                        .putExtra("shiftId", shift.id)
                        .putExtra("mode", "income")
                        .putExtra("part", "all")));
        Ui.addButton(box, byNotes);
    }

    private void recalc(EditText due, EditText given) {
        double d = Fmt.parse(due.getText().toString());
        double g = Fmt.parse(given.getText().toString());
        double change = g - d;
        if (g <= 0) change = 0;

        changeView.setText(Fmt.money(change > 0 ? change : 0));
        breakdown.removeAllViews();
        if (change <= 0) {
            breakdown.addView(Ui.muted(this, "Сдачи нет: введите, сколько дал пассажир."));
            return;
        }
        List<Integer> denoms = denominations();
        double rest = change;
        StringBuilder sb = new StringBuilder();
        for (int denom : denoms) {
            int n = (int) (rest / denom);
            if (n <= 0) continue;
            rest -= (double) n * denom;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(denom).append(" × ").append(n);
        }
        if (sb.length() > 0) {
            breakdown.addView(Ui.muted(this, "Выдать: " + sb));
        }
        if (rest > 0.009) {
            breakdown.addView(Ui.muted(this, "Не разложилось: " + Fmt.money2(rest)
                    + " — нет подходящих номиналов."));
        }
    }

    private List<Integer> denominations() {
        Currency c = store.settings.currency("KZT");
        ArrayList<Integer> list = new ArrayList<>();
        if (c != null) {
            list.addAll(c.notes);
            list.addAll(c.coins);
        }
        java.util.Collections.sort(list, java.util.Collections.reverseOrder());
        return list;
    }

    private void save(EditText due, EditText given) {
        double d = Fmt.parse(due.getText().toString());
        if (d <= 0) {
            Ui.toast(this, "Введите сумму к оплате");
            return;
        }
        Payment p = new Payment();
        p.source = C.CASH;
        p.currency = "KZT";
        p.amount = d;
        p.at = System.currentTimeMillis();
        shift.addPayment(p);
        store.save();
        Widgets.refresh(this);
        Ui.toast(this, "Записано: " + Fmt.money(d));
        finish();
    }
}
