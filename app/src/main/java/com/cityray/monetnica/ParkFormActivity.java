package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Добавление и правка таксопарка: название и процент. */
public class ParkFormActivity extends Activity {

    private Store store;
    private Park park;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        park = store.settings.parkById(getIntent().getStringExtra("parkId"));
        boolean isNew = park == null;
        if (isNew) park = new Park();

        LinearLayout box = Ui.screen(this, isNew ? "Новый таксопарк" : "Таксопарк", -1);

        LinearLayout c = Ui.card(this);
        final EditText name = Ui.text(this, "название парка, например AltynJol");
        name.setText(park.name);
        c.addView(label("Название таксопарка"));
        c.addView(name);

        final EditText percent = Ui.number(this, "например 2");
        percent.setText(Fmt.num2(park.percent).replace(",00", ""));
        c.addView(label("Сколько забирает парк, % от заказа"));
        c.addView(percent);

        final Park target = park;
        box.addView(c);

        Button save = Ui.button(this, "Сохранить", v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) {
                Ui.toast(this, "Впишите название парка");
                return;
            }
            double p = Fmt.parse(percent.getText().toString());
            if (p < 0 || p > 60) {
                Ui.toast(this, "Процент выглядит странно: 0–60");
                return;
            }
            target.name = n;
            target.percent = p;
            if (isNew) store.settings.parks.add(target);
            store.save();
            finish();
        });
        Ui.addButton(box, save);

        if (!isNew) {
            Button del = Ui.danger(this, "Удалить таксопарк", v -> Ui.confirm(this,
                    "Удалить таксопарк?",
                    park.name + " исчезнет из списка. Прошлые смены сохранятся.",
                    "Удалить", () -> {
                        store.settings.parks.remove(park);
                        store.save();
                        finish();
                    }));
            Ui.addButton(box, del);
        }
    }

    private TextView label(String s) {
        TextView t = Ui.muted(this, s);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        return t;
    }
}
