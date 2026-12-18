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
        box.addView(Ui.muted(this, "Шаг 7 из 7"));
        box.addView(Ui.title(this, "Проверьте перед закрытием"));
        ShiftReview.render(this, box, store, shift);

        Button back = Ui.ghost(this, "Назад", v -> {
            step--;
            render();
        });
        Button close = Ui.button(this, "Закрыть смену", v -> closeShift());
        box.addView(Ui.buttonRow(this, back, close));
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
