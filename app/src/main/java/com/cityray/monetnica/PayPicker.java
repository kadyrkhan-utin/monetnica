package com.cityray.monetnica;

import android.app.Activity;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import java.util.List;

/**
 * Выбор «откуда деньги»: наличные и все включённые карты из настроек.
 * Одно место, чтобы источник и карта не расходились при сохранении и правке.
 */
final class PayPicker {

    static final int ID_CASH = 100;
    static final int ID_CARD = 200;
    static final int ID_AGG = 300;

    private PayPicker() {
    }

    static RadioGroup group(Activity a, Store store, String source, String cardId) {
        return group(a, store, source, cardId, false);
    }

    static RadioGroup group(Activity a, Store store, String source, String cardId,
                            boolean allowAgg) {
        RadioGroup rg = new RadioGroup(a);
        rg.setOrientation(RadioGroup.VERTICAL);

        RadioButton cash = new RadioButton(a);
        cash.setId(ID_CASH);
        cash.setText("Наличные");
        cash.setTextColor(Ui.textColor);
        cash.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
        rg.addView(cash);
        if (C.CASH.equals(source)) rg.check(ID_CASH);

        List<Card> cards = store.settings.enabledCards();
        for (int i = 0; i < cards.size(); i++) {
            RadioButton rb = new RadioButton(a);
            rb.setId(ID_CARD + i);
            rb.setText("Карта " + cards.get(i).name);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            rg.addView(rb);
            if (C.CARD.equals(source) && cards.get(i).id.equals(cardId)) {
                rg.check(ID_CARD + i);
            }
        }
        if (allowAgg) {
            RadioButton agg = new RadioButton(a);
            agg.setId(ID_AGG);
            agg.setText("Баланс " + store.settings.aggName);
            agg.setTextColor(Ui.textColor);
            agg.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            rg.addView(agg);
            if (C.AGG_BALANCE.equals(source)) rg.check(ID_AGG);
        }

        if (rg.getCheckedRadioButtonId() == -1) {
            // источник не найден (карту удалили) — показываем наличные, но не врём молча
            rg.check(ID_CASH);
        }
        return rg;
    }

    /** @return {source, cardId} */
    static String[] read(RadioGroup rg, Store store) {
        int checked = rg.getCheckedRadioButtonId();
        if (checked == ID_AGG) return new String[]{C.AGG_BALANCE, ""};
        if (checked >= ID_CARD) {
            List<Card> cards = store.settings.enabledCards();
            int idx = checked - ID_CARD;
            if (idx >= 0 && idx < cards.size()) {
                return new String[]{C.CARD, cards.get(idx).id};
            }
        }
        return new String[]{C.CASH, ""};
    }

    static String name(Store store, String source, String cardId) {
        if (C.CARD.equals(source)) {
            Card c = store.settings.cardById(cardId);
            return c == null ? "карта" : "карта " + c.name;
        }
        if (C.AGG_BALANCE.equals(source)) return "баланс " + store.settings.aggName;
        return "наличные";
    }
}
