package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;

/** Отдельное окно добавления расхода: открывается виджетом. */
public class QuickExpenseActivity extends Activity {

    private Store store;
    private Shift shift;
    private LinearLayout box;
    private String chosenName = "";
    private String chosenCategory = C.DRIVER;
    private Button nameBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.activeShift();
        if (!store.settings.items.isEmpty()) {
            chosenName = store.settings.items.get(0).name;
            chosenCategory = store.settings.items.get(0).category;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        box = Ui.screen(this, "Расход", -1);

        if (shift == null) {
            box.addView(Ui.muted(this, "Смена не начата. Расход записывается внутрь смены, "
                    + "чтобы он вошёл в прибыль."));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(box, start);
            return;
        }

        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Что потратил"));

        nameBtn = Ui.ghost(this, "Статья: " + chosenName, null);
        nameBtn.setOnClickListener(v -> pickItem());
        c.addView(nameBtn);

        c.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amount = Ui.number(this, "0");
        c.addView(amount);

        c.addView(Ui.muted(this, "Откуда деньги"));
        final RadioGroup payGroup = PayPicker.group(this, store, C.CASH, "", true);
        c.addView(payGroup);
        box.addView(c);

        Button save = Ui.button(this, "Сохранить", v -> save(amount, payGroup));
        Ui.addButton(box, save);

        Button open = Ui.ghost(this, "Открыть программу",
                v -> startActivity(new Intent(this, MainActivity.class)));
        Ui.addButton(box, open);
    }

    private void pickItem() {
        final java.util.List<ExpenseItem> items = store.settings.items;
        String[] names = new String[items.size() + 1];
        for (int i = 0; i < items.size(); i++) names[i] = items.get(i).name;
        names[items.size()] = "Своя статья…";

        Ui.dialog(this).setTitle("Статья расхода").setItems(names, (d, which) -> {
            if (which == items.size()) {
                final EditText e = Ui.text(this, "название");
                Ui.dialog(this).setTitle("Своя статья").setView(e)
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Ок", (dd, w) -> {
                            String n = e.getText().toString().trim();
                            if (n.isEmpty()) return;
                            ExpenseItem it = new ExpenseItem();
                            it.name = n;
                            store.settings.items.add(it);
                            store.save();
                            chosenName = n;
                            chosenCategory = it.category;
                            nameBtn.setText("Статья: " + n);
                        }).show();
            } else {
                chosenName = items.get(which).name;
                chosenCategory = items.get(which).category;
                nameBtn.setText("Статья: " + chosenName);
            }
        }).show();
    }

    private void save(EditText amount, RadioGroup payGroup) {
        double sum = Fmt.parse(amount.getText().toString());
        if (sum <= 0) {
            Ui.toast(this, "Введите сумму");
            return;
        }
        if (chosenName.isEmpty()) {
            Ui.toast(this, "Выберите статью");
            return;
        }

        String[] src = PayPicker.read(payGroup, store);
        Expense e = new Expense();
        e.name = chosenName;
        e.amount = sum;
        e.category = chosenCategory;
        e.source = src[0];
        e.cardId = src[1];
        e.at = System.currentTimeMillis();
        shift.expenses.add(e);
        shift.updatedAt = e.at;
        store.save();
        Widgets.refresh(this);

        Ui.toast(this, "Расход записан: " + Fmt.money(sum));
        finish();
    }
}
