package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import java.util.List;

/** Отдельное окно заправки: открывается виджетом, без экрана программы. */
public class QuickFuelActivity extends Activity {

    private Store store;
    private Shift shift;
    private LinearLayout box;
    private FuelType type;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.activeShift();
        if (store.settings.fuels.isEmpty()) type = null;
        else type = store.settings.fuels.get(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        box = Ui.screen(this, "Заправка", -1);

        if (shift == null) {
            box.addView(Ui.muted(this, "Смена не начата. Заправку можно записать внутри смены, "
                    + "чтобы она вошла в расходы и в расчёт топлива."));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(box, start);
            return;
        }
        if (type == null) {
            box.addView(Ui.muted(this, "Виды топлива не заданы. Добавьте их в настройках."));
            Button open = Ui.ghost(this, "Открыть программу",
                    v -> startActivity(new Intent(this, MainActivity.class)));
            Ui.addButton(box, open);
            return;
        }

        final List<FuelType> fuels = store.settings.fuels;

        if (fuels.size() > 1) {
            LinearLayout pick = Ui.card(this);
            pick.addView(Ui.h2(this, "Топливо"));
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            for (final FuelType t : fuels) {
                Button b = new Button(this);
                b.setText(t.name);
                b.setAllCaps(false);
                b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 15);
                boolean sel = t.id.equals(type.id);
                b.setTextColor(sel ? Ui.onAccent : Ui.textColor);
                b.setBackground(Ui.rounded(sel ? Ui.accentColor : Ui.fieldBg,
                        sel ? 0 : Ui.strokeColor, Design.R_CHIP, this));
                b.setMinHeight(Ui.tap(this));
                b.setOnClickListener(v -> {
                    type = t;
                    render();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                lp.rightMargin = Ui.dp(this, 6);
                chips.addView(b, lp);
            }
            pick.addView(chips);
            box.addView(pick);
        }

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Сколько залил"));

        c.addView(Ui.muted(this, "Количество, " + type.unit));
        final EditText liters = Ui.number(this, "0");
        c.addView(liters);

        c.addView(Ui.muted(this, "Цена за " + ("л".equals(type.unit) ? "литр" : type.unit) + ", ₸"));
        final EditText price = Ui.number(this, "0");
        if (type.price > 0) price.setText(Fmt.num2(type.price).replace(",00", ""));
        c.addView(price);

        c.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amount = Ui.number(this, "0");
        c.addView(amount);

        c.addView(Ui.muted(this, "Одометр, км"));
        final EditText odo = Ui.number(this, "0");
        double known = shift.odoEnd > 0 ? shift.odoEnd : shift.odoStart;
        if (known > 0) odo.setText(String.valueOf((long) known));
        c.addView(odo);

        final CheckBox full = new CheckBox(this);
        full.setText("Залил до полного бака");
        full.setTextColor(Ui.textColor);
        full.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        full.setChecked(C.FUEL_FULL.equals(store.settings.fuelMode));
        c.addView(full);

        c.addView(Ui.muted(this, "Чем платили"));
        final RadioGroup rg = new RadioGroup(this);
        final List<Card> cards = store.settings.enabledCards();

        RadioButton cash = new RadioButton(this);
        cash.setId(101);
        cash.setText("Наличные");
        cash.setTextColor(Ui.textColor);
        cash.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        rg.addView(cash);

        RadioButton agg = new RadioButton(this);
        agg.setId(102);
        agg.setText("Баланс " + store.settings.aggName);
        agg.setTextColor(Ui.textColor);
        agg.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        rg.addView(agg);

        for (int i = 0; i < cards.size(); i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(200 + i);
            rb.setText("Карта " + cards.get(i).name);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            rg.addView(rb);
        }
        RadioButton none = new RadioButton(this);
        none.setId(103);
        none.setText("Не платил (только для расчёта расхода)");
        none.setTextColor(Ui.textColor);
        none.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        rg.addView(none);

        rg.check(101);
        c.addView(rg);
        box.addView(c);

        bind(liters, price, amount);

        Button save = Ui.button(this, "Сохранить", v -> save(liters, price, amount, odo, full, rg));
        Ui.addButton(box, save);

        Button open = Ui.ghost(this, "Открыть программу",
                v -> startActivity(new Intent(this, MainActivity.class)));
        Ui.addButton(box, open);
    }

    /** Объём, цена и сумма связаны: правка любой пересчитывает остальные. */
    private void bind(final EditText liters, final EditText price, final EditText amount) {
        final boolean[] lock = {false};
        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable e) {
                if (lock[0]) return;
                lock[0] = true;
                try {
                    double l = Fmt.parse(liters.getText().toString());
                    double p = Fmt.parse(price.getText().toString());
                    double a = Fmt.parse(amount.getText().toString());
                    if (e == amount.getEditableText()) {
                        // Сумма задаёт литры по известной цене: цену не трогаем.
                        if (p > 0 && a > 0) liters.setText(Fmt.num2(a / p).replace(",00", ""));
                    } else if (l > 0 && p > 0) {
                        amount.setText(Fmt.num2(l * p).replace(",00", ""));
                    } else if (p > 0 && a > 0) {
                        liters.setText(Fmt.num2(a / p).replace(",00", ""));
                    }
                } finally {
                    lock[0] = false;
                }
            }
        };
        liters.addTextChangedListener(w);
        price.addTextChangedListener(w);
        amount.addTextChangedListener(w);
    }

    private void save(EditText liters, EditText price, EditText amount, EditText odo,
                      CheckBox full, RadioGroup rg) {
        double l = Fmt.parse(liters.getText().toString());
        double p = Fmt.parse(price.getText().toString());
        double sum = Fmt.parse(amount.getText().toString());
        if (l <= 0 && sum <= 0) {
            Ui.toast(this, "Введите количество или сумму");
            return;
        }
        if (p <= 0) {
            Ui.toast(this, "Введите цену за " + type.unit);
            return;
        }
        if (l <= 0) l = sum / p;

        FuelEntry f = new FuelEntry();
        f.shiftId = shift.id;
        f.fuelTypeId = type.id;
        f.liters = l;
        f.price = p;
        f.amount = l * p;
        double o = Fmt.parse(odo.getText().toString());
        f.odometer = o > 0 ? o : shift.odoStart;
        f.full = full.isChecked();
        f.at = System.currentTimeMillis();

        int checked = rg.getCheckedRadioButtonId();
        List<Card> cards = store.settings.enabledCards();
        if (checked == 103) {
            f.source = C.NONE;
            f.cardId = "";
        } else if (checked == 102) {
            f.source = C.AGG_BALANCE;
            f.cardId = "";
        } else if (checked >= 200) {
            int idx = checked - 200;
            f.source = C.CARD;
            f.cardId = idx < cards.size() ? cards.get(idx).id : "";
        } else {
            f.source = C.CASH;
            f.cardId = "";
        }

        store.fuel.add(f);
        type.price = p;

        // Без оплаты расход в деньгах не создаём: литры нужны только для расчёта топлива.
        if (!C.NONE.equals(f.source)) {
            Expense e = new Expense();
            e.itemId = f.id;
            e.name = "Топливо: " + type.name;
            e.category = C.CAR;
            e.amount = f.amount;
            e.source = f.source;
            e.cardId = f.cardId;
            e.dependsOnDistance = true;
            e.system = true;
            e.at = f.at;
            shift.expenses.add(e);
        }
        shift.updatedAt = System.currentTimeMillis();
        store.save();
        Widgets.refresh(this);

        Ui.toast(this, "Заправка записана: " + Fmt.money(f.amount));
        finish();
    }
}
