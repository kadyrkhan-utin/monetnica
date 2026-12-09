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
 * Подсчёт наличности по номиналам. Мастер показывает купюры и монеты отдельными экранами
 * (part = "notes" | "coins"), режим "all" оставлен для старых вызовов.
 */
public class CashActivity extends Activity {

    private final LinkedHashMap<Integer, EditText> fields = new LinkedHashMap<>();
    private final LinkedHashMap<Integer, TextView> sums = new LinkedHashMap<>();
    private TextView totalView;
    private List<Integer> denoms = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);

        Store store = Store.get(this);
        String part = getIntent().getStringExtra("part");
        if (part == null) part = "all";
        boolean notes = "notes".equals(part);
        boolean coins = "coins".equals(part);

        List<Integer> src = notes ? store.settings.notes
                : coins ? store.settings.coins
                : merged(store.settings.notes, store.settings.coins);
        denoms = new ArrayList<>(src);

        LinkedHashMap<Integer, Integer> have = parse(getIntent().getStringExtra("cash"));
        for (Integer d : have.keySet()) {
            boolean fits = notes ? Settings.isNote(d) : coins ? !Settings.isNote(d) : true;
            if (fits && !denoms.contains(d)) denoms.add(d);
        }
        java.util.Collections.sort(denoms, java.util.Collections.reverseOrder());

        boolean end = "end".equals(getIntent().getStringExtra("mode"));
        boolean prefilled = getIntent().getBooleanExtra("prefilled", false);

        String title;
        if (notes) title = end ? "Купюры в конце" : "Купюры в начале";
        else if (coins) title = end ? "Монеты в конце" : "Монеты в начале";
        else title = end ? "Наличные в конце" : "Наличные в начале";

        LinearLayout box = Ui.screen(this, title, -1);
        box.addView(Ui.muted(this, "От крупных к мелким. Впишите количество штук — сумма посчитается сама."));
        if (prefilled) {
            TextView hint = Ui.body(this, "Подставлены значения прошлой смены. Если не изменилось — нажмите «Готово».");
            hint.setTextColor(Ui.accentColor);
            hint.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            box.addView(hint);
        }

        addBlock(box, notes ? "Купюры" : coins ? "Монеты" : "Наличные", denoms, have);

        LinearLayout totalCard = Ui.card(this);
        totalCard.addView(Ui.h2(this, "Итого"));
        totalView = Ui.bigAccent(this, "0\u00A0₸");
        totalCard.addView(totalView);
        box.addView(totalCard);

        Button done = Ui.button(this, notes || coins ? "Готово, дальше" : "Готово", v -> {
            Intent out = new Intent();
            out.putExtra("cash", dump());
            setResult(RESULT_OK, out);
            finish();
        });
        Ui.addButton(box, done);

        Button clear = Ui.danger(this, "Очистить всё", v -> Ui.confirm(this, "Очистить поля?",
                "Все введённые количества обнулятся. Отменить будет нельзя.",
                "Очистить", () -> {
                    for (EditText e : fields.values()) e.setText("");
                }));
        Ui.addButton(box, clear);

        recalc();
    }

    private static List<Integer> merged(List<Integer> a, List<Integer> b) {
        ArrayList<Integer> out = new ArrayList<>(a);
        for (Integer v : b) if (!out.contains(v)) out.add(v);
        return out;
    }

    private void addBlock(LinearLayout box, String title, List<Integer> list,
                          LinkedHashMap<Integer, Integer> have) {
        if (list.isEmpty()) return;
        LinearLayout card = Ui.card(this);
        card.addView(Ui.h2(this, title));

        for (final Integer d : list) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView name = Ui.body(this, Fmt.num(d));
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            row.addView(name, new LinearLayout.LayoutParams(Ui.dp(this, 84),
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView x = Ui.muted(this, "×");
            x.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            row.addView(x);

            final EditText count = Ui.number(this, "0");
            count.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            count.setGravity(android.view.Gravity.CENTER);
            row.addView(count, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView sum = Ui.body(this, "");
            sum.setGravity(Gravity.END);
            row.addView(sum, new LinearLayout.LayoutParams(Ui.dp(this, 96),
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            Integer v = have.get(d);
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
            sums.put(d, sum);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = Ui.dp(this, 6);
            card.addView(row, rlp);
        }
        box.addView(card);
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
                tv.setText(count > 0 ? Fmt.money(sum) : "");
                tv.setTextColor(count > 0 ? Ui.textColor : Ui.mutedColor);
            }
        }
        if (totalView != null) totalView.setText(Fmt.money(total));
    }

    private String dump() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, EditText> e : fields.entrySet()) {
            int count = (int) Fmt.parse(e.getValue().getText().toString());
            if (count > 0) {
                if (sb.length() > 0) sb.append(',');
                sb.append(e.getKey()).append(':').append(count);
            }
        }
        return sb.toString();
    }

    static LinkedHashMap<Integer, Integer> parse(String s) {
        LinkedHashMap<Integer, Integer> m = new LinkedHashMap<>();
        if (s == null || s.trim().isEmpty()) return m;
        for (String part : s.split(",")) {
            String[] kv = part.split(":");
            if (kv.length != 2) continue;
            try {
                m.put(Integer.parseInt(kv[0].trim()), Integer.parseInt(kv[1].trim()));
            } catch (Exception ignored) {
            }
        }
        return m;
    }

    static String dump(LinkedHashMap<Integer, Integer> m) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, Integer> e : m.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(e.getKey()).append(':').append(e.getValue());
        }
        return sb.toString();
    }
}
