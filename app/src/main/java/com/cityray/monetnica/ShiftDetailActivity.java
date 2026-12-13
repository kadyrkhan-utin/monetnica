package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Карточка смены из журнала: тот же вид, что при закрытии смены,
 * плюс сравнение «начало — конец — разница» и все записи.
 */
public class ShiftDetailActivity extends Activity {

    private Store store;
    private Shift shift;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.findShift(getIntent().getStringExtra("shiftId"));
        if (shift == null) {
            Ui.toast(this, "Смена не найдена");
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (shift != null) render();
    }

    private void render() {
        Settings st = store.settings;
        Calc.Result r = Calc.shift(shift, st);
        box = Ui.screen(this, "Смена", -1);

        Car car = st.carById(shift.carId);
        Park park = st.parkById(shift.parkId);

        box.addView(Ui.muted(this, Fmt.dateTime(shift.startedAt) + " — "
                + (shift.closed ? Fmt.dateTime(shift.endedAt) : "не закрыта")));
        if (car != null) box.addView(Ui.muted(this, car.title()));
        if (park != null) box.addView(Ui.muted(this, "Парк: " + park.name
                + " · " + Fmt.num2(park.percent) + "%"));

        // Итог — сразу сверху, как на последнем шаге мастера закрытия.
        LinearLayout total = Ui.card(this);
        total.addView(Ui.h2(this, "Итог смены"));
        total.addView(Ui.row(this, "Доход", Fmt.money2(r.revenue)));
        total.addView(Ui.row(this, "Расходы", Fmt.money2(r.expensesTotal)));
        total.addView(Ui.row(this, "Чистая прибыль", Fmt.money2(r.profit),
                r.profit >= 0 ? Ui.accentColor : Ui.dangerColor));
        total.addView(Ui.row(this, "Пробег", Fmt.km(r.distance)));
        box.addView(total);

        comparison(r);

        LinearLayout cash = Ui.card(this);
        cash.addView(Ui.h2(this, "Наличные"));
        for (Currency cur : st.enabledCurrencies()) {
            double[] v = r.cashByCurrency.get(cur.code);
            if (v == null || (v[0] == 0 && v[1] == 0 && v[2] == 0 && v[3] == 0)) continue;
            cash.addView(Ui.muted(this, cur.code + " купюрами: " + Fmt.num2(v[0])
                    + " → " + Fmt.num2(v[2])));
            cash.addView(Ui.muted(this, cur.code + " монетами: " + Fmt.num2(v[1])
                    + " → " + Fmt.num2(v[3])));
        }
        cash.addView(Ui.row(this, "На руках на конец", Fmt.money2(r.cashEndSum)));
        cash.addView(Ui.row(this, "Было в начале", Fmt.money2(r.cashStartSum)));
        double cashDelta = r.cashEndSum - r.cashStartSum;
        cash.addView(Ui.row(this, "Изменение", signed(cashDelta), deltaColor(cashDelta)));
        cash.addView(Ui.row(this, "Приход по записям", Fmt.money2(r.incomeCash)));
        box.addView(cash);

        if (st.aggEnabled) box.addView(aggCard(r));

        box.addView(cardsCard(r));

        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        if (shift.expenses.isEmpty() && shift.inDriver <= 0) {
            exp.addView(Ui.muted(this, "Расходов нет."));
        }
        for (Expense e : shift.expenses) {
            exp.addView(Ui.row(this, e.name + " · " + C.catName(e.category),
                    Fmt.money2(e.amount)));
            exp.addView(Ui.muted(this, Fmt.time(e.at) + " · " + C.srcName(e.source)));
        }
        if (shift.inDriver > 0) exp.addView(Ui.row(this, "InDriver", Fmt.money2(shift.inDriver)));
        exp.addView(Ui.divider(this));
        exp.addView(Ui.row(this, "Всего расходов", Fmt.money2(r.expensesTotal)));
        box.addView(exp);

        fuelCard(st);

        incomeCard(st);

        Button del = Ui.danger(this, "Удалить смену", v -> Ui.confirm(this, "Удалить смену?",
                "Смена от " + Fmt.dateTime(shift.startedAt) + " и её заправки удалятся безвозвратно.",
                "Удалить", () -> {
                    store.deleteShift(shift.id);
                    finish();
                }));
        Ui.addButton(box, del);
    }

    /** Начало, конец и разница по каждому месту — то, что водитель сверяет глазами. */
    private void comparison(Calc.Result r) {
        Settings st = store.settings;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Начало и конец"));

        c.addView(Ui.body(this, "Начало"));
        c.addView(Ui.muted(this, "одометр " + String.valueOf((long) shift.odoStart)));
        double[] start = r.cashByCurrency.get("KZT");
        if (start != null) {
            c.addView(Ui.muted(this, "наличные: купюрами " + Fmt.num2(start[0])
                    + ", монетами " + Fmt.num2(start[1])));
        }
        c.addView(Ui.muted(this, "баланс " + st.aggName + " " + Fmt.money2(shift.balanceStart)));
        for (Card card : st.enabledCards()) {
            CardAmount ca = shift.card(card.id);
            if (ca == null) continue;
            c.addView(Ui.muted(this, card.name + " " + Fmt.money2(ca.start)));
        }

        c.addView(Ui.divider(this));
        c.addView(Ui.body(this, "Конец"));
        c.addView(Ui.muted(this, "одометр " + String.valueOf((long) shift.odoEnd)));
        double[] end = r.cashByCurrency.get("KZT");
        if (end != null) {
            c.addView(Ui.muted(this, "наличные: купюрами " + Fmt.num2(end[2])
                    + ", монетами " + Fmt.num2(end[3])));
        }
        c.addView(Ui.muted(this, "баланс " + st.aggName + " " + Fmt.money2(shift.balanceEnd)));
        for (Card card : st.enabledCards()) {
            CardAmount ca = shift.card(card.id);
            if (ca == null) continue;
            c.addView(Ui.muted(this, card.name + " " + Fmt.money2(ca.end)));
        }

        c.addView(Ui.divider(this));
        c.addView(Ui.body(this, "Разница"));
        c.addView(Ui.row(this, "Пробег", Fmt.km(r.distance)));
        if (start != null && end != null) {
            double notes = end[2] - start[0];
            double coins = end[3] - start[1];
            c.addView(Ui.row(this, "Наличные купюрами", signed(notes), deltaColor(notes)));
            c.addView(Ui.row(this, "Наличные монетами", signed(coins), deltaColor(coins)));
        }
        double aggDelta = shift.balanceEnd - shift.balanceStart;
        c.addView(Ui.row(this, "Баланс " + st.aggName, signed(aggDelta), deltaColor(aggDelta)));
        for (Card card : st.enabledCards()) {
            CardAmount ca = shift.card(card.id);
            if (ca == null) continue;
            double d = ca.end - ca.start;
            c.addView(Ui.row(this, card.name, signed(d), deltaColor(d)));
        }
        if (shift.aggWithdrawn > 0) {
            c.addView(Ui.muted(this, "выведено с баланса " + Fmt.money2(shift.aggWithdrawn)
                    + " — это перевод, в доход второй раз не входит"));
        }
        box.addView(c);
    }

    private LinearLayout cardsCard(Calc.Result r) {
        Settings st = store.settings;
        LinearLayout cc = Ui.card(this);
        cc.addView(Ui.h2(this, "Карты"));
        boolean any = false;
        for (Card card : st.enabledCards()) {
            CardAmount ca = shift.card(card.id);
            if (ca == null) continue;
            any = true;
            double d = ca.end - ca.start;
            cc.addView(Ui.row(this, card.name + " на конец", Fmt.money2(ca.end)));
            TextView sub = Ui.muted(this, "было " + Fmt.money2(ca.start)
                    + ", изменение " + signed(d));
            sub.setTextColor(deltaColor(d));
            cc.addView(sub);
            double income = shift.cardIncomeFor(card.id);
            if (income != 0) {
                cc.addView(Ui.muted(this, "перевели пассажиры " + Fmt.money2(income)));
            }
        }
        if (!any) cc.addView(Ui.muted(this, "Карт в смене не было."));
        return cc;
    }

    private LinearLayout aggCard(Calc.Result r) {
        Settings st = store.settings;
        Calc.Agg a = r.agg;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, st.aggName));
        c.addView(Ui.row(this, "Баланс на конец", Fmt.money2(shift.balanceEnd)));
        c.addView(Ui.row(this, "Баланс на начало", Fmt.money2(shift.balanceStart)));
        double d = shift.balanceEnd - shift.balanceStart;
        c.addView(Ui.row(this, "Изменение", signed(d), deltaColor(d)));

        if (!shift.withdrawals.isEmpty()) {
            c.addView(Ui.divider(this));
            c.addView(Ui.body(this, "Выведено"));
            for (Withdrawal w : shift.withdrawals) {
                Card card = st.cardById(w.cardId);
                c.addView(Ui.muted(this, (card == null ? "карта" : card.name)
                        + " · " + Fmt.money2(w.amount)));
            }
            if (a.withdrawFee > 0) {
                c.addView(Ui.row(this, "Комиссия за вывод",
                        "−" + Fmt.money2(a.withdrawFee), Ui.dangerColor));
            }
        }

        if (a.hasData()) {
            c.addView(Ui.divider(this));
            c.addView(Ui.body(this, "Удержано"));
            c.addView(Ui.muted(this, "комиссия сервиса · " + Fmt.money2(a.service)));
            c.addView(Ui.muted(this, "НДС · " + Fmt.money2(a.vat)));
            c.addView(Ui.muted(this, "парк · " + Fmt.money2(a.park)
                    + (a.parkPercent > 0 ? " (" + Fmt.num1(a.parkPercent) + "%)" : "")));
            c.addView(Ui.muted(this, "соц. платежи · " + Fmt.money2(a.social)));
            c.addView(Ui.row(this, "Всего удержано",
                    "−" + Fmt.money2(a.deductions), Ui.dangerColor));
        }
        return c;
    }

    private void fuelCard(Settings st) {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Заправки"));
        List<FuelEntry> entries = store.fuelForShift(shift.id);
        if (entries.isEmpty()) c.addView(Ui.muted(this, "Заправок нет."));
        for (FuelEntry f : entries) {
            FuelType t = st.fuelById(f.fuelTypeId);
            String unit = t == null ? "л" : t.unit;
            c.addView(Ui.row(this, (t == null ? "Топливо" : t.name) + " · "
                    + Fmt.num2(f.liters) + " " + unit, Fmt.money2(f.amount)));
            c.addView(Ui.muted(this, Fmt.time(f.at) + " · " + sourceName(f)
                    + (f.full ? " · до полного" : "") + " · одометр " + Fmt.num1(f.odometer)));
        }
        box.addView(c);
    }

    private void incomeCard(Settings st) {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Записи приходов"));
        int count = shift.payments.size();
        c.addView(Ui.muted(this, "всего " + count + " записей"));
        for (final Payment p : shift.payments) {
            String where = C.CASH.equals(p.source) ? "наличные" : cardName(st, p.cardId);
            c.addView(Ui.row(this, where, Fmt.money2(p.amount)));
            c.addView(Ui.muted(this, Fmt.dateTime(p.at)));
        }
        if (count == 0) c.addView(Ui.muted(this, "Записей нет."));
        box.addView(c);
    }

    private String cardName(Settings st, String id) {
        Card c = st.cardById(id);
        return c == null ? "карта" : c.name;
    }

    private String sourceName(FuelEntry f) {
        if (C.CARD.equals(f.source)) return "карта " + cardName(store.settings, f.cardId);
        if (C.AGG_BALANCE.equals(f.source)) return "баланс " + store.settings.aggName;
        return "наличные";
    }

    private String signed(double v) {
        String s = Fmt.money2(Math.abs(v));
        if (v > 0) return "+" + s;
        if (v < 0) return "−" + s;
        return s;
    }

    private int deltaColor(double v) {
        if (v > 0) return Ui.accentColor;
        if (v < 0) return Ui.dangerColor;
        return Ui.mutedColor;
    }
}
