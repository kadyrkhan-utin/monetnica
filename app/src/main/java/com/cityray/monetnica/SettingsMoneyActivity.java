package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

/** Деньги: ставки агрегатора, таксопарки, карты. */
public class SettingsMoneyActivity extends Activity {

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

    private String section = "";

    private boolean sec(String name) {
        return section.isEmpty() || section.equals(name);
    }

    private String sectionTitle() {
        if ("parks".equals(section)) return "Таксопарки";
        if ("cards".equals(section)) return "Банковские карты";
        if ("currency".equals(section)) return "Валюты кассы";
        if ("cash".equals(section)) return "Касса";
        return store.settings.aggName;
    }

    private void render() {
        Settings st = store.settings;
        section = getIntent().getStringExtra("section");
        if (section == null) section = "";
        box = Ui.screen(this, sectionTitle(), -1);

        if (sec("agg")) {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, st.aggName + ": ставки"));
        c.addView(Ui.row(this, "Комиссия сервиса", Fmt.num2(st.aggService) + "%"));
        c.addView(Ui.row(this, "НДС", Fmt.num2(st.aggVat) + "%"));
        c.addView(Ui.row(this, "Соц. платежи", Fmt.num2(st.aggSocial) + "%"));
        c.addView(Ui.row(this, "Комиссия при выводе", Fmt.num2(st.aggWithdraw) + "%"));
        c.addView(Ui.muted(this, "Комиссию парка задаёт сам парк — она в списке ниже. "
                + "Ставки считаются от оплаты пассажиров."));
        Button edit = Ui.ghost(this, "Изменить ставки", v -> ratesDialog());
        Ui.addButton(c, edit);
        box.addView(c);

        LinearLayout profit = Ui.card(this);
        profit.addView(Ui.h2(this, "Чистая прибыль"));
        final android.widget.CheckBox withoutFuel = new android.widget.CheckBox(this);
        withoutFuel.setText("Не вычитать заправку с баланса «" + st.aggName + "» из чистой прибыли");
        withoutFuel.setTextColor(Ui.textColor);
        withoutFuel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        withoutFuel.setChecked(st.excludeAggFuelFromProfit);
        withoutFuel.setOnCheckedChangeListener((b, v) -> {
            st.excludeAggFuelFromProfit = v;
            store.save();
        });
        profit.addView(withoutFuel);
        profit.addView(Ui.muted(this, "Если включено, заправки с баланса «" + st.aggName
                + "» не уменьшают чистую прибыль. Расходы при этом не меняются. "
                + "Снимите галочку, чтобы считать как раньше."));
        box.addView(profit);
        }

        if (sec("parks")) {
        LinearLayout p = Ui.card(this);
        p.addView(Ui.h2(this, "Таксопарки"));
        if (st.parks.isEmpty()) p.addView(Ui.muted(this, "Парков нет."));
        for (final Park park : st.parks) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(Ui.body(this, park.name));
            info.addView(Ui.muted(this, "забирает " + Fmt.num2(park.percent) + "%"
                    + (park.unwithdrawn > 0 ? " · не выведено " + Fmt.money(park.unwithdrawn) : "")));
            row.addView(info, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.link(this, "изм.", v -> editPark(park)));
            Button del = Ui.link(this, "×", v -> Ui.confirm(this, "Удалить таксопарк?",
                    park.name + " исчезнет из списка. Прошлые смены сохранятся.", "Удалить", () -> {
                        st.parks.remove(park);
                        store.save();
                        render();
                    }));
            del.setTextColor(Ui.dangerColor);
            row.addView(del);
            p.addView(row);
        }
        Button addPark = Ui.ghost(this, "+ Таксопарк", v -> addPark());
        Ui.addButton(p, addPark);
        box.addView(p);
        }

        if (sec("cards")) {
        LinearLayout cards = Ui.card(this);
        cards.addView(Ui.h2(this, "Карты"));
        cards.addView(Ui.muted(this, "По включённым картам мастер закрытия смены спросит остаток."));
        if (st.cards.isEmpty()) cards.addView(Ui.muted(this, "Карт нет."));
        for (final Card card : st.cards) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            final android.widget.CheckBox on = new android.widget.CheckBox(this);
            on.setText(card.name);
            on.setTextColor(Ui.textColor);
            on.setChecked(card.enabled);
            on.setOnCheckedChangeListener((b, v) -> {
                card.enabled = v;
                store.save();
            });
            row.addView(on, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.link(this, "изм.", v -> startActivity(new Intent(this, CardFormActivity.class)
                    .putExtra("cardId", card.id))));
            Button del = Ui.link(this, "×", v -> Ui.confirm(this, "Удалить карту?",
                    card.name + " исчезнет из списка и из мастеров смены.", "Удалить", () -> {
                        st.cards.remove(card);
                        store.save();
                        render();
                    }));
            del.setTextColor(Ui.dangerColor);
            row.addView(del);
            cards.addView(row);
        }
        Button addCard = Ui.ghost(this, "+ Карта", v -> startActivity(new Intent(this, CardFormActivity.class)));
        Ui.addButton(cards, addCard);
        box.addView(cards);
        }

        if (sec("currency")) currencies();
        if (sec("cash")) cashCard();
    }

    // ---------- валюты ----------

    /** Логика кассы: ввод по номиналам или расчёт со сдачей. */
    private void cashCard() {
        final Settings st = store.settings;
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Логика приёма наличных"));
        c.addView(Ui.muted(this, "Первая: вводите купюры и монеты, которые дал пассажир. "
                + "Вторая: вводите сумму к оплате и сколько дали — программа считает сдачу "
                + "и подсказывает, чем её выдать."));

        final RadioGroup rg = new RadioGroup(this);
        String[] names = {"По номиналам (как сейчас)",
                "Со сдачей: сумма к оплате и подсказка выдачи"};
        for (int i = 0; i < names.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(8100 + i);
            rb.setText(names[i]);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            rg.addView(rb);
            if (st.cashMode == i) rg.check(8100 + i);
        }
        if (rg.getCheckedRadioButtonId() == -1) rg.check(8100);
        rg.setOnCheckedChangeListener((g, id) -> {
            st.cashMode = id - 8100;
            store.save();
        });
        c.addView(rg);
        box.addView(c);
    }

    private void currencies() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Валюты кассы"));
        c.addView(Ui.muted(this, "Включите те, в которых принимаете наличные. Курс нужен, "
                + "чтобы итоги смены считались в тенге."));

        for (final Currency cur : store.settings.currencies) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

            final android.widget.CheckBox on = new android.widget.CheckBox(this);
            on.setText(cur.code + " " + cur.symbol
                    + (cur.rate == 1 ? "" : " · " + Fmt.num2(cur.rate) + " ₸"));
            on.setTextColor(Ui.textColor);
            on.setChecked(cur.enabled);
            on.setOnCheckedChangeListener((b, v) -> {
                cur.enabled = v;
                store.save();
            });
            row.addView(on, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            if (!"KZT".equals(cur.code)) {
                row.addView(Ui.link(this, "курс", v -> rateDialog(cur)));
            }
            c.addView(row);
        }
        box.addView(c);
    }

    private void rateDialog(final Currency cur) {
        final EditText rate = Ui.number(this, "тенге за 1 " + cur.code);
        rate.setText(Fmt.num2(cur.rate));
        Ui.dialog(this).setTitle("Курс " + cur.code).setView(rate)
                .setMessage("Сколько тенге стоит одна единица валюты. Обновляйте вручную.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    double v = Fmt.parse(rate.getText().toString());
                    if (v <= 0) {
                        Ui.toast(this, "Курс должен быть больше нуля");
                        return;
                    }
                    cur.rate = v;
                    store.save();
                    render();
                }).show();
    }

    private void addPark() {
        startActivity(new Intent(this, ParkFormActivity.class));
    }

    private void editPark(Park park) {
        startActivity(new Intent(this, ParkFormActivity.class).putExtra("parkId", park.id));
    }

    private void ratesDialog() {
        Settings st = store.settings;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        v.addView(Ui.muted(this, "Комиссия сервиса, %"));
        final EditText service = Ui.number(this, "0");
        service.setText(num(st.aggService));
        v.addView(service);

        v.addView(Ui.muted(this, "НДС, %"));
        final EditText vat = Ui.number(this, "0");
        vat.setText(num(st.aggVat));
        v.addView(vat);

        v.addView(Ui.muted(this, "Соц. платежи, %"));
        final EditText social = Ui.number(this, "0");
        social.setText(num(st.aggSocial));
        v.addView(social);

        v.addView(Ui.muted(this, "Комиссия при выводе, %"));
        final EditText withdraw = Ui.number(this, "0");
        withdraw.setText(num(st.aggWithdraw));
        v.addView(withdraw);

        Ui.dialog(this).setTitle("Ставки").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    st.aggService = Fmt.parse(service.getText().toString());
                    st.aggVat = Fmt.parse(vat.getText().toString());
                    st.aggSocial = Fmt.parse(social.getText().toString());
                    st.aggWithdraw = Fmt.parse(withdraw.getText().toString());
                    store.save();
                    render();
                }).show();
    }

    private static String num(double v) {
        return Fmt.num2(v).replace(",00", "");
    }
}
