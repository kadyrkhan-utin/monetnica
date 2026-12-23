package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import java.util.List;

/** Приём оплаты из виджета: наличные отдельно, карта отдельно. */
public class QuickPayActivity extends Activity {

    private Store store;
    private Shift shift;
    private LinearLayout box;
    private TripCalcPanel tripPanel;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.activeShift();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        tripPanel = null;
        box = Ui.screen(this, "Оплата от пассажира", -1);
        Ui.imePadding(box);

        if (shift == null) {
            box.addView(Ui.muted(this, "Смена не начата. Приход записывается внутрь смены."));
            Button start = Ui.button(this, "Начать смену",
                    v -> startActivity(new Intent(this, ShiftStartActivity.class)));
            Ui.addButton(box, start);
            return;
        }

        LinearLayout cashCard = Ui.card(this);
        cashCard.addView(Ui.h2(this, "Наличные"));
        cashCard.addView(Ui.muted(this, store.settings.cashMode == 1
                ? "Сумма к оплате и сдача: программа подскажет, чем выдать."
                : "Ввод по купюрам и монетам, которые дал пассажир."));
        Button cash = Ui.button(this, "Приём наличных", v -> openCash());
        Ui.addButton(cashCard, cash);
        box.addView(cashCard);

        LinearLayout cardCard = Ui.card(this);
        cardCard.addView(Ui.h2(this, "Карта"));
        cardCard.addView(Ui.muted(this, "Куда пришли деньги и сколько."));

        final List<Card> cards = store.settings.enabledCards();
        if (cards.isEmpty()) {
            cardCard.addView(Ui.muted(this, "Карты не заданы в настройках."));
            box.addView(cardCard);
        } else {
            cardCard.addView(Ui.muted(this, "Сумма, ₸"));
            final EditText amount = Ui.number(this, "0");
            cardCard.addView(amount);

            final RadioGroup rg = new RadioGroup(this);
            for (int i = 0; i < cards.size(); i++) {
                RadioButton rb = new RadioButton(this);
                rb.setId(600 + i);
                rb.setText(cards.get(i).name);
                rb.setTextColor(Ui.textColor);
                rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
                rg.addView(rb);
            }
            rg.check(600);
            cardCard.addView(rg);

            final TripCalcPanel cardTrip = TripCalcPanel.addPlain(this, cardCard, store, shift,
                    () -> Fmt.parse(amount.getText().toString()));
            tripPanel = cardTrip;
            amount.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                public void afterTextChanged(Editable s) {
                    if (cardTrip != null) cardTrip.refresh();
                }
            });

            Button save = Ui.button(this, "Записать на карту", v -> saveCard(amount, rg, cards));
            Ui.addButton(cardCard, save);
            box.addView(cardCard);
        }

        if (!shift.paused) {
            LinearLayout yandexCard = Ui.card(this);
            yandexCard.addView(Ui.h2(this, "На баланс " + store.settings.aggName));
            yandexCard.addView(Ui.muted(this, "Справочная поездка Яндекс Про: в доход и прибыль не входит."));
            Button yandex = Ui.button(this, "Поездка Яндекс", v ->
                    YandexTripForm.addAmountOnly(this, store, shift, this::finish));
            Ui.addButton(yandexCard, yandex);
            box.addView(yandexCard);
        }

        Button open = Ui.ghost(this, "Открыть программу",
                v -> startActivity(new Intent(this, MainActivity.class)));
        Ui.addButton(box, open);
    }

    private void openCash() {
        Intent i;
        if (store.settings.cashMode == 1) {
            i = new Intent(this, CashChangeActivity.class);
        } else {
            i = new Intent(this, CashActivity.class)
                    .putExtra("shiftId", shift.id)
                    .putExtra("mode", "income")
                    .putExtra("part", "all")
                    .putExtra("tripCalc", true);
        }
        startActivity(i);
        finish();
    }

    private void saveCard(EditText amount, RadioGroup rg, List<Card> cards) {
        double sum = Fmt.parse(amount.getText().toString());
        if (sum <= 0) {
            Ui.toast(this, "Введите сумму");
            return;
        }
        if (tripPanel != null && !tripPanel.validateForSave()) return;
        int checked = rg.getCheckedRadioButtonId();
        int idx = checked - 600;
        Payment p = new Payment();
        p.source = C.CARD;
        p.cardId = idx >= 0 && idx < cards.size() ? cards.get(idx).id : "";
        p.amount = sum;
        p.at = System.currentTimeMillis();
        if (tripPanel != null) tripPanel.applyTo(p);
        shift.addPayment(p);
        store.save();
        Widgets.refresh(this);
        Ui.toast(this, "Записано: " + Fmt.money(sum));
        finish();
    }
}
