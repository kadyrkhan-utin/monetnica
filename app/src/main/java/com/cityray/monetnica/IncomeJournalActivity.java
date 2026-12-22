package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Журнал доходов: сводка по смене, каждая строка ведёт в список своих записей. */
public class IncomeJournalActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private final DateBar filter = DateBar.all();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        Settings st = store.settings;
        box = Ui.screen(this, "Журнал доходов", -1);
        box.addView(filter.view(this, this::render));

        ArrayList<Shift> list = new ArrayList<>();
        for (Shift s : store.shifts) {
            if (s.draft) continue;
            if (!filter.match(s.startedAt)) continue;
            list.add(s);
        }
        java.util.Collections.sort(list, (a, b) -> Long.compare(b.startedAt, a.startedAt));

        if (list.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.muted(this, "За выбранный период доходов нет."));
            box.addView(c);
            return;
        }

        int shown = 0;
        for (final Shift s : list) {
            if (shown++ >= 40) break;
            LinearLayout c = Ui.card(this);
            c.addView(Ui.body(this, Fmt.dateTime(s.startedAt)));

            // Наличные: отдельные записи по номиналам
            ArrayList<Payment> cash = s.cashPayments();
            double cashSum = 0, cashRate = 0;
            for (Payment p : cash) {
                double rate = st.rate(p.currency);
                cashSum += p.amount * rate;
                cashRate = rate;
            }
            c.addView(groupRow(s, "Получено наличными",
                    cash.size(), cashSum, "CASH"));

            for (final Card card : st.enabledCards()) {
                ArrayList<Payment> ps = s.cardPayments(card.id);
                if (ps.isEmpty()) continue;
                double sum = 0;
                for (Payment p : ps) sum += p.amount;
                c.addView(groupRow(s, "Перевели на " + card.name, ps.size(), sum,
                        "CARD:" + card.id));
            }

            if (s.kaspi != 0) {
                c.addView(row(s, "Kaspi: переводы (старая запись, без разбивки по картам)",
                        s.kaspi, "kaspi"));
            }

            c.addView(yandexTripsRow(s, st));

            LinkedHashMap<String, Double> byCard = new LinkedHashMap<>();
            for (Withdrawal w : s.withdrawals) {
                Double was = byCard.get(w.cardId);
                byCard.put(w.cardId, (was == null ? 0 : was) + w.amount);
            }
            for (String cardId : byCard.keySet()) {
                Card card = st.cardById(cardId);
                c.addView(groupRow(s, st.aggName + ": вывод с баланса на карту "
                                + (card == null ? "—" : card.name),
                        countWithdrawals(s, cardId), byCard.get(cardId), "WITHDRAW"));
            }

            box.addView(c);
        }
    }

    /** Поездки Яндекс Про: количество и сумма; список и правка начисления — отсюда. */
    private LinearLayout yandexTripsRow(final Shift s, final Settings st) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

        String text = st.aggName + ": поездки · " + Calc.yandexTripsCount(s) + " зап. · "
                + Fmt.money2(Calc.yandexTripsSum(s));
        r.addView(Ui.body(this, text), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.link(this, "начислено",
                v -> edit(s, st.aggName + ": начислено на баланс", s.aggNetFact, "agg")));
        r.addView(Ui.link(this, "открыть", v -> YandexUi.startList(this, s)));
        r.setOnClickListener(v -> YandexUi.startList(this, s));
        return r;
    }

    private int countWithdrawals(Shift s, String cardId) {
        int n = 0;
        for (Withdrawal w : s.withdrawals) if (w.cardId.equals(cardId)) n++;
        return n;
    }

    /** Строка со счётчиком записей: нажатие открывает список этих записей. */
    private LinearLayout groupRow(final Shift s, String label, int count, double sum,
                                  final String kind) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

        String text = label + " · " + count + " зап. · " + Fmt.money2(sum);
        android.widget.TextView t = Ui.body(this, text);
        r.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        r.addView(Ui.link(this, "открыть", v -> startActivity(new Intent(this,
                        IncomeDetailActivity.class)
                .putExtra(IncomeDetailActivity.EXTRA_SHIFT, s.id)
                .putExtra(IncomeDetailActivity.EXTRA_KIND, kind))));

        final Shift target = s;
        r.setOnClickListener(v -> startActivity(new Intent(this, IncomeDetailActivity.class)
                .putExtra(IncomeDetailActivity.EXTRA_SHIFT, target.id)
                .putExtra(IncomeDetailActivity.EXTRA_KIND, kind)));
        return r;
    }

    /** Одна сумма без списка: правится сразу. */
    private LinearLayout row(final Shift s, String label, double value, final String kind) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

        android.widget.TextView t = Ui.body(this, label + " · " + Fmt.money2(value));
        r.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.link(this, "правка", v -> edit(s, label, value, kind)));
        return r;
    }

    private void edit(final Shift s, String label, double value, final String kind) {
        final EditText e = Ui.number(this, "сумма, ₸");
        e.setText(Fmt.num2(value).replace(",00", ""));
        Ui.dialog(this).setTitle(label).setView(e)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double v = Fmt.parse(e.getText().toString());
                    if ("kaspi".equals(kind)) s.kaspi = v;
                    else if ("agg".equals(kind)) s.aggNetFact = v;
                    s.updatedAt = System.currentTimeMillis();
                    store.save();
                    render();
                }).show();
    }
}
