package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Подсчёт наличности: купюры и монеты отдельными экранами, валюты — переключателем сверху.
 * Пишет прямо в смену, поэтому возврат назад и смена приложения ввод не теряют.
 */
public class CashActivity extends Activity {

    private final LinkedHashMap<Integer, EditText> fields = new LinkedHashMap<>();
    private final LinkedHashMap<Integer, TextView> sums = new LinkedHashMap<>();
    private TextView totalView;
    private TextView currencyTotalView;

    private Store store;
    private Shift shift;
    private boolean end;
    private boolean notesPart;
    private boolean allPart;
    private boolean incomeMode;
    private Payment editing;
    private String currency = "KZT";
    private LinearLayout box;
    private LinearLayout tabsRow;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.findShift(getIntent().getStringExtra("shiftId"));
        if (shift == null) {
            finish();
            return;
        }
        end = "end".equals(getIntent().getStringExtra("mode"));
        String mode = getIntent().getStringExtra("mode");
        incomeMode = "income".equals(mode) || "editPayment".equals(mode);
        String payId = getIntent().getStringExtra("paymentId");
        if (payId != null) {
            for (Payment p : shift.payments) {
                if (p.id.equals(payId)) editing = p;
            }
        }
        String part = getIntent().getStringExtra("part");
        if (part == null) part = "all";
        allPart = "all".equals(part);
        notesPart = "notes".equals(part);

        ArrayList<Currency> enabled = store.settings.enabledCurrencies();
        currency = editing != null ? editing.currency : enabled.get(0).code;
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Приход добавляется только кнопкой «Готово»: иначе экран добавил бы запись
        // при каждом сворачивании.
        if (!incomeMode) {
            collect();
            store.save();
        }
    }

    private void render() {
        String ttl = editing != null ? "Правка прихода"
                : incomeMode ? "Приход наличными"
                : allPart ? "Наличные" : notesPart ? "Купюры" : "Монеты";
        box = Ui.screen(this, ttl + (incomeMode ? "" : end ? " в конце" : " в начале"), -1);
        Ui.imePadding(box);
        box.addView(Ui.muted(this, editing != null
                ? "Исправьте состав купюр и монет — запись пересчитается."
                : incomeMode
                ? "Сколько купюр и монет дал пассажир. Каждое «Готово» — отдельная запись прихода."
                : "От крупных к мелким. Количество штук — сумма считается сама."));

        if (incomeMode) {
            Button top = Ui.button(this, "Готово", v -> finishIncome());
            Ui.addButton(box, top);
        }

        tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(tabsRow);

        LinearLayout totalCard = Ui.card(this);
        totalCard.addView(Ui.h2(this, "Итого"));
        totalView = Ui.bigAccent(this, "0");
        totalCard.addView(totalView);
        currencyTotalView = Ui.muted(this, "");
        totalCard.addView(currencyTotalView);
        box.addView(totalCard);

        final LinearLayout rowsCard = Ui.card(this);
        box.addView(rowsCard);

        if (!incomeMode) {
            Button done = Ui.button(this, "Готово, дальше", v -> {
                collect();
                store.save();
                setResult(RESULT_OK, new Intent());
                finish();
            });
            Ui.addButton(box, done);
        }

        buildCurrencyTabs();
        buildRows(rowsCard);
    }

    private void buildCurrencyTabs() {
        tabsRow.removeAllViews();
        ArrayList<Currency> enabled = store.settings.enabledCurrencies();
        for (final Currency c : enabled) {
            boolean sel = c.code.equals(currency);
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
                collect();
                currency = c.code;
                store.save();
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 6);
            tabsRow.addView(b, lp);
        }
    }

    private void buildRows(LinearLayout card) {
        card.removeAllViews();
        fields.clear();
        sums.clear();

        Currency c = store.settings.currency(currency);
        if (c == null) return;
        List<Integer> list = new ArrayList<>();
        if (allPart || notesPart) list.addAll(c.notes);
        if (allPart || !notesPart) {
            for (Integer v : c.coins) if (!list.contains(v)) list.add(v);
        }
        java.util.Collections.sort(list, java.util.Collections.reverseOrder());

        LinkedHashMap<Integer, Integer> values = editing != null
                ? editing.denoms
                : incomeMode ? new LinkedHashMap<Integer, Integer>()
                : shift.cash(currency, end);
        // Номиналы, которых уже нет в настройках, не теряем, но только своего вида:
        // на шаге монет не должно появляться купюр и наоборот.
        for (Integer d : values.keySet()) {
            if (values.get(d) <= 0 || list.contains(d)) continue;
            boolean isNote = c.notes.contains(d) || (!c.coins.contains(d) && d >= 500);
            boolean fits = allPart || (isNote == notesPart);
            if (fits) list.add(d);
        }
        java.util.Collections.sort(list, java.util.Collections.reverseOrder());

        if (list.isEmpty()) {
            card.addView(Ui.muted(this, "Номиналы не заданы: " + c.code));
            return;
        }

        String what = allPart ? "купюры и монеты" : notesPart ? "купюры" : "монеты";
        card.addView(Ui.h2(this, c.code + " " + c.symbol + " · " + what));

        List<Integer> notes = new ArrayList<>();
        List<Integer> coins = new ArrayList<>();
        for (Integer d : list) {
            boolean isNote = c.notes.contains(d) || (!c.coins.contains(d) && d >= 500);
            if (isNote) notes.add(d);
            else coins.add(d);
        }

        if (!notes.isEmpty() && !coins.isEmpty()) {
            LinearLayout cols = new LinearLayout(this);
            cols.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            cols.addView(column(notes, values, "Купюры"), lp);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            rp.leftMargin = Ui.dp(this, 12);
            cols.addView(column(coins, values, "Монеты"), rp);
            card.addView(cols);
        } else {
            card.addView(column(notes.isEmpty() ? coins : notes, values,
                    notes.isEmpty() ? "Монеты" : "Купюры"));
        }
        recalc();
    }

    /** Один столбец номиналов: подпись, «×» и узкое поле количества на три знака. */
    private LinearLayout column(List<Integer> denoms, LinkedHashMap<Integer, Integer> values,
                                String title) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.muted(this, title));

        for (final Integer d : denoms) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 4), 0, 0);

            // Номинал и сумма в одной строке: во второй колонке иначе не помещается.
            TextView name = Ui.body(this, Fmt.num(d));
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            final EditText count = Ui.number(this, "0");
            count.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            count.setGravity(Gravity.CENTER);
            count.setFilters(new android.text.InputFilter[]{
                    new android.text.InputFilter.LengthFilter(3)});
            row.addView(count, new LinearLayout.LayoutParams(Ui.dp(this, 56),
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            Integer v = values.get(d);
            if (v != null && v > 0) count.setText(String.valueOf(v));

            count.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                }

                public void onTextChanged(CharSequence s, int a, int b, int c) {
                }

                public void afterTextChanged(Editable s) {
                    recalc();
                }
            });

            fields.put(d, count);
            sums.put(d, name);
            col.addView(row);
        }
        return col;
    }

    /** Добавляет одну запись прихода и закрывает экран. */
    private void finishIncome() {
        Currency c = store.settings.currency(currency);
        if (c == null) {
            finish();
            return;
        }
        Payment p = new Payment();
        p.source = C.CASH;
        p.currency = currency;
        p.at = System.currentTimeMillis();
        double sum = 0;
        for (Map.Entry<Integer, EditText> e : fields.entrySet()) {
            int denom = e.getKey();
            int count = (int) Fmt.parse(e.getValue().getText().toString());
            if (count <= 0) continue;
            p.denoms.put(denom, count);
            sum += (double) denom * count;
        }
        if (sum <= 0) {
            Ui.toast(this, "Ничего не введено");
            return;
        }
        p.amount = sum;

        if (editing != null) {
            // Правка существующей записи: заменяем состав и сумму, новую не заводим.
            editing.currency = currency;
            editing.denoms.clear();
            editing.denoms.putAll(p.denoms);
            editing.amount = sum;
            shift.updatedAt = System.currentTimeMillis();
        } else {
            shift.addPayment(p);
        }
        store.save();
        setResult(RESULT_OK, new Intent());
        finish();
    }

    /** Складывает введённое обратно в смену: пересчёт заменяет значения. */
    private void collect() {
        Currency c = store.settings.currency(currency);
        if (c == null) return;

        if (incomeMode) return; // приход добавляет finishIncome(), а не сворачивание экрана

        LinkedHashMap<Integer, Integer> target = shift.cash(currency, end);
        for (Map.Entry<Integer, EditText> e : fields.entrySet()) {
            int denom = e.getKey();
            int count = (int) Fmt.parse(e.getValue().getText().toString());
            boolean isNote = c.notes.contains(denom) || (!c.coins.contains(denom) && denom >= 500);
            boolean include = allPart || (isNote == notesPart);
            if (!include) continue;
            if (count > 0) target.put(denom, count);
            else target.remove(denom);
        }
    }

    /** «20 000 · 60 000»: номинал жирным, накопленная сумма рядом мелким. */
    private CharSequence label(int denom, long sum) {
        android.text.SpannableStringBuilder sb =
                new android.text.SpannableStringBuilder(Fmt.num(denom));
        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                0, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (sum > 0) {
            int start = sb.length();
            sb.append("  ").append(Fmt.num(sum));
            sb.setSpan(new android.text.style.ForegroundColorSpan(Ui.mutedColor),
                    start, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.RelativeSizeSpan(0.8f),
                    start, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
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
                tv.setText(count > 0 ? Fmt.num(sum) : "");
                tv.setTextColor(count > 0 ? Ui.textColor : Ui.mutedColor);
            }
        }
        if (totalView != null) totalView.setText(Fmt.num(total) + " " + store.settings.symbol(currency));
        if (currencyTotalView != null) {
            double kzt = total * store.settings.rate(currency);
            currencyTotalView.setText("в тенге: " + Fmt.money(kzt));
        }
    }
}
