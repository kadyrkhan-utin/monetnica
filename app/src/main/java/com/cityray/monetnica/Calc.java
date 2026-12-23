package com.cityray.monetnica;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Все расчёты программы в одном месте. Экраны только показывают — так цифры
 * можно проверить отдельно от интерфейса.
 */
final class Calc {

    private Calc() {
    }

    // ---------- наличность ----------

    static double cashSum(Map<Integer, Integer> m) {
        if (m == null) return 0;
        double sum = 0;
        for (Map.Entry<Integer, Integer> e : m.entrySet()) {
            int count = e.getValue() == null ? 0 : e.getValue();
            if (count > 0) sum += e.getKey() * (double) count;
        }
        return sum;
    }

    static int cashCount(Map<Integer, Integer> m) {
        if (m == null) return 0;
        int n = 0;
        for (Map.Entry<Integer, Integer> e : m.entrySet()) {
            int count = e.getValue() == null ? 0 : e.getValue();
            if (count > 0) n += count;
        }
        return n;
    }

    /** Купюра это или монета: по списку номиналов валюты, иначе 500 и выше — купюра. */
    private static boolean isNote(int denom, Currency c) {
        if (c == null) return denom >= 500;
        if (c.notes.contains(denom)) return true;
        if (c.coins.contains(denom)) return false;
        return denom >= 500;
    }

    static double notesSum(Map<Integer, Integer> m, Currency c) {
        if (m == null) return 0;
        double sum = 0;
        for (Map.Entry<Integer, Integer> e : m.entrySet()) {
            int count = e.getValue() == null ? 0 : e.getValue();
            if (count > 0 && isNote(e.getKey(), c)) sum += e.getKey() * (double) count;
        }
        return sum;
    }

    static double coinsSum(Map<Integer, Integer> m, Currency c) {
        if (m == null) return 0;
        double sum = 0;
        for (Map.Entry<Integer, Integer> e : m.entrySet()) {
            int count = e.getValue() == null ? 0 : e.getValue();
            if (count > 0 && !isNote(e.getKey(), c)) sum += e.getKey() * (double) count;
        }
        return sum;
    }

    /** Касса в тенге по курсам: сумма по всем включённым валютам. */
    static double cashKzt(Shift s, boolean end, Settings st) {
        double total = 0;
        for (Currency c : st.enabledCurrencies()) {
            Map<Integer, Integer> m = end ? s.cashEnd.get(c.code) : s.cashStart.get(c.code);
            total += cashSum(m) * st.rate(c.code);
        }
        return total;
    }

    // ---------- расходы ----------

    static double expensesSum(Shift s) {
        double v = 0;
        for (Expense e : s.expenses) v += e.amount;
        return v;
    }

    static double expensesCash(Shift s) {
        double v = 0;
        for (Expense e : s.expenses) if (C.CASH.equals(e.source)) v += e.amount;
        return v;
    }

    static double expensesCard(Shift s) {
        double v = 0;
        for (Expense e : s.expenses) if (C.CARD.equals(e.source)) v += e.amount;
        return v;
    }

    static double expensesVariable(Shift s) {
        double v = 0;
        for (Expense e : s.expenses) if (e.dependsOnDistance) v += e.amount;
        return v;
    }

    /** 0 — автомобиль, 1 — водитель, 2 — штрафы. Удержания агрегатора сюда не входят. */
    static double[] expensesByCategory(Shift s) {
        double[] out = new double[3];
        for (Expense e : s.expenses) {
            if (C.CAR.equals(e.category)) out[0] += e.amount;
            else if (C.DRIVER.equals(e.category)) out[1] += e.amount;
            else if (C.FINE.equals(e.category)) out[2] += e.amount;
        }
        return out;
    }

    /** Старый режим: одна комиссия процентом от начисленного. */
    static double commission(Shift s, Settings st) {
        double pct = st == null ? 0 : st.commissionPercent;
        if (pct <= 0 || s.aggGross <= 0) return 0;
        return s.aggGross * pct / 100.0;
    }

    // ---------- агрегатор ----------

    /**
     * Разбор удержаний агрегатора за смену. Все ставки — проценты от суммы оплаты
     * пассажиров, поэтому цифры сходятся с чеком заказа.
     */
    static final class Agg {
        boolean enabled;
        double gross, service, vat, park, social, deductions;
        double netCalc;   // к выплате по расчёту
        double netFact;   // «Начислено по заказам» из приложения
        double net;       // что берём в доход смены
        double diff;      // факт минус расчёт
        double withdrawn, withdrawFee, payout;
        double balanceEnd;
        String parkName = "";
        double parkPercent = 0;

        boolean hasData() {
            return gross > 0 || netFact > 0;
        }
    }

    /** Удержания агрегатора по заданной сумме оплаты: база для факта и расчёта по поездкам. */
    static Agg aggForGross(Shift s, Settings st, double gross) {
        Agg a = new Agg();
        a.enabled = st.aggEnabled;
        a.gross = gross;

        Park park = st.parkById(s.parkId);
        double parkPercent = park != null ? park.percent : st.aggPark;

        a.service = a.gross * st.aggService / 100.0;
        a.vat = a.gross * st.aggVat / 100.0;
        a.park = a.gross * parkPercent / 100.0;
        a.social = a.gross * st.aggSocial / 100.0;
        a.deductions = a.service + a.vat + a.park + a.social;
        a.netCalc = a.gross - a.deductions;

        a.parkName = park == null ? "" : park.name;
        a.parkPercent = parkPercent;
        return a;
    }

    static Agg agg(Shift s, Settings st) {
        Agg a = aggForGross(s, st, s.aggGross);
        a.balanceEnd = s.balanceEnd;

        a.netFact = s.aggNetFact;
        a.net = a.netFact > 0 ? a.netFact : a.netCalc;
        a.diff = a.netFact > 0 ? a.netFact - a.netCalc : 0;

        a.withdrawn = s.aggWithdrawn;
        a.withdrawFee = a.withdrawn * st.aggWithdraw / 100.0;
        a.payout = a.withdrawn - a.withdrawFee;
        return a;
    }

    // ---------- поездки Яндекс Про: справочный счётчик ----------

    static int yandexTripsCount(Shift s) {
        return s == null ? 0 : s.yandexTrips.size();
    }

    static double yandexTripsSum(Shift s) {
        double sum = 0;
        if (s != null) for (YandexTrip t : s.yandexTrips) sum += t.amount;
        return sum;
    }

    /** Сумма введённых поездок минус оплата от пассажиров. */
    static double yandexGrossDiff(Shift s) {
        return yandexTripsSum(s) - (s == null ? 0 : s.aggGross);
    }

    /** «Начислено на баланс» из Яндекса минус расчёт по комиссиям от суммы поездок. */
    static double yandexNetDiff(Shift s, Settings st) {
        if (s == null) return 0;
        double expected = aggForGross(s, st, yandexTripsSum(s)).netCalc;
        return s.aggNetFact - expected;
    }

    // ---------- километр ----------

    static double normCostPerKm(Settings st) {
        double v = st.servicePerKm + st.tiresPerKm + st.amortPerKm;
        for (FuelType f : st.fuels) {
            if (f.normPer100 > 0 && f.price > 0) v += f.normPer100 / 100.0 * f.price;
        }
        return v;
    }

    // ---------- итог смены ----------

    static final class Result {
        double cashStartSum, cashEndSum, cashCashOut, cashRevenue;
        /** Деньги на начало: наличные (все валюты в тенге) + карты. */
        double cardsStartSum, startMoney;
        /** Заправки, оплаченные с баланса агрегатора (входят в расходы). */
        double aggFuel;
        double kaspi, kaspiDelta, appNet;
        double revenue;
        double expensesOther, expensesTotal;
        double inDriver;
        double profit;
        double distance;
        double revenuePerKm, variablePerKm, normPerKm, marginPerKm;
        double variableExpenses;
        double[] byCat = new double[3];
        Agg agg = new Agg();
        /** Валюта -> {купюры начало, монеты начало, купюры конец, монеты конец} в единицах валюты. */
        java.util.LinkedHashMap<String, double[]> cashByCurrency = new java.util.LinkedHashMap<>();
        /** Оприходовано за смену: наличными в тенге и по каждой карте. */
        double cashIncomeKzt;
        /** Пробег вне заказов (паузы) и рабочий пробег. */
        double pausedDistance;
        double driveDistance;
        /** Доход по записям приходов: наличные, карты, Kaspi, вывод с баланса. */
        double incomeCash;
        double incomeCards;
        double incomeKaspi;
        double incomeWithdrawn;
        double incomeByRecords;
        boolean recordsMode;
        java.util.LinkedHashMap<String, Double> cardIncome = new java.util.LinkedHashMap<>();
        boolean hasData;
    }

    /** Чистая прибыль с учётом настройки: заправку с баланса агрегатора можно не вычитать. */
    static double netProfit(double income, Result r, Settings st) {
        return income - r.expensesTotal
                + (st != null && st.excludeAggFuelFromProfit ? r.aggFuel : 0);
    }

    static Result shift(Shift s, Settings st) {
        Result r = new Result();
        r.hasData = s != null;
        if (s == null) return r;

        for (Currency c : st.enabledCurrencies()) {
            double ns = notesSum(s.cashStart.get(c.code), c);
            double cs = coinsSum(s.cashStart.get(c.code), c);
            double ne = notesSum(s.cashEnd.get(c.code), c);
            double ce = coinsSum(s.cashEnd.get(c.code), c);
            r.cashByCurrency.put(c.code, new double[]{ns, cs, ne, ce});
            r.cashStartSum += (ns + cs) * c.rate;
            r.cashEndSum += (ne + ce) * c.rate;
        }
        r.cashCashOut = expensesCash(s);
        r.cashRevenue = r.cashEndSum - r.cashStartSum + r.cashCashOut;

        boolean kaspiCard = false;
        double cardsStart = 0;
        for (Card card : st.enabledCards()) {
            CardAmount ca = s.card(card.id);
            if (ca == null) continue;
            if (card.name != null && card.name.toLowerCase().contains("kaspi")) kaspiCard = true;
            cardsStart += ca.start;
        }
        if (!kaspiCard) cardsStart += s.kaspiStart;
        r.cardsStartSum = cardsStart;
        r.startMoney = r.cashStartSum + cardsStart;

        for (Currency c : st.enabledCurrencies()) {
            r.cashIncomeKzt += s.cashIncomeSum(c.code) * c.rate;
        }
        for (Payment p : s.payments) {
            if (C.CARD.equals(p.source)) {
                Double was = r.cardIncome.get(p.cardId);
                r.cardIncome.put(p.cardId, (was == null ? 0 : was) + p.amount);
            }
        }

        r.incomeCash = r.cashIncomeKzt;
        double cards = 0;
        for (Double v : r.cardIncome.values()) cards += v == null ? 0 : v;
        r.incomeCards = cards;
        r.incomeKaspi = s.kaspi;
        r.incomeWithdrawn = s.aggWithdrawn;
        r.incomeByRecords = r.incomeCash + r.incomeCards + r.incomeKaspi + r.incomeWithdrawn;
        boolean hasCashRecords = !s.cashPayments().isEmpty();
        // Режим записей включается, когда водитель реально вёл приходы:
        // без этого старые смены считались бы по одним переводам.
        r.recordsMode = hasCashRecords || cards > 0;
        if (r.recordsMode) {
            // Владелец считает заработок по записям приходов, а не по разнице остатков:
            // остаток на руках включает свои деньги, которые он внёс на старте.
            r.revenue = r.incomeByRecords;
        }

        r.kaspi = s.kaspi;
        r.kaspiDelta = s.kaspiEnd - s.kaspiStart;

        r.agg = agg(s, st);
        if (st.aggEnabled) {
            r.appNet = r.agg.net;
        } else {
            r.appNet = s.aggGross - commission(s, st);
        }

        if (!r.recordsMode) r.revenue = r.cashRevenue + r.kaspi + r.appNet;

        r.inDriver = s.inDriver;
        r.expensesOther = expensesSum(s);
        // Комиссия за вывод не входит в расходы: она уже внутри баланса агрегатора,
        // поэтому показывается отдельным блоком «Сборы», а не второй раз в прибыли.
        r.expensesTotal = r.expensesOther + r.inDriver;
        r.aggFuel = 0;
        for (Expense e : s.expenses) {
            if (e.system && C.AGG_BALANCE.equals(e.source)) r.aggFuel += e.amount;
        }
        r.profit = netProfit(r.revenue, r, st);

        r.distance = Math.max(0, s.odoEnd - s.odoStart);
        for (Pause p : s.pauses) r.pausedDistance += p.distance();
        r.driveDistance = Math.max(0, r.distance - r.pausedDistance);
        r.byCat = expensesByCategory(s);
        r.variableExpenses = expensesVariable(s);
        r.normPerKm = normCostPerKm(st);

        if (r.distance > 0) {
            r.revenuePerKm = r.revenue / r.distance;
            r.variablePerKm = r.variableExpenses / r.distance;
            double base = r.normPerKm > 0 ? r.normPerKm : r.variablePerKm;
            r.marginPerKm = r.revenuePerKm - base;
        }
        return r;
    }

    // ---------- итог за период ----------

    static final class Period {
        int shifts;
        double revenue, expenses, profit, cash, kaspi, appNet, distance;
        double aggDeductions;

        boolean empty() {
            return shifts == 0;
        }
    }

    static Period period(List<Shift> shifts, Settings st, long from, long to) {
        Period p = new Period();
        for (Shift s : shifts) {
            if (s.draft) continue;
            if (s.startedAt < from || s.startedAt > to) continue;
            Result r = shift(s, st);
            p.shifts++;
            p.revenue += r.revenue;
            p.expenses += r.expensesTotal;
            p.profit += r.profit;
            p.cash += r.cashRevenue;
            p.kaspi += r.kaspi;
            p.appNet += r.appNet;
            p.distance += r.distance;
            if (st.aggEnabled) p.aggDeductions += r.agg.deductions;
        }
        return p;
    }

    // ---------- сдача и разница оплаты (чистые функции) ----------

    /** Итог приёма наличных со сдачей: только входные числа, без состояния и побочных эффектов. */
    static final class Change {
        final double accepted;
        final double need;
        final double rest;

        Change(double accepted, double need, double rest) {
            this.accepted = accepted;
            this.need = need;
            this.rest = rest;
        }
    }

    /**
     * Принято, нужно отдать сдачи, остаток сдачи.
     * need = принятые − стоимость поездки (не меньше нуля);
     * rest = need − выданные (не меньше нуля), он же уходит на Каспий.
     */
    static Change change(double accepted, double due, double given) {
        double need = Math.max(0, accepted - due);
        double rest = Math.max(0, need - given);
        return new Change(accepted, need, rest);
    }

    /** Сколько наличных остаётся у водителя: принятые минус выданные, не меньше нуля. */
    static double cashNet(double accepted, double given) {
        return Math.max(0, accepted - given);
    }

    /** Разница оплаты картой: минус — недоплата, плюс — чаевые. */
    static double cardDiff(double due, double got) {
        return got - due;
    }

    /** Текст разницы оплаты картой; пустая строка — обе суммы ещё не введены. */
    static String cardDiffText(double due, double got) {
        if (due <= 0 && got <= 0) return "";
        double d = cardDiff(due, got);
        if (d < -0.004) return "Вам не доплатили: " + Fmt.money(-d);
        if (d > 0.004) return "Вам оставили чаевые: " + Fmt.money(d);
        return "Оплачено ровно: " + Fmt.money(got);
    }

    /** Доход смены по видам: купюры, монеты, карты, Яндекс. Чистая функция от смены и настроек. */
    static final class Income {
        final double notes;
        final double coins;
        final double cards;
        final double yandexDiff;
        final double withdrawn;
        final double total;

        Income(double notes, double coins, double cards,
               double yandexDiff, double withdrawn, double total) {
            this.notes = notes;
            this.coins = coins;
            this.cards = cards;
            this.yandexDiff = yandexDiff;
            this.withdrawn = withdrawn;
            this.total = total;
        }
    }

    /**
     * Итог дохода: купюры + монеты + прибыль карт (без вывода Яндекса) + вывод Яндекса на карты.
     * Остаток на балансе Яндекса в итог не входит: заработок Яндекса считаем только по выводу.
     */
    static Income income(Shift s, Settings st) {
        Result r = shift(s, st);
        double notes = 0, coins = 0;
        for (Currency c : st.enabledCurrencies()) {
            double[] v = r.cashByCurrency.get(c.code);
            if (v == null) continue;
            notes += (v[2] - v[0]) * c.rate;
            coins += (v[3] - v[1]) * c.rate;
        }

        double cards = 0;
        boolean kaspiCard = false;
        for (Card card : st.enabledCards()) {
            if (card.name != null && card.name.toLowerCase().contains("kaspi")) kaspiCard = true;
            CardAmount ca = s.card(card.id);
            if (ca != null) cards += ca.end - ca.start;
        }
        if (!kaspiCard) cards += s.kaspiEnd - s.kaspiStart;

        double yandexDiff = s.balanceEnd - s.balanceStart;
        double withdrawn = 0;
        for (Withdrawal w : s.withdrawals) withdrawn += w.amount;
        double total = notes + coins + cards + withdrawn;
        return new Income(notes, coins, cards, yandexDiff, withdrawn, total);
    }

    // ---------- расход топлива ----------

    static final class Cons {
        boolean valid;
        double liters;
        double distance;
        double per100;
        double money;
        double perKm;
        long fromTime, toTime;
    }

    private static List<FuelEntry> sorted(List<FuelEntry> all) {
        ArrayList<FuelEntry> list = new ArrayList<>(all);
        Collections.sort(list, new Comparator<FuelEntry>() {
            @Override
            public int compare(FuelEntry a, FuelEntry b) {
                return Long.compare(a.at, b.at);
            }
        });
        return list;
    }

    static Cons forShift(Shift s, List<FuelEntry> all, String typeId) {
        Cons c = new Cons();
        if (s == null || typeId == null) return c;

        FuelEntry end = null;
        for (FuelEntry f : all) {
            if (!f.shiftId.equals(s.id) || !f.full) continue;
            if (!f.fuelTypeId.equals(typeId)) continue;
            if (end == null || f.at > end.at) end = f;
        }
        if (end == null) return c;

        FuelEntry start = null;
        for (FuelEntry f : all) {
            if (!f.full || !f.fuelTypeId.equals(typeId)) continue;
            if (f.at >= end.at) continue;
            if (start == null || f.at > start.at) start = f;
        }
        if (start == null) return c;
        if (Math.abs(start.odometer - s.odoStart) > 1.0) return c;
        if (end.odometer - start.odometer <= 0.5) return c;

        double liters = 0;
        for (FuelEntry f : all) {
            if (!f.fuelTypeId.equals(typeId)) continue;
            if (f.at > start.at && f.at <= end.at) liters += f.liters;
        }
        c.valid = true;
        c.liters = liters;
        c.distance = end.odometer - start.odometer;
        c.per100 = liters / c.distance * 100.0;
        c.fromTime = start.at;
        c.toTime = end.at;
        return c;
    }

    static Cons forPeriod(List<FuelEntry> all, String typeId, long from, long to) {
        Cons c = new Cons();
        if (typeId == null) return c;

        FuelEntry a = null, b = null;
        for (FuelEntry f : sorted(all)) {
            if (!f.full || !f.fuelTypeId.equals(typeId)) continue;
            if (f.at <= from) a = f;
            if (f.at <= to) b = f;
        }
        if (a == null || b == null || b.at <= a.at) return c;
        if (b.odometer - a.odometer <= 0.5) return c;

        double liters = 0;
        for (FuelEntry f : all) {
            if (!f.fuelTypeId.equals(typeId)) continue;
            if (f.at > a.at && f.at <= b.at) liters += f.liters;
        }
        c.valid = true;
        c.liters = liters;
        c.distance = b.odometer - a.odometer;
        c.per100 = liters / c.distance * 100.0;
        c.fromTime = a.at;
        c.toTime = b.at;
        return c;
    }

    static int countFull(List<FuelEntry> all, String typeId) {
        int n = 0;
        for (FuelEntry f : all) if (f.full && f.fuelTypeId.equals(typeId)) n++;
        return n;
    }

    // ---------- расход по баку ----------

    static String tankOf(FuelType t) {
        String tank = t == null || t.tank == null ? "PETROL" : t.tank;
        // Старые файлы писали LIQUID: это был общий бак бензина.
        return "LIQUID".equals(tank) ? "PETROL" : tank;
    }

    static String guessTank(String name) {
        String n = name == null ? "" : name.toLowerCase();
        if (n.contains("дизел") || n.contains("дт") || n.contains("соляр")) return "DIESEL";
        if (n.contains("газ") || n.contains("пропан") || n.contains("метан")) return "GAS";
        if (n.contains("электро") || n.contains("заряд") || n.contains("квт")) return "ELECTRIC";
        if (n.contains("водород")) return "HYDROGEN";
        return "PETROL";
    }

    static String tankName(String tank) {
        if ("PETROL".equals(tank)) return "Бензин";
        if ("DIESEL".equals(tank)) return "Дизель";
        if ("GAS".equals(tank)) return "Газ";
        if ("ELECTRIC".equals(tank)) return "Электричество";
        if ("HYDROGEN".equals(tank)) return "Водород";
        return "Бензин";
    }

    private static boolean sameTank(FuelEntry f, java.util.List<FuelType> fuels, String tankId) {
        for (FuelType t : fuels) {
            if (t.id.equals(f.fuelTypeId)) return tankOf(t).equals(tankId);
        }
        return false;
    }

    /** Расход за смену по баку: сорта бензина считаются вместе. */
    static Cons forShiftTank(Shift s, java.util.List<FuelEntry> all,
                             java.util.List<FuelType> fuels, String tankId) {
        Cons c = new Cons();
        if (s == null) return c;

        FuelEntry end = null;
        for (FuelEntry f : all) {
            if (!f.shiftId.equals(s.id) || !f.full) continue;
            if (!sameTank(f, fuels, tankId)) continue;
            if (end == null || f.at > end.at) end = f;
        }
        if (end == null) return c;

        FuelEntry start = null;
        for (FuelEntry f : all) {
            if (!f.full || !sameTank(f, fuels, tankId)) continue;
            if (f.at >= end.at) continue;
            if (start == null || f.at > start.at) start = f;
        }
        if (start == null) return c;
        if (Math.abs(start.odometer - s.odoStart) > 1.0) return c;
        if (end.odometer - start.odometer <= 0.5) return c;

        double liters = 0;
        for (FuelEntry f : all) {
            if (!sameTank(f, fuels, tankId)) continue;
            if (f.at > start.at && f.at <= end.at) liters += f.liters;
        }
        c.valid = true;
        c.liters = liters;
        c.distance = end.odometer - start.odometer;
        c.per100 = liters / c.distance * 100.0;
        c.fromTime = start.at;
        c.toTime = end.at;
        return c;
    }

    /** Расход за период по баку. */
    static Cons forPeriodTank(java.util.List<FuelEntry> all, java.util.List<FuelType> fuels,
                              String tankId, long from, long to) {
        Cons c = new Cons();
        FuelEntry a = null, b = null;
        for (FuelEntry f : sorted(all)) {
            if (!f.full || !sameTank(f, fuels, tankId)) continue;
            if (f.at <= from) a = f;
            if (f.at <= to) b = f;
        }
        if (a == null || b == null || b.at <= a.at) return c;
        if (b.odometer - a.odometer <= 0.5) return c;

        double liters = 0;
        for (FuelEntry f : all) {
            if (!sameTank(f, fuels, tankId)) continue;
            if (f.at > a.at && f.at <= b.at) liters += f.liters;
        }
        c.valid = true;
        c.liters = liters;
        c.distance = b.odometer - a.odometer;
        c.per100 = liters / c.distance * 100.0;
        c.fromTime = a.at;
        c.toTime = b.at;
        return c;
    }

    /** Расход на одну заправку «до полного бака»: от предыдущей полной того же бака. */
    static Cons forFill(java.util.List<FuelEntry> all, java.util.List<FuelType> fuels, FuelEntry f) {
        Cons c = new Cons();
        if (f == null || !f.full) return c;
        FuelType type = null;
        for (FuelType t : fuels) if (t.id.equals(f.fuelTypeId)) type = t;
        if (type == null) return c;
        String tankId = tankOf(type);

        FuelEntry prev = null;
        for (FuelEntry x : sorted(all)) {
            if (!x.full || x.at >= f.at) continue;
            if (!sameTank(x, fuels, tankId)) continue;
            prev = x;
        }
        if (prev == null) return c;
        if (f.odometer - prev.odometer <= 0.5) return c;

        double liters = 0, money = 0;
        for (FuelEntry x : all) {
            if (!sameTank(x, fuels, tankId)) continue;
            if (x.at > prev.at && x.at <= f.at) {
                liters += x.liters;
                money += x.amount;
            }
        }
        c.valid = true;
        c.liters = liters;
        c.money = money;
        c.distance = f.odometer - prev.odometer;
        c.per100 = liters / c.distance * 100.0;
        c.perKm = money / c.distance;
        c.fromTime = prev.at;
        c.toTime = f.at;
        return c;
    }

    // ---------- расчёт поездки по одометру и фактическому топливу ----------

    static final class Trip {
        boolean entered;
        boolean valid;
        boolean fuelKnown;
        double previousOdo;
        double odo;
        double km;
        double fuelLiters;
        double fuelCost;
        double paidPerKm;
        double fuelPerKm;
    }

    /** Последнее сохранённое показание одометра по любой оплате; иначе — начало смены. */
    static double previousOdometer(Shift s) {
        if (s == null) return 0;
        long best = Long.MIN_VALUE;
        double odo = 0;
        boolean found = false;
        for (Payment p : s.payments) {
            if (p.odo > 0 && p.at > best) {
                best = p.at;
                odo = p.odo;
                found = true;
            }
        }
        for (YandexTrip t : s.yandexTrips) {
            if (t.odo > 0 && t.at > best) {
                best = t.at;
                odo = t.odo;
                found = true;
            }
        }
        return found ? odo : s.odoStart;
    }

    /** Последний доступный фактический расход между двумя заправками «до полного». */
    static Cons latestConsumption(List<FuelEntry> all, List<FuelType> fuels) {
        Cons empty = new Cons();
        if (all == null || fuels == null) return empty;
        List<FuelEntry> sorted = sorted(all);
        for (int i = sorted.size() - 1; i >= 0; i--) {
            FuelEntry f = sorted.get(i);
            if (!f.full) continue;
            Cons c = forFill(all, fuels, f);
            if (c.valid) return c;
        }
        return empty;
    }

    /** Расчёт заявки: один конечный одометр, фактический расход и цена километра. */
    static Trip trip(Shift s, double odo, double amountKzt,
                     List<FuelEntry> all, List<FuelType> fuels) {
        Trip r = new Trip();
        r.odo = odo;
        r.previousOdo = previousOdometer(s);
        r.entered = odo > 0;
        if (!r.entered) return r;
        r.valid = odo >= r.previousOdo;
        if (!r.valid) return r;
        r.km = odo - r.previousOdo;
        if (r.km <= 0) return r;
        r.paidPerKm = amountKzt / r.km;
        Cons c = latestConsumption(all, fuels);
        if (c.valid) {
            r.fuelKnown = true;
            r.fuelLiters = r.km * c.per100 / 100.0;
            r.fuelCost = r.km * c.perKm;
            r.fuelPerKm = c.perKm;
        }
        return r;
    }

    /** Баки, по которым есть виды топлива в настройках. */
    static java.util.ArrayList<String> tanks(java.util.List<FuelType> fuels) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (FuelType t : fuels) {
            String tank = tankOf(t);
            if (!out.contains(tank)) out.add(tank);
        }
        if (out.isEmpty()) out.add("PETROL");
        return out;
    }
}