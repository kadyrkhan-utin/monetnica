package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Карточка смены из журнала: блоки по видам данных — одометр, купюры, монеты,
 * Яндекс Про, банковские карты, расходы, заправки, записи приходов.
 * В каждом блоке начало, конец и разница, чтобы не считать в уме.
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

        LinearLayout total = Ui.card(this);
        total.addView(Ui.h2(this, "Итог смены"));
        total.addView(Ui.row(this, "Доход", Fmt.money2(r.revenue)));
        total.addView(Ui.row(this, "Расходы", Fmt.money2(r.expensesTotal)));
        total.addView(Ui.row(this, "Чистая прибыль", Fmt.money2(r.profit),
                r.profit >= 0 ? Ui.accentColor : Ui.dangerColor));
        box.addView(total);

        odometerCard(r);

        for (Currency cur : st.enabledCurrencies()) {
            cashCard(cur, true);
            cashCard(cur, false);
        }

        if (st.aggEnabled || shift.balanceStart != 0 || shift.balanceEnd != 0
                || !shift.withdrawals.isEmpty()) {
            aggCard(r);
        }

        for (Card card : st.enabledCards()) cardsCard(card);

        if (shift.kaspiStart != 0 || shift.kaspiEnd != 0 || shift.kaspi != 0) {
            kaspiLegacyCard();
        }

        expensesCard(r);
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

    // ---------- одометр ----------

    private void odometerCard(Calc.Result r) {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Одометр"));
        c.addView(Ui.row(this, "На начало смены", String.valueOf((long) shift.odoStart)));
        c.addView(Ui.row(this, "На конец смены", String.valueOf((long) shift.odoEnd)));
        c.addView(Ui.row(this, "Пробег", Fmt.km(r.distance), Ui.accentColor));
        if (r.pausedDistance > 0) {
            c.addView(Ui.muted(this, "вне заказов (паузы): " + Fmt.km(r.pausedDistance)
                    + ", по заказам: " + Fmt.km(r.driveDistance)));
        }
        box.addView(c);
    }

    // ---------- купюры и монеты ----------

    private boolean isNote(Currency c, int d) {
        return c.notes.contains(d) || (!c.coins.contains(d) && d >= 500);
    }

    private void cashCard(Currency cur, boolean notes) {
        LinkedHashMap<Integer, Integer> start = shift.cash(cur.code, false);
        LinkedHashMap<Integer, Integer> end = shift.cash(cur.code, true);

        if (!hasKind(start, cur, notes) && !hasKind(end, cur, notes)) return;

        String title = (notes ? "Купюры" : "Монеты");
        if (!"KZT".equals(cur.code)) title += " (" + cur.code + ")";

        long startSum = kindSum(start, cur, notes);
        long endSum = kindSum(end, cur, notes);
        long delta = endSum - startSum;

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, title));

        c.addView(Ui.body(this, "На начало смены итог: " + moneyFor(cur, startSum)));
        String sb = breakdown(start, cur, notes);
        if (!sb.isEmpty()) c.addView(Ui.muted(this, sb));

        c.addView(Ui.body(this, "На конец смены итог: " + moneyFor(cur, endSum)));
        String eb = breakdown(end, cur, notes);
        if (!eb.isEmpty()) c.addView(Ui.muted(this, eb));

        c.addView(Ui.row(this, notes ? "Итог по купюрам" : "Итог по монетам",
                signedFor(cur, delta), deltaColor(delta)));
        box.addView(c);
    }

    private String moneyFor(Currency cur, double v) {
        return "KZT".equals(cur.code) ? Fmt.money2(v) : Fmt.num2(v) + " " + cur.symbol;
    }

    private String signedFor(Currency cur, double v) {
        String s = moneyFor(cur, Math.abs(v));
        if (v > 0) return "+" + s;
        if (v < 0) return "−" + s;
        return s;
    }

    private boolean hasKind(LinkedHashMap<Integer, Integer> map, Currency cur, boolean notes) {
        for (int d : map.keySet()) {
            Integer v = map.get(d);
            if (v == null || v <= 0) continue;
            if (isNote(cur, d) == notes) return true;
        }
        return false;
    }

    private long kindSum(LinkedHashMap<Integer, Integer> map, Currency cur, boolean notes) {
        long sum = 0;
        for (int d : map.keySet()) {
            Integer v = map.get(d);
            if (v == null || v <= 0) continue;
            if (isNote(cur, d) == notes) sum += (long) d * v;
        }
        return sum;
    }

    /** «5000×1=5000, 1000×1=1000, 500×3=1500» — от крупных к мелким. */
    private String breakdown(LinkedHashMap<Integer, Integer> map, Currency cur,
                             boolean notes) {
        ArrayList<Integer> denoms = new ArrayList<>(map.keySet());
        Collections.sort(denoms, Collections.reverseOrder());
        StringBuilder sb = new StringBuilder();
        for (int d : denoms) {
            Integer v = map.get(d);
            if (v == null || v <= 0) continue;
            if (isNote(cur, d) != notes) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(Fmt.num(d)).append("×").append(v).append("=").append(Fmt.num((long) d * v));
        }
        return sb.toString();
    }

    // ---------- Яндекс Про ----------

    private void aggCard(Calc.Result r) {
        Settings st = store.settings;
        Calc.Agg a = r.agg;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, st.aggName));

        c.addView(Ui.row(this, "Баланс на начало смены", Fmt.money2(shift.balanceStart)));
        c.addView(Ui.row(this, "Баланс на конец смены", Fmt.money2(shift.balanceEnd)));
        double d = shift.balanceEnd - shift.balanceStart;
        c.addView(Ui.row(this, "Разница на балансе", signed(d), deltaColor(d)));

        LinkedHashMap<String, Double> byCard = new LinkedHashMap<>();
        double withdrawn = 0;
        for (Withdrawal w : shift.withdrawals) {
            Double was = byCard.get(w.cardId);
            byCard.put(w.cardId, (was == null ? 0 : was) + w.amount);
            withdrawn += w.amount;
        }
        for (String cardId : byCard.keySet()) {
            Card card = st.cardById(cardId);
            c.addView(Ui.row(this, "Выведено на карту "
                            + (card == null ? "—" : card.name),
                    Fmt.money2(byCard.get(cardId))));
        }
        if (withdrawn > 0) {
            if (a.withdrawFee > 0) {
                c.addView(Ui.row(this, "Комиссия за вывод", Fmt.money2(a.withdrawFee)));
            }
            double after = shift.balanceEnd - withdrawn;
            if (after < 0) after = 0;
            c.addView(Ui.row(this, "Остаток баланса после вывода", Fmt.money2(after)));
        }
        box.addView(c);
    }

    // ---------- карты ----------

    private void cardsCard(final Card card) {
        CardAmount ca = shift.card(card.id);
        if (ca == null) return;

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Карта " + card.name));
        c.addView(Ui.row(this, "Остаток на начало смены", Fmt.money2(ca.start)));
        c.addView(Ui.row(this, "Остаток на конец смены", Fmt.money2(ca.end)));
        double d = ca.end - ca.start;
        c.addView(Ui.row(this, "Разница остатка", signed(d), deltaColor(d)));
        double income = shift.cardIncomeFor(card.id);
        if (income != 0) {
            c.addView(Ui.muted(this, "перевели пассажиры: " + Fmt.money2(income)));
        }
        box.addView(c);
    }

    private void kaspiLegacyCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Kaspi"));
        c.addView(Ui.row(this, "Остаток на начало смены", Fmt.money2(shift.kaspiStart)));
        c.addView(Ui.row(this, "Остаток на конец смены", Fmt.money2(shift.kaspiEnd)));
        double d = shift.kaspiEnd - shift.kaspiStart;
        c.addView(Ui.row(this, "Разница остатка", signed(d), deltaColor(d)));
        if (shift.kaspi != 0) c.addView(Ui.muted(this, "переводы: " + Fmt.money2(shift.kaspi)));
        box.addView(c);
    }

    // ---------- расходы ----------

    private void expensesCard(Calc.Result r) {
        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        if (shift.expenses.isEmpty() && shift.inDriver <= 0) {
            exp.addView(Ui.muted(this, "Расходов нет."));
            box.addView(exp);
            return;
        }

        double car = 0, driver = 0, fine = 0;
        for (Expense e : shift.expenses) {
            exp.addView(Ui.row(this, e.name + " · " + C.catName(e.category),
                    Fmt.money2(e.amount)));
            exp.addView(Ui.muted(this, Fmt.time(e.at) + " · " + C.srcName(e.source)));
            if (C.CAR.equals(e.category)) car += e.amount;
            else if (C.DRIVER.equals(e.category)) driver += e.amount;
            else if (C.FINE.equals(e.category)) fine += e.amount;
        }
        if (shift.inDriver > 0) exp.addView(Ui.row(this, "InDriver", Fmt.money2(shift.inDriver)));

        exp.addView(Ui.divider(this));
        if (car > 0) exp.addView(Ui.muted(this, "Автомобиль: " + Fmt.money2(car)));
        if (driver > 0) exp.addView(Ui.muted(this, "Водитель: " + Fmt.money2(driver)));
        if (fine > 0) exp.addView(Ui.muted(this, "Штрафы: " + Fmt.money2(fine)));
        exp.addView(Ui.row(this, "Всего расходов", Fmt.money2(r.expensesTotal)));
        box.addView(exp);
    }

    // ---------- заправки ----------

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

    // ---------- записи приходов ----------

    private void incomeCard(Settings st) {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Записи приходов"));
        c.addView(Ui.muted(this, "всего " + shift.payments.size() + " записей"));
        for (Payment p : shift.payments) {
            String where = C.CASH.equals(p.source) ? "наличные" : cardName(p.cardId);
            c.addView(Ui.row(this, where, Fmt.money2(p.amount)));
            c.addView(Ui.muted(this, Fmt.dateTime(p.at)));
        }
        if (shift.payments.isEmpty()) c.addView(Ui.muted(this, "Записей нет."));
        box.addView(c);
    }

    private String cardName(String id) {
        Card c = store.settings.cardById(id);
        return c == null ? "карта" : c.name;
    }

    private String sourceName(FuelEntry f) {
        if (C.CARD.equals(f.source)) return "карта " + cardName(f.cardId);
        if (C.AGG_BALANCE.equals(f.source)) return "баланс " + store.settings.aggName;
        if (C.NONE.equals(f.source)) return "не платил";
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
