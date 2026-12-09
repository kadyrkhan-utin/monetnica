package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;

/** Журнал смен: номера, время, продолжительность, доход и прибыль; удаление здесь. */
public class ShiftLogActivity extends Activity {

    private Store store;
    private LinearLayout box;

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

        ArrayList<ShiftLog.Row> rows = ShiftLog.build(store.shifts, st);
        int week = countThisWeek();

        LinearLayout head = Ui.card(this);
        head.addView(Ui.h2(this, "Смен всего: " + rows.size()));
        head.addView(Ui.row(this, "За эту неделю", String.valueOf(week)));
        Button cfg = Ui.ghost(this, "Настройка журнала", v -> logSettings());
        Ui.addButton(head, cfg);
        box.addView(head);

        if (rows.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.muted(this, "Смен ещё нет."));
            box.addView(empty);
            return;
        }

        ArrayList<ShiftLog.Row> desc = new ArrayList<>(rows);
        java.util.Collections.reverse(desc);

        int shown = 0;
        for (final ShiftLog.Row r : desc) {
            if (shown++ >= 60) break;
            LinearLayout c = Ui.card(this);

            TextView mask = Ui.body(this, r.mask(st));
            mask.setTypeface(mask.getTypeface(), android.graphics.Typeface.BOLD);
            c.addView(mask);

            c.addView(Ui.muted(this, "Начало смены: " + Fmt.dateTime(r.shift.startedAt)));
            c.addView(Ui.muted(this, "Конец смены: "
                    + (r.shift.closed ? Fmt.dateTime(r.shift.endedAt) : "не закрыта")));
            c.addView(Ui.muted(this, "Продолжительность смены: " + r.duration()));
            c.addView(Ui.row(this, "Доход за смену", Fmt.money(r.revenue)));
            c.addView(Ui.row(this, "Прибыль за смену", Fmt.money(r.profit),
                    r.profit >= 0 ? Ui.accentColor : Ui.dangerColor));

            Button del = Ui.danger(this, "Удалить смену", v -> Ui.confirm(this, "Удалить смену?",
                    r.mask(st) + "\n" + Fmt.dateTime(r.shift.startedAt)
                            + "\n\nСмена и её заправки удалятся безвозвратно.",
                    "Удалить", () -> {
                        store.deleteShift(r.shift.id);
                        render();
                    }));
            Ui.addButton(c, del);
            box.addView(c);
        }
    }

    private int countThisWeek() {
        Calendar now = Calendar.getInstance();
        int w = now.get(Calendar.WEEK_OF_YEAR);
        int y = now.get(Calendar.YEAR);
        int n = 0;
        for (Shift s : store.shifts) {
            if (s.draft) continue;
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(s.startedAt);
            if (c.get(Calendar.WEEK_OF_YEAR) == w && c.get(Calendar.YEAR) == y) n++;
        }
        return n;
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
