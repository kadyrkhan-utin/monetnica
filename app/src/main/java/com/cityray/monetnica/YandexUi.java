package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.widget.LinearLayout;

/** Общие строки «Баланса Яндекс Про» и переход в список поездок. */
final class YandexUi {

    private YandexUi() {
    }

    static String balanceTitle(Settings st) {
        return "Баланс " + st.aggName;
    }

    /** Сводка: поездки, расчёт по комиссиям и (если есть) сверка со старыми итогами. */
    static void summaryRows(Activity a, LinearLayout box, Shift shift, Settings st,
                            boolean showMissingNet) {
        int count = Calc.yandexTripsCount(shift);
        double sum = Calc.yandexTripsSum(shift);
        Calc.Agg expected = Calc.aggForGross(shift, st, sum);

        box.addView(Ui.row(a, "Поездок", String.valueOf(count)));
        box.addView(Ui.row(a, "Сумма поездок (до удержаний)", Fmt.money2(sum)));
        box.addView(Ui.row(a, "Расчётное начисление", Fmt.money2(expected.netCalc)));

        if (shift.aggGross > 0) {
            double diff = Calc.yandexGrossDiff(shift);
            box.addView(Ui.row(a, "Оплата от пассажиров", Fmt.money2(shift.aggGross)));
            box.addView(Ui.row(a, "Расхождение с оплатой", signed(diff), diffColor(diff)));
        }
        if (shift.aggNetFact > 0) {
            double diff = Calc.yandexNetDiff(shift, st);
            box.addView(Ui.row(a, "Начислено на баланс", Fmt.money2(shift.aggNetFact)));
            box.addView(Ui.row(a, "Расхождение с начислением", signed(diff), diffColor(diff)));
        } else if (showMissingNet) {
            box.addView(Ui.row(a, "Начислено на баланс", "не введено"));
        }
    }

    /** Компактная строка для «Записей приходов»: сумма, расчёт и проверка. */
    static LinearLayout compactSummary(Activity a, Shift shift, Settings st) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));

        double sum = Calc.yandexTripsSum(shift);
        Calc.Agg expected = Calc.aggForGross(shift, st, sum);
        box.addView(Ui.row(a, balanceTitle(st), Fmt.money2(sum)));
        box.addView(Ui.muted(a, "Поездок: " + Calc.yandexTripsCount(shift)
                + " · расчётное начисление: " + Fmt.money2(expected.netCalc)));
        if (shift.aggGross > 0) {
            box.addView(Ui.muted(a, "Оплата от пассажиров: " + Fmt.money2(shift.aggGross)
                    + " · расхождение: " + signed(Calc.yandexGrossDiff(shift))));
        }
        if (shift.aggNetFact > 0) {
            box.addView(Ui.muted(a, "Начислено на баланс: " + Fmt.money2(shift.aggNetFact)
                    + " · расхождение: " + signed(Calc.yandexNetDiff(shift, st))));
        } else {
            box.addView(Ui.muted(a, "Начислено на баланс: не введено"));
        }
        box.addView(Ui.muted(a, "Нажмите, чтобы открыть список поездок."));
        return box;
    }

    static Intent openList(Activity a, Shift shift) {
        return new Intent(a, YandexTripsActivity.class).putExtra("shiftId", shift.id);
    }

    static void startList(Activity a, Shift shift) {
        a.startActivity(openList(a, shift));
    }

    static String signed(double v) {
        if (Math.abs(v) < 0.005) return Fmt.money2(0);
        return (v > 0 ? "+" : "−") + Fmt.money2(Math.abs(v));
    }

    private static int diffColor(double v) {
        return Math.abs(v) < 0.005 ? Ui.accentColor : Ui.dangerColor;
    }
}
