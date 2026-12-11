package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;

/** Журнал доходов: приход наличных, по картам, Kaspi и начислено; фильтр по датам и правка. */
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

            double cash = 0;
            for (Currency cur : st.enabledCurrencies()) {
                cash += Calc.cashSum(s.cashIncome.get(cur.code)) * cur.rate;
            }
            c.addView(row(s, "Приход наличных", cash, "cash"));
            for (final Card card : st.enabledCards()) {
                double v = s.cardIncomeFor(card.id);
                if (v == 0) continue;
                c.addView(row(s, "Приход на " + card.name, v, card.id));
            }
            c.addView(row(s, "Переводы Kaspi", s.kaspi, "kaspi"));
            c.addView(row(s, st.aggName + ": начислено", s.aggNetFact, "agg"));
            box.addView(c);
        }
    }

    private LinearLayout row(final Shift s, String label, double value, final String kind) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));

        android.widget.TextView t = Ui.body(this, label + " · " + Fmt.money2(value));
        r.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button edit = Ui.link(this, "правка", v -> edit(s, label, value, kind));
        r.addView(edit);
        return r;
    }

    private void edit(final Shift s, String label, double value, final String kind) {
        if ("cash".equals(kind)) {
            startActivity(new Intent(this, CashActivity.class)
                    .putExtra("shiftId", s.id)
                    .putExtra("mode", "income")
                    .putExtra("part", "all"));
            return;
        }
        final EditText e = Ui.number(this, "сумма, ₸");
        e.setText(Fmt.num2(value).replace(",00", ""));
        Ui.dialog(this).setTitle(label).setView(e)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double v = Fmt.parse(e.getText().toString());
                    if ("kaspi".equals(kind)) s.kaspi = v;
                    else if ("agg".equals(kind)) s.aggNetFact = v;
                    else s.cardIncome.put(kind, v);
                    s.updatedAt = System.currentTimeMillis();
                    store.save();
                    render();
                }).show();
    }
}
