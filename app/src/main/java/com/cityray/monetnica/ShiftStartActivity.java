package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Мастер начала смены: автомобиль → одометр → купюры → монеты → таксопарк →
 * баланс парка → карты → активная смена. Каждый шаг — отдельный экран,
 * введённое сразу пишется в черновик смены, поэтому не теряется.
 */
public class ShiftStartActivity extends Activity {

    private static final int REQ_CASH_NOTES = 31;
    private static final int REQ_CASH_COINS = 32;

    private Store store;
    private Shift shift;
    private LinearLayout box;
    private int step = 0;
    private int savedStep = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        store = Store.get(this);
        shift = store.draftOrNew();
        if (b != null) step = b.getInt("step", 0);

        // Если смена уже идёт, второй мастер не нужен.
        if (store.activeShift() != null && b == null) {
            startActivity(new Intent(this, ShiftActivity.class)
                    .putExtra("shiftId", store.activeShift().id));
            finish();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("step", step);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        box = Ui.screen(this, "Начало смены", -1);
        switch (step) {
            case 0:
                stepCar();
                break;
            case 1:
                stepOdometer();
                break;
            case 2:
                stepNotes();
                break;
            case 3:
                stepCoins();
                break;
            case 4:
                stepPark();
                break;
            case 5:
                stepParkBalance();
                break;
            default:
                stepCards();
                break;
        }
    }

    private void header(String title, String hint) {
        box.addView(Ui.muted(this, "Шаг " + (step + 1) + " из 7"));
        box.addView(Ui.title(this, title));
        TextView h = Ui.muted(this, hint);
        h.setPadding(0, 0, 0, Ui.dp(this, 8));
        box.addView(h);
    }

    private void nav(boolean canBack, final Runnable onNext) {
        Button back = Ui.ghost(this, "Назад", v -> {
            if (step == 0) finish();
            else {
                step--;
                render();
            }
        });
        back.setEnabled(canBack);
        Button next = Ui.button(this, "Дальше", v -> {
            if (onNext != null) onNext.run();
            step++;
            store.save();
            render();
        });
        box.addView(Ui.buttonRow(this, back, next));
    }

    // ---------- 1. автомобиль ----------

    private void stepCar() {
        header("Автомобиль", "Выберите машину из гаража или добавьте новую.");

        if (store.settings.cars.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.h2(this, "Гараж пуст"));
            c.addView(Ui.muted(this, "Добавьте автомобиль: марка, модель, вид топлива и объём бака."));
            Button add = Ui.button(this, "Добавить автомобиль", v -> addCar());
            Ui.addButton(c, add);
            box.addView(c);
        } else {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.h2(this, "Гараж"));
            final RadioGroup rg = new RadioGroup(this);
            for (final Car car : store.settings.cars) {
                RadioButton rb = new RadioButton(this);
                rb.setId(6000 + store.settings.cars.indexOf(car));
                rb.setText(car.title());
                rb.setTextColor(Ui.textColor);
                rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Ui.car ? 24 : 16);
                rb.setChecked(car.id.equals(shift.carId));
                rb.setOnClickListener(v -> {
                    shift.carId = car.id;
                    store.settings.currentCarId = car.id;
                    store.save();
                });
                rg.addView(rb);
            }
            c.addView(rg);
            Button add = Ui.ghost(this, "+ Автомобиль", v -> addCar());
            Ui.addButton(c, add);
            box.addView(c);
        }

        nav(true, () -> {
            if (shift.carId.isEmpty() && !store.settings.cars.isEmpty()) {
                shift.carId = store.settings.cars.get(0).id;
            }
            if (shift.carId.isEmpty()) {
                Ui.toast(this, "Выберите автомобиль");
                step--;
            }
        });
    }

    private void addCar() {
        startActivity(new Intent(this, CarFormActivity.class));
    }

    // ---------- 2. одометр ----------

    private void stepOdometer() {
        header("Одометр", "Показание одометра на начало смены, целое число километров.");
        LinearLayout c = Ui.card(this);
        final EditText e = Ui.number(this, "например 128450");
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if (shift.odoStart > 0) e.setText(String.valueOf((long) shift.odoStart));
        else {
            Shift last = store.lastClosedShift();
            if (last != null && last.odoEnd > 0) e.setText(String.valueOf((long) last.odoEnd));
        }
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                shift.odoStart = Math.round(Fmt.parse(s.toString()));
            }
        });
        c.addView(e);
        box.addView(c);

        nav(true, () -> {
            if (shift.odoStart <= 0) {
                Ui.toast(this, "Впишите показание одометра");
                step--;
            }
        });
    }

    // ---------- 3-4. наличные ----------

    private void stepNotes() {
        header("Купюры", "Сколько купюр каждого номинала сейчас на руках.");
        cashCard(true);
        nav(true, null);
    }

    private void stepCoins() {
        header("Монеты", "Сколько монет каждого номинала сейчас на руках.");
        cashCard(false);
        nav(true, null);
    }

    private void cashCard(final boolean notes) {
        LinearLayout c = Ui.card(this);
        double notesSum = Calc.cashNotes(shift.cashStart, store.settings);
        double coinsSum = Calc.cashCoins(shift.cashStart, store.settings);
        c.addView(Ui.row(this, notes ? "Купюрами" : "Монетами",
                Fmt.money(notes ? notesSum : coinsSum)));
        c.addView(Ui.row(this, "Всего наличными", Fmt.money(Calc.cashSum(shift.cashStart))));
        Button count = Ui.ghost(this, notes ? "Посчитать купюры" : "Посчитать монеты",
                v -> openCash(notes ? REQ_CASH_NOTES : REQ_CASH_COINS, notes));
        Ui.addButton(c, count);
        box.addView(c);
    }

    private void openCash(int req, boolean notes) {
        Intent i = new Intent(this, CashActivity.class);
        i.putExtra("cash", CashActivity.dump(shift.cashStart));
        i.putExtra("mode", "start");
        i.putExtra("part", notes ? "notes" : "coins");
        startActivityForResult(i, req);
    }

    // ---------- 5. таксопарк ----------

    private void stepPark() {
        header("Таксопарк", "В каком парке Яндекс Про работаете эту смену.");
        LinearLayout c = Ui.card(this);

        if (store.settings.parks.isEmpty()) {
            c.addView(Ui.h2(this, "Парков нет"));
            c.addView(Ui.muted(this, "Добавьте парк: название и процент, который он забирает."));
            Button add = Ui.button(this, "Добавить таксопарк", v -> startActivity(new Intent(this, ParkFormActivity.class)));
            Ui.addButton(c, add);
            box.addView(c);
            nav(true, () -> {
                if (shift.parkId.isEmpty()) {
                    Ui.toast(this, "Добавьте таксопарк");
                    step--;
                }
            });
            return;
        }

        final RadioGroup rg = new RadioGroup(this);
        for (final Park p : store.settings.parks) {
            RadioButton rb = new RadioButton(this);
            rb.setId(7000 + store.settings.parks.indexOf(p));
            rb.setText(p.name + " · " + Fmt.num2(p.percent) + "%");
            rb.setTextColor(Ui.textColor);
            rb.setChecked(p.id.equals(shift.parkId));
            rb.setOnClickListener(v -> {
                shift.parkId = p.id;
                store.save();
            });
            rg.addView(rb);
        }
        c.addView(rg);
        Button add = Ui.ghost(this, "+ Таксопарк", v -> startActivity(new Intent(this, ParkFormActivity.class)));
        Ui.addButton(c, add);
        box.addView(c);

        nav(true, () -> {
            if (shift.parkId.isEmpty() && !store.settings.parks.isEmpty()) {
                shift.parkId = store.settings.parks.get(0).id;
            }
            if (shift.parkId.isEmpty()) {
                Ui.toast(this, "Выберите таксопарк");
                step--;
            }
        });
    }

    // ---------- 6. баланс ----------

    private void stepParkBalance() {
        header("Баланс парка", "Сколько денег на балансе Яндекс Про на начало смены.");
        LinearLayout c = Ui.card(this);
        final EditText e = Ui.number(this, "₸");
        if (shift.balanceStart > 0) e.setText(Fmt.num1(shift.balanceStart));
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                shift.balanceStart = Fmt.parse(s.toString());
            }
        });
        c.addView(e);
        box.addView(c);
        nav(true, null);
    }

    // ---------- 7. карты ----------

    private void stepCards() {
        header("Карты", "Сколько денег на каждой карте на начало смены.");
        final List<Card> cards = store.settings.enabledCards();
        final List<EditText> fields = new ArrayList<>();

        LinearLayout c = Ui.card(this);
        if (cards.isEmpty()) {
            c.addView(Ui.h2(this, "Карт нет"));
            c.addView(Ui.muted(this, "Добавьте карту: название банка. Можно добавить несколько."));
        }
        for (Card card : cards) {
            CardAmount ca = shift.cardOrCreate(card.id);
            TextView l = Ui.body(this, card.name);
            l.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
            c.addView(l);
            EditText e = Ui.number(this, "на начало, ₸");
            if (ca.start > 0) e.setText(Fmt.num1(ca.start));
            final CardAmount target = ca;
            e.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                }

                public void onTextChanged(CharSequence s, int a, int b, int c) {
                }

                public void afterTextChanged(Editable s) {
                    target.start = Fmt.parse(s.toString());
                }
            });
            c.addView(e);
            fields.add(e);
        }
        Button add = Ui.ghost(this, "+ Карта", v -> startActivity(new Intent(this, CardFormActivity.class)));
        Ui.addButton(c, add);
        box.addView(c);

        Button back = Ui.ghost(this, "Назад", v -> {
            step--;
            render();
        });
        Button finish = Ui.button(this, "Начать смену", v -> startShift());
        box.addView(Ui.buttonRow(this, back, finish));
    }

    private void startShift() {
        shift.draft = false;
        shift.startedAt = System.currentTimeMillis();
        // Статьи «каждую смену» с заданной суммой подставляются сразу.
        for (ExpenseItem it : store.settings.items) {
            if (!it.everyShift || it.system || it.defaultAmount <= 0) continue;
            Expense e = new Expense();
            e.itemId = it.id;
            e.name = it.name;
            e.category = it.category;
            e.amount = it.defaultAmount;
            e.source = it.source;
            e.dependsOnDistance = it.dependsOnDistance;
            e.at = System.currentTimeMillis();
            shift.expenses.add(e);
        }
        if (!shift.carId.isEmpty()) store.settings.currentCarId = shift.carId;
        shift.updatedAt = System.currentTimeMillis();
        store.save();
        step = -1;
        startActivity(new Intent(this, ShiftActivity.class).putExtra("shiftId", shift.id));
        finish();
    }

    // ---------- результаты ----------

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        LinkedHashMap<Integer, Integer> m = CashActivity.parse(data.getStringExtra("cash"));
        if (req == REQ_CASH_NOTES) {
            shift.cashStart.keySet().removeIf(d -> Settings.isNote(d));
            shift.cashStart.putAll(m);
            store.save();
            step = 3;
            render();
        } else if (req == REQ_CASH_COINS) {
            shift.cashStart.keySet().removeIf(d -> !Settings.isNote(d));
            shift.cashStart.putAll(m);
            store.save();
            step = 4;
            render();
        }
    }
}
