package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.view.ViewGroup;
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

        // Название выбирается из справочника статей, руками не набирается.
        final String[] chosenName = {e.name};
        final Button nameBtn = Ui.ghost(this, "Статья: " + e.name, null);
        nameBtn.setOnClickListener(x -> pickItem(chosenName, nameBtn));
        v.addView(Ui.muted(this, "Статья расхода"));
        v.addView(nameBtn);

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
        final RadioGroup payGroup = PayPicker.group(this, store, e.source, e.cardId, true);
        v.addView(payGroup);

        Ui.dialog(this).setTitle("Правка расхода").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double sum = Fmt.parse(amount.getText().toString());
                    if (sum <= 0) {
                        Ui.toast(this, "Сумма должна быть больше нуля");
                        return;
                    }
                    e.name = chosenName[0];
                    e.amount = sum;
                    e.category = C.CATEGORIES[rg.getCheckedRadioButtonId() - 9000];
                    String[] src = PayPicker.read(payGroup, store);
                    e.source = src[0];
                    e.cardId = src[1];
                    r.shift.updatedAt = System.currentTimeMillis();
                    store.save();
                    render();
                }).show();
    }

    /** Список статей из настроек; «Своя» заводит новую статью. */
    private void pickItem(final String[] chosen, final Button nameBtn) {
        final java.util.List<ExpenseItem> items = store.settings.items;
        String[] names = new String[items.size() + 1];
        for (int i = 0; i < items.size(); i++) names[i] = items.get(i).name;
        names[items.size()] = "Своя статья…";

        Ui.dialog(this).setTitle("Статья расхода").setItems(names, (d, which) -> {
            if (which == items.size()) {
                final EditText e = Ui.text(this, "название статьи");
                Ui.dialog(this).setTitle("Своя статья").setView(e)
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Ок", (dd, ww) -> {
                            String n = e.getText().toString().trim();
                            if (n.isEmpty()) return;
                            ExpenseItem it = new ExpenseItem();
                            it.name = n;
                            store.settings.items.add(it);
                            store.save();
                            chosen[0] = n;
                            nameBtn.setText("Статья: " + n);
                        }).show();
            } else {
                chosen[0] = items.get(which).name;
                nameBtn.setText("Статья: " + chosen[0]);
            }
        }).show();
    }
}
