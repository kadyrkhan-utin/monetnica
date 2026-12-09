package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.List;

/** Вывод денег с баланса Яндекс Про на выбранную карту. */
public class WithdrawActivity extends Activity {

    private Store store;
    private Shift shift;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.findShift(getIntent().getStringExtra("shiftId"));
        if (shift == null) {
            finish();
            return;
        }

        LinearLayout box = Ui.screen(this, "Вывод на карту", -1);

        LinearLayout c = Ui.card(this);
        final EditText amount = Ui.number(this, "сколько вывели, ₸");
        c.addView(label("Сумма вывода"));
        c.addView(amount);

        final List<Card> cards = store.settings.enabledCards();
        final RadioGroup rg = new RadioGroup(this);
        if (cards.isEmpty()) {
            c.addView(Ui.muted(this, "Карт нет. Добавьте карту в настройках."));
        } else {
            c.addView(label("На какую карту"));
            for (int i = 0; i < cards.size(); i++) {
                RadioButton rb = new RadioButton(this);
                rb.setId(8000 + i);
                rb.setText(cards.get(i).name);
                rb.setTextColor(Ui.textColor);
                rg.addView(rb);
            }
            rg.check(8000);
            c.addView(rg);
        }
        box.addView(c);

        Button save = Ui.button(this, "Подтвердить вывод", v -> {
            if (cards.isEmpty()) {
                Ui.toast(this, "Сначала добавьте карту");
                return;
            }
            double sum = Fmt.parse(amount.getText().toString());
            if (sum <= 0) {
                Ui.toast(this, "Впишите сумму вывода");
                return;
            }
            Withdrawal w = new Withdrawal();
            w.cardId = cards.get(rg.getCheckedRadioButtonId() - 8000).id;
            w.amount = sum;
            shift.withdrawals.add(w);
            shift.recalcWithdrawn();
            shift.updatedAt = System.currentTimeMillis();
            store.save();
            setResult(RESULT_OK, new Intent());
            finish();
        });
        Ui.addButton(box, save);

        Button cancel = Ui.ghost(this, "Отмена", v -> finish());
        Ui.addButton(box, cancel);
    }

    private TextView label(String s) {
        TextView t = Ui.muted(this, s);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        return t;
    }
}
