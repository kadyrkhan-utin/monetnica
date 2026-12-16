package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.ArrayList;

/** Журнал расходов: по сменам, с итогом по каждой, правкой и удалением записи. */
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

    private void render() {
        box = Ui.screen(this, "Журнал расходов", -1);
        box.addView(filter.view(this, this::render));

        ArrayList<Shift> list = new ArrayList<>();
        for (Shift s : store.shifts) {
            if (s.draft) continue;
            if (!filter.match(s.startedAt)) continue;
            if (s.expenses.isEmpty()) continue;
            list.add(s);
        }
        java.util.Collections.sort(list, (a, b) -> Long.compare(b.startedAt, a.startedAt));

        double totalAll = 0;
        int countAll = 0;
        for (Shift s : list) {
            for (Expense e : s.expenses) totalAll += e.amount;
            countAll += s.expenses.size();
        }

        // Расходы вне смены: водитель может тратиться до начала и после закрытия смены.
        final ArrayList<Expense> off = new ArrayList<>();
        for (Expense e : store.expenses) if (filter.match(e.at)) off.add(e);
        double offSum = 0;
        for (Expense e : off) offSum += e.amount;
        totalAll += offSum;
        countAll += off.size();

        LinearLayout head = Ui.card(this);
        head.addView(Ui.h2(this, "Расходов: " + countAll));
        head.addView(Ui.row(this, "На сумму", Fmt.money2(totalAll)));
        head.addView(Ui.muted(this, "Смен с расходами: " + list.size()
                + (off.isEmpty() ? "" : " · вне смены: " + off.size())));
        box.addView(head);

        if (list.isEmpty() && off.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.muted(this, "За выбранный период расходов нет."));
            box.addView(c);
            return;
        }

        int shown = 0;
        for (final Shift s : list) {
            if (shown++ >= 30) break;

            double sum = 0;
            for (Expense e : s.expenses) sum += e.amount;

            LinearLayout c = Ui.card(this);
            c.addView(Ui.body(this, Fmt.dateTime(s.startedAt)));
            TextView total = Ui.body(this, "Итого по смене: " + Fmt.money2(sum));
            total.setTextColor(Ui.accentColor);
            c.addView(total);

            for (final Expense e : s.expenses) {
                c.addView(Ui.divider(this));
                TextView line = Ui.body(this, e.name + " · " + Fmt.money2(e.amount));
                line.setTypeface(line.getTypeface(), android.graphics.Typeface.BOLD);
                c.addView(line);
                c.addView(Ui.muted(this, Fmt.time(e.at) + " · " + C.catName(e.category)
                        + " · " + C.srcName(e.source)));

                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setGravity(Gravity.END);
                actions.addView(Ui.link(this, "Редактировать", v -> editDialog(s, e)));
                actions.addView(Ui.link(this, "Удалить", v -> Ui.confirm(this, "Удалить расход?",
                        e.name + " · " + Fmt.money2(e.amount) + "\n"
                                + Fmt.dateTime(e.at) + "\n\nПрибыль этой смены пересчитается.",
                        "Удалить", () -> {
                            s.expenses.remove(e);
                            s.updatedAt = System.currentTimeMillis();
                            store.save();
                            render();
                        })));
                c.addView(actions);
            }
            box.addView(c);
        }

        if (!off.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.body(this, "Вне смены"));
            TextView total = Ui.body(this, "Итого вне смены: " + Fmt.money2(offSum));
            total.setTextColor(Ui.accentColor);
            c.addView(total);
            for (final Expense e : off) {
                c.addView(Ui.divider(this));
                TextView line = Ui.body(this, e.name + " · " + Fmt.money2(e.amount));
                line.setTypeface(line.getTypeface(), android.graphics.Typeface.BOLD);
                c.addView(line);
                c.addView(Ui.muted(this, Fmt.dateTime(e.at) + " · " + C.catName(e.category)
                        + " · " + C.srcName(e.source)));

                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setGravity(Gravity.END);
                actions.addView(Ui.link(this, "Редактировать", v -> editDialog(null, e)));
                actions.addView(Ui.link(this, "Удалить", v -> Ui.confirm(this, "Удалить расход?",
                        e.name + " · " + Fmt.money2(e.amount) + "\n"
                                + Fmt.dateTime(e.at) + "\n\nРасход удалится из журнала.",
                        "Удалить", () -> {
                            store.expenses.remove(e);
                            store.save();
                            render();
                        })));
                c.addView(actions);
            }
            box.addView(c);
        }
    }

    private void editDialog(final Shift s, final Expense e) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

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
                    if (s != null) s.updatedAt = System.currentTimeMillis();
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
