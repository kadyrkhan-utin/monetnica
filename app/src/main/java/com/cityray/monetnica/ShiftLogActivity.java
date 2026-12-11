package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/** Журнал смен: фильтр по датам, страницы, короткая строка, подробности по нажатию. */
public class ShiftLogActivity extends Activity {

    private static final int PER_PAGE = 10;

    private Store store;
    private LinearLayout box;
    private final DateBar filter = DateBar.all();
    private int page = 0;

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
        Settings st = store.settings;
        box = Ui.screen(this, "Журнал смен", -1);

        box.addView(filter.view(this, this::render));

        ArrayList<ShiftLog.Row> all = ShiftLog.build(store.shifts, st);
        ArrayList<ShiftLog.Row> rows = new ArrayList<>();
        int week = 0;
        for (ShiftLog.Row r : all) {
            if (!filter.match(r.shift.startedAt)) continue;
            rows.add(r);
            if (r.durationMs > 0 && isThisWeek(r.shift.startedAt)) week++;
        }
        java.util.Collections.reverse(rows);

        LinearLayout head = Ui.card(this);
        head.addView(Ui.h2(this, "Смен: " + rows.size()));
        head.addView(Ui.muted(this, "За эту неделю: " + week));
        Button cfg = Ui.ghost(this, "Настройка журнала", v -> logSettings());
        Ui.addButton(head, cfg);
        box.addView(head);

        if (rows.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.muted(this, "За выбранный период смен нет."));
            box.addView(empty);
            return;
        }

        int pages = (rows.size() + PER_PAGE - 1) / PER_PAGE;
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;

        int from = page * PER_PAGE;
        int to = Math.min(from + PER_PAGE, rows.size());
        for (int i = from; i < to; i++) {
            final ShiftLog.Row r = rows.get(i);
            LinearLayout c = Ui.card(this);

            TextView mask = Ui.body(this, r.mask(st));
            mask.setTypeface(mask.getTypeface(), android.graphics.Typeface.BOLD);
            c.addView(mask);
            c.addView(Ui.muted(this, Fmt.dateTime(r.shift.startedAt)
                    + (r.shift.closed ? " → " + Fmt.time(r.shift.endedAt) : " · не закрыта")
                    + " · " + r.duration()));
            TextView profit = Ui.muted(this, "Прибыль " + Fmt.money(r.profit));
            profit.setTextColor(r.profit >= 0 ? Ui.accentColor : Ui.dangerColor);
            c.addView(profit);

            c.setOnClickListener(v -> startActivity(new Intent(this, ShiftDetailActivity.class)
                    .putExtra("shiftId", r.shift.id)));
            box.addView(c);
        }

        // Листание страниц
        LinearLayout pager = new LinearLayout(this);
        pager.setOrientation(LinearLayout.HORIZONTAL);
        pager.setGravity(Gravity.CENTER_VERTICAL);
        pager.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));

        Button prev = Ui.ghost(this, "‹", v -> {
            if (page > 0) {
                page--;
                render();
            }
        });
        Button next = Ui.ghost(this, "›", v -> {
            if (page < pages - 1) {
                page++;
                render();
            }
        });
        TextView info = Ui.body(this, "Страница " + (page + 1) + " из " + pages);
        info.setGravity(Gravity.CENTER);

        pager.addView(prev, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pager.addView(info, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pager.addView(next, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(pager);
    }

    private boolean isThisWeek(long time) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(time);
        return c.get(java.util.Calendar.WEEK_OF_YEAR) == now.get(java.util.Calendar.WEEK_OF_YEAR)
                && c.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR);
    }

    private void logSettings() {
        final Settings st = store.settings;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final CheckBox week = new CheckBox(this);
        week.setText("Показывать номер за неделю");
        week.setTextColor(Ui.textColor);
        week.setChecked(st.logShowWeek);
        v.addView(week);

        final CheckBox month = new CheckBox(this);
        month.setText("Показывать номер за месяц");
        month.setTextColor(Ui.textColor);
        month.setChecked(st.logShowMonth);
        v.addView(month);

        final CheckBox year = new CheckBox(this);
        year.setText("Показывать номер за год");
        year.setTextColor(Ui.textColor);
        year.setChecked(st.logShowYear);
        v.addView(year);

        Ui.dialog(this).setTitle("Настройка журнала").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    st.logShowWeek = week.isChecked();
                    st.logShowMonth = month.isChecked();
                    st.logShowYear = year.isChecked();
                    store.save();
                    render();
                }).show();
    }
}
