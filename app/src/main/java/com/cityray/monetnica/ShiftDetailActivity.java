package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import java.util.List;

/** Подробная карточка смены: всё, что записано за смену. */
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

        LinearLayout km = Ui.card(this);
        km.addView(Ui.h2(this, "Пробег и время"));
        km.addView(Ui.row(this, "Одометр на начало", String.valueOf((long) shift.odoStart)));
        km.addView(Ui.row(this, "Одометр на конец", String.valueOf((long) shift.odoEnd)));
        km.addView(Ui.row(this, "Пробег", Fmt.km(r.distance)));
        long duration = shift.closed && shift.endedAt > shift.startedAt
                ? shift.endedAt - shift.startedAt : 0;
        km.addView(Ui.row(this, "Продолжительность", duration > 0
                ? Fmt.num1(duration / 3600000.0) + " ч" : "—"));
        box.addView(km);

        LinearLayout inc = Ui.card(this);
        inc.addView(Ui.h2(this, "Доход"));
        inc.addView(Ui.row(this, "Наличными за смену", Fmt.money(r.cashRevenue)));
        inc.addView(Ui.muted(this, "на руках: " + Fmt.money2(r.cashEndSum)
                + ", было: " + Fmt.money2(r.cashStartSum)));
        double cashIn = 0;
        for (Currency c : st.enabledCurrencies()) {
            cashIn += Calc.cashSum(shift.cashIncome.get(c.code)) * c.rate;
        }
        inc.addView(Ui.row(this, "Приход наличных (записи)", Fmt.money(cashIn)));
        for (Card card : st.enabledCards()) {
            double v = shift.cardIncomeFor(card.id);
            if (v != 0) inc.addView(Ui.row(this, "Приход на " + card.name, Fmt.money(v)));
        }
        if (shift.kaspi != 0) inc.addView(Ui.row(this, "Переводы Kaspi", Fmt.money(shift.kaspi)));
        inc.addView(Ui.row(this, "Из " + st.aggName, Fmt.money2(r.appNet)));
        inc.addView(Ui.divider(this));
        inc.addView(Ui.row(this, "Всего доход", Fmt.money2(r.revenue)));
        box.addView(inc);

        if (st.aggEnabled) {
            LinearLayout agg = Ui.card(this);
            agg.addView(Ui.h2(this, "Сборы " + st.aggName));
            agg.addView(Ui.muted(this, "оплата от пассажиров: " + Fmt.money2(shift.aggGross)));
            agg.addView(Ui.muted(this, "начислено по заказам: "
                    + (shift.aggNetFact > 0 ? Fmt.money2(shift.aggNetFact) : "не введено")));
            Calc.Agg a = r.agg;
            agg.addView(Ui.muted(this, "сервис " + Fmt.money2(a.service)
                    + " · НДС " + Fmt.money2(a.vat)
                    + " · парк " + Fmt.money2(a.park)
                    + " · соц " + Fmt.money2(a.social)));
            if (a.withdrawFee > 0) {
                agg.addView(Ui.muted(this, "комиссия за вывод " + Fmt.money2(a.withdrawFee)));
            }
            agg.addView(Ui.row(this, "Всего сборов",
                    Fmt.money2(a.deductions + a.withdrawFee), Ui.dangerColor));
            agg.addView(Ui.divider(this));
            agg.addView(Ui.row(this, "Баланс на начало", Fmt.money2(shift.balanceStart)));
            agg.addView(Ui.row(this, "Баланс на конец", Fmt.money2(shift.balanceEnd)));
            agg.addView(Ui.row(this, "Изменение баланса",
                    Fmt.money2(shift.balanceEnd - shift.balanceStart)));
            if (shift.aggWithdrawn > 0) {
                agg.addView(Ui.row(this, "Выведено на карты", Fmt.money2(shift.aggWithdrawn)));
                for (Withdrawal w : shift.withdrawals) {
                    Card card = st.cardById(w.cardId);
                    agg.addView(Ui.muted(this, "  " + (card == null ? "карта" : card.name)
                            + " · " + Fmt.money2(w.amount)));
                }
            }
            box.addView(agg);
        }

        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        if (shift.expenses.isEmpty()) {
            exp.addView(Ui.muted(this, "Расходов нет."));
        }
        for (Expense e : shift.expenses) {
            exp.addView(Ui.row(this, e.name + " · " + C.catName(e.category),
                    Fmt.money2(e.amount)));
            exp.addView(Ui.muted(this, Fmt.time(e.at) + " · " + C.srcName(e.source)));
        }
        exp.addView(Ui.divider(this));
        exp.addView(Ui.row(this, "Всего расходов", Fmt.money2(r.expensesTotal)));
        box.addView(exp);

        LinearLayout fuel = Ui.card(this);
        fuel.addView(Ui.h2(this, "Заправки"));
        List<FuelEntry> entries = store.fuelForShift(shift.id);
        if (entries.isEmpty()) fuel.addView(Ui.muted(this, "Заправок нет."));
        for (FuelEntry f : entries) {
            FuelType t = st.fuelById(f.fuelTypeId);
            String unit = t == null ? "л" : t.unit;
            fuel.addView(Ui.row(this, (t == null ? "Топливо" : t.name) + " · "
                    + Fmt.num2(f.liters) + " " + unit, Fmt.money2(f.amount)));
            fuel.addView(Ui.muted(this, Fmt.time(f.at) + " · " + sourceName(f)
                    + (f.full ? " · до полного" : "") + " · одометр " + Fmt.num1(f.odometer)));
        }
        box.addView(fuel);

        LinearLayout money = Ui.card(this);
        money.addView(Ui.h2(this, "Деньги по местам"));
        money.addView(Ui.row(this, "Kaspi начало", Fmt.money2(shift.kaspiStart)));
        money.addView(Ui.row(this, "Kaspi конец", Fmt.money2(shift.kaspiEnd)));
        for (Card card : st.enabledCards()) {
            CardAmount ca = shift.card(card.id);
            if (ca == null) continue;
            money.addView(Ui.row(this, card.name, Fmt.money2(ca.start)
                    + " → " + Fmt.money2(ca.end)));
        }
        box.addView(money);

        LinearLayout total = Ui.card(this);
        total.addView(Ui.row(this, "Доход", Fmt.money2(r.revenue)));
        total.addView(Ui.row(this, "Расходы", Fmt.money2(r.expensesTotal)));
        total.addView(Ui.row(this, "Чистая прибыль", Fmt.money2(r.profit),
                r.profit >= 0 ? Ui.accentColor : Ui.dangerColor));
        box.addView(total);

        android.widget.Button del = Ui.danger(this, "Удалить смену", v -> Ui.confirm(this,
                "Удалить смену?",
                "Смена от " + Fmt.dateTime(shift.startedAt) + " и её заправки удалятся безвозвратно.",
                "Удалить", () -> {
                    store.deleteShift(shift.id);
                    finish();
                }));
        Ui.addButton(box, del);
    }

    private String sourceName(FuelEntry f) {
        if (C.CARD.equals(f.source)) {
            Card c = store.settings.cardById(f.cardId);
            return c == null ? "карта" : "карта " + c.name;
        }
        if (C.AGG_BALANCE.equals(f.source)) return "баланс " + store.settings.aggName;
        return "наличные";
    }
}
