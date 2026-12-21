package com.cityray.monetnica;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.ArrayList;

/**
 * Разбор смены для шага 7 и экрана «Смена закрыта»: одни и те же блоки в одном порядке.
 * Блоки: пробег, купюры, монеты, наличные, карты, Яндекс Про, расходы, доход.
 */
final class ShiftReview {

    private ShiftReview() {
    }

    /** Полный разбор смены. Используется и в мастере закрытия, и после закрытия. */
    static void render(Activity a, LinearLayout box, Store store, Shift shift) {
        Settings st = store.settings;
        Calc.Result r = Calc.shift(shift, st);
        odometer(a, box, shift, r);
        cash(a, box, shift, st, r);
        cards(a, box, shift, st);
        if (st.aggEnabled || shift.balanceStart != 0 || shift.balanceEnd != 0
                || !shift.withdrawals.isEmpty()) {
            agg(a, box, shift, st, r);
        }
        expenses(a, box, shift, r);
        income(a, box, shift, st, r);
    }

    /** Только блок дохода — для карточки смены из журнала. */
    static void incomeCard(Activity a, LinearLayout box, Store store, Shift shift) {
        Settings st = store.settings;
        Calc.Result r = Calc.shift(shift, st);
        income(a, box, shift, st, r);
    }

    // ---------- пробег ----------

    private static void odometer(Activity a, LinearLayout box, Shift shift, Calc.Result r) {
        LinearLayout odo = Ui.card(a);
        odo.addView(Ui.h2(a, "Пробег"));
        odo.addView(Ui.row(a, "Одометр на конец", String.valueOf((long) shift.odoEnd)));
        odo.addView(Ui.row(a, "Одометр на начало", String.valueOf((long) shift.odoStart)));
        odo.addView(Ui.row(a, "Пробег за смену", Fmt.km(r.distance), Ui.accentColor));
        box.addView(odo);
    }

    // ---------- купюры, монеты, наличные ----------

    private static void cash(Activity a, LinearLayout box, Shift shift, Settings st, Calc.Result r) {
        ArrayList<Currency> list = new ArrayList<>();
        for (Currency cur : st.enabledCurrencies()) {
            double[] v = r.cashByCurrency.get(cur.code);
            if (v == null) continue;
            if (v[0] != 0 || v[1] != 0 || v[2] != 0 || v[3] != 0) list.add(cur);
        }
        if (list.isEmpty()) {
            Currency cur = st.currency("KZT");
            if (cur == null && !st.enabledCurrencies().isEmpty()) cur = st.enabledCurrencies().get(0);
            if (cur != null) list.add(cur);
        }
        boolean multi = list.size() > 1;

        for (Currency cur : list) {
            double[] v = r.cashByCurrency.get(cur.code);
            double ns = v == null ? 0 : v[0];
            double cs = v == null ? 0 : v[1];
            double ne = v == null ? 0 : v[2];
            double ce = v == null ? 0 : v[3];
            String suffix = multi ? " " + cur.code : "";

            LinearLayout notes = Ui.card(a);
            notes.addView(Ui.h2(a, "Купюры" + suffix));
            notes.addView(Ui.row(a, "На конец смены", moneyFor(cur, ne)));
            notes.addView(Ui.row(a, "На начало смены", moneyFor(cur, ns)));
            notes.addView(Ui.row(a, "Разница", signedFor(cur, ne - ns), deltaColor(ne - ns)));
            box.addView(notes);

            LinearLayout coins = Ui.card(a);
            coins.addView(Ui.h2(a, "Монеты" + suffix));
            coins.addView(Ui.row(a, "На конец смены", moneyFor(cur, ce)));
            coins.addView(Ui.row(a, "На начало смены", moneyFor(cur, cs)));
            coins.addView(Ui.row(a, "Разница", signedFor(cur, ce - cs), deltaColor(ce - cs)));
            box.addView(coins);

            LinearLayout all = Ui.card(a);
            all.addView(Ui.h2(a, "Наличные" + suffix));
            all.addView(Ui.row(a, "Всего на конец смены", moneyFor(cur, ne + ce)));
            all.addView(Ui.row(a, "Всего на начало смены", moneyFor(cur, ns + cs)));
            double d = (ne + ce) - (ns + cs);
            all.addView(Ui.row(a, "Разница", signedFor(cur, d), deltaColor(d)));
            box.addView(all);
        }
    }

    private static String moneyFor(Currency cur, double v) {
        return "KZT".equals(cur.code) ? Fmt.money2(v) : Fmt.num2(v) + " " + cur.symbol;
    }

    private static String signedFor(Currency cur, double v) {
        if (Math.abs(v) < 0.005) return moneyFor(cur, 0);
        return (v > 0 ? "+" : "−") + moneyFor(cur, Math.abs(v));
    }

    // ---------- карты ----------

    private static void cards(Activity a, LinearLayout box, Shift shift, Settings st) {
        boolean kaspiCard = false;
        for (Card card : st.enabledCards()) {
            if (card.name != null && card.name.toLowerCase().contains("kaspi")) kaspiCard = true;
            CardAmount ca = shift.card(card.id);
            double w = withdrawnTo(shift, card.id);
            if (ca == null && w == 0) continue;
            double start = ca == null ? 0 : ca.start;
            double end = ca == null ? 0 : ca.end;

            LinearLayout c = Ui.card(a);
            c.addView(Ui.h2(a, "Карта " + card.name));
            c.addView(Ui.row(a, "На начало смены", Fmt.money2(start)));
            c.addView(Ui.row(a, "На конец смены (до вывода с Яндекса)", Fmt.money2(end)));
            if (w > 0) {
                c.addView(Ui.row(a, "Вывод с Яндекса на карту", Fmt.money2(w)));
                c.addView(Ui.row(a, "Остаток на конец после вывода", Fmt.money2(end + w)));
            }
            double d = end - start;
            c.addView(Ui.row(a, "Разница", signed(d), deltaColor(d)));
            double income = shift.cardIncomeFor(card.id);
            if (income != 0) c.addView(Ui.muted(a, "перевели пассажиры: " + Fmt.money2(income)));
            box.addView(c);
        }

        // Старый Kaspi отдельными полями, если его нет среди карт.
        if (!kaspiCard && (shift.kaspiStart != 0 || shift.kaspiEnd != 0 || shift.kaspi != 0)) {
            LinearLayout c = Ui.card(a);
            c.addView(Ui.h2(a, "Kaspi"));
            c.addView(Ui.row(a, "На начало смены", Fmt.money2(shift.kaspiStart)));
            c.addView(Ui.row(a, "На конец смены", Fmt.money2(shift.kaspiEnd)));
            double d = shift.kaspiEnd - shift.kaspiStart;
            c.addView(Ui.row(a, "Разница", signed(d), deltaColor(d)));
            box.addView(c);
        }
    }

    private static double withdrawnTo(Shift shift, String cardId) {
        double v = 0;
        for (Withdrawal w : shift.withdrawals) {
            if (cardId != null && cardId.equals(w.cardId)) v += w.amount;
        }
        return v;
    }

    // ---------- Яндекс Про ----------

    private static void agg(Activity a, LinearLayout box, Shift shift, Settings st, Calc.Result r) {
        Calc.Agg g = r.agg;
        LinearLayout c = Ui.card(a);
        c.addView(Ui.h2(a, st.aggName));
        c.addView(Ui.row(a, "Баланс на начало смены", Fmt.money2(shift.balanceStart)));
        c.addView(Ui.row(a, "Баланс на конец смены", Fmt.money2(shift.balanceEnd)));
        double d = shift.balanceEnd - shift.balanceStart;
        c.addView(Ui.row(a, "Разница на балансе", signed(d), deltaColor(d)));

        if (!shift.withdrawals.isEmpty()) {
            c.addView(Ui.divider(a));
            c.addView(Ui.body(a, "Выведено"));
            for (Withdrawal w : shift.withdrawals) {
                Card card = st.cardById(w.cardId);
                double share = g.withdrawn > 0 ? w.amount * 100 / g.withdrawn : 0;
                c.addView(Ui.muted(a, (card == null ? "Карта" : card.name) + " · "
                        + Fmt.money(w.amount) + " · " + Fmt.num1(share) + "%"));
            }
            c.addView(Ui.row(a, "Комиссия за вывод", "−" + Fmt.money(g.withdrawFee), Ui.dangerColor));
            c.addView(Ui.row(a, "Остаток на балансе после вывода",
                    Fmt.money2(Math.max(0, shift.balanceEnd - g.withdrawn))));
            c.addView(Ui.muted(a, "В доход смены идёт только выведенное на карты."));
        }

        if (g.hasData()) {
            c.addView(Ui.divider(a));
            c.addView(Ui.body(a, "Удержано Яндексом"));
            c.addView(Ui.muted(a, "комиссия сервиса · " + Fmt.money(g.service)));
            c.addView(Ui.muted(a, "НДС · " + Fmt.money(g.vat)));
            c.addView(Ui.muted(a, "парк · " + Fmt.money(g.park)
                    + (g.parkPercent > 0 ? " (" + Fmt.num1(g.parkPercent) + "%)" : "")));
            c.addView(Ui.muted(a, "соц. платежи · " + Fmt.money(g.social)));
            c.addView(Ui.row(a, "Всего удержано", "−" + Fmt.money(g.deductions), Ui.dangerColor));
        }
        box.addView(c);
    }

    // ---------- расходы ----------

    private static void expenses(Activity a, LinearLayout box, Shift shift, Calc.Result r) {
        LinearLayout exp = Ui.card(a);
        exp.addView(Ui.h2(a, "Расходы"));
        if (r.expensesOther <= 0 && r.inDriver <= 0 && r.agg.withdrawFee <= 0) {
            exp.addView(Ui.muted(a, "Расходов нет."));
            for (Expense e : shift.expenses) {
                exp.addView(Ui.muted(a, e.name + " · " + Fmt.money(e.amount)));
            }
        } else {
            for (Expense e : shift.expenses) {
                exp.addView(Ui.muted(a, e.name + " · " + Fmt.money(e.amount)));
            }
            if (shift.inDriver > 0) {
                exp.addView(Ui.muted(a, "InDriver · " + Fmt.money(shift.inDriver)));
            }
            if (r.agg.withdrawFee > 0) {
                exp.addView(Ui.muted(a, "Комиссия за вывод · " + Fmt.money(r.agg.withdrawFee)));
            }
        }
        exp.addView(Ui.divider(a));
        exp.addView(Ui.row(a, "Всего расходов", Fmt.money(r.expensesTotal)));
        box.addView(exp);
    }

    // ---------- доход ----------

    private static void income(Activity a, LinearLayout box, Shift shift, Settings st, Calc.Result r) {
        Calc.Income inc = Calc.income(shift, st);

        ArrayList<String> noteParts = new ArrayList<>();
        ArrayList<String> coinParts = new ArrayList<>();
        for (Currency cur : st.enabledCurrencies()) {
            double[] v = r.cashByCurrency.get(cur.code);
            if (v == null) continue;
            double nd = v[2] - v[0];
            double cd = v[3] - v[1];
            if (Math.abs(nd) > 0.004) noteParts.add(cur.code + ": " + signedFor(cur, nd));
            if (Math.abs(cd) > 0.004) coinParts.add(cur.code + ": " + signedFor(cur, cd));
        }

        LinearLayout c = Ui.card(a);
        c.addView(Ui.h2(a, "Доход смены"));
        c.addView(Ui.row(a, "Прибыль купюрами", signed(inc.notes), deltaColor(inc.notes)));
        if (noteParts.size() > 1) c.addView(Ui.muted(a, join(noteParts)));
        c.addView(Ui.row(a, "Прибыль монетами", signed(inc.coins), deltaColor(inc.coins)));
        if (coinParts.size() > 1) c.addView(Ui.muted(a, join(coinParts)));

        String cardTitle = "Прибыль на карты (без вывода с Яндекса)";
        if (st.enabledCards().size() == 1) {
            cardTitle = "Прибыль на " + st.enabledCards().get(0).name + " (без вывода с Яндекса)";
        } else if (st.enabledCards().isEmpty()) {
            cardTitle = "Прибыль на Kaspi (без вывода с Яндекса)";
        }
        c.addView(Ui.row(a, cardTitle, signed(inc.cards), deltaColor(inc.cards)));

        c.addView(Ui.muted(a, "Прибыль на " + st.aggName + " (до вывода): "
                + signed(inc.yandexDiff) + " — справочно, в итог не входит"));
        c.addView(Ui.row(a, "Выведено с " + st.aggName + " на карты",
                Fmt.money2(inc.withdrawn)));
        c.addView(Ui.divider(a));
        c.addView(Ui.row(a, "Итого доход", Fmt.money2(inc.total),
                inc.total >= 0 ? Ui.accentColor : Ui.dangerColor));
        c.addView(Ui.row(a, "Расходы", Fmt.money2(r.expensesTotal)));
        if (st.excludeAggFuelFromProfit && r.aggFuel > 0) {
            c.addView(Ui.muted(a, "Заправка с баланса " + st.aggName
                    + " не вычитается из прибыли: " + Fmt.money2(r.aggFuel)));
        }
        double profit = Calc.netProfit(inc.total, r, st);
        c.addView(Ui.row(a, "Чистая прибыль", Fmt.money2(profit),
                profit >= 0 ? Ui.accentColor : Ui.dangerColor));
        box.addView(c);
    }

    private static String join(ArrayList<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String s : parts) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(s);
        }
        return sb.toString();
    }

    // ---------- стрелки и цвет разницы ----------

    private static String signed(double v) {
        if (Math.abs(v) < 0.005) return Fmt.money2(0);
        return (v > 0 ? "+" : "−") + Fmt.money2(Math.abs(v));
    }

    private static int deltaColor(double v) {
        if (Math.abs(v) < 0.005) return Ui.mutedColor;
        return v > 0 ? Ui.accentColor : Ui.dangerColor;
    }
}
