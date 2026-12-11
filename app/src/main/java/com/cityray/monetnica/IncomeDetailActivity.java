package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.ArrayList;

/** Список отдельных записей одного вида дохода: наличные, конкретная карта или выводы. */
public class IncomeDetailActivity extends Activity {

    static final String EXTRA_SHIFT = "shiftId";
    static final String EXTRA_KIND = "kind"; // CASH, CARD:<id>, WITHDRAW

    private Store store;
    private Shift shift;
    private String kind = "CASH";
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.findShift(getIntent().getStringExtra(EXTRA_SHIFT));
        kind = getIntent().getStringExtra(EXTRA_KIND);
        if (kind == null) kind = "CASH";
        if (shift == null) {
            Ui.toast(this, "Смена не найдена");
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (shift != null) render();
    }

    private String cardId() {
        return kind.startsWith("CARD:") ? kind.substring(5) : "";
    }

    private void render() {
        String title = "CASH".equals(kind) ? "Наличные"
                : "WITHDRAW".equals(kind) ? "Вывод с баланса"
                : cardName(cardId());
        box = Ui.screen(this, title, -1);

        if ("WITHDRAW".equals(kind)) {
            withdrawals();
        } else {
            payments();
        }
    }

    private String cardName(String id) {
        Card c = store.settings.cardById(id);
        return c == null ? "Карта" : c.name;
    }

    private void payments() {
        ArrayList<Payment> list = "CASH".equals(kind)
                ? shift.cashPayments()
                : shift.cardPayments(cardId());

        double total = 0;
        for (Payment p : list) total += p.amount;

        LinearLayout head = Ui.card(this);
        head.addView(Ui.h2(this, "Записей: " + list.size()));
        head.addView(Ui.row(this, "Всего", Fmt.money2(total)));
        box.addView(head);

        if (list.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.muted(this, "Записей нет."));
            box.addView(c);
        }

        for (final Payment p : list) {
            LinearLayout c = Ui.card(this);
            TextView sum = Ui.body(this, Fmt.money2(p.amount));
            sum.setTypeface(sum.getTypeface(), android.graphics.Typeface.BOLD);
            c.addView(sum);
            c.addView(Ui.muted(this, Fmt.dateTime(p.at)
                    + (C.CASH.equals(p.source) ? " · " + p.currency : "")));

            if (!p.denoms.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (java.util.Map.Entry<Integer, Integer> e : p.denoms.entrySet()) {
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(e.getKey()).append("×").append(e.getValue());
                }
                c.addView(Ui.muted(this, sb.toString()));
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            android.view.View spacer = new android.view.View(this);
            row.addView(spacer, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.link(this, "Редактировать", v -> editPayment(p)));
            row.addView(Ui.link(this, "Удалить", v -> Ui.confirm(this, "Удалить запись?",
                    "Запись на " + Fmt.money2(p.amount) + " от " + Fmt.dateTime(p.at)
                            + " удалится, доход смены уменьшится.",
                    "Удалить", () -> {
                        shift.payments.remove(p);
                        store.save();
                        render();
                    })));
            c.addView(row);
            box.addView(c);
        }

        Button add = Ui.button(this, "Добавить", v -> addPayment());
        Ui.addButton(box, add);
    }

    private void addPayment() {
        if ("CASH".equals(kind)) {
            startActivity(new Intent(this, CashActivity.class)
                    .putExtra("shiftId", shift.id)
                    .putExtra("mode", "income")
                    .putExtra("part", "all"));
            return;
        }
        final EditText e = Ui.number(this, "сумма, ₸");
        Ui.dialog(this).setTitle("Перевод на " + cardName(cardId())).setView(e)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (d, w) -> {
                    double v = Fmt.parse(e.getText().toString());
                    if (v <= 0) return;
                    Payment p = new Payment();
                    p.source = C.CARD;
                    p.cardId = cardId();
                    p.amount = v;
                    shift.addPayment(p);
                    store.save();
                    render();
                }).show();
    }

    private void editPayment(final Payment p) {
        if (C.CASH.equals(p.source)) {
            // Наличные правятся в той же форме с номиналами, что и при вводе.
            startActivity(new Intent(this, CashActivity.class)
                    .putExtra("shiftId", shift.id)
                    .putExtra("mode", "editPayment")
                    .putExtra("paymentId", p.id)
                    .putExtra("part", "all"));
            return;
        }
        final EditText e = Ui.number(this, "сумма, ₸");
        e.setText(Fmt.num2(p.amount).replace(",00", ""));
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        v.addView(Ui.muted(this, "Сумма записи"));
        v.addView(e);
        v.addView(Ui.muted(this, "Если поменять сумму, состав купюр сбросится: "
                + "его проще ввести заново."));

        Ui.dialog(this).setTitle("Правка записи").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double sum = Fmt.parse(e.getText().toString());
                    if (sum <= 0) return;
                    p.amount = sum;
                    p.denoms.clear();
                    shift.updatedAt = System.currentTimeMillis();
                    store.save();
                    render();
                }).show();
    }

    private void withdrawals() {
        double total = 0;
        for (Withdrawal w : shift.withdrawals) total += w.amount;

        LinearLayout head = Ui.card(this);
        head.addView(Ui.h2(this, "Выведено с баланса"));
        head.addView(Ui.row(this, "Всего", Fmt.money2(total)));
        head.addView(Ui.muted(this, "Вывод — перевод между своими счетами, в доход он "
                + "входит отдельной строкой и не считается заработком дважды."));
        box.addView(head);

        if (shift.withdrawals.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.muted(this, "Выводов нет."));
            box.addView(c);
        }

        for (final Withdrawal w : shift.withdrawals) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.body(this, cardName(w.cardId) + " · " + Fmt.money2(w.amount)));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            android.view.View spacerW = new android.view.View(this);
            row.addView(spacerW, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.link(this, "Редактировать", v -> editWithdrawal(w)));
            row.addView(Ui.link(this, "Удалить", v -> Ui.confirm(this, "Удалить вывод?",
                    Fmt.money2(w.amount) + " на " + cardName(w.cardId),
                    "Удалить", () -> {
                        shift.withdrawals.remove(w);
                        shift.recalcWithdrawn();
                        store.save();
                        render();
                    })));
            c.addView(row);
            box.addView(c);
        }
    }

    private void editWithdrawal(final Withdrawal w) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        v.addView(Ui.muted(this, "Сумма, ₸"));
        final EditText amount = Ui.number(this, "0");
        amount.setText(Fmt.num2(w.amount).replace(",00", ""));
        v.addView(amount);

        v.addView(Ui.muted(this, "На карту"));
        final RadioGroup rg = new RadioGroup(this);
        final java.util.List<Card> cards = store.settings.enabledCards();
        for (int i = 0; i < cards.size(); i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(4000 + i);
            rb.setText(cards.get(i).name);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            rg.addView(rb);
            if (cards.get(i).id.equals(w.cardId)) rg.check(4000 + i);
        }
        if (rg.getCheckedRadioButtonId() == -1 && !cards.isEmpty()) rg.check(4000);
        v.addView(rg);

        Ui.dialog(this).setTitle("Правка вывода").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, x) -> {
                    double sum = Fmt.parse(amount.getText().toString());
                    if (sum <= 0) return;
                    w.amount = sum;
                    int checked = rg.getCheckedRadioButtonId();
                    if (checked >= 4000 && checked - 4000 < cards.size()) {
                        w.cardId = cards.get(checked - 4000).id;
                    }
                    shift.recalcWithdrawn();
                    store.save();
                    render();
                }).show();
    }
}
