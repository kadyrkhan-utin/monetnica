package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Добавление и правка карты: название банка. */
public class CardFormActivity extends Activity {

    private Store store;
    private Card card;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        card = store.settings.cardById(getIntent().getStringExtra("cardId"));
        boolean isNew = card == null;
        if (isNew) card = new Card();

        LinearLayout box = Ui.screen(this, isNew ? "Новая карта" : "Карта", -1);

        LinearLayout c = Ui.card(this);
        final EditText name = Ui.text(this, "например Kaspi Gold, Halyk");
        name.setText(card.name);
        c.addView(label("Банк или название карты"));
        c.addView(name);
        box.addView(c);

        final Card target = card;
        Button save = Ui.button(this, "Сохранить карту", v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) {
                Ui.toast(this, "Впишите название");
                return;
            }
            target.name = n;
            if (isNew) store.settings.cards.add(target);
            store.save();
            finish();
        });
        Ui.addButton(box, save);

        if (!isNew) {
            Button del = Ui.danger(this, "Удалить карту", v -> Ui.confirm(this,
                    "Удалить карту?",
                    card.name + " исчезнет из списка и из мастера закрытия смены.",
                    "Удалить", () -> {
                        store.settings.cards.remove(card);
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
