package com.cityray.monetnica;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Модуль подсчёта наличных: два столбца «Купюры» и «Монеты», в строке поле количества,
 * «× номинал» и «= сумма». Тот же вид, что на экране подсчёта наличных.
 * Один экземпляр — одна таблица: «Принятые» и «Выданные» на экране со сдачей.
 */
final class CashTable {

    interface Listener {
        void changed();
    }

    private final Activity a;
    private final Store store;
    private final LinkedHashMap<Integer, EditText> fields = new LinkedHashMap<>();
    private final LinkedHashMap<Integer, TextView> sums = new LinkedHashMap<>();
    private Listener listener;

    CashTable(Activity a, Store store) {
        this.a = a;
        this.store = store;
    }

    void setListener(Listener l) {
        this.listener = l;
    }

    void build(LinearLayout card, String currency, LinkedHashMap<Integer, Integer> values) {
        card.removeAllViews();
        fields.clear();
        sums.clear();

        Currency c = store.settings.currency(currency);
        if (c == null) return;

        List<Integer> list = new ArrayList<>();
        list.addAll(c.notes);
        for (Integer v : c.coins) if (!list.contains(v)) list.add(v);
        for (Integer d : values.keySet()) if (values.get(d) > 0 && !list.contains(d)) list.add(d);
        Collections.sort(list, Collections.reverseOrder());

        if (list.isEmpty()) {
            card.addView(Ui.muted(a, "Номиналы не заданы: " + c.code));
            return;
        }

        card.addView(Ui.h2(a, c.code + " " + c.symbol + " · купюры и монеты"));

        List<Integer> notes = new ArrayList<>();
        List<Integer> coins = new ArrayList<>();
        for (Integer d : list) {
            boolean isNote = c.notes.contains(d) || (!c.coins.contains(d) && d >= 500);
            if (isNote) notes.add(d);
            else coins.add(d);
        }

        if (!notes.isEmpty() && !coins.isEmpty()) {
            LinearLayout cols = new LinearLayout(a);
            cols.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            cols.addView(column(notes, values, "Купюры"), lp);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            rp.leftMargin = Ui.dp(a, 12);
            cols.addView(column(coins, values, "Монеты"), rp);
            card.addView(cols);
        } else {
            card.addView(column(notes.isEmpty() ? coins : notes, values,
                    notes.isEmpty() ? "Монеты" : "Купюры"));
        }
        recalc();
    }

    private LinearLayout column(List<Integer> denoms, LinkedHashMap<Integer, Integer> values,
                                String title) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.muted(a, title));

        for (final Integer d : denoms) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.rounded(Ui.fieldBg, Ui.strokeColor, Design.R_CARD, a));
            row.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));

            final EditText count = Ui.number(a, "0");
            count.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            count.setGravity(Gravity.CENTER);
            count.setFilters(new android.text.InputFilter[]{
                    new android.text.InputFilter.LengthFilter(3)});
            row.addView(count, new LinearLayout.LayoutParams(Ui.dp(a, 64),
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            LinearLayout info = new LinearLayout(a);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(Ui.dp(a, 8), 0, 0, 0);
            TextView name = Ui.body(a, "× " + Fmt.num(d));
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            name.setSingleLine(true);
            info.addView(name);
            TextView sum = Ui.muted(a, "");
            sum.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 11);
            info.addView(sum);
            row.addView(info, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Integer v = values.get(d);
            if (v != null && v > 0) count.setText(String.valueOf(v));

            count.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int st, int c, int after) {
                }

                public void onTextChanged(CharSequence s, int st, int b, int c) {
                }

                public void afterTextChanged(Editable s) {
                    recalc();
                }
            });

            fields.put(d, count);
            sums.put(d, sum);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = Ui.dp(a, 8);
            col.addView(row, rlp);
        }
        return col;
    }

    private void recalc() {
        long total = 0;
        for (Map.Entry<Integer, EditText> e : fields.entrySet()) {
            int denom = e.getKey();
            int count = (int) Fmt.parse(e.getValue().getText().toString());
            if (count < 0) count = 0;
            long sum = (long) denom * count;
            total += sum;
            TextView tv = sums.get(denom);
            if (tv != null) {
                tv.setText("= " + Fmt.num(sum));
                tv.setTextColor(count > 0 ? Ui.textColor : Ui.mutedColor);
            }
        }
        if (listener != null) listener.changed();
    }

    /** Сумма всех введённых номиналов. */
    double total() {
        long total = 0;
        for (Map.Entry<Integer, EditText> e : fields.entrySet()) {
            int count = (int) Fmt.parse(e.getValue().getText().toString());
            if (count > 0) total += (long) e.getKey() * count;
        }
        return total;
    }

    /** Введённые количества: номинал → штук (только больше нуля). */
    LinkedHashMap<Integer, Integer> counts() {
        LinkedHashMap<Integer, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<Integer, EditText> e : fields.entrySet()) {
            int count = (int) Fmt.parse(e.getValue().getText().toString());
            if (count > 0) out.put(e.getKey(), count);
        }
        return out;
    }
}
