package com.cityray.monetnica;

import java.util.ArrayList;

/**
 * Текст одной заправки для журнала. Один источник для «Журнала заправок» и блока
 * «Заправки» в карточке смены, чтобы формат не расходился.
 *
 * Вид записи:
 *   12.12.2026 13:51 - одометр: 39067
 *   Бензин заправлен с Яндекс ПРО:
 *   34,74 л, × 244 ₸/л = 8 511 ₸
 *   Расход 25,66 ₸ на 1 км пути
 *   Средний расход 10,43 л на 100 км
 */
final class FuelText {

    private FuelText() {
    }

    static String[] lines(Store store, FuelEntry f) {
        Settings st = store.settings;
        FuelType t = st.fuelById(f.fuelTypeId);
        String name = t == null ? "Топливо" : t.name;
        String unit = t == null ? "л" : t.unit;

        ArrayList<String> out = new ArrayList<>();
        out.add(Fmt.dateTime(f.at) + " - одометр: " + String.valueOf((long) f.odometer));
        out.add(name + " " + sourcePhrase(st, f) + ":");

        double price = f.price > 0 ? f.price : (f.liters > 0 ? f.amount / f.liters : 0);
        out.add(Fmt.num2(f.liters) + " " + unit + ", × " + Fmt.num(price) + " ₸/" + unit
                + " = " + Fmt.money(f.amount));

        Calc.Cons cons = Calc.forFill(store.fuel, st.fuels, f);
        if (cons.valid) {
            out.add("Расход " + Fmt.money2(cons.perKm) + " на 1 км пути");
            out.add("Средний расход " + Fmt.num2(cons.per100) + " " + unit + " на 100 км");
        } else {
            out.add("Расход топлива считается после заправки «до полного бака»");
        }
        return out.toArray(new String[0]);
    }

    private static String sourcePhrase(Settings st, FuelEntry f) {
        if (C.AGG_BALANCE.equals(f.source)) return "заправлен с " + st.aggName;
        if (C.CARD.equals(f.source)) {
            Card c = st.cardById(f.cardId);
            return "заправлен с карты " + (c == null ? "—" : c.name);
        }
        if (C.NONE.equals(f.source)) return "не оплачен";
        return "заправлен за наличные";
    }
}
