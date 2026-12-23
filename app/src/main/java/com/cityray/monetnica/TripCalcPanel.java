package com.cityray.monetnica;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Необязательное поле одометра и живой расчёт по заявке. Один и тот же блок
 * используется во всех новых формах приёма оплаты. Показ расчёта и запись
 * снимка включаются настройкой «Поездки».
 */
final class TripCalcPanel {

    interface Amount {
        /** Фактически записанная сумма в тенге на текущий момент ввода. */
        double kzt();
    }

    private final Activity a;
    private final Store store;
    private final Shift shift;
    private final Amount amount;
    private final EditText odo;
    private final LinearLayout preview;

    private TripCalcPanel(Activity a, Store store, Shift shift, Amount amount) {
        this.a = a;
        this.store = store;
        this.shift = shift;
        this.amount = amount;

        odo = Ui.number(a, "Например, 40123");
        odo.setContentDescription("Одометр после заявки");
        preview = new LinearLayout(a);
        preview.setOrientation(LinearLayout.VERTICAL);
        odo.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                refresh();
            }
        });
    }

    /** Карточка для обычной формы приёма оплаты. */
    static TripCalcPanel addCard(Activity a, LinearLayout box, Store store, Shift shift,
                                 Amount amount) {
        if (!store.settings.tripCalcEnabled) return null;
        TripCalcPanel p = new TripCalcPanel(a, store, shift, amount);
        LinearLayout card = Ui.card(a);
        card.addView(Ui.h2(a, "Расчёт по заявке"));
        card.addView(Ui.muted(a, "Одометр после заявки, км — необязательно"));
        card.addView(p.odo);
        card.addView(p.preview);
        box.addView(card);
        p.refresh();
        return p;
    }

    /** Блок для диалогов: без отдельной карточки. */
    static TripCalcPanel addPlain(Activity a, LinearLayout box, Store store, Shift shift,
                                  Amount amount) {
        if (!store.settings.tripCalcEnabled) return null;
        TripCalcPanel p = new TripCalcPanel(a, store, shift, amount);
        box.addView(Ui.muted(a, "Одометр после заявки, км — необязательно"));
        box.addView(p.odo);
        box.addView(p.preview);
        p.refresh();
        return p;
    }

    /** Пересчитать и показать расчёт по текущему одометру и сумме. */
    void refresh() {
        if (preview == null) return;
        preview.removeAllViews();
        String raw = odo.getText() == null ? "" : odo.getText().toString().trim();
        if (raw.isEmpty()) {
            preview.addView(Ui.muted(a, "Введите одометр, чтобы увидеть расчёт."));
            return;
        }
        double value = Fmt.parse(raw);
        if (value <= 0) {
            error("Введите показание одометра.");
            return;
        }
        Calc.Trip t = Calc.trip(shift, value, amount.kzt(), store.fuel, store.settings.fuels);
        if (!t.valid) {
            error("Одометр не может быть меньше предыдущего: " + Fmt.num1(t.previousOdo) + " км.");
            return;
        }
        preview.addView(Ui.muted(a, "Предыдущее показание: " + Fmt.num1(t.previousOdo) + " км"));
        preview.addView(Ui.body(a, "Километраж заявки: " + Fmt.num1(t.km) + " км"));
        if (t.km > 0) {
            if (t.fuelKnown) {
                preview.addView(Ui.muted(a, "Топливо: " + Fmt.num2(t.fuelLiters)
                        + " л · " + Fmt.money2(t.fuelCost)));
                preview.addView(Ui.muted(a, "Топливо на 1 км: " + Fmt.money2(t.fuelPerKm) + "/км"));
            }
            if (t.paidPerKm > 0) {
                preview.addView(Ui.muted(a, "Пассажир заплатил за 1 км: "
                        + Fmt.money2(t.paidPerKm) + "/км"));
            }
        }
    }

    private void error(String text) {
        TextView v = Ui.muted(a, text);
        v.setTextColor(Ui.dangerColor);
        preview.addView(v);
    }

    /** Проверка перед записью: пустое поле разрешено, меньше предыдущего — нет. */
    boolean validateForSave() {
        String raw = odo.getText() == null ? "" : odo.getText().toString().trim();
        if (raw.isEmpty()) return true;
        double value = Fmt.parse(raw);
        if (value <= 0) {
            Ui.toast(a, "Введите показание одометра");
            return false;
        }
        Calc.Trip t = Calc.trip(shift, value, amount.kzt(), store.fuel, store.settings.fuels);
        if (!t.valid) {
            Ui.toast(a, "Одометр не может быть меньше предыдущего: " + Fmt.num1(t.previousOdo) + " км");
            return false;
        }
        return true;
    }

    void applyTo(Payment p) {
        Calc.Trip t = current();
        if (t == null) return;
        p.odo = t.odo;
        p.tripKm = t.km;
        p.fuelLiters = t.fuelKnown ? t.fuelLiters : 0;
        p.fuelCost = t.fuelKnown ? t.fuelCost : 0;
    }

    void applyTo(YandexTrip trip) {
        Calc.Trip t = current();
        if (t == null) return;
        trip.odo = t.odo;
        trip.tripKm = t.km;
        trip.fuelLiters = t.fuelKnown ? t.fuelLiters : 0;
        trip.fuelCost = t.fuelKnown ? t.fuelCost : 0;
    }

    private Calc.Trip current() {
        String raw = odo.getText() == null ? "" : odo.getText().toString().trim();
        if (raw.isEmpty()) return null;
        double value = Fmt.parse(raw);
        if (value <= 0) return null;
        Calc.Trip t = Calc.trip(shift, value, amount.kzt(), store.fuel, store.settings.fuels);
        return t.entered && t.valid ? t : null;
    }
}
