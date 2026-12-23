package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;

/** Поездки одной смены: список, правка, удаление и добавление задним числом. */
public class YandexTripsActivity extends Activity {

    static final String EXTRA_SHIFT = "shiftId";

    private Store store;
    private Shift shift;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.findShift(getIntent().getStringExtra(EXTRA_SHIFT));
        if (shift == null) {
            Ui.toast(this, "Смена не найдена");
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (shift != null) render();
    }

    private void render() {
        Settings st = store.settings;
        box = Ui.screen(this, st.aggName + ": поездки", -1);

        LinearLayout summary = Ui.card(this);
        summary.addView(Ui.h2(this, YandexUi.balanceTitle(st)));
        YandexUi.summaryRows(this, summary, shift, st, true);
        summary.addView(Ui.muted(this, "Сумма поездок справочная: в доход и прибыль "
                + "смены она не входит."));
        box.addView(summary);

        Button add = Ui.button(this, "Добавить поездку",
                v -> YandexTripForm.addWithTime(this, store, shift, this::render));
        Ui.addButton(box, add);

        LinearLayout list = Ui.card(this);
        list.addView(Ui.h2(this, "Поездки"));

        ArrayList<YandexTrip> trips = new ArrayList<>(shift.yandexTrips);
        Collections.sort(trips, (a, b) -> Long.compare(b.at, a.at));
        if (trips.isEmpty()) {
            list.addView(Ui.muted(this, "Поездок нет. Добавьте первой — можно задним числом."));
        }
        for (final YandexTrip trip : trips) {
            list.addView(Ui.divider(this));
            list.addView(Ui.row(this, Fmt.dateTime(trip.at), Fmt.money2(trip.amount)));
            TripUi.addTrip(this, list, trip, st);
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.END);
            actions.addView(Ui.link(this, "Редактировать",
                    v -> YandexTripForm.edit(this, store, shift, trip, this::render)));
            actions.addView(Ui.link(this, "Удалить", v -> Ui.confirm(this,
                    "Удалить поездку?",
                    "Поездка на " + Fmt.money2(trip.amount) + " от " + Fmt.dateTime(trip.at)
                            + " удалится. Доход и прибыль смены не изменятся.",
                    "Удалить", () -> {
                        shift.yandexTrips.remove(trip);
                        shift.updatedAt = System.currentTimeMillis();
                        store.save();
                        render();
                    })));
            list.addView(actions);
        }
        box.addView(list);
    }
}
