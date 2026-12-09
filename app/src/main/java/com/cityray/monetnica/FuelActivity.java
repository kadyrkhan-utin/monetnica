package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Журнал заправок и расход топлива за период. */
public class FuelActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private int days = 30;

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
        box = Ui.screen(this, "Журнал заправок", Ui.TAB_FUEL);
        box.addView(Ui.muted(this, "Расход топлива считается между заправками «до полного бака»."));

        periodTabs();
        consumption();
        journal();
    }

    private void periodTabs() {
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"7 дней", "30 дней", "90 дней", "Всё"};
        int[] vals = {7, 30, 90, 0};
        for (int i = 0; i < names.length; i++) {
            final int d = vals[i];
            Button b = new Button(this);
            b.setText(names[i]);
            b.setAllCaps(false);
            b.setTextSize(14);
            boolean sel = days == d;
            b.setTextColor(sel ? Ui.onAccent : Ui.textColor);
            b.setBackground(Ui.rounded(sel ? Ui.accentColor : Ui.fieldBg,
                    sel ? 0 : Ui.strokeColor, 12, this));
            b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setOnClickListener(v -> {
                days = d;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = i < names.length - 1 ? Ui.dp(this, 6) : 0;
            tabs.addView(b, lp);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        box.addView(tabs, lp);
    }

    private long from() {
        if (days == 0) return 0;
        return System.currentTimeMillis() - days * 24L * 3600 * 1000;
    }

    private void consumption() {
        long now = System.currentTimeMillis();
        long from = from();
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Расход"));

        double money = 0;
        for (FuelEntry f : store.fuel) if (f.at >= from) money += f.amount;
        c.addView(Ui.row(this, "Потрачено на топливо", Fmt.money(money)));

        if (store.settings.fuels.isEmpty()) {
            c.addView(Ui.muted(this, "Виды топлива не заданы — добавьте в настройках."));
        }
        for (FuelType t : store.settings.fuels) {
            Calc.Cons cons = Calc.forPeriod(store.fuel, t.id, from, now);
            if (cons.valid) {
                c.addView(Ui.divider(this));
                c.addView(Ui.row(this, t.name, Fmt.num2(cons.per100) + " " + t.unit + "/100 км"));
                c.addView(Ui.muted(this, Fmt.num2(cons.liters) + " " + t.unit + " на "
                        + Fmt.km(cons.distance) + ", интервал " + Fmt.shortDate(cons.fromTime)
                        + " — " + Fmt.shortDate(cons.toTime)));
            } else {
                int full = Calc.countFull(store.fuel, t.id);
                c.addView(Ui.divider(this));
                c.addView(Ui.row(this, t.name, "—"));
                c.addView(Ui.muted(this, full < 2
                        ? "Нужны две заправки «до полного бака», чтобы посчитать расход."
                        : "В этом периоде не хватает заправок «до полного» на границах."));
            }
        }
        box.addView(c);
    }

    private void journal() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Все заправки"));

        Shift active = store.activeShift();
        if (active != null) {
            c.addView(Ui.muted(this, "Смена идёт: заправку добавляйте из смены кнопкой «+ Заправка»."));
        } else {
            c.addView(Ui.muted(this, "Заправка вносится внутри смены, чтобы деньги попали в расходы."));
        }

        List<FuelEntry> list = new ArrayList<>(store.fuel);
        if (list.isEmpty()) {
            c.addView(Ui.muted(this, "Заправок пока нет."));
            box.addView(c);
            return;
        }
        Collections.sort(list, (a, b) -> Long.compare(b.at, a.at));
        int shown = 0;
        for (final FuelEntry f : list) {
            if (shown++ >= 60) break;
            FuelType t = store.settings.fuelById(f.fuelTypeId);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));

            String head = (t == null ? "Топливо" : t.name) + " · " + Fmt.num2(f.liters)
                    + (t == null ? " л" : " " + t.unit) + " · " + Fmt.money(f.amount);
            TextView h = Ui.body(this, head);
            h.setTypeface(h.getTypeface(), android.graphics.Typeface.BOLD);
            row.addView(h);

            String sub = Fmt.dateTime(f.at) + " · одометр " + Fmt.num1(f.odometer)
                    + (f.full ? " · до полного" : "") + " · " + sourceName(f);
            row.addView(Ui.muted(this, sub));

            row.addView(Ui.link(this, "Удалить заправку", v -> Ui.confirm(this, "Удалить заправку?",
                    head + "\n" + sub + "\n\nЗапись уйдёт из расходов смены.",
                    "Удалить", () -> deleteFuel(f))));

            row.setOnLongClickListener(v -> {
                Ui.confirm(this, "Удалить заправку?",
                        head + "\n" + sub + "\n\nЗапись уйдёт из расходов смены.",
                        "Удалить", () -> {
                            deleteFuel(f);
                        });
                return true;
            });
            c.addView(row);
            View d = new android.view.View(this);
            d.setBackgroundColor(Ui.strokeColor);
            c.addView(d, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1));
        }
        c.addView(Ui.muted(this, "Долгое нажатие — удалить заправку."));
        box.addView(c);
    }

    private String sourceName(FuelEntry f) {
        if (C.CARD.equals(f.source)) {
            Card c = store.settings.cardById(f.cardId);
            return c == null ? "карта" : "карта " + c.name;
        }
        if (C.AGG_BALANCE.equals(f.source)) return "баланс " + store.settings.aggName;
        return "наличные";
    }

    private void deleteFuel(FuelEntry f) {
        store.fuel.remove(f);
        Shift s = store.findShift(f.shiftId);
        if (s != null) {
            for (int i = s.expenses.size() - 1; i >= 0; i--) {
                Expense e = s.expenses.get(i);
                if (e.system && f.id.equals(e.itemId)) s.expenses.remove(i);
            }
            s.updatedAt = System.currentTimeMillis();
        }
        store.save();
        render();
    }
}
