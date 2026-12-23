package com.cityray.monetnica;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;

/** Быстрый приём на карту с необязательным одометром и предпросмотром. */
final class TripCardForm {

    private TripCardForm() {
    }

    static void card(final Activity a, final Store store, final Shift shift,
                     String title, final String cardId, final Runnable onDone) {
        final EditText amount = Ui.number(a, "Сумма, ₸");
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0);
        body.addView(amount);
        body.addView(Ui.muted(a, "Сумма, которая поступила на карту."));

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
                .setTitle(title)
                .setView(body)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Записать", null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double sum = Fmt.parse(amount.getText().toString());
            if (sum <= 0) {
                Ui.toast(a, "Введите сумму");
                return;
            }
            if (panel != null && !panel.validateForSave()) return;
            Payment p = new Payment();
            p.source = C.CARD;
            p.cardId = cardId;
            p.amount = sum;
            p.at = System.currentTimeMillis();
            if (panel != null) panel.applyTo(p);
            shift.addPayment(p);
            shift.updatedAt = System.currentTimeMillis();
            store.save();
            Widgets.refresh(a);
            dialog.dismiss();
            Ui.toast(a, "Записано: " + Fmt.money(sum));
            if (onDone != null) onDone.run();
        });
    }
}
