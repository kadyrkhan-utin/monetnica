package com.cityray.monetnica;

import java.util.ArrayList;

/**
 * Проверка расчётов без телефона: те же классы, что в APK, запускаются на JVM.
 * Запуск: powershell -NoProfile -ExecutionPolicy Bypass -File logic-test\run.ps1
 */
public class LogicTest {

    private static int failed = 0;
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        testCash();
        testCashSplit();
        testCurrency();
        testShift();
        testInDriverAndPark();
        testCommission();
        testPerKm();
        testAggregator();
        testAggregatorWithdraw();
        testConsumption();
        testPeriodConsumption();
        testFillConsumption();
        testChange();
        testStartCashFromPrevious();
        testStartMoney();
        testAggFuelProfit();
        testYandexTrips();
        testTripCalc();
        testOffShiftExpense();
        testIncome();
        testJsonRoundTrip();

        System.out.println();
        System.out.println("ПРОЙДЕНО: " + passed + ", ПРОВАЛЕНО: " + failed);
        if (failed > 0) System.exit(1);
    }

    private static void eq(String name, double expected, double actual) {
        if (Math.abs(expected - actual) < 0.05) {
            passed++;
            return;
        }
        failed++;
        System.out.println("ПРОВАЛ: " + name + " — ждали " + expected + ", получили " + actual);
    }

    private static void eq(String name, String expected, String actual) {
        if (expected.equals(actual)) {
            passed++;
            return;
        }
        failed++;
        System.out.println("ПРОВАЛ: " + name + " — ждали «" + expected + "», получили «" + actual + "»");
    }

    private static void ok(String name, boolean cond) {
        if (cond) {
            passed++;
            return;
        }
        failed++;
        System.out.println("ПРОВАЛ: " + name);
    }

    private static Expense exp(String name, String cat, double amount, String src, boolean perKm) {
        Expense e = new Expense();
        e.name = name;
        e.category = cat;
        e.amount = amount;
        e.source = src;
        e.dependsOnDistance = perKm;
        return e;
    }

    // ---------- наличность ----------

    private static void testCashSplit() {
        Settings st = Store.defaults();
        java.util.LinkedHashMap<Integer, Integer> m = new java.util.LinkedHashMap<>();
        m.put(10000, 1);
        m.put(500, 2);
        m.put(200, 3);
        m.put(50, 4);
        eq("купюрами", 11000, Calc.notesSum(m, st.currency("KZT")));
        eq("монетами", 800, Calc.coinsSum(m, st.currency("KZT")));
        eq("всего", 11800, Calc.cashSum(m));
    }

    private static void testCurrency() {
        Settings st = Store.defaults();
        Currency rub = st.currency("RUB");
        rub.enabled = true;
        rub.rate = 5.6;

        Shift s = new Shift();
        s.cash("KZT", true).put(10000, 1);
        s.cash("RUB", true).put(1000, 2);

        Calc.Result r = Calc.shift(s, st);
        eq("тенге плюс рубли в тенге", 10000 + 2 * 1000 * 5.6, r.cashEndSum);
        double[] row = r.cashByCurrency.get("RUB");
        ok("рубли попали в разбивку", row != null && row[2] == 2000);
        eq("тенге в разбивке", 10000, r.cashByCurrency.get("KZT")[2]);
    }

    private static void testInDriverAndPark() {
        Settings st = Store.defaults();
        Park park = new Park();
        park.name = "AltynJol";
        park.percent = 3;
        st.parks.add(park);

        Shift s = baseShift();
        s.parkId = park.id;
        s.inDriver = 500;

        Calc.Agg a = Calc.agg(s, st);
        eq("процент парка из парка", 10000 * 0.03, a.park);
        eq("процент парка учтён", 3, a.parkPercent);

        Calc.Result r = Calc.shift(s, st);
        ok("InDriver в расходах", r.expensesTotal >= 36500);
        eq("InDriver отдельной строкой", 500, r.inDriver);
    }

    private static void testCash() {
        java.util.LinkedHashMap<Integer, Integer> m = new java.util.LinkedHashMap<>();
        m.put(10000, 2);
        m.put(5000, 1);
        m.put(500, 3);
        m.put(100, 4);
        eq("наличность по номиналам", 26900, Calc.cashSum(m));
        eq("пустая наличность", 0, Calc.cashSum(new java.util.LinkedHashMap<Integer, Integer>()));
        eq("null наличность", 0, Calc.cashSum(null));
    }

    // ---------- итог смены ----------

    private static Shift baseShift() {
        Shift s = new Shift();
        s.odoStart = 1000;
        s.odoEnd = 1300;
        s.cash("KZT", false).put(10000, 2);              // 20 000
        s.cash("KZT", true).put(10000, 3);
        s.cash("KZT", true).put(5000, 1);                 // 35 000
        s.expenses.add(exp("Аренда", C.CAR, 5000, C.CASH, false));
        s.expenses.add(exp("Мойка", C.CAR, 1000, C.CARD, false));
        s.expenses.add(exp("Штраф", C.FINE, 30000, C.CASH, false));
        s.kaspi = 5000;
        s.aggGross = 10000;
        s.closed = true;
        return s;
    }

    private static void testShift() {
        Settings st = Store.defaults();
        st.aggEnabled = false;
        st.commissionPercent = 20;
        Calc.Result r = Calc.shift(baseShift(), st);

        eq("начало смены наличными", 20000, r.cashStartSum);
        eq("конец смены наличными", 35000, r.cashEndSum);
        eq("наличные расходы", 35000, r.cashCashOut);
        eq("выручка наличными", 50000, r.cashRevenue);
        eq("приложение к выплате", 8000, r.appNet);       // 10000 - 20%
        eq("доход всего", 63000, r.revenue);
        eq("расходы", 36000, r.expensesTotal);
        eq("чистая прибыль", 27000, r.profit);
        eq("пробег", 300, r.distance);
        eq("штрафы", 30000, r.byCat[2]);
        eq("автомобиль", 6000, r.byCat[0]);
        eq("водитель", 0, r.byCat[1]);
    }

    private static void testCommission() {
        Settings st = Store.defaults();
        st.aggEnabled = false;
        st.commissionPercent = 15;
        Shift s = baseShift();
        eq("комиссия 15% от 10000", 1500, Calc.commission(s, st));
        Calc.Result r = Calc.shift(s, st);
        eq("к выплате 8500", 8500, r.appNet);
    }

    private static void testPerKm() {
        Settings st = Store.defaults();
        st.aggEnabled = false;
        st.commissionPercent = 20;
        Shift s = baseShift();
        s.expenses.add(exp("ТО", C.CAR, 3000, C.CARD, true));
        Calc.Result r = Calc.shift(s, st);

        eq("доход на км", 63000.0 / 300, r.revenuePerKm);
        eq("переменные расходы", 3000, r.variableExpenses);
        eq("расход на км (факт)", 10, r.variablePerKm);

        st.servicePerKm = 1.5;
        st.tiresPerKm = 0.5;
        st.amortPerKm = 3;
        st.fuels.get(0).price = 250;
        st.fuels.get(0).normPer100 = 8;
        eq("норма километра", 1.5 + 0.5 + 3 + 0.08 * 250, Calc.normCostPerKm(st));
    }

    // ---------- агрегатор ----------

    private static void testAggregator() {
        Settings st = Store.defaults();
        Shift s = new Shift();
        s.aggGross = 530;

        Calc.Agg a = Calc.agg(s, st);
        // 530 - 10.75% - 1.7% - 2% - 4% = 432.2
        eq("комиссия сервиса", 530 * 0.1075, a.service);
        eq("НДС", 530 * 0.017, a.vat);
        eq("комиссия парка", 530 * 0.02, a.park);
        eq("соц. платежи", 530 * 0.04, a.social);
        eq("всего удержано", 530 * 0.1845, a.deductions);
        eq("к выплате", 432.2, a.netCalc);
        eq("в доход идёт расчёт", 432.2, a.net);

        // Факт из приложения важнее расчёта
        s.aggNetFact = 432;
        Calc.Agg b = Calc.agg(s, st);
        eq("в доход идёт факт", 432, b.net);
        eq("расхождение", 432 - 432.2, b.diff);

        // Проверка на заказе 530: доход 432
        eq("заказ 530 даёт 432", 432, Math.round(a.netCalc));
    }

    private static void testAggregatorWithdraw() {
        Settings st = Store.defaults();
        Shift s = new Shift();
        s.aggGross = 4337;
        s.aggWithdrawn = 4135;
        s.balanceEnd = 202;

        Calc.Agg a = Calc.agg(s, st);
        eq("комиссия за вывод 1.1%", 4135 * 0.011, a.withdrawFee);
        eq("поступит на карту", 4135 - 4135 * 0.011, a.payout);

        Shift s2 = baseShift();
        s2.aggWithdrawn = 1000;
        Calc.Result r = Calc.shift(s2, st);
        eq("комиссия за вывод не в расходах", 36000, r.expensesTotal);
        eq("комиссия за вывод считается отдельно", 1000 * 0.011, r.agg.withdrawFee);
    }

    // ---------- топливо ----------

    private static void testIncome() {
        Settings st = Store.defaults();

        Shift s = baseShift();
        Card card = new Card();
        card.id = "c1";
        card.name = "Kaspi";
        card.enabled = true;
        st.cards.add(card);
        CardAmount ca = s.cardOrCreate("c1");
        ca.start = 1000;
        ca.end = 1650;
        Withdrawal w = new Withdrawal();
        w.cardId = "c1";
        w.amount = 9000;
        s.withdrawals.add(w);
        s.balanceStart = 200;
        s.balanceEnd = 10000;

        Calc.Income inc = Calc.income(s, st);
        eq("прибыль купюрами", 15000, inc.notes);
        eq("прибыль монетами", 0, inc.coins);
        eq("прибыль картами без вывода", 650, inc.cards);
        eq("разница баланса Яндекса", 9800, inc.yandexDiff);
        eq("вывод с Яндекса", 9000, inc.withdrawn);
        eq("итого доход по видам", 15000 + 650 + 9000, inc.total);
    }

    private static void testChange() {
        Calc.Change c = Calc.change(5000, 3500, 1000);
        eq("принято", 5000, c.accepted);
        eq("нужно отдать сдачи", 1500, c.need);
        eq("остаток сдачи", 500, c.rest);

        Calc.Change none = Calc.change(1000, 1500, 0);
        eq("принято меньше стоимости — сдачи нет", 0, none.need);

        Calc.Change full = Calc.change(5000, 3500, 1500);
        eq("выдали всю сдачу — остаток 0", 0, full.rest);

        eq("к записи 2000 − 280", 1720, Calc.cashNet(2000, 280));
        eq("к записи 2000 − 250", 1750, Calc.cashNet(2000, 250));
        eq("выдано больше принятого — не меньше нуля", 0, Calc.cashNet(1000, 1500));

        eq("недоплата картой", -200, Calc.cardDiff(1500, 1300));
        eq("чаевые картой", 100, Calc.cardDiff(1500, 1600));
        ok("текст недоплаты", Calc.cardDiffText(1500, 1300).startsWith("Вам не доплатили"));
        ok("текст чаевых", Calc.cardDiffText(1500, 1600).startsWith("Вам оставили чаевые"));
        ok("пустой текст без сумм", Calc.cardDiffText(0, 0).isEmpty());
    }

    private static void testStartCashFromPrevious() {
        Shift previous = new Shift();
        previous.cash("KZT", true).put(10000, 2);
        previous.cash("KZT", true).put(5000, 1);
        previous.cash("KZT", true).put(100, 4);

        Shift next = new Shift();
        next.inheritStartCash(previous);

        eq("купюры прошлой смены в начале", 2, next.cash("KZT", false).get(10000));
        eq("другие купюры прошлой смены в начале", 1, next.cash("KZT", false).get(5000));
        eq("монеты прошлой смены в начале", 4, next.cash("KZT", false).get(100));

        next.cash("KZT", false).put(10000, 5);
        eq("копия не меняет прошлую смену", 2, previous.cash("KZT", true).get(10000));
    }

    private static void testStartMoney() {
        Settings st = Store.defaults();
        Shift s = new Shift();
        s.cash("KZT", false).put(10000, 2);
        Card card = new Card();
        card.name = "Halyk";
        st.cards.add(card);
        s.cardOrCreate(card.id).start = 1500;
        s.kaspiStart = 300;

        Calc.Result r = Calc.shift(s, st);
        eq("наличные на начало", 20000, r.cashStartSum);
        eq("карты на начало", 1800, r.cardsStartSum);
        eq("итого наличными и на картах на начало", 21800, r.startMoney);

        Card kaspi = new Card();
        kaspi.name = "Kaspi";
        st.cards.add(kaspi);
        s.cardOrCreate(kaspi.id).start = 100;
        Calc.Result r2 = Calc.shift(s, st);
        eq("Kaspi-карта заменяет старый остаток", 21600, r2.startMoney);
    }

    private static void testAggFuelProfit() {
        Settings st = Store.defaults();
        st.aggEnabled = false;
        st.commissionPercent = 20;

        Shift s = baseShift();
        Expense fuel = new Expense();
        fuel.name = "Топливо: Бензин";
        fuel.category = C.CAR;
        fuel.amount = 5000;
        fuel.source = C.AGG_BALANCE;
        fuel.system = true;
        s.expenses.add(fuel);

        Expense other = new Expense();
        other.name = "Прочее";
        other.category = C.CAR;
        other.amount = 1000;
        other.source = C.AGG_BALANCE;
        other.system = false;
        s.expenses.add(other);

        st.excludeAggFuelFromProfit = false;
        Calc.Result off = Calc.shift(s, st);
        st.excludeAggFuelFromProfit = true;
        Calc.Result on = Calc.shift(s, st);

        ok("по умолчанию заправка с баланса не вычитается", Store.defaults().excludeAggFuelFromProfit);
        eq("заправка с баланса найдена", 5000, on.aggFuel);
        eq("расходы не зависят от настройки", off.expensesTotal, on.expensesTotal);
        eq("прибыль без заправки с баланса выше", off.profit + 5000, on.profit);
    }

    private static void testYandexTrips() {
        Settings st = Store.defaults();
        Shift s = baseShift();
        Calc.Result before = Calc.shift(s, st);

        YandexTrip a = new YandexTrip();
        a.at = 1000;
        a.amount = 1000.10;
        s.yandexTrips.add(a);
        YandexTrip b = new YandexTrip();
        b.at = 2000;
        b.amount = 2000.20;
        s.yandexTrips.add(b);

        eq("поездок Яндекс", 2, Calc.yandexTripsCount(s));
        eq("сумма поездок Яндекс", 3000.30, Calc.yandexTripsSum(s));

        Calc.Result after = Calc.shift(s, st);
        eq("поездки не меняют доход", before.revenue, after.revenue);
        eq("поездки не меняют прибыль", before.profit, after.profit);

        double gross = Calc.yandexTripsSum(s);
        double expectedNet = gross * (1 - (st.aggService + st.aggVat + st.aggPark + st.aggSocial) / 100.0);
        eq("расчётное начисление по комиссиям", expectedNet,
                Calc.aggForGross(s, st, gross).netCalc);

        s.aggGross = 3000;
        s.aggNetFact = 2400;
        eq("разница оплаты от пассажиров", 0.30, Calc.yandexGrossDiff(s));
        eq("разница начисления на баланс", 2400 - expectedNet, Calc.yandexNetDiff(s, st));
    }

    private static void testTripCalc() {
        Settings defaults = Store.defaults();
        ok("расчёт поездки включён по умолчанию", defaults.tripCalcEnabled);

        FuelType ft = new FuelType();
        ft.id = "ft-petrol";
        ft.name = "Бензин";
        ArrayList<FuelType> types = new ArrayList<>();
        types.add(ft);

        FuelEntry a = new FuelEntry();
        a.at = 1000;
        a.fuelTypeId = ft.id;
        a.odometer = 10000;
        a.liters = 40;
        a.amount = 10000;
        a.full = true;
        FuelEntry b = new FuelEntry();
        b.at = 2000;
        b.fuelTypeId = ft.id;
        b.odometer = 10400;
        b.liters = 30;
        b.amount = 7500;
        b.full = true;
        FuelEntry c = new FuelEntry();
        c.at = 3000;
        c.fuelTypeId = ft.id;
        c.odometer = 11000;
        c.liters = 50;
        c.amount = 13000;
        c.full = true;
        ArrayList<FuelEntry> fuel = new ArrayList<>();
        fuel.add(a);
        fuel.add(b);
        fuel.add(c);

        Calc.Cons cons = Calc.latestConsumption(fuel, types);
        ok("последний полный участок найден", cons.valid);
        eq("расход последнего полного участка", 50.0 / 600 * 100, cons.per100);
        eq("стоимость километра последнего участка", 13000.0 / 600, cons.perKm);

        Shift s = new Shift();
        s.odoStart = 1000;
        eq("первое показание от начала смены", 1000, Calc.previousOdometer(s));

        Payment old = new Payment();
        old.at = 1000;
        old.odo = 1200;
        s.payments.add(old);
        YandexTrip yandex = new YandexTrip();
        yandex.at = 2000;
        yandex.odo = 1400;
        s.yandexTrips.add(yandex);
        Payment skipped = new Payment();
        skipped.at = 3000;
        skipped.odo = 0;
        s.payments.add(skipped);
        eq("предыдущее показание по всем оплатам", 1400, Calc.previousOdometer(s));

        Calc.Trip trip = Calc.trip(s, 1500, 10000, fuel, types);
        ok("новая заявка принята", trip.entered && trip.valid);
        eq("километраж заявки", 100, trip.km);
        ok("фактический расход топлива найден", trip.fuelKnown);
        eq("литры на заявку", 100 * cons.per100 / 100, trip.fuelLiters);
        eq("стоимость топлива на заявку", 100 * cons.perKm, trip.fuelCost);
        eq("топливо на 1 км", cons.perKm, trip.fuelPerKm);
        eq("пассажир заплатил за 1 км", 100, trip.paidPerKm);

        Calc.Trip same = Calc.trip(s, 1400, 10000, fuel, types);
        ok("равное показание разрешено", same.entered && same.valid);
        eq("нулевой километраж", 0, same.km);
        eq("при нулевом километраже цена за км не считается", 0, same.paidPerKm);

        Calc.Trip lower = Calc.trip(s, 1300, 10000, fuel, types);
        ok("меньшее показание отклонено", lower.entered && !lower.valid);

        Calc.Trip noFuel = Calc.trip(s, 1500, 10000, new ArrayList<FuelEntry>(), types);
        ok("без фактического топлива км считается", noFuel.entered && noFuel.valid);
        ok("без фактического топлива блок топлива пуст", !noFuel.fuelKnown);
        eq("без фактического топлива цена пассажира остаётся", 100, noFuel.paidPerKm);

        Calc.Trip blank = Calc.trip(s, 0, 10000, fuel, types);
        ok("без одометра расчёта нет", !blank.entered);
    }

    private static void testOffShiftExpense() throws Exception {
        Settings st = new Settings();
        ArrayList<Shift> shifts = new ArrayList<>();
        ArrayList<FuelEntry> fuel = new ArrayList<>();
        ArrayList<Expense> off = new ArrayList<>();
        Expense e = new Expense();
        e.name = "Мойка";
        e.amount = 1200;
        e.category = C.CAR;
        off.add(e);

        String text = Store.encode(st, shifts, fuel, off).toString();
        Store.Data d = Store.decode(text);
        eq("расходов вне смены после чтения", 1, d.expenses.size());
        eq("сумма расхода вне смены", 1200, d.expenses.get(0).amount);
        ok("название расхода вне смены", "Мойка".equals(d.expenses.get(0).name));
    }

    private static void testFillConsumption() {
        ArrayList<FuelType> fuels = new ArrayList<>();
        FuelType t = new FuelType();
        t.id = "petrol";
        t.name = "Бензин";
        t.unit = "л";
        t.tank = "PETROL";
        fuels.add(t);

        ArrayList<FuelEntry> all = new ArrayList<>();
        FuelEntry a = new FuelEntry();
        a.id = "a";
        a.at = 1000;
        a.odometer = 39067;
        a.liters = 34.74;
        a.amount = 8511;
        a.price = 244.96;
        a.full = true;
        a.fuelTypeId = "petrol";
        all.add(a);

        FuelEntry b = new FuelEntry();
        b.id = "b";
        b.at = 2000;
        b.odometer = 39400;
        b.liters = 30;
        b.amount = 7500;
        b.full = true;
        b.fuelTypeId = "petrol";
        all.add(b);

        Calc.Cons c = Calc.forFill(all, fuels, b);
        ok("расход по заправке посчитан", c.valid);
        eq("литров между полными", 30, c.liters);
        eq("км между полными", 333, c.distance);
        eq("литров на 100 км по заправке", 30.0 / 333 * 100, c.per100);
        eq("тенге на 1 км по заправке", 7500.0 / 333, c.perKm);

        Calc.Cons first = Calc.forFill(all, fuels, a);
        ok("первая полная без предыдущей не считается", !first.valid);
    }

    private static void testConsumption() {
        Shift s = baseShift();
        s.id = "shift-1";
        s.odoStart = 1000;
        s.odoEnd = 1300;

        ArrayList<FuelEntry> all = new ArrayList<>();
        FuelEntry a = new FuelEntry();
        a.id = "a";
        a.at = 1000;
        a.odometer = 1000;
        a.liters = 20;
        a.full = true;
        a.fuelTypeId = "petrol";
        all.add(a);

        FuelEntry b = new FuelEntry();
        b.id = "b";
        b.at = 2000;
        b.odometer = 1300;
        b.liters = 25;
        b.full = true;
        b.fuelTypeId = "petrol";
        b.shiftId = "shift-1";
        all.add(b);

        Calc.Cons c = Calc.forShift(s, all, "petrol");
        ok("расход за смену посчитан", c.valid);
        eq("израсходовано литров", 25, c.liters);
        eq("расход на 100 км", 25.0 / 300 * 100, c.per100);

        s.odoStart = 1050;
        ok("нет данных, если смена началась не после полного бака",
                !Calc.forShift(s, all, "petrol").valid);

        s.odoStart = 1000;
        b.shiftId = "другая";
        ok("нет данных без заправки в конце смены", !Calc.forShift(s, all, "petrol").valid);
    }

    private static void testPeriodConsumption() {
        ArrayList<FuelEntry> all = new ArrayList<>();
        FuelEntry a = new FuelEntry();
        a.at = 1000;
        a.odometer = 10000;
        a.liters = 40;
        a.full = true;
        a.fuelTypeId = "petrol";
        FuelEntry b = new FuelEntry();
        b.at = 2000;
        b.odometer = 10500;
        b.liters = 45;
        b.full = true;
        b.fuelTypeId = "petrol";
        all.add(a);
        all.add(b);

        Calc.Cons c = Calc.forPeriod(all, "petrol", 1000, 2500);
        ok("расход за период посчитан", c.valid);
        eq("расход за период", 45.0 / 500 * 100, c.per100);
    }

    // ---------- файл обмена ----------

    private static void testJsonRoundTrip() throws Exception {
        Settings st = Store.defaults();
        st.aggService = 12.5;
        st.communityUrl = "https://chat.whatsapp.com/test";
        st.fuelMode = C.FUEL_LAMP;
        st.uiScale = 1.3f;
        st.orientation = "landscape";
        st.excludeAggFuelFromProfit = false;
        st.tripCalcEnabled = false;
        st.notes.clear();
        st.notes.add(20000);
        st.notes.add(10000);

        Park p = new Park();
        p.name = "AltynJol";
        p.unwithdrawn = 1000;
        st.parks.add(p);

        Card card = new Card();
        card.name = "Kaspi Gold";
        st.cards.add(card);

        Shift s = baseShift();
        s.id = "s-1";
        s.parkId = p.id;
        s.kaspiEnd = 12345;
        s.aggWithdrawn = 4090;
        CardAmount ca = new CardAmount();
        ca.cardId = card.id;
        ca.end = 777;
        s.cardAmounts.add(ca);

        YandexTrip yt = new YandexTrip();
        yt.id = "yt-1";
        yt.at = 123456789L;
        yt.amount = 4321.55;
        yt.odo = 40123.5;
        yt.tripKm = 12.5;
        yt.fuelLiters = 1.25;
        yt.fuelCost = 312.5;
        s.yandexTrips.add(yt);
        Payment pay = new Payment();
        pay.id = "p-1";
        pay.at = 123456789L;
        pay.amount = 777;
        pay.odo = 40124.5;
        pay.tripKm = 1.0;
        pay.fuelLiters = 0.1;
        pay.fuelCost = 20;
        s.payments.add(pay);

        FuelEntry f = new FuelEntry();
        f.id = "f-1";
        f.shiftId = "s-1";
        f.fuelTypeId = st.fuels.get(0).id;
        f.liters = 32.5;
        f.price = 245;
        f.amount = 32.5 * 245;
        f.odometer = 1300;
        f.full = true;

        ArrayList<Shift> shifts = new ArrayList<>();
        shifts.add(s);
        ArrayList<FuelEntry> fuel = new ArrayList<>();
        fuel.add(f);

        String text = Store.encode(st, shifts, fuel).toString(2);
        ok("файл содержит смену", text.contains("\"s-1\""));
        ok("файл содержит кириллицу без экранирования", text.contains("Аренда"));

        Store.Data d = Store.decode(text);
        eq("смен после чтения", 1, d.shifts.size());
        eq("заправок после чтения", 1, d.fuel.size());
        eq("комиссия сервиса сохранилась", 12.5, d.settings.aggService);
        eq("ссылка сохранилась", "https://chat.whatsapp.com/test", d.settings.communityUrl);
        eq("масштаб сохранился", 1.3, d.settings.uiScale);
        eq("ориентация сохранилась", "landscape", d.settings.orientation);
        ok("настройка прибыли сохранилась", !d.settings.excludeAggFuelFromProfit);
        ok("настройка расчёта поездки сохранилась", !d.settings.tripCalcEnabled);
        eq("купюры сохранились", 2, d.settings.notes.size());
        eq("парков", 1, d.settings.parks.size());
        eq("не выведено у парка", 1000, d.settings.parks.get(0).unwithdrawn);
        eq("карт", 1, d.settings.cards.size());
        ok("ссылки сообщества есть", d.settings.links.size() >= 4);

        Shift s2 = d.shifts.get(0);
        eq("одометр начала", 1000, s2.odoStart);
        eq("наличные конца", 35000, Calc.cashKzt(s2, true, d.settings));
        eq("kaspi доступно", 12345, s2.kaspiEnd);
        eq("выведено с баланса", 4090, s2.aggWithdrawn);
        eq("остаток на карте", 777, s2.cardAmounts.get(0).end);
        eq("поездок Яндекс после чтения", 1, s2.yandexTrips.size());
        eq("сумма поездки после чтения", 4321.55, s2.yandexTrips.get(0).amount);
        ok("время поездки сохранилось", s2.yandexTrips.get(0).at == 123456789L);
        eq("одометр поездки сохранился", 40123.5, s2.yandexTrips.get(0).odo);
        eq("пробег поездки сохранился", 12.5, s2.yandexTrips.get(0).tripKm);
        eq("литры поездки сохранились", 1.25, s2.yandexTrips.get(0).fuelLiters);
        eq("топливо поездки сохранилось", 312.5, s2.yandexTrips.get(0).fuelCost);
        eq("приход после чтения", 1, s2.payments.size());
        eq("одометр прихода сохранился", 40124.5, s2.payments.get(0).odo);
        eq("пробег прихода сохранился", 1.0, s2.payments.get(0).tripKm);
        eq("литры прихода сохранились", 0.1, s2.payments.get(0).fuelLiters);
        eq("топливо прихода сохранилось", 20, s2.payments.get(0).fuelCost);
        eq("парк сохранён", p.id, s2.parkId);

        Settings st2 = d.settings;
        st2.aggEnabled = false;
        st2.commissionPercent = 20;
        st.aggEnabled = false;
        st.commissionPercent = 20;
        eq("прибыль до записи и после чтения",
                Calc.shift(s, st).profit, Calc.shift(s2, st2).profit);
    }
}
