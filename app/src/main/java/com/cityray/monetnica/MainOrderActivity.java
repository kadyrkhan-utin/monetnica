package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/** Порядок блоков на главной: стрелками вверх и вниз. */
public class MainOrderActivity extends Activity {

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

    private String title(String id) {
        if ("tiles".equals(id)) return "Оплата от пассажира, расходы, заправка";
        if ("qr".equals(id)) return "QR и соцсети";
        if ("shift".equals(id)) return "Смена идёт";
        if ("totals".equals(id)) return "Итоги";
        return id;
    }

    private String hint(String id) {
        Settings st = store.settings;
        if ("shift".equals(id) && !st.showMainShift) return "скрыт в настройках";
        if ("totals".equals(id) && !st.showMainTotals) return "скрыт в настройках";
        return "";
    }

    private void render() {
        box = Ui.screen(this, "Порядок блоков", -1);
        box.addView(Ui.muted(this, "Переставьте блоки стрелками. Скрытые блоки остаются "
                + "на месте и включаются своим переключателем."));

        ArrayList<String> order = store.settings.mainOrder;
        LinearLayout card = Ui.card(this);

        for (int i = 0; i < order.size(); i++) {
            final int index = i;
            final String id = order.get(i);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView t = Ui.body(this, (i + 1) + ". " + title(id));
            texts.addView(t);
            String hint = hint(id);
            if (!hint.isEmpty()) texts.addView(Ui.muted(this, hint));
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button up = Ui.ghost(this, "↑", v -> move(index, -1));
            Button down = Ui.ghost(this, "↓", v -> move(index, +1));
            if (i == 0) up.setEnabled(false);
            if (i == order.size() - 1) down.setEnabled(false);
            row.addView(up);
            row.addView(down);

            card.addView(row);
            if (i < order.size() - 1) card.addView(Ui.divider(this));
        }
        box.addView(card);
    }

    private void move(int index, int delta) {
        ArrayList<String> order = store.settings.mainOrder;
        int to = index + delta;
        if (to < 0 || to >= order.size()) return;
        String id = order.get(index);
        order.remove(index);
        order.add(to, id);
        store.save();
        render();
    }
}
