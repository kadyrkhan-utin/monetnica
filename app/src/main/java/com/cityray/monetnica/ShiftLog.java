package com.cityray.monetnica;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/** Нумерация и сводка смен для журнала: сквозной номер, за неделю, за месяц, за год. */
final class ShiftLog {

    private ShiftLog() {
    }

    static class Row {
        Shift shift;
        int number;      // сквозной
        int week;        // порядковый в неделе
        int month;       // порядковый в месяце
        int year;        // порядковый в году
        long durationMs;
        double revenue;
        double profit;

        String mask(Settings st) {
            StringBuilder sb = new StringBuilder("Смена №").append(number);
            if (st.logShowWeek) sb.append("; нед: ").append(week);
            if (st.logShowMonth) sb.append("; мес: ").append(month);
            if (st.logShowYear) sb.append("; год: ").append(year);
            return sb.toString();
        }

        String duration() {
            if (durationMs <= 0) return "—";
            double h = durationMs / 3600000.0;
            return Fmt.num1(h) + " ч";
        }
    }

    /** Смены по возрастанию времени начала, без черновиков. */
    static ArrayList<Row> build(List<Shift> shifts, Settings st) {
        ArrayList<Shift> list = new ArrayList<>();
        for (Shift s : shifts) if (!s.draft) list.add(s);
        Collections.sort(list, (a, b) -> Long.compare(a.startedAt, b.startedAt));

        ArrayList<Row> rows = new ArrayList<>();
        int n = 0;
        String lastWeek = "", lastMonth = "", lastYear = "";
        int w = 0, m = 0, y = 0;

        for (Shift s : list) {
            n++;
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(s.startedAt);
            String week = c.get(Calendar.YEAR) + "-" + c.get(Calendar.WEEK_OF_YEAR);
            String month = c.get(Calendar.YEAR) + "-" + c.get(Calendar.MONTH);
            String year = String.valueOf(c.get(Calendar.YEAR));

            if (!week.equals(lastWeek)) {
                w = 1;
                lastWeek = week;
            } else w++;
            if (!month.equals(lastMonth)) {
                m = 1;
                lastMonth = month;
            } else m++;
            if (!year.equals(lastYear)) {
                y = 1;
                lastYear = year;
            } else y++;

            Row r = new Row();
            r.shift = s;
            r.number = n;
            r.week = w;
            r.month = m;
            r.year = y;
            r.durationMs = s.closed && s.endedAt > s.startedAt ? s.endedAt - s.startedAt : 0;

            Calc.Result res = Calc.shift(s, st);
            r.revenue = res.revenue;
            r.profit = res.profit;
            rows.add(r);
        }
        return rows;
    }
}
