package com.cityray.monetnica;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/**
 * Виджеты на рабочий стол: три кнопки быстрых действий и сводка последней смены.
 * Кнопка открывает программу и сразу нужное окно — на ходу это одно касание.
 */
public class Widgets {

    static final String EXTRA_ACTION = "widget_action";

    private Widgets() {
    }

    /** Общая часть: разметка кнопки, значок и запуск действия. */
    abstract static class ActionBase extends AppWidgetProvider {
        abstract String action();

        abstract String label();

        abstract int icon();

        /** Экран, который открывает кнопка: отдельное окно, без оболочки программы. */
        Class<?> target() {
            return MainActivity.class;
        }

        @Override
        public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
            for (int id : ids) {
                RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.w_action);
                views.setTextViewText(R.id.widget_title, label());
                views.setImageViewResource(R.id.widget_icon, icon());

                Intent i = new Intent(context, target());
                i.putExtra(EXTRA_ACTION, action());
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent pi = PendingIntent.getActivity(context, action().hashCode(), i,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                views.setOnClickPendingIntent(R.id.widget_root, pi);
                manager.updateAppWidget(id, views);
            }
        }
    }

    public static class Fuel extends ActionBase {
        String action() {
            return "fuel";
        }

        String label() {
            return "Заправка";
        }

        int icon() {
            return R.drawable.ic_widget_fuel;
        }

        Class<?> target() {
            return QuickFuelActivity.class;
        }
    }

    public static class Expense extends ActionBase {
        String action() {
            return "expense";
        }

        String label() {
            return "Расход";
        }

        int icon() {
            return R.drawable.ic_widget_expense;
        }

        Class<?> target() {
            return QuickExpenseActivity.class;
        }
    }

    public static class Pay extends ActionBase {
        String action() {
            return "pay";
        }

        String label() {
            return "Оплата от пассажира";
        }

        int icon() {
            return R.drawable.ic_widget_pay;
        }

        Class<?> target() {
            return QuickPayActivity.class;
        }
    }

    /** QR-код: сразу открывает экран оплаты на весь экран. */
    public static class Qr extends ActionBase {
        String action() {
            return "qr";
        }

        String label() {
            return "QR-код";
        }

        int icon() {
            return R.drawable.ic_widget_qr;
        }

        Class<?> target() {
            return QrActivity.class;
        }
    }

    /** Сводка: последняя закрытая смена или текущая. */
    public static class Summary extends AppWidgetProvider {

        @Override
        public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
            for (int id : ids) manager.updateAppWidget(id, build(context));
        }

        static RemoteViews build(Context context) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.w_summary);
            Store store = Store.get(context);
            Settings st = store.settings;

            Shift s = store.activeShift();
            if (s == null) s = store.lastClosedShift();

            if (s == null) {
                views.setTextViewText(R.id.widget_title, "Монетница");
                views.setTextViewText(R.id.widget_line1, "Смен ещё нет");
                views.setTextViewText(R.id.widget_line2, "Начните смену в программе");
            } else {
                Calc.Result r = Calc.shift(s, st);
                views.setTextViewText(R.id.widget_title,
                        (s.closed ? "Смена закрыта · " : "Смена идёт · ") + Fmt.shortDate(s.startedAt));
                views.setTextViewText(R.id.widget_line1,
                        "Доход " + Fmt.money(r.revenue) + " · " + Fmt.km(r.distance));
                views.setTextViewText(R.id.widget_line2, "Прибыль " + Fmt.money(r.profit));
            }

            Intent i = new Intent(context, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(context, 100, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.widget_root, pi);
            return views;
        }
    }

    /** Переставить кнопки на новые экраны: старые виджеты хранят прежний обработчик. */
    static void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        Class<?>[] providers = {Fuel.class, Expense.class, Pay.class, Qr.class, Summary.class};
        for (Class<?> p : providers) {
            try {
                ComponentName name = new ComponentName(context, p);
                int[] ids = manager.getAppWidgetIds(name);
                if (ids == null) continue;
                for (int id : ids) {
                    if (p == Summary.class) {
                        manager.updateAppWidget(id, Summary.build(context));
                    } else {
                        android.content.Intent i = new android.content.Intent(
                                AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                        i.setComponent(name);
                        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, new int[]{id});
                        context.sendBroadcast(i);
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    /** Обновить сводку: вызывается после закрытия смены и после изменений. */
    public static void refresh(Context context) {
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            ComponentName name = new ComponentName(context, Summary.class);
            int[] ids = manager.getAppWidgetIds(name);
            if (ids == null || ids.length == 0) return;
            for (int id : ids) manager.updateAppWidget(id, Summary.build(context));
        } catch (Exception e) {
            Diag.write(context, "виджет", e);
        }
    }
}
