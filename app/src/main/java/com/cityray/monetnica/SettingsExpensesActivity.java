package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.ArrayList;

/** Расходы и номиналы: статьи расходов и деньги для подсчёта по каждой валюте. */
public class SettingsExpensesActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private String denomCurrency = "KZT";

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

    private String section = "";

    private void render() {
        section = getIntent().getStringExtra("section");
        if (section == null) section = "";
        boolean denoms = "denoms".equals(section);
        box = Ui.screen(this, denoms ? "Номиналы" : "Статьи расходов", -1);
        if (section.isEmpty() || "expenses".equals(section)) expensesCard();
        if (section.isEmpty() || denoms) denominationsCard();
    }

    private void expensesCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Статьи расходов"));
        c.addView(Ui.muted(this, "«Каждую смену» — подставляется сама. «Зависит от пробега» — идёт в ₸/км."));
        for (final ExpenseItem it : store.settings.items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

            LinearLayout top = new LinearLayout(this);
            TextView nm = Ui.body(this, it.name);
            nm.setTypeface(nm.getTypeface(), android.graphics.Typeface.BOLD);
            top.addView(nm, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            if (!it.system) {
                top.addView(Ui.link(this, "изм.", v -> itemDialog(it)));
                Button del = Ui.link(this, "×", v -> Ui.confirm(this, "Удалить статью?",
                        it.name + " исчезнет из списка расходов смены. Записанные расходы останутся.",
                        "Удалить", () -> {
                            store.settings.items.remove(it);
                            store.save();
                            render();
                        }));
                del.setTextColor(Ui.dangerColor);
                top.addView(del);
            }
            row.addView(top);

            StringBuilder sub = new StringBuilder(C.catName(it.category));
            sub.append(" · ").append(C.srcName(it.source));
            if (it.defaultAmount > 0) sub.append(" · ").append(Fmt.money(it.defaultAmount));
            if (it.everyShift) sub.append(" · каждую смену");
            if (it.dependsOnDistance) sub.append(" · зависит от пробега");
            if (it.system) sub.append(" · из журнала заправок");
            row.addView(Ui.muted(this, sub.toString()));
            c.addView(row);
        }
        Button add = Ui.ghost(this, "+ Статья расхода", v -> itemDialog(null));
        Ui.addButton(c, add);
        box.addView(c);
    }

    private void denominationsCard() {
        LinearLayout d = Ui.card(this);
        d.addView(Ui.h2(this, "Номиналы в подсчёте"));
        d.addView(Ui.muted(this, "Выберите валюту, затем отметьте, чем реально пользуетесь."));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        for (final Currency c : store.settings.enabledCurrencies()) {
            boolean sel = c.code.equals(denomCurrency);
            Button b = new Button(this);
            b.setText(c.code);
            b.setAllCaps(false);
            b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 22 : 14);
            b.setTextColor(sel ? Ui.onAccent : Ui.textColor);
            b.setBackground(Ui.rounded(sel ? Ui.accentColor : Ui.fieldBg,
                    sel ? 0 : Ui.strokeColor, 12, this));
            b.setMinHeight(Ui.dp(this, Ui.car ? 64 : 44));
            b.setMinimumHeight(Ui.dp(this, Ui.car ? 64 : 44));
            b.setOnClickListener(v -> {
                denomCurrency = c.code;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 6);
            tabs.addView(b, lp);
        }
        d.addView(tabs);

        Currency cur = store.settings.currency(denomCurrency);
        if (cur == null) {
            box.addView(d);
            return;
        }

        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(Ui.body(this, "Купюры"));
        for (int denom : new int[]{20000, 10000, 5000, 2000, 1000, 500, 200, 100, 50, 20, 10, 5, 1}) {
            left.addView(denomCheck(denom, cur, true));
        }

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.addView(Ui.body(this, "Монеты"));
        for (int denom : new int[]{20000, 10000, 5000, 2000, 1000, 500, 200, 100, 50, 20, 10, 5, 2, 1}) {
            right.addView(denomCheck(denom, cur, false));
        }

        cols.addView(left, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cols.addView(right, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        d.addView(cols);
        box.addView(d);
    }

    private CheckBox denomCheck(final int denom, final Currency cur, final boolean notesColumn) {
        final ArrayList<Integer> list = notesColumn ? cur.notes : cur.coins;
        CheckBox cb = new CheckBox(this);
        cb.setText(Fmt.num(denom) + " " + cur.symbol);
        cb.setTextColor(Ui.textColor);
        cb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 22 : 15);
        cb.setChecked(list.contains(denom));
        cb.setOnCheckedChangeListener((b, checked) -> {
            ArrayList<Integer> other = notesColumn ? cur.coins : cur.notes;
            if (checked) {
                if (!list.contains(denom)) list.add(denom);
                other.remove(Integer.valueOf(denom));
            } else {
                list.remove(Integer.valueOf(denom));
            }
            java.util.Collections.sort(list, java.util.Collections.reverseOrder());
            store.save();
        });
        return cb;
    }

    private void itemDialog(final ExpenseItem existing) {
        final ExpenseItem it = existing == null ? new ExpenseItem() : existing;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        v.addView(Ui.muted(this, "Название"));
        final EditText name = Ui.text(this, "мойка, аренда, штраф");
        name.setText(it.name);
        v.addView(name);

        v.addView(Ui.muted(this, "Сумма по умолчанию, ₸"));
        final EditText amount = Ui.number(this, "0");
        if (it.defaultAmount > 0) amount.setText(Fmt.num2(it.defaultAmount).replace(",00", ""));
        v.addView(amount);

        v.addView(Ui.muted(this, "Категория"));
        final RadioGroup rg = new RadioGroup(this);
        String[] cats = {"Автомобиль", "Водитель", "Штрафы"};
        for (int i = 0; i < cats.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(4000 + i);
            rb.setText(cats[i]);
            rb.setTextColor(Ui.textColor);
            rg.addView(rb);
            if (C.CATEGORIES[i].equals(it.category)) rg.check(4000 + i);
        }
        v.addView(rg);

        final CheckBox every = new CheckBox(this);
        every.setText("Подставлять каждую смену");
        every.setTextColor(Ui.textColor);
        every.setChecked(it.everyShift);
        v.addView(every);

        final CheckBox perKm = new CheckBox(this);
        perKm.setText("Зависит от пробега");
        perKm.setTextColor(Ui.textColor);
        perKm.setChecked(it.dependsOnDistance);
        v.addView(perKm);

        final CheckBox card = new CheckBox(this);
        card.setText("Обычно платится картой");
        card.setTextColor(Ui.textColor);
        card.setChecked(C.CARD.equals(it.source));
        v.addView(card);

        Ui.dialog(this).setTitle(existing == null ? "Новая статья" : "Статья расхода").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) n = "Расход";
                    it.name = n;
                    it.defaultAmount = Fmt.parse(amount.getText().toString());
                    it.category = C.CATEGORIES[rg.getCheckedRadioButtonId() - 4000];
                    it.everyShift = every.isChecked();
                    it.dependsOnDistance = perKm.isChecked();
                    it.source = card.isChecked() ? C.CARD : C.CASH;
                    if (existing == null) store.settings.items.add(it);
                    store.save();
                    render();
                }).show();
    }
}
