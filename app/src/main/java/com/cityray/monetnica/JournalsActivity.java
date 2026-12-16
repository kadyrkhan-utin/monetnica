package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Журналы — кнопками в один столбец: смены, доходы, расходы, заправки. */
public class JournalsActivity extends Activity {

    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        box = Ui.screen(this, "Журналы", Ui.TAB_FUEL);
        tile("Журнал смен", "номера, время, прибыль", ShiftLogActivity.class);
        tile("Доходы", "оплата и переводы", IncomeJournalActivity.class);
        tile("Расходы", "все траты за смены", ExpenseJournalActivity.class);
        tile("Заправки", "литры, цена, расход", FuelActivity.class);
    }

    private void tile(String title, String subtitle, final Class<?> target) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(Ui.pad(this), Ui.dp(this, 14), Ui.pad(this), Ui.dp(this, 14));
        t.setBackground(Ui.rounded(Ui.cardBg, Ui.strokeColor, Design.R_TILE, this));
        t.setMinimumHeight(Ui.tap(this));

        t.addView(Ui.h2(this, title));
        TextView s = Ui.muted(this, subtitle);
        s.setPadding(0, Ui.dp(this, 4), 0, 0);
        t.addView(s);
        t.setOnClickListener(v -> startActivity(new Intent(this, target)));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 12);
        box.addView(t, lp);
    }
}
