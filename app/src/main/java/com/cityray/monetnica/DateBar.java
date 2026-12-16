package com.cityray.monetnica;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** Одинаковый фильтр по времени для всех журналов: пресеты и две даты. */
final class DateBar {

    long from = 0;
    long to = Long.MAX_VALUE;
    private int preset = 3; // 0 день, 1 семь дней, 2 тридцать дней, 3 всё

    static DateBar all() {
        return new DateBar();
    }

    boolean match(long time) {
        return time >= from && time <= to;
    }

    String title() {
        if (preset == 0) return "сегодня";
        if (preset == 1) return "7 дней";
        if (preset == 2) return "30 дней";
        if (from == 0 && to == Long.MAX_VALUE) return "всё время";
        String a = from == 0 ? "начало" : Fmt.shortDate(from);
        String b = to == Long.MAX_VALUE ? "сегодня" : Fmt.shortDate(to);
        return a + " — " + b;
    }

    private void applyPreset(int p) {
        preset = p;
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long today = c.getTimeInMillis();
        from = p == 0 ? today : p == 1 ? today - 6L * 86400000L : p == 2 ? today - 29L * 86400000L : 0;
        to = Long.MAX_VALUE;
    }

    LinearLayout view(final Activity a, final Runnable onChange) {
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);

        TextView label = Ui.muted(a, "Период: " + title());
        label.setPadding(0, 0, 0, Ui.dp(a, 8));
        wrap.addView(label);

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"День", "7 дней", "30 дней", "Всё"};
        for (int i = 0; i < names.length; i++) {
            final int p = i;
            Button b = new Button(a);
            b.setText(names[i]);
            b.setAllCaps(false);
            b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 13);
            boolean sel = preset == p;
            b.setTextColor(sel ? Ui.onAccent : Ui.textColor);
            b.setBackground(Ui.rounded(sel ? Ui.accentColor : Ui.fieldBg,
                    sel ? 0 : Ui.strokeColor, Design.R_CHIP, a));
            b.setMinHeight(Ui.tap(a));
            b.setMinimumHeight(Ui.tap(a));
            b.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            b.setOnClickListener(v -> {
                applyPreset(p);
                onChange.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(a, 4);
            row.addView(b, lp);
        }
        wrap.addView(row);

        LinearLayout dates = new LinearLayout(a);
        dates.setOrientation(LinearLayout.HORIZONTAL);
        dates.setPadding(0, Ui.dp(a, 8), 0, 0);
        dates.setGravity(Gravity.CENTER_VERTICAL);

        Button fromBtn = Ui.link(a, "с: " + (from == 0 ? "начало" : Fmt.shortDate(from)), v -> {
            pick(a, from == 0 ? System.currentTimeMillis() : from, true, onChange);
        });
        Button toBtn = Ui.link(a, "по: " + (to == Long.MAX_VALUE ? "сегодня" : Fmt.shortDate(to)), v -> {
            pick(a, to == Long.MAX_VALUE ? System.currentTimeMillis() : to, false, onChange);
        });
        dates.addView(fromBtn);
        dates.addView(toBtn);
        wrap.addView(dates);

        return wrap;
    }

    private void pick(final Activity a, long initial, final boolean isFrom,
                      final Runnable onChange) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(initial);
        new DatePickerDialog(a, (view, year, month, day) -> {
            Calendar d = Calendar.getInstance();
            d.set(year, month, day, 0, 0, 0);
            d.set(Calendar.MILLISECOND, 0);
            if (isFrom) {
                from = d.getTimeInMillis();
                preset = -1;
            } else {
                d.set(Calendar.HOUR_OF_DAY, 23);
                d.set(Calendar.MINUTE, 59);
                d.set(Calendar.SECOND, 59);
                to = d.getTimeInMillis();
                preset = -1;
            }
            onChange.run();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
}
