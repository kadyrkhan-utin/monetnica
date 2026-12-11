package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

/** Автомобиль и гараж: машины, виды топлива, себестоимость километра. */
public class SettingsGarageActivity extends Activity {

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
        if ("fuel".equals(section)) return "Виды топлива";
        if ("perkm".equals(section)) return "Себестоимость километра";
        return "Гараж";
    }

    private void render() {
        section = getIntent().getStringExtra("section");
        if (section == null) section = "";
        box = Ui.screen(this, sectionTitle(), -1);

        if (sec("garage")) {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Гараж"));
        c.addView(Ui.muted(this, "В начале смены водитель выбирает машину из гаража."));
        if (store.settings.cars.isEmpty()) {
            c.addView(Ui.muted(this, "Машин пока нет."));
        }
        for (final Car car : store.settings.cars) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

            LinearLayout top = new LinearLayout(this);
            TextView nm = Ui.body(this, car.title());
            nm.setTypeface(nm.getTypeface(), android.graphics.Typeface.BOLD);
            top.addView(nm, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(Ui.link(this, "изм.", v -> edit(car)));
            row.addView(top);

            StringBuilder sub = new StringBuilder();
            for (CarFuel f : car.fuels) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append(C.fuelName(f.kind)).append(" ")
                        .append(Fmt.num2(f.tank)).append(" ").append(f.unit());
            }
            row.addView(Ui.muted(this, sub.toString()));
            c.addView(row);
        }
        Button add = Ui.ghost(this, "+ Автомобиль", v -> startActivity(
                new android.content.Intent(this, CarFormActivity.class)));
        Ui.addButton(c, add);
        box.addView(c);
        }

        if (sec("fuel")) {
        LinearLayout f = Ui.card(this);
        f.addView(Ui.h2(this, "Виды топлива для заправок"));
        f.addView(Ui.muted(this, "Цена за единицу подставляется в мастер заправки."));
        for (final FuelType t : store.settings.fuels) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(Ui.body(this, t.name + ", " + t.unit));
            String sub = t.normPer100 > 0
                    ? "норма " + Fmt.num2(t.normPer100) + " " + t.unit + "/100 км"
                    : "норма не задана";
            if (t.price > 0) sub += " · " + Fmt.money1(t.price) + "/" + t.unit;
            info.addView(Ui.muted(this, sub));
            row.addView(info, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.link(this, "изм.", v -> fuelDialog(t)));
            if (store.settings.fuels.size() > 1) {
                Button del = Ui.link(this, "×", v -> Ui.confirm(this, "Удалить вид топлива?",
                        t.name + " исчезнет из списка заправок.", "Удалить", () -> {
                            store.settings.fuels.remove(t);
                            store.save();
                            render();
                        }));
                del.setTextColor(Ui.dangerColor);
                row.addView(del);
            }
            f.addView(row);
        }
        Button addFuel = Ui.ghost(this, "+ Вид топлива", v -> fuelDialog(null));
        Ui.addButton(f, addFuel);
        box.addView(f);
        }

        if (sec("perkm")) {
        LinearLayout km = Ui.card(this);
        km.addView(Ui.h2(this, "Себестоимость километра"));
        km.addView(Ui.muted(this, "Необязательно. Нужна, чтобы видеть норму и маржу."));
        km.addView(Ui.row(this, "ТО и ремонт, ₸/км", Fmt.money1(store.settings.servicePerKm)));
        km.addView(Ui.row(this, "Шины, ₸/км", Fmt.money1(store.settings.tiresPerKm)));
        km.addView(Ui.row(this, "Амортизация, ₸/км", Fmt.money1(store.settings.amortPerKm)));
        km.addView(Ui.row(this, "Итого", Fmt.money1(Calc.normCostPerKm(store.settings))));
        Button edit = Ui.ghost(this, "Изменить", v -> perKmDialog());
        Ui.addButton(km, edit);
        box.addView(km);
        }
    }

    private void edit(Car car) {
        startActivity(new android.content.Intent(this, CarFormActivity.class)
                .putExtra("carId", car.id));
    }

    private void perKmDialog() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        v.addView(Ui.muted(this, "ТО, ₸/км"));
        final EditText service = Ui.number(this, "0");
        if (store.settings.servicePerKm > 0) service.setText(num(store.settings.servicePerKm));
        v.addView(service);
        v.addView(Ui.muted(this, "Шины, ₸/км"));
        final EditText tires = Ui.number(this, "0");
        if (store.settings.tiresPerKm > 0) tires.setText(num(store.settings.tiresPerKm));
        v.addView(tires);
        v.addView(Ui.muted(this, "Амортизация, ₸/км"));
        final EditText amort = Ui.number(this, "0");
        if (store.settings.amortPerKm > 0) amort.setText(num(store.settings.amortPerKm));
        v.addView(amort);

        Ui.dialog(this).setTitle("Себестоимость километра").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    store.settings.servicePerKm = Fmt.parse(service.getText().toString());
                    store.settings.tiresPerKm = Fmt.parse(tires.getText().toString());
                    store.settings.amortPerKm = Fmt.parse(amort.getText().toString());
                    store.save();
                    render();
                }).show();
    }

    private static String num(double v) {
        return Fmt.num2(v).replace(",00", "");
    }

    private void fuelDialog(final FuelType existing) {
        final FuelType t = existing == null ? new FuelType() : existing;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        v.addView(Ui.muted(this, "Название"));
        final EditText name = Ui.text(this, "бензин, газ, электричество");
        name.setText(t.name);
        v.addView(name);

        v.addView(Ui.muted(this, "Единица"));
        final EditText unit = Ui.text(this, "л или кВт·ч");
        unit.setText(t.unit);
        v.addView(unit);

        v.addView(Ui.muted(this, "Цена за единицу, ₸"));
        final EditText price = Ui.number(this, "0");
        if (t.price > 0) price.setText(num(t.price));
        v.addView(price);

        v.addView(Ui.muted(this, "Норма на 100 км"));
        final EditText norm = Ui.number(this, "0");
        if (t.normPer100 > 0) norm.setText(num(t.normPer100));
        v.addView(norm);

        v.addView(Ui.muted(this, "Бак"));
        v.addView(Ui.muted(this, "Выберите бак, в который заливается это топливо. "
                + "92, 95 и 98 идут в бензиновый бак и считаются вместе; дизель, газ и "
                + "электричество — каждый в своём."));
        final RadioGroup tanks = new RadioGroup(this);
        String[] tankNames = {"Бензиновый бак", "Дизельный бак", "Газовый баллон",
                "Электричество", "Водород"};
        String[] tankIds = {"PETROL", "DIESEL", "GAS", "ELECTRIC", "HYDROGEN"};
        for (int i = 0; i < tankIds.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(5000 + i);
            rb.setText(tankNames[i]);
            rb.setTextColor(Ui.textColor);
            rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            tanks.addView(rb);
            if (tankIds[i].equals(Calc.tankOf(t))) tanks.check(5000 + i);
        }
        if (tanks.getCheckedRadioButtonId() == -1) tanks.check(5000);
        v.addView(tanks);

        Ui.dialog(this).setTitle(existing == null ? "Новый вид топлива" : "Вид топлива").setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) n = "Топливо";
                    t.name = n;
                    String u = unit.getText().toString().trim();
                    t.unit = u.isEmpty() ? "л" : u;
                    t.price = Fmt.parse(price.getText().toString());
                    t.normPer100 = Fmt.parse(norm.getText().toString());
                    int checkedTank = tanks.getCheckedRadioButtonId();
                    t.tank = checkedTank >= 5000
                            ? tankIds[checkedTank - 5000] : Calc.guessTank(t.name);
                    if (existing == null) store.settings.fuels.add(t);
                    store.save();
                    render();
                }).show();
    }
}
