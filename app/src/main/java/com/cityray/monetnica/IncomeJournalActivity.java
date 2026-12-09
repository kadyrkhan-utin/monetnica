package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;

/** Журнал доходов: правка оплаты от пассажиров и переводов Kaspi по сменам. */
public class IncomeJournalActivity extends Activity {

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

    private void render() {
        box = Ui.screen(this, "Журнал доходов", -1);

        ArrayList<Shift> list = new ArrayList<>();
        for (Shift s : store.shifts) if (!s.draft) list.add(s);
        java.util.Collections.sort(list, (a, b) -> Long.compare(b.startedAt, a.startedAt));

        if (list.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.muted(this, "Доходов пока нет: смены не закрывались."));
            box.addView(c);
            return;
        }

        int shown = 0;
        for (final Shift s : list) {
            if (shown++ >= 40) break;
            Calc.Result r = Calc.shift(s, store.settings);
            LinearLayout c = Ui.card(this);
            c.addView(Ui.body(this, Fmt.dateTime(s.startedAt)));
            c.addView(Ui.row(this, "Оплата от пассажиров", Fmt.money(s.aggGross)));
            c.addView(Ui.row(this, "Kaspi за смену", Fmt.money(s.kaspi)));
            c.addView(Ui.row(this, "Из " + store.settings.aggName, Fmt.money(r.appNet)));
            c.addView(Ui.link(this, "Исправить доход", v -> editIncome(s)));
            box.addView(c);
        }
    }

    private void editIncome(final Shift s) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        v.addView(Ui.muted(this, "Оплата от пассажиров, ₸"));
        final EditText gross = Ui.number(this, "0");
        if (s.aggGross > 0) gross.setText(Fmt.num1(s.aggGross));
        v.addView(gross);

        v.addView(Ui.muted(this, "Kaspi за смену, ₸"));
        final EditText kaspi = Ui.number(this, "0");
        if (s.kaspi > 0) kaspi.setText(Fmt.num1(s.kaspi));
        v.addView(kaspi);

        Ui.dialog(this).setTitle("Доход смены " + Fmt.shortDate(s.startedAt)).setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    s.aggGross = Fmt.parse(gross.getText().toString());
                    s.kaspi = Fmt.parse(kaspi.getText().toString());
                    s.updatedAt = System.currentTimeMillis();
                    store.save();
                    render();
                }).show();
    }
}
