package com.cityray.monetnica;

import android.app.Activity;
import android.widget.LinearLayout;

/** Показ сохранённого расчёта поездки в списках и деталях. */
final class TripUi {

    private TripUi() {
    }

    static void addPayment(Activity a, LinearLayout box, Payment p, Settings st) {
        if (p == null) return;
        add(a, box, p.odo, p.tripKm, p.fuelLiters, p.fuelCost,
                p.amount * st.rate(p.currency), st);
    }

    static void addTrip(Activity a, LinearLayout box, YandexTrip t, Settings st) {
        if (t == null) return;
        add(a, box, t.odo, t.tripKm, t.fuelLiters, t.fuelCost, t.amount, st);
    }

    private static void add(Activity a, LinearLayout box, double odo, double km,
                            double liters, double cost, double amountKzt, Settings st) {
        if (!st.tripCalcEnabled || odo <= 0) return;
        box.addView(Ui.muted(a, "Одометр: " + Fmt.num1(odo) + " км · пробег заявки: "
                + Fmt.num1(km) + " км"));
        if (km <= 0) return;
        if (liters > 0 || cost > 0) {
            box.addView(Ui.muted(a, "Топливо: " + Fmt.num2(liters) + " л · "
                    + Fmt.money2(cost)));
            box.addView(Ui.muted(a, "Топливо на 1 км: " + Fmt.money2(cost / km) + "/км"));
        }
        if (amountKzt > 0) {
            box.addView(Ui.muted(a, "Пассажир заплатил за 1 км: "
                    + Fmt.money2(amountKzt / km) + "/км"));
        }
    }
}
