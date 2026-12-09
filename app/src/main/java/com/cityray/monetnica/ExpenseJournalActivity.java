package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

/** Журнал расходов: все траты за все смены, с датой и удалением. */
public class ExpenseJournalActivity extends Activity {

    private Store store;
    private LinearLayout box;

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

    private static class Row {
        Shift shift;
        Expense expense;
    }

    private void render() {
        box = Ui.screen(this, "Журнал расходов", -1);

        ArrayList<Row> rows = new ArrayList<>();
        for (Shift s : store.shifts) {
            if (s.draft) continue;
            for (Expense e : s.expenses) {
                Row r = new Row();
                r.shift = s;
                r.expense = e;
                rows.add(r);
            }
        }
        Collections.sort(rows, new Comparator<Row>() {
            @Override
            public int compare(Row a, Row b) {
                return Long.compare(b.expense.at, a.expense.at);
            }
        });

        double total = 0;
        for (Row r : rows) total += r.expense.amount;

        LinearLayout head = Ui.card(this);
        head.addView(Ui.h2(this, "Расходов всего: " + rows.size()));
        head.addView(Ui.row(this, "На сумму", Fmt.money(total)));
        box.addView(head);

        if (rows.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.muted(this, "Расходов пока нет."));
            box.addView(c);
            return;
        }

        int shown = 0;
        for (final Row r : rows) {
            if (shown++ >= 80) break;
            LinearLayout c = Ui.card(this);

            TextView name = Ui.body(this, r.expense.name + " · " + Fmt.money(r.expense.amount));
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            c.addView(name);
            c.addView(Ui.muted(this, Fmt.dateTime(r.expense.at) + " · " + C.catName(r.expense.category)
                    + " · " + C.srcName(r.expense.source)));
            c.addView(Ui.muted(this, "Смена от " + Fmt.dateTime(r.shift.startedAt)));

            Button del = Ui.danger(this, "Удалить расход", v -> Ui.confirm(this, "Удалить расход?",
                    r.expense.name + " · " + Fmt.money(r.expense.amount)
                            + "\n" + Fmt.dateTime(r.expense.at)
                            + "\n\nПрибыль этой смены пересчитается.",
                    "Удалить", () -> {
                        r.shift.expenses.remove(r.expense);
                        r.shift.updatedAt = System.currentTimeMillis();
                        store.save();
                        render();
                    }));
            Ui.addButton(c, del);
            box.addView(c);
        }
    }
}
