package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

/** Журнал расходов: фильтр по датам, правка и удаление записи. */
public class ExpenseJournalActivity extends Activity {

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

    private static class Row {
        Shift shift;
        Expense expense;
    }

    private void render() {
        box = Ui.screen(this, "Журнал расходов", -1);
        box.addView(filter.view(this, this::render));

        ArrayList<Row> rows = new ArrayList<>();
        for (Shift s : store.shifts) {
            if (s.draft) continue;
            for (Expense e : s.expenses) {
                if (!filter.match(e.at)) continue;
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
        head.addView(Ui.h2(this, "Расходов: " + rows.size()));
        head.addView(Ui.row(this, "На сумму", Fmt.money2(total)));
        box.addView(head);

        if (rows.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.muted(this, "За выбранный период расходов нет."));
            box.addView(c);
            return;
        }

        int shown = 0;
        for (final Row r : rows) {
            if (shown++ >= 100) break;
            LinearLayout c = Ui.card(this);

            TextView name = Ui.body(this, r.expense.name + " · " + Fmt.money2(r.expense.amount));
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            c.addView(name);
            c.addView(Ui.muted(this, Fmt.dateTime(r.expense.at) + " · "
                    + C.catName(r.expense.category) + " · " + C.srcName(r.expense.source)));

            Button edit = Ui.link(this, "Редактировать", v -> editDialog(r));
            c.addView(edit);

            Button del = Ui.danger(this, "Удалить расход", v -> Ui.confirm(this, "Удалить расход?",
                    r.expense.name + " · " + Fmt.money2(r.expense.amount) + "\n"
                            + Fmt.dateTime(r.expense.at) + "\n\nПрибыль этой смены пересчитается.",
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

    private void editDialog(final Row r) {
        final Expense e = r.expense;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        v.addView(Ui.muted(this, "Название"));
        final EditText name = Ui.text(this, "напиток, мойка, штраф");
        name.setText(e.name);
        v.addView(name);

        v.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amount = Ui.number(this, "0");
        amount.setText(Fmt.num2(e.amount).replace(",00", ""));
        v.addView(amount);

        v.addView(Ui.muted(this, "Категория"));
        final RadioGroup rg = new RadioGroup(this);
        String[] cats = {"Автомобиль", "Водитель", "Штрафы"};
        for (int i = 0; i < cats.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(9000 + i);
            rb.setText(cats[i]);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            rg.addView(rb);
            if (C.CATEGORIES[i].equals(e.category)) rg.check(9000 + i);
        }
        v.addView(rg);

        v.addView(Ui.muted(this, "Откуда деньги"));
        final RadioGroup src = new RadioGroup(this);
        final java.util.List<Card> cards = store.settings.enabledCards();
        RadioButton cash = new RadioButton(this);
        cash.setId(9100);
        cash.setText("Наличные");
        cash.setTextColor(Ui.textColor);
        cash.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        src.addView(cash);
        if (C.CASH.equals(e.source)) src.check(9100);
        for (int i = 0; i < cards.size(); i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(9200 + i);
            rb.setText("Карта " + cards.get(i).name);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            src.addView(rb);
            if (C.CARD.equals(e.source)) src.check(9200 + i);
        }
        v.addView(src);

        Ui.dialog(this).setTitle("Правка расхода").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double sum = Fmt.parse(amount.getText().toString());
                    if (sum <= 0) {
                        Ui.toast(this, "Сумма должна быть больше нуля");
                        return;
                    }
                    String n = name.getText().toString().trim();
                    e.name = n.isEmpty() ? "Расход" : n;
                    e.amount = sum;
                    e.category = C.CATEGORIES[rg.getCheckedRadioButtonId() - 9000];
                    int checked = src.getCheckedRadioButtonId();
                    if (checked >= 9200) {
                        e.source = C.CARD;
                        e.cardId = cards.get(checked - 9200).id;
                    } else {
                        e.source = C.CASH;
                    }
                    r.shift.updatedAt = System.currentTimeMillis();
                    store.save();
                    render();
                }).show();
    }
}
