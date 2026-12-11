package com.cityray.monetnica;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Форматирование чисел, денег и дат по-русски: пробел в разрядах, запятая в дробях. */
final class Fmt {

    private static final DecimalFormatSymbols SYM;

    static {
        SYM = new DecimalFormatSymbols(new Locale("ru", "KZ"));
        SYM.setGroupingSeparator('\u00A0');
        SYM.setDecimalSeparator(',');
    }

    private static DecimalFormat pattern(String p) {
        return new DecimalFormat(p, SYM);
    }

    static String money(double v) {
        return pattern("#,##0").format(Math.round(v)) + "\u00A0₸";
    }

    /** Для сверки с банком: без округления, с копейками. */
    static String money2(double v) {
        String s = pattern("#,##0.00").format(v);
        return s + "\u00A0₸";
    }

    static String money1(double v) {
        return pattern("#,##0.0").format(v) + "\u00A0₸";
    }

    static String num(double v) {
        return pattern("#,##0").format(Math.round(v));
    }

    static String num1(double v) {
        return pattern("#,##0.0").format(v);
    }

    static String num2(double v) {
        return pattern("#,##0.00").format(v);
    }

    static String km(double v) {
        return num1(v) + "\u00A0км";
    }

    static String date(long t) {
        return new SimpleDateFormat("dd.MM.yyyy", new Locale("ru")).format(new Date(t));
    }

    static String shortDate(long t) {
        return new SimpleDateFormat("dd.MM", new Locale("ru")).format(new Date(t));
    }

    static String time(long t) {
        return new SimpleDateFormat("HH:mm", new Locale("ru")).format(new Date(t));
    }

    static String dateTime(long t) {
        return new SimpleDateFormat("dd.MM.yyyy HH:mm", new Locale("ru")).format(new Date(t));
    }

    /** Разбор введённого числа: пробелы и запятая допустимы. */
    static double parse(String s) {
        if (s == null) return 0;
        String t = s.replace('\u00A0', ' ').replace(" ", "").replace(',', '.').trim();
        if (t.isEmpty()) return 0;
        try {
            return Double.parseDouble(t);
        } catch (Exception e) {
            return 0;
        }
    }

    static String pct(double v) {
        return num2(v) + "\u00A0%";
    }
}
