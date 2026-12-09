package com.cityray.monetnica;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Добавление и правка автомобиля в гараже. */
public class CarFormActivity extends Activity {

    private Store store;
    private Car car;
    private final LinkedHashMap<String, CheckBox> kinds = new LinkedHashMap<>();
    private final LinkedHashMap<String, EditText> tanks = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        String id = getIntent().getStringExtra("carId");
        car = store.settings.carById(id);
        boolean isNew = car == null;
        if (isNew) {
            car = new Car();
            car.fuels.add(new CarFuel(C.PETROL));
        }

        LinearLayout box = Ui.screen(this, isNew ? "Новый автомобиль" : "Автомобиль", -1);

        LinearLayout c = Ui.card(this);
        final EditText brand = Ui.text(this, "марка, например Geely");
        brand.setText(car.brand);
        c.addView(label("Марка, обязательно"));
        c.addView(brand);

        final EditText model = Ui.text(this, "модель, например Cityray");
        model.setText(car.model);
        c.addView(label("Модель, обязательно"));
        c.addView(model);

        final EditText plate = Ui.text(this, "госномер, необязательно");
        plate.setText(car.plate);
        c.addView(label("Госномер"));
        c.addView(plate);
        box.addView(c);

        LinearLayout fuelCard = Ui.card(this);
        fuelCard.addView(Ui.h2(this, "Виды топлива"));
        fuelCard.addView(Ui.muted(this, "Отметьте, чем заправляется машина, и укажите объём. "
                + "Для электричества это кВт·ч, для водорода — кг."));

        for (final String kind : C.FUEL_KINDS) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);

            final CheckBox cb = new CheckBox(this);
            cb.setText(C.fuelName(kind) + " · " + C.fuelUnit(kind));
            cb.setTextColor(Ui.textColor);
            cb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
            final CarFuel existing = car.fuel(kind);
            cb.setChecked(existing != null);
            row.addView(cb);

            final EditText tank = Ui.number(this, "объём, " + C.fuelUnit(kind));
            if (existing != null) tank.setText(Fmt.num2(existing.tank).replace(",00", ""));
            else tank.setText(Fmt.num2(C.fuelDefaultTank(kind)).replace(",00", ""));
            tank.setEnabled(cb.isChecked());
            row.addView(tank);

            cb.setOnCheckedChangeListener((v, checked) -> tank.setEnabled(checked));

            kinds.put(kind, cb);
            tanks.put(kind, tank);
            fuelCard.addView(row);
        }
        box.addView(fuelCard);

        Button save = Ui.button(this, "Сохранить автомобиль", v -> save(brand, model, plate, isNew));
        Ui.addButton(box, save);

        if (!isNew) {
            Button del = Ui.danger(this, "Удалить автомобиль", v -> Ui.confirm(this,
                    "Удалить автомобиль?",
                    car.title() + " исчезнет из гаража. Прошлые смены не изменятся.",
                    "Удалить", () -> {
                        store.settings.cars.remove(car);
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

    private void save(EditText brand, EditText model, EditText plate, boolean isNew) {
        String b = brand.getText().toString().trim();
        String m = model.getText().toString().trim();
        if (b.isEmpty()) {
            Ui.toast(this, "Впишите марку");
            return;
        }
        if (m.isEmpty()) {
            Ui.toast(this, "Впишите модель");
            return;
        }

        ArrayList<CarFuel> fuels = new ArrayList<>();
        for (Map.Entry<String, CheckBox> e : kinds.entrySet()) {
            if (!e.getValue().isChecked()) continue;
            double tank = Fmt.parse(tanks.get(e.getKey()).getText().toString());
            if (tank <= 0) {
                Ui.toast(this, "Укажите объём: " + C.fuelName(e.getKey()));
                return;
            }
            CarFuel f = new CarFuel(e.getKey());
            f.tank = tank;
            fuels.add(f);
        }
        if (fuels.isEmpty()) {
            Ui.toast(this, "Отметьте хотя бы один вид топлива");
            return;
        }

        car.brand = b;
        car.model = m;
        car.plate = plate.getText().toString().trim();
        car.fuels = fuels;
        if (isNew) store.settings.cars.add(car);
        if (store.settings.currentCarId.isEmpty()) store.settings.currentCarId = car.id;
        store.save();
        finish();
    }
}
