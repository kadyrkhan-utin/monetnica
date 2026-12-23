package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.view.View;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;

/**
 * Приём наличных со сдачей: стоимость поездки, принятые купюры и монеты,
 * сколько нужно отдать сдачи, выданные сдачи и остаток на каспий пассажира.
 * Таблицы номиналов — общий модуль {@link CashTable}, вид как на экране подсчёта наличных.
 */
public class CashChangeActivity extends Activity {

    private Store store;
    private Shift shift;
    private LinearLayout box;

    private CashTable acceptedTable;
    private CashTable givenTable;
    private EditText dueField;
    private EditText kaspiField;
    private android.widget.TextView acceptedSumView;
    private android.widget.TextView givenSumView;
    private android.widget.TextView changeView;
    private android.widget.TextView restView;
    private android.widget.TextView netView;
    private LinearLayout givenCard;
    private LinearLayout kaspiCard;
    private Button noChangeButton;
    private boolean noChange;
    private TripCalcPanel tripPanel;
    private double previewKzt;

    private String currency = "KZT";
    private boolean settingKaspi;
    private final HashSet<String> kaspiManual = new HashSet<>();

    private final LinkedHashMap<String, LinkedHashMap<Integer, Integer>> acceptedMaps = new LinkedHashMap<>();
    private final LinkedHashMap<String, LinkedHashMap<Integer, Integer>> givenMaps = new LinkedHashMap<>();
    private final LinkedHashMap<String, Double> dueByCur = new LinkedHashMap<>();
    private final LinkedHashMap<String, Double> kaspiByCur = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.activeShift();
        ArrayList<Currency> enabled = store.settings.enabledCurrencies();
        if (!enabled.isEmpty()) currency = enabled.get(0).code;
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        storeInputs();
    }

    private View switchButton() {
        final ArrayList<Currency> enabled = store.settings.enabledCurrencies();
        if (enabled.size() < 2) return null;
        Button b = Ui.small(this, currency, v -> {
            storeInputs();
            int idx = 0;
            for (int i = 0; i < enabled.size(); i++) {
                if (enabled.get(i).code.equals(currency)) idx = i;
            }
            currency = enabled.get((idx + 1) % enabled.size()).code;
            render();
        });
        b.setContentDescription("Переключить валюту");
        return b;
    }

    private void render() {
        box = Ui.screenWithRight(this, "Приём наличных", -1, switchButton());
        Ui.imePadding(box);

        if (shift == null) {
            box.addView(Ui.muted(this, "Смена не начата. Приход записывается внутрь смены."));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(box, start);
            return;
        }

        TextWatcher dueWatch = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                recalc();
            }
        };
        TextWatcher kaspiWatch = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                if (!settingKaspi) kaspiManual.add(currency);
            }
        };

        // 1. Стоимость поездки.
        LinearLayout trip = Ui.card(this);
        trip.addView(Ui.h2(this, "Стоимость поездки:"));
        dueField = Ui.number(this, "0");
        trip.addView(dueField);
        dueField.addTextChangedListener(dueWatch);
        box.addView(trip);

        // 2. Принятые номиналы.
        LinearLayout accCard = Ui.card(this);
        accCard.addView(Ui.h2(this, "Принятые номиналы денег:"));
        acceptedTable = new CashTable(this, store);
        acceptedTable.setListener(this::recalc);
        LinkedHashMap<Integer, Integer> accValues = acceptedMaps.get(currency);
        acceptedTable.build(accCard, currency, accValues == null
                ? new LinkedHashMap<>() : accValues);
        accCard.addView(Ui.divider(this));
        acceptedSumView = Ui.body(this, "Сумма принятых: 0");
        accCard.addView(acceptedSumView);
        box.addView(accCard);

        // 3. Сдача, которую нужно отдать.
        LinearLayout ch = Ui.card(this);
        ch.addView(Ui.h2(this, "Нужно отдать сдачи:"));
        changeView = Ui.bigAccent(this, "0");
        ch.addView(changeView);
        netView = Ui.body(this, "Принято минус выдано: 0");
        ch.addView(netView);
        noChangeButton = Ui.ghost(this, "Без сдачи", v -> toggleNoChange());
        Ui.addButton(ch, noChangeButton);
        box.addView(ch);

        // 4. Выданные сдачи.
        givenCard = Ui.card(this);
        givenCard.addView(Ui.h2(this, "Выданные сдачи:"));
        givenTable = new CashTable(this, store);
        givenTable.setListener(this::recalc);
        LinkedHashMap<Integer, Integer> givValues = givenMaps.get(currency);
        givenTable.build(givenCard, currency, givValues == null
                ? new LinkedHashMap<>() : givValues);
        givenCard.addView(Ui.divider(this));
        givenSumView = Ui.body(this, "Сумма выданных: 0");
        givenCard.addView(givenSumView);
        restView = Ui.body(this, "Остаток сдачи: 0");
        givenCard.addView(restView);
        box.addView(givenCard);

        // 5. Остаток на каспий пассажира.
        kaspiCard = Ui.card(this);
        kaspiCard.addView(Ui.h2(this, "Выдано на каспий пассажира:"));
        kaspiField = Ui.number(this, "0");
        kaspiCard.addView(kaspiField);
        kaspiField.addTextChangedListener(kaspiWatch);
        kaspiCard.addView(Ui.muted(this, "Подставляется остаток сдачи (нужно отдать минус выданные). "
                + "Это сумма, выданная пассажиру через Каспий; можно исправить."));
        box.addView(kaspiCard);

        applyNoChange();

        Double due = dueByCur.get(currency);
        if (due != null && due > 0) dueField.setText(Fmt.num(due));
        Double k = kaspiByCur.get(currency);
        if (kaspiManual.contains(currency) && k != null) {
            settingKaspi = true;
            kaspiField.setText(Fmt.num(k));
            settingKaspi = false;
        }

        tripPanel = TripCalcPanel.addCard(this, box, store, shift, () -> previewKzt);

        // Кнопка внизу страницы: при клавиатуре уходит вверх вместе с полями (imePadding).
        Button save = Ui.button(this, "Записать приход", v -> save());
        Ui.addButton(box, save);

        recalc();
    }

    private void recalc() {
        if (dueField == null || kaspiField == null || acceptedTable == null || givenTable == null
                || acceptedSumView == null || givenSumView == null || changeView == null
                || restView == null || netView == null) {
            return;
        }
        double acc = acceptedTable.total();
        double giv = noChange ? 0 : givenTable.total();
        double due = Fmt.parse(dueField.getText().toString());
        Calc.Change res = Calc.change(acc, due, giv);
        double need = res.need;
        double rest = res.rest;

        String sym = store.settings.symbol(currency);
        acceptedSumView.setText("Сумма принятых: " + Fmt.num(acc) + " " + sym);
        givenSumView.setText("Сумма выданных: " + Fmt.num(giv) + " " + sym);
        changeView.setText((need > 0 ? Fmt.num(need) : "0") + " " + sym);
        restView.setText("Остаток сдачи: " + (rest > 0 ? Fmt.num(rest) : "0") + " " + sym);
        netView.setText("Принято минус выдано: " + Fmt.num(Calc.cashNet(acc, giv)) + " " + sym);
        previewKzt = Calc.cashNet(acc, giv) * store.settings.rate(currency);
        if (tripPanel != null) tripPanel.refresh();

        if (!kaspiManual.contains(currency)) {
            settingKaspi = true;
            kaspiField.setText(Fmt.num(rest));
            settingKaspi = false;
        }
    }

    private void toggleNoChange() {
        noChange = !noChange;
        applyNoChange();
        recalc();
    }

    private void applyNoChange() {
        if (givenCard != null) givenCard.setVisibility(noChange ? View.GONE : View.VISIBLE);
        if (kaspiCard != null) kaspiCard.setVisibility(noChange ? View.GONE : View.VISIBLE);
        if (noChangeButton != null) noChangeButton.setText(noChange ? "Со сдачей" : "Без сдачи");
    }

    private void storeInputs() {
        if (dueField != null) dueByCur.put(currency, Fmt.parse(dueField.getText().toString()));
        if (kaspiField != null) kaspiByCur.put(currency, Fmt.parse(kaspiField.getText().toString()));
        if (acceptedTable != null) acceptedMaps.put(currency, acceptedTable.counts());
        if (givenTable != null) givenMaps.put(currency, givenTable.counts());
    }

    private void save() {
        double due = Fmt.parse(dueField.getText().toString());
        if (due <= 0) {
            Ui.toast(this, "Введите стоимость поездки");
            return;
        }
        double acc = acceptedTable.total();
        double giv = noChange ? 0 : givenTable.total();
        double net = Calc.cashNet(acc, giv);
        if (net <= 0) {
            Ui.toast(this, "Введите принятые номиналы");
            return;
        }
        if (tripPanel != null && !tripPanel.validateForSave()) return;
        Payment p = new Payment();
        p.source = C.CASH;
        p.currency = currency;
        p.amount = net;
        p.at = System.currentTimeMillis();
        if (tripPanel != null) tripPanel.applyTo(p);
        shift.addPayment(p);
        store.save();
        Widgets.refresh(this);
        Ui.toast(this, "Записано: " + Fmt.num(net) + " " + store.settings.symbol(currency));
        finish();
    }
}
