package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;

/** Статистика: итоги за период и два графика — прибыль по дням и расходы по категориям. */
public class StatisticsActivity extends Activity {

    private Store store;
    private LinearLayout box;
    private final DateBar filter = DateBar.all();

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
        box = Ui.screen(this, "Статистика", Ui.TAB_STATS);
        box.addView(filter.view(this, this::render));

        ArrayList<Shift> list = new ArrayList<>();
        for (Shift s : store.shifts) {
            if (s.draft || !s.closed) continue;
            if (!filter.match(s.startedAt)) continue;
            list.add(s);
        }

        if (list.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.muted(this, "За выбранный период закрытых смен нет."));
            box.addView(c);
            return;
        }

        Calc.Period p = new Calc.Period();
        double fuelMoney = 0;
        for (Shift s : list) {
            Calc.Result r = Calc.shift(s, st);
            p.shifts++;
            p.revenue += r.revenue;
            p.expenses += r.expensesTotal;
            p.profit += r.profit;
            p.distance += r.distance;
        }
        for (FuelEntry f : store.fuel) if (filter.match(f.at)) fuelMoney += f.amount;

        LinearLayout totals = Ui.card(this);
        totals.addView(Ui.h2(this, "Итоги за период"));
        totals.addView(Ui.row(this, "Смен", String.valueOf(p.shifts)));
        totals.addView(Ui.row(this, "Доход", Fmt.money(p.revenue)));
        totals.addView(Ui.row(this, "Расходы", Fmt.money(p.expenses)));
        totals.addView(Ui.row(this, "Чистая прибыль", Fmt.money(p.profit),
                p.profit >= 0 ? Ui.accentColor : Ui.dangerColor));
        totals.addView(Ui.row(this, "Пробег", Fmt.km(p.distance)));
        if (p.distance > 0) {
            totals.addView(Ui.row(this, "Доход на километр", Fmt.money1(p.revenue / p.distance)));
            totals.addView(Ui.row(this, "Прибыль на километр", Fmt.money1(p.profit / p.distance)));
        }
        if (p.shifts > 0) {
            totals.addView(Ui.row(this, "Прибыль за смену", Fmt.money(p.profit / p.shifts)));
        }
        if (fuelMoney > 0) {
            totals.addView(Ui.row(this, "Заправки", Fmt.money(fuelMoney)));
        }
        box.addView(totals);

        // Прибыль по дням
        LinkedHashMap<String, double[]> byDay = new LinkedHashMap<>();
        for (Shift s : list) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(s.startedAt);
            String key = String.format("%02d.%02d", c.get(Calendar.DAY_OF_MONTH),
                    c.get(Calendar.MONTH) + 1);
            double[] v = byDay.get(key);
            if (v == null) {
                v = new double[2];
                byDay.put(key, v);
            }
            Calc.Result r = Calc.shift(s, st);
            v[0] += r.revenue;
            v[1] += r.profit;
        }
        String[] labels = new String[byDay.size()];
        double[] profits = new double[byDay.size()];
        int i = 0;
        for (Map.Entry<String, double[]> e : byDay.entrySet()) {
            labels[i] = e.getKey();
            profits[i] = e.getValue()[1];
            i++;
        }

        LinearLayout chart = Ui.card(this);
        chart.addView(Ui.h2(this, "Прибыль по дням"));
        BarChart bc = new BarChart(this);
        bc.setData(labels, profits, Ui.accentColor, Ui.mutedColor);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 180));
        lp.topMargin = Ui.dp(this, 8);
        chart.addView(bc, lp);
        box.addView(chart);

        // Расходы по категориям
        double[] cats = new double[3];
        for (Shift s : list) {
            for (Expense e : s.expenses) {
                if (C.CAR.equals(e.category)) cats[0] += e.amount;
                else if (C.DRIVER.equals(e.category)) cats[1] += e.amount;
                else if (C.FINE.equals(e.category)) cats[2] += e.amount;
            }
        }
        LinearLayout catCard = Ui.card(this);
        catCard.addView(Ui.h2(this, "Расходы по категориям"));
        BarChart cc = new BarChart(this);
        cc.setData(new String[]{"Авто", "Водитель", "Штрафы"}, cats,
                Ui.dangerColor, Ui.mutedColor);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 160));
        clp.topMargin = Ui.dp(this, 8);
        catCard.addView(cc, clp);
        catCard.addView(Ui.row(this, "Автомобиль", Fmt.money(cats[0])));
        catCard.addView(Ui.row(this, "Водитель", Fmt.money(cats[1])));
        catCard.addView(Ui.row(this, "Штрафы", Fmt.money(cats[2])));
        box.addView(catCard);

        // Расход топлива за период
        LinearLayout fuel = Ui.card(this);
        fuel.addView(Ui.h2(this, "Топливо за период"));
        long to = filter.to == Long.MAX_VALUE ? System.currentTimeMillis() : filter.to;
        for (String tank : Calc.tanks(st.fuels)) {
            String unit = "ELECTRIC".equals(tank) ? "кВт·ч" : "л";
            Calc.Cons cons = Calc.forPeriodTank(store.fuel, st.fuels, tank, filter.from, to);
            if (cons.valid) {
                fuel.addView(Ui.row(this, Calc.tankName(tank),
                        Fmt.num2(cons.per100) + " " + unit + "/100 км"));
                fuel.addView(Ui.muted(this, Fmt.num2(cons.liters) + " " + unit
                        + " на " + Fmt.km(cons.distance)));
            } else {
                fuel.addView(Ui.row(this, Calc.tankName(tank), "—"));
                fuel.addView(Ui.muted(this, "Нужны заправки «до полного» на границах периода"));
            }
        }
        box.addView(fuel);
    }
}
