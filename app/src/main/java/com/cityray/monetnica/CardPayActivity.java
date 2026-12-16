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

/**
 * Оплата на карту после показа QR: сколько надо получить за поездку и сколько поступило.
 * Разница минус — «Вам не доплатили», плюс — «Вам оставили чаевые».
 */
public class CardPayActivity extends Activity {

    private Store store;
    private Shift shift;
    private Card card;
    private LinearLayout box;
    private EditText dueField;
    private EditText gotField;
    private TextView diffView;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.activeShift();
        String cardId = getIntent() == null ? null : getIntent().getStringExtra("cardId");
        card = cardId == null ? null : store.settings.cardById(cardId);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        box = Ui.screen(this, "Оплата на карту", -1);
        Ui.imePadding(box);

        if (shift == null) {
            box.addView(Ui.muted(this, "Смена не начата. Оплата записывается внутрь смены."));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(box, start);
            return;
        }
        if (card == null) {
            box.addView(Ui.muted(this, "Карта не найдена — выберите её в настройках."));
            return;
        }

        final String name = card.name;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, name));
        c.addView(Ui.muted(this, "Сумма, которую надо получить за поездку:"));
        dueField = Ui.number(this, "0");
        c.addView(dueField);
        c.addView(Ui.muted(this, "Сумма, которая поступила на " + name + ":"));
        gotField = Ui.number(this, "0");
        c.addView(gotField);
        box.addView(c);

        diffView = Ui.bigAccent(this, "");
        box.addView(diffView);

        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                recalc();
            }
        };
        dueField.addTextChangedListener(w);
        gotField.addTextChangedListener(w);

        Button save = Ui.button(this, "Записать приход", v -> save());
        Ui.addButton(box, save);

        recalc();
    }

    private void recalc() {
        if (diffView == null || dueField == null || gotField == null) return;
        double due = Fmt.parse(dueField.getText().toString());
        double got = Fmt.parse(gotField.getText().toString());
        if (due <= 0 && got <= 0) {
            diffView.setText("");
            return;
        }
        double diff = got - due;
        if (diff < 0) {
            diffView.setTextColor(Ui.dangerColor);
            diffView.setText("Вам не доплатили: " + Fmt.money(-diff));
        } else if (diff > 0) {
            diffView.setTextColor(Ui.accentColor);
            diffView.setText("Вам оставили чаевые: " + Fmt.money(diff));
        } else {
            diffView.setTextColor(Ui.accentColor);
            diffView.setText("Оплачено ровно: " + Fmt.money(got));
        }
    }

    private void save() {
        double got = Fmt.parse(gotField.getText().toString());
        if (got <= 0) {
            Ui.toast(this, "Введите сумму, которая поступила");
            return;
        }
        Payment p = new Payment();
        p.source = C.CARD;
        p.cardId = card.id;
        p.amount = got;
        p.at = System.currentTimeMillis();
        shift.addPayment(p);
        store.save();
        Widgets.refresh(this);
        Ui.toast(this, "Записано на " + card.name + ": " + Fmt.money(got));
        finish();
    }
}
