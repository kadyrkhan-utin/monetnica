package com.cityray.monetnica;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Проверка файла обмена: читается ли он кодом 0.11 и что в нём сохранилось. */
public class DbCheck {

    public static void main(String[] args) throws Exception {
        String text = new String(Files.readAllBytes(Paths.get(args[0])), StandardCharsets.UTF_8);
        Store.Data d = Store.decode(text);

        System.out.println("смен: " + d.shifts.size());
        System.out.println("заправок: " + d.fuel.size());
        System.out.println("парков: " + d.settings.parks.size()
                + " -> " + (d.settings.parks.isEmpty() ? "-" : d.settings.parks.get(0).name));
        System.out.println("карт: " + d.settings.cards.size());
        System.out.println("машин: " + d.settings.cars.size());
        System.out.println("настроек валют: " + d.settings.currencies.size());

        int closed = 0;
        for (Shift s : d.shifts) {
            if (!s.closed) continue;
            closed++;
            Calc.Result r = Calc.shift(s, d.settings);
            String park = d.settings.parkById(s.parkId) == null ? "нет" : d.settings.parkById(s.parkId).name;
            System.out.println("смена: одометр " + (long) s.odoStart + " -> " + (long) s.odoEnd
                    + ", пробег " + (long) r.distance + " км");
            System.out.println("  парк: " + park
                    + ", баланс " + Fmt.num2(s.balanceStart) + " -> " + Fmt.num2(s.balanceEnd)
                    + ", выведено " + Fmt.num2(s.aggWithdrawn));
            System.out.println("  наличные начало " + Fmt.num2(r.cashStartSum)
                    + ", конец " + Fmt.num2(r.cashEndSum)
                    + ", приход " + Fmt.num2(r.cashIncomeKzt));
            System.out.println("  расходов: " + s.expenses.size() + ", заправок: " + d.fuel.size()
                    + ", приход по картам: " + s.cardIncome.size());
            System.out.println("  доход " + Fmt.num2(r.revenue) + ", прибыль " + Fmt.num2(r.profit));
        }
        System.out.println("закрытых смен: " + closed);
        System.out.println("ИТОГ: файл читается без ошибок");
    }
}
