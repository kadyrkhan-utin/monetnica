package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Мастер закрытия смены: одометр → купюры → монеты → баланс Яндекс Про и вывод →
 * карты → проверка и закрытие. Никакой аналитики до последнего шага: только фиксация.
 */
public class ShiftCloseActivity extends Activity {

    private static final int REQ_NOTES = 41;
    private static final int REQ_COINS = 42;
    private static final int REQ_WITHDRAW = 43;

    private Store store;
    private Shift shift;
    private LinearLayout box;
    private int step = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.findShift(getIntent().getStringExtra("shiftId"));
        if (shift == null) {
            Ui.toast(this, "Смена не найдена");
            finish();
            return;
        }
        if (b != null) step = b.getInt("step", 0);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("step", step);
    }

    @Override
    protected void onPause() {
        super.onPause();
        store.save();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        box = Ui.screen(this, "Закрытие смены", -1);
        switch (step) {
            case 0:
                stepOdometer();
                break;
            case 1:
                stepNotes();
                break;
            case 2:
                stepCoins();
                break;
            case 3:
                stepBalance();
                break;
            case 4:
                stepWithdraw();
                break;
            case 5:
                stepCards();
                break;
            default:
                stepReview();
                break;
        }
    }

    private void header(String title, String hint) {
        box.addView(Ui.muted(this, "Шаг " + (step + 1) + " из 7"));
        box.addView(Ui.title(this, title));
        TextView h = Ui.muted(this, hint);
        h.setPadding(0, 0, 0, Ui.dp(this, 8));
        box.addView(h);
    }

    private void nav(Runnable onNext) {
        Button back = Ui.ghost(this, "Назад", v -> {
            if (step == 0) finish();
            else {
                step--;
                render();
            }
        });
        Button next = Ui.button(this, "Дальше", v -> {
            if (onNext != null) onNext.run();
            step++;
            store.save();
            render();
        });
        box.addView(Ui.buttonRow(this, back, next));
    }

    // ---------- 1 ----------

    private void stepOdometer() {
        header("Одометр на конец", "Целое число километров, как на приборке.");
        LinearLayout c = Ui.card(this);
        c.addView(Ui.row(this, "На начало смены", Fmt.km(shift.odoStart)));
        final EditText e = Ui.number(this, "например 128612");
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if (shift.odoEnd > 0) e.setText(String.valueOf((long) shift.odoEnd));
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                shift.odoEnd = Math.round(Fmt.parse(s.toString()));
            }
        });
        c.addView(e);
        box.addView(c);

        nav(() -> {
            if (shift.odoEnd < shift.odoStart || shift.odoEnd <= 0) {
                Ui.toast(this, "Одометр меньше, чем в начале смены");
                step--;
            }
        });
    }

    // ---------- 2-3 ----------

    private void stepNotes() {
        header("Купюры", "Сколько купюр на руках сейчас.");
        cashCard(true);
        nav(null);
    }

    private void stepCoins() {
        header("Монеты", "Сколько монет на руках сейчас.");
        cashCard(false);
        nav(null);
    }

    private void cashCard(final boolean notes) {
        Settings st = store.settings;
        LinearLayout c = Ui.card(this);
        for (Currency cur : st.enabledCurrencies()) {
            LinkedHashMap<Integer, Integer> m = shift.cash(cur.code, true);
            double v = notes ? Calc.notesSum(m, cur) : Calc.coinsSum(m, cur);
            c.addView(Ui.row(this, cur.code + " · " + (notes ? "купюры" : "монеты"),
                    Fmt.num(v) + " " + cur.symbol));
        }
        c.addView(Ui.row(this, "Всего наличными", Fmt.money(Calc.cashKzt(shift, true, st))));
        Button count = Ui.ghost(this, notes ? "Посчитать купюры" : "Посчитать монеты",
                v -> openCash(notes));
        Ui.addButton(c, count);
        box.addView(c);
    }

    private void openCash(boolean notes) {
        Intent i = new Intent(this, CashActivity.class);
        i.putExtra("shiftId", shift.id);
        i.putExtra("mode", "end");
        i.putExtra("part", notes ? "notes" : "coins");
        startActivityForResult(i, notes ? REQ_NOTES : REQ_COINS);
    }

    // ---------- 4 ----------

    private void stepBalance() {
        header("Яндекс Про", "Сколько денег на балансе сейчас. Выводить или нет — следующий шаг.");

        LinearLayout c = Ui.card(this);
        final EditText e = Ui.number(this, "баланс на конец, ₸");
        if (shift.balanceEnd > 0) e.setText(Fmt.num1(shift.balanceEnd));
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                shift.balanceEnd = Fmt.parse(s.toString());
            }
        });
        c.addView(e);
        c.addView(Ui.muted(this, "Это только фиксация остатка. Пополнение InDriver вносится расходом."));
        box.addView(c);
        nav(null);
    }

    // ---------- 5. вывод ----------

    private void stepWithdraw() {
        header("Вывод денег", "Будешь выводить на карту? Если нет — деньги останутся на балансе.");

        LinearLayout w = Ui.card(this);
        w.addView(Ui.row(this, "На балансе", Fmt.money(shift.balanceEnd)));

        if (shift.withdrawals.isEmpty()) {
            w.addView(Ui.muted(this, "Выводов пока нет."));
        } else {
            w.addView(Ui.divider(this));
            for (Withdrawal wd : shift.withdrawals) {
                Card card = store.settings.cardById(wd.cardId);
                w.addView(Ui.row(this, card == null ? "Карта" : card.name, Fmt.money(wd.amount)));
            }
            w.addView(Ui.row(this, "Всего выведено", Fmt.money(shift.aggWithdrawn)));
        }

        Button yes = Ui.button(this, "Да, вывести", v -> startActivityForResult(
                new Intent(this, WithdrawActivity.class).putExtra("shiftId", shift.id), REQ_WITHDRAW));
        Button no = Ui.ghost(this, "Нет, дальше", v -> {
            step = 5;
            store.save();
            render();
        });
        box.addView(Ui.buttonRow(this, yes, no));
        box.addView(w);
    }

    // ---------- 5 ----------

    private void stepCards() {
        header("Карты", "Сверьте с банком и впишите, сколько на каждой карте на конец смены.");
        final List<Card> cards = store.settings.enabledCards();
        LinearLayout c = Ui.card(this);
        if (cards.isEmpty()) {
            c.addView(Ui.muted(this, "Карт нет — шаг пропускается."));
        }
        for (Card card : cards) {
            CardAmount ca = shift.cardOrCreate(card.id);
            c.addView(Ui.row(this, card.name + " · на начало", Fmt.money(ca.start)));
            EditText e = Ui.number(this, "на конец, ₸");
            if (ca.end > 0) e.setText(Fmt.num1(ca.end));
            final CardAmount target = ca;
            e.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                }

                public void onTextChanged(CharSequence s, int a, int b, int c) {
                }

                public void afterTextChanged(Editable s) {
                    target.end = Fmt.parse(s.toString());
                }
            });
            c.addView(e);
        }
        box.addView(c);
        nav(null);
    }

    // ---------- 6 ----------

    private void stepReview() {
        Settings st = store.settings;
        Calc.Result r = Calc.shift(shift, st);

        box.addView(Ui.muted(this, "Шаг 7 из 7"));
        box.addView(Ui.title(this, "Проверьте перед закрытием"));

        LinearLayout odo = Ui.card(this);
        odo.addView(Ui.h2(this, "Пробег"));
        odo.addView(Ui.row(this, "Одометр на конец", String.valueOf((long) shift.odoEnd)));
        odo.addView(Ui.row(this, "Одометр на начало", String.valueOf((long) shift.odoStart)));
        odo.addView(Ui.row(this, "Пробег за смену", Fmt.km(r.distance), Ui.accentColor));
        box.addView(odo);

        LinearLayout cash = Ui.card(this);
        cash.addView(Ui.h2(this, "Наличные"));
        for (Currency cur : st.enabledCurrencies()) {
            double[] v = r.cashByCurrency.get(cur.code);
            if (v == null || (v[2] == 0 && v[3] == 0)) continue;
            cash.addView(Ui.row(this, cur.code + " купюрами", Fmt.num(v[2]) + " " + cur.symbol));
            cash.addView(Ui.row(this, cur.code + " монетами", Fmt.num(v[3]) + " " + cur.symbol));
        }
        cash.addView(Ui.row(this, "Всего на руках", Fmt.money(r.cashEndSum)));
        cash.addView(Ui.row(this, "Было в начале", Fmt.money(r.cashStartSum)));
        double cashDelta = r.cashEndSum - r.cashStartSum;
        cash.addView(Ui.row(this, "Изменение", signed(cashDelta), color(deltaColor(cashDelta))));
        box.addView(cash);

        // Kaspi показываем отдельно только если это не карта из настроек
        // и по нему есть движение: иначе блок дублирует карты.
        boolean kaspiIsCard = false;
        for (Card c : st.enabledCards()) if (c.name.toLowerCase().contains("kaspi")) kaspiIsCard = true;
        if (!kaspiIsCard && (shift.kaspi != 0 || shift.kaspiStart != 0 || shift.kaspiEnd != 0)) {
            LinearLayout kaspi = Ui.card(this);
            kaspi.addView(Ui.h2(this, "Kaspi"));
            kaspi.addView(Ui.row(this, "На начало", Fmt.money2(shift.kaspiStart)));
            kaspi.addView(Ui.row(this, "На конец", Fmt.money2(shift.kaspiEnd)));
            kaspi.addView(Ui.row(this, "Изменение", signed(r.kaspiDelta), color(deltaColor(r.kaspiDelta))));
            if (shift.kaspi > 0) {
                kaspi.addView(Ui.row(this, "Переводы за смену", Fmt.money(shift.kaspi)));
            }
            box.addView(kaspi);
        }

        List<Card> cards = st.enabledCards();
        if (!cards.isEmpty()) {
            LinearLayout cc = Ui.card(this);
            cc.addView(Ui.h2(this, "Карты"));
            for (Card card : cards) {
                CardAmount ca = shift.card(card.id);
                if (ca == null) continue;
                double d = ca.end - ca.start;
                cc.addView(Ui.row(this, card.name + " на конец", Fmt.money2(ca.end)));
                TextView sub = Ui.muted(this, "было " + Fmt.money2(ca.start)
                        + ", изменение " + signed(d));
                sub.setTextColor(deltaColor(d));
                cc.addView(sub);
            }
            box.addView(cc);
        }

        if (st.aggEnabled) {
            box.addView(aggCard(r));
        }

        LinearLayout exp = Ui.card(this);
        exp.addView(Ui.h2(this, "Расходы"));
        if (r.expensesOther <= 0 && r.inDriver <= 0 && r.agg.withdrawFee <= 0) {
            exp.addView(Ui.muted(this, "Расходов нет."));
            for (Expense e : shift.expenses) {
                exp.addView(Ui.muted(this, e.name + " · " + Fmt.money(e.amount)));
            }
        } else {
            for (Expense e : shift.expenses) {
                exp.addView(Ui.muted(this, e.name + " · " + Fmt.money(e.amount)));
            }
            if (shift.inDriver > 0) {
                exp.addView(Ui.muted(this, "InDriver · " + Fmt.money(shift.inDriver)));
            }
            if (r.agg.withdrawFee > 0) {
                exp.addView(Ui.muted(this, "Комиссия за вывод · " + Fmt.money(r.agg.withdrawFee)));
            }
        }
        exp.addView(Ui.divider(this));
        exp.addView(Ui.row(this, "Всего расходов", Fmt.money(r.expensesTotal)));
        box.addView(exp);

        LinearLayout total = Ui.card(this);
        total.addView(Ui.row(this, "Доход", Fmt.money(r.revenue)));
        total.addView(Ui.row(this, "Чистая прибыль", Fmt.money(r.profit),
                r.profit >= 0 ? Ui.accentColor : Ui.dangerColor));
        box.addView(total);

        Button back = Ui.ghost(this, "Назад", v -> {
            step--;
            render();
        });
        Button close = Ui.button(this, "Закрыть смену", v -> closeShift());
        box.addView(Ui.buttonRow(this, back, close));
    }

    private LinearLayout aggCard(Calc.Result r) {
        Calc.Agg a = r.agg;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Яндекс Про"));
        c.addView(Ui.row(this, "Баланс на конец", Fmt.money(shift.balanceEnd)));
        c.addView(Ui.row(this, "Баланс на начало", Fmt.money(shift.balanceStart)));
        double d = shift.balanceEnd - shift.balanceStart;
        c.addView(Ui.row(this, "Изменение", signed(d), color(deltaColor(d))));

        if (!shift.withdrawals.isEmpty()) {
            c.addView(Ui.divider(this));
            c.addView(Ui.body(this, "Выведено"));
            for (Withdrawal w : shift.withdrawals) {
                Card card = store.settings.cardById(w.cardId);
                double share = a.withdrawn > 0 ? w.amount * 100 / a.withdrawn : 0;
                c.addView(Ui.muted(this, (card == null ? "Карта" : card.name) + " · "
                        + Fmt.money(w.amount) + " · " + Fmt.num1(share) + "%"));
            }
            c.addView(Ui.row(this, "Комиссия за вывод", "−" + Fmt.money(a.withdrawFee), Ui.dangerColor));
            c.addView(Ui.row(this, "Поступит на карты", Fmt.money2(a.withdrawn)));
        }

        if (a.hasData()) {
            c.addView(Ui.divider(this));
            c.addView(Ui.body(this, "Удержано Яндексом"));
            c.addView(Ui.muted(this, "комиссия сервиса · " + Fmt.money(a.service)));
            c.addView(Ui.muted(this, "НДС · " + Fmt.money(a.vat)));
            c.addView(Ui.muted(this, "парк · " + Fmt.money(a.park)
                    + (a.parkPercent > 0 ? " (" + Fmt.num1(a.parkPercent) + "%)" : "")));
            c.addView(Ui.muted(this, "соц. платежи · " + Fmt.money(a.social)));
            c.addView(Ui.row(this, "Всего удержано", "−" + Fmt.money(a.deductions), Ui.dangerColor));
        }
        return c;
    }

    private static String signed(double v) {
        if (Math.abs(v) < 0.5) return "0\u00A0₸";
        return (v > 0 ? "+" : "−") + Fmt.money(Math.abs(v));
    }

    private static int deltaColor(double v) {
        if (Math.abs(v) < 0.5) return Ui.mutedColor;
        return v > 0 ? Ui.accentColor : Ui.dangerColor;
    }

    private static int color(int c) {
        return c;
    }

    private void closeShift() {
        shift.closed = true;
        shift.endedAt = System.currentTimeMillis();
        shift.updatedAt = System.currentTimeMillis();
        // Смена закрыта с паузы: последнюю паузу закрываем на конечном одометре,
        // иначе пробег паузы пропадёт и в «личный» не попадёт.
        if (shift.paused) {
            if (!shift.pauses.isEmpty()) {
                Pause p = shift.pauses.get(shift.pauses.size() - 1);
                p.toAt = shift.endedAt;
                p.toOdo = shift.odoEnd;
            }
            shift.paused = false;
            shift.pauseOdo = 0;
        }
        shift.recalcWithdrawn();
        store.save();
        Widgets.refresh(this);
        // CLEAR_TOP: вернуть уже открытую вкладку «Смена» вместо нового экземпляра.
        // Иначе после «Готово» на экране итога снова открывался тот же экран.
        Intent i = new Intent(this, ShiftActivity.class).putExtra("shiftId", shift.id);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }

    // ---------- результаты ----------

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK) return;
        if (req == REQ_WITHDRAW) {
            step = 4;
            shift.recalcWithdrawn();
            render();
            return;
        }
        store.save();
        if (req == REQ_NOTES) {
            step = 2;
            render();
        } else if (req == REQ_COINS) {
            step = 3;
            render();
        }
    }
}
