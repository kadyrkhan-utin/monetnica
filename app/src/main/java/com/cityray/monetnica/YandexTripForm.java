package com.cityray.monetnica;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.Calendar;

/** Окна ввода поездки Яндекс Про: только сумма или сумма с временем. */
final class YandexTripForm {

    private YandexTripForm() {
    }

    /** Кнопка на главной и в «Смене»: сумма, время — момент нажатия. */
    static void addAmountOnly(final Activity a, final Store store, final Shift shift,
                              final Runnable onDone) {
        final EditText amount = Ui.number(a, "Сумма, ₸");
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0);
        body.addView(amount);
        body.addView(Ui.muted(a, "Оплата картой пассажира до удержаний, "
                + "без чаевых и бонусов."));

        final TripCalcPanel panel = TripCalcPanel.addPlain(a, body, store, shift,
                () -> Fmt.parse(amount.getText().toString()));
        amount.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                if (panel != null) panel.refresh();
            }
        });

        final AlertDialog dialog = Ui.dialog(a)
                .setTitle("Поездка Яндекс")
                .setView(body)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Записать", null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double value = amountValue(amount);
            if (value <= 0) {
                Ui.toast(a, "Введите сумму больше нуля");
                return;
            }
            if (panel != null && !panel.validateForSave()) return;
            saveTrip(store, shift, null, value, System.currentTimeMillis(), panel);
            dialog.dismiss();
            if (onDone != null) onDone.run();
        });
    }

    /** «Добавить» из списка: сумма и дата/время. */
    static void addWithTime(final Activity a, final Store store, final Shift shift,
                            final Runnable onDone) {
        editTrip(a, store, shift, null, System.currentTimeMillis(), "Поездка Яндекс",
                "Добавить", onDone);
    }

    /** «Редактировать» в списке: сумма и дата/время. */
    static void edit(final Activity a, final Store store, final Shift shift,
                     final YandexTrip trip, final Runnable onDone) {
        editTrip(a, store, shift, trip, trip == null ? System.currentTimeMillis() : trip.at,
                "Правка поездки", "Сохранить", onDone);
    }

    private static void editTrip(final Activity a, final Store store, final Shift shift,
                                 final YandexTrip trip, long initialAt,
                                 String title, String positive, final Runnable onDone) {
        final Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(initialAt > 0 ? initialAt : System.currentTimeMillis());
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        final EditText amount = Ui.number(a, "Сумма, ₸");
        if (trip != null) amount.setText(Fmt.num2(trip.amount).replace(",00", ""));

        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0);
        body.addView(amount);
        body.addView(Ui.muted(a, "Оплата картой пассажира до удержаний, "
                + "без чаевых и бонусов."));
        body.addView(Ui.muted(a, "Время поездки"));

        final Button date = Ui.link(a, "Дата: " + Fmt.date(cal.getTimeInMillis()), v -> { });
        final Button time = Ui.link(a, "Время: " + Fmt.time(cal.getTimeInMillis()), v -> { });
        date.setOnClickListener(v -> new DatePickerDialog(a, (view, year, month, day) -> {
            cal.set(Calendar.YEAR, year);
            cal.set(Calendar.MONTH, month);
            cal.set(Calendar.DAY_OF_MONTH, day);
            date.setText("Дата: " + Fmt.date(cal.getTimeInMillis()));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)).show());
        time.setOnClickListener(v -> new TimePickerDialog(a, (view, hour, minute) -> {
            cal.set(Calendar.HOUR_OF_DAY, hour);
            cal.set(Calendar.MINUTE, minute);
            time.setText("Время: " + Fmt.time(cal.getTimeInMillis()));
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show());

        LinearLayout when = new LinearLayout(a);
        when.setOrientation(LinearLayout.HORIZONTAL);
        when.addView(date);
        when.addView(time);
        body.addView(when);

        final AlertDialog dialog = Ui.dialog(a)
                .setTitle(title)
                .setView(body)
                .setNegativeButton("Отмена", null)
                .setPositiveButton(positive, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double value = amountValue(amount);
            if (value <= 0) {
                Ui.toast(a, "Введите сумму больше нуля");
                return;
            }
            saveTrip(store, shift, trip, value, cal.getTimeInMillis());
            dialog.dismiss();
            if (onDone != null) onDone.run();
        });
    }

    /** Деньги — с точностью до двух знаков; ноль и отрицательные не принимаем. */
    private static double amountValue(EditText field) {
        double value = Fmt.parse(field.getText() == null ? "" : field.getText().toString());
        if (value <= 0) return 0;
        double rounded = Math.round(value * 100.0) / 100.0;
        return rounded > 0 ? rounded : 0;
    }

    private static void saveTrip(Store store, Shift shift, YandexTrip trip,
                                 double amount, long at) {
        saveTrip(store, shift, trip, amount, at, null);
    }

    private static void saveTrip(Store store, Shift shift, YandexTrip trip,
                                 double amount, long at, TripCalcPanel panel) {
        if (trip == null) {
            trip = new YandexTrip();
            shift.yandexTrips.add(trip);
        }
        trip.amount = amount;
        trip.at = at;
        if (panel != null) panel.applyTo(trip);
        shift.updatedAt = System.currentTimeMillis();
        store.save();
    }
}
