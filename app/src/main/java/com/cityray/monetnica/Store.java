package com.cityray.monetnica;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Хранилище: один JSON-файл в приватной папке приложения.
 * Файл же служит форматом обмена между устройствами (экспорт/импорт).
 */
final class Store {

    private static final String FILE_NAME = "monetnica.json";
    private static final int FORMAT = 2;

    private static Store inst;

    Settings settings = new Settings();
    ArrayList<Shift> shifts = new ArrayList<>();
    ArrayList<FuelEntry> fuel = new ArrayList<>();
    /** Расходы вне смены: водитель тратится и до начала, и после закрытия смены. */
    ArrayList<Expense> expenses = new ArrayList<>();

    private final File file;

    private Store(Context ctx) {
        file = new File(ctx.getApplicationContext().getFilesDir(), FILE_NAME);
        load();
    }

    static Store get(Context ctx) {
        if (inst == null) inst = new Store(ctx);
        return inst;
    }

    File file() {
        return file;
    }

    // ---------- чтение и запись ----------

    void load() {
        settings = defaults();
        shifts = new ArrayList<>();
        fuel = new ArrayList<>();
        expenses = new ArrayList<>();
        if (!file.exists()) return;
        try {
            Data d = decode(readFile(file));
            settings = d.settings;
            shifts = d.shifts;
            fuel = d.fuel;
            expenses = d.expenses;
        } catch (Exception e) {
            // Битый файл не должен съедать данные молча: откладываем копию и работаем с пустыми.
            try {
                file.renameTo(new File(file.getParentFile(), FILE_NAME + ".broken"));
            } catch (Exception ignored) {
            }
        }
    }

    /** Порядок блоков главной по умолчанию. */
    static java.util.ArrayList<String> defaultMainOrder() {
        java.util.ArrayList<String> list = new java.util.ArrayList<>();
        list.add("tiles");
        list.add("qr");
        list.add("shift");
        list.add("totals");
        return list;
    }

    void save() {
        try {
            String json = toJson().toString(2);
            File tmp = new File(file.getParentFile(), FILE_NAME + ".tmp");
            FileOutputStream fos = new FileOutputStream(tmp);
            OutputStreamWriter w = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
            w.write(json);
            w.flush();
            w.close();
            fos.close();
            if (file.exists() && !file.delete()) {
                writeDirect(json);
                return;
            }
            if (!tmp.renameTo(file)) writeDirect(json);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void writeDirect(String json) {
        try {
            FileOutputStream fos = new FileOutputStream(file);
            OutputStreamWriter w = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
            w.write(json);
            w.flush();
            w.close();
            fos.close();
        } catch (Exception ignored) {
        }
    }

    private static String readFile(File f) throws Exception {
        FileInputStream in = new FileInputStream(f);
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        return sb.toString();
    }

    // ---------- выборки ----------

    Shift activeShift() {
        Shift best = null;
        for (Shift s : shifts) {
            if (s.closed || s.draft) continue;
            if (best == null || s.startedAt > best.startedAt) best = s;
        }
        return best;
    }

    /** Черновик мастера начала смены, если водитель не дошёл до конца. */
    Shift draftShift() {
        for (Shift s : shifts) if (s.draft && !s.closed) return s;
        return null;
    }

    Shift draftOrNew() {
        Shift s = draftShift();
        if (s == null) {
            s = new Shift();
            s.draft = true;
            s.startedAt = System.currentTimeMillis();
            s.inheritStartCash(lastClosedShift());
            shifts.add(s);
        }
        return s;
    }

    void dropDraft() {
        for (int i = shifts.size() - 1; i >= 0; i--) {
            if (shifts.get(i).draft) shifts.remove(i);
        }
    }

    Shift findShift(String id) {
        for (Shift s : shifts) if (s.id.equals(id)) return s;
        return null;
    }

    Shift lastClosedShift() {
        Shift best = null;
        for (Shift s : shifts) {
            if (!s.closed) continue;
            if (best == null || s.startedAt > best.startedAt) best = s;
        }
        return best;
    }
    ArrayList<FuelEntry> fuelForShift(String shiftId) {
        ArrayList<FuelEntry> out = new ArrayList<>();
        for (FuelEntry f : fuel) if (f.shiftId.equals(shiftId)) out.add(f);
        return out;
    }

    void deleteShift(String id) {
        Shift s = findShift(id);
        if (s != null) shifts.remove(s);
        for (int i = fuel.size() - 1; i >= 0; i--) {
            if (fuel.get(i).shiftId.equals(id)) fuel.remove(i);
        }
        save();
    }

    // ---------- умолчания ----------

    static Settings defaults() {
        Settings s = new Settings();
        s.mainOrder = defaultMainOrder();

        // Купюры: 200 тенге — монета, поэтому её здесь нет.
        s.notes.add(20000);
        s.notes.add(10000);
        s.notes.add(5000);
        s.notes.add(2000);
        s.notes.add(1000);
        s.notes.add(500);

        s.coins.add(200);
        s.coins.add(100);
        s.coins.add(50);
        s.coins.add(20);
        s.coins.add(10);
        s.coins.add(5);
        s.coins.add(2);
        s.coins.add(1);

        ExpenseItem fuelItem = new ExpenseItem();
        fuelItem.name = "Топливо";
        fuelItem.category = C.CAR;
        fuelItem.source = C.CASH;
        fuelItem.dependsOnDistance = true;
        fuelItem.system = true;
        s.items.add(fuelItem);

        s.items.add(item("Аренда автомобиля", C.CAR, 0, C.CASH, true, false));
        s.items.add(item("План службе", C.DRIVER, 0, C.CASH, true, false));
        s.items.add(item("Мойка", C.CAR, 0, C.CASH, false, false));
        s.items.add(item("ТО и ремонт", C.CAR, 0, C.CARD, false, true));
        s.items.add(item("Шины", C.CAR, 0, C.CARD, false, true));
        s.items.add(item("Связь и интернет", C.DRIVER, 0, C.CASH, true, false));
        s.items.add(item("Питание", C.DRIVER, 0, C.CASH, false, false));
        s.items.add(item("Штраф", C.FINE, 0, C.CASH, false, false));
        s.items.add(item("Пополнение InDriver", C.DRIVER, 0, C.CARD, false, false));

        FuelType petrol = new FuelType();
        petrol.name = "Бензин";
        petrol.unit = "л";
        s.fuels.add(petrol);

        // Парков по умолчанию нет: водитель заводит свой. Старые файлы со списком читаются как есть.

        s.links.add(link(C.L_WHATSAPP, "Сообщество 10kz в WhatsApp",
                "https://chat.whatsapp.com/Lvn2Jm038IO5NBtGnk2N0F", true));
        s.links.add(link(C.L_TELEGRAM, "Канал 10kz в Telegram", "", true));
        s.links.add(link(C.L_INSTAGRAM, "10kz в Instagram", "", true));
        s.links.add(link(C.L_YOUTUBE, "10kz на YouTube", "", true));

        s.currencies.add(currency("KZT", "₸", 1, true,
                new int[]{20000, 10000, 5000, 2000, 1000, 500},
                new int[]{200, 100, 50, 20, 10, 5, 2, 1}));
        s.currencies.add(currency("RUB", "₽", 5.6, false,
                new int[]{5000, 2000, 1000, 500, 200, 100},
                new int[]{10, 5, 2, 1}));
        s.currencies.add(currency("KGS", "сом", 0.55, false,
                new int[]{5000, 1000, 500, 200, 100, 50, 20},
                new int[]{10, 5, 1}));
        s.currencies.add(currency("CNY", "¥", 68, false,
                new int[]{100, 50, 20, 10, 5, 1},
                new int[]{}));

        return s;
    }

    private static Currency currency(String code, String symbol, double rate, boolean enabled,
                                     int[] notes, int[] coins) {
        Currency c = new Currency();
        c.code = code;
        c.symbol = symbol;
        c.rate = rate;
        c.enabled = enabled;
        for (int v : notes) c.notes.add(v);
        for (int v : coins) c.coins.add(v);
        return c;
    }

    private static Link link(String kind, String title, String url, boolean visible) {
        Link l = new Link();
        l.kind = kind;
        l.title = title;
        l.url = url;
        l.builtIn = true;
        l.visible = visible;
        return l;
    }

    private static ExpenseItem item(String name, String cat, double def, String src,
                                    boolean everyShift, boolean perKm) {
        ExpenseItem i = new ExpenseItem();
        i.name = name;
        i.category = cat;
        i.defaultAmount = def;
        i.source = src;
        i.everyShift = everyShift;
        i.dependsOnDistance = perKm;
        return i;
    }

    // ---------- JSON ----------

    static class Data {
        Settings settings = defaults();
        ArrayList<Shift> shifts = new ArrayList<>();
        ArrayList<FuelEntry> fuel = new ArrayList<>();
        ArrayList<Expense> expenses = new ArrayList<>();
    }

    JSONObject toJson() {
        return encode(settings, shifts, fuel, expenses);
    }

    static JSONObject encode(Settings settings, List<Shift> shifts, List<FuelEntry> fuel) {
        return encode(settings, shifts, fuel, new ArrayList<Expense>());
    }

    static JSONObject encode(Settings settings, List<Shift> shifts, List<FuelEntry> fuel,
                             List<Expense> expenses) {
        try {
            JSONObject root = new JSONObject();
            root.put("format", FORMAT);
            root.put("app", "Монетница");
            root.put("savedAt", System.currentTimeMillis());
            root.put("settings", settingsToJson(settings));
            JSONArray sa = new JSONArray();
            for (Shift s : shifts) sa.put(shiftToJson(s));
            root.put("shifts", sa);
            JSONArray fa = new JSONArray();
            for (FuelEntry f : fuel) fa.put(fuelToJson(f));
            root.put("fuel", fa);
            JSONArray oa = new JSONArray();
            for (Expense e : expenses) oa.put(expenseToJson(e));
            root.put("expenses", oa);
            return root;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static Data decode(String text) throws Exception {
        JSONObject root = new JSONObject(text);
        Data d = new Data();
        if (root.has("settings")) d.settings = settingsFrom(root.getJSONObject("settings"));
        JSONArray sa = root.optJSONArray("shifts");
        if (sa != null) {
            for (int i = 0; i < sa.length(); i++) d.shifts.add(shiftFrom(sa.getJSONObject(i)));
        }
        JSONArray fa = root.optJSONArray("fuel");
        if (fa != null) {
            for (int i = 0; i < fa.length(); i++) d.fuel.add(fuelFrom(fa.getJSONObject(i)));
        }
        JSONArray oa = root.optJSONArray("expenses");
        if (oa != null) {
            for (int i = 0; i < oa.length(); i++) {
                d.expenses.add(expenseFrom(oa.getJSONObject(i)));
            }
        }
        return d;
    }

    String exportText() {
        try {
            return toJson().toString(2);
        } catch (Exception e) {
            return toJson().toString();
        }
    }

    private static JSONObject settingsToJson(Settings s) throws Exception {
        JSONObject o = new JSONObject();
        o.put("aggEnabled", s.aggEnabled);
        o.put("aggName", s.aggName);
        o.put("aggService", s.aggService);
        o.put("aggVat", s.aggVat);
        o.put("aggPark", s.aggPark);
        o.put("aggSocial", s.aggSocial);
        o.put("aggWithdraw", s.aggWithdraw);
        o.put("excludeAggFuelFromProfit", s.excludeAggFuelFromProfit);
        o.put("tripCalcEnabled", s.tripCalcEnabled);
        o.put("commissionPercent", s.commissionPercent);
        o.put("communityUrl", s.communityUrl);
        o.put("superPin", s.superPin);
        o.put("updateUrl", s.updateUrl);
        o.put("fuelMode", s.fuelMode);
        o.put("showConsumption", s.showConsumption);
        o.put("showCostPerKm", s.showCostPerKm);
        o.put("servicePerKm", s.servicePerKm);
        o.put("tiresPerKm", s.tiresPerKm);
        o.put("amortPerKm", s.amortPerKm);
        o.put("uiScale", s.uiScale);
        o.put("orientation", s.orientation);
        o.put("showTabLabels", s.showTabLabels);
        o.put("showMainShift", s.showMainShift);
        o.put("showMainQr", s.showMainQr);
        o.put("showMainWhatsapp", s.showMainWhatsapp);
        o.put("showMainTotals", s.showMainTotals);
        o.put("showMainAmounts", s.showMainAmounts);
        JSONArray order = new JSONArray();
        for (String id : s.mainOrder) order.put(id);
        o.put("mainOrder", order);
        o.put("qrPhone", s.qrPhone);
        o.put("qrShow", s.qrShow);
        o.put("cashMode", s.cashMode);
        o.put("qrPhoneTop", s.qrPhoneTop);
        o.put("qrCaption", s.qrCaption);
        o.put("qrCaptionTop", s.qrCaptionTop);
        o.put("fullscreenEdges", s.fullscreenEdges);
        o.put("colorScheme", s.colorScheme);
        o.put("logShowWeek", s.logShowWeek);
        o.put("logShowMonth", s.logShowMonth);
        o.put("logShowYear", s.logShowYear);
        o.put("notes", new JSONArray(s.notes));
        o.put("coins", new JSONArray(s.coins));

        JSONArray items = new JSONArray();
        for (ExpenseItem i : s.items) {
            JSONObject io = new JSONObject();
            io.put("id", i.id);
            io.put("name", i.name);
            io.put("category", i.category);
            io.put("defaultAmount", i.defaultAmount);
            io.put("source", i.source);
            io.put("everyShift", i.everyShift);
            io.put("dependsOnDistance", i.dependsOnDistance);
            io.put("system", i.system);
            items.put(io);
        }
        o.put("items", items);

        JSONArray fuels = new JSONArray();
        for (FuelType f : s.fuels) {
            JSONObject fo = new JSONObject();
            fo.put("id", f.id);
            fo.put("name", f.name);
            fo.put("unit", f.unit);
            fo.put("price", f.price);
            fo.put("normPer100", f.normPer100);
            fo.put("tank", f.tank);
            fuels.put(fo);
        }
        o.put("fuels", fuels);

        JSONArray parks = new JSONArray();
        for (Park p : s.parks) {
            JSONObject po = new JSONObject();
            po.put("id", p.id);
            po.put("name", p.name);
            po.put("percent", p.percent);
            po.put("active", p.active);
            po.put("unwithdrawn", p.unwithdrawn);
            parks.put(po);
        }
        o.put("parks", parks);

        JSONArray cars = new JSONArray();
        for (Car c : s.cars) {
            JSONObject co = new JSONObject();
            co.put("id", c.id);
            co.put("brand", c.brand);
            co.put("model", c.model);
            co.put("plate", c.plate);
            JSONArray fa = new JSONArray();
            for (CarFuel f : c.fuels) {
                JSONObject fo = new JSONObject();
                fo.put("kind", f.kind);
                fo.put("tank", f.tank);
                fa.put(fo);
            }
            co.put("fuels", fa);
            cars.put(co);
        }
        o.put("cars", cars);
        o.put("currentCarId", s.currentCarId);

        JSONArray cards = new JSONArray();
        for (Card c : s.cards) {
            JSONObject co = new JSONObject();
            co.put("id", c.id);
            co.put("name", c.name);
            co.put("enabled", c.enabled);
            cards.put(co);
        }
        o.put("cards", cards);

        JSONArray links = new JSONArray();
        for (Link l : s.links) {
            JSONObject lo = new JSONObject();
            lo.put("id", l.id);
            lo.put("kind", l.kind);
            lo.put("title", l.title);
            lo.put("url", l.url);
            lo.put("builtIn", l.builtIn);
            lo.put("visible", l.visible);
            links.put(lo);
        }
        o.put("links", links);

        JSONArray curs = new JSONArray();
        for (Currency c : s.currencies) {
            JSONObject co = new JSONObject();
            co.put("code", c.code);
            co.put("symbol", c.symbol);
            co.put("rate", c.rate);
            co.put("enabled", c.enabled);
            co.put("notes", new JSONArray(c.notes));
            co.put("coins", new JSONArray(c.coins));
            curs.put(co);
        }
        o.put("currencies", curs);
        return o;
    }

    static Settings settingsFrom(JSONObject o) {
        Settings s = defaults();
        s.aggEnabled = o.optBoolean("aggEnabled", true);
        s.aggName = o.optString("aggName", "Яндекс Про");
        s.aggService = o.optDouble("aggService", s.aggService);
        s.aggVat = o.optDouble("aggVat", s.aggVat);
        s.aggPark = o.optDouble("aggPark", s.aggPark);
        s.aggSocial = o.optDouble("aggSocial", s.aggSocial);
        s.aggWithdraw = o.optDouble("aggWithdraw", s.aggWithdraw);
        s.excludeAggFuelFromProfit = o.optBoolean("excludeAggFuelFromProfit", true);
        s.tripCalcEnabled = o.optBoolean("tripCalcEnabled", true);
        s.commissionPercent = o.optDouble("commissionPercent", 0);
        s.communityUrl = o.optString("communityUrl", "");
        s.superPin = o.optString("superPin", "");
        s.updateUrl = o.optString("updateUrl", "");
        s.fuelMode = o.optString("fuelMode", C.FUEL_FULL);
        s.showConsumption = o.optBoolean("showConsumption", true);
        s.showCostPerKm = o.optBoolean("showCostPerKm", true);
        s.servicePerKm = o.optDouble("servicePerKm", 0);
        s.tiresPerKm = o.optDouble("tiresPerKm", 0);
        s.amortPerKm = o.optDouble("amortPerKm", 0);
        s.uiScale = (float) o.optDouble("uiScale", 1);
        s.orientation = o.optString("orientation", "auto");
        s.showTabLabels = o.optBoolean("showTabLabels", true);
        s.showMainShift = o.optBoolean("showMainShift", true);
        s.showMainQr = o.optBoolean("showMainQr", true);
        s.showMainWhatsapp = o.optBoolean("showMainWhatsapp", true);
        s.showMainTotals = o.optBoolean("showMainTotals", true);
        s.showMainAmounts = o.optBoolean("showMainAmounts", true);
        s.mainOrder = new ArrayList<>();
        JSONArray order = o.optJSONArray("mainOrder");
        if (order != null) {
            for (int i = 0; i < order.length(); i++) {
                String id = order.optString(i, "");
                if (id != null && !id.isEmpty() && !s.mainOrder.contains(id)) s.mainOrder.add(id);
            }
        }
        for (String id : defaultMainOrder()) {
            if (!s.mainOrder.contains(id)) s.mainOrder.add(id);
        }
        // Лишние неизвестные id убираем: они от другой версии.
        for (int i = s.mainOrder.size() - 1; i >= 0; i--) {
            if (!defaultMainOrder().contains(s.mainOrder.get(i))) s.mainOrder.remove(i);
        }
        s.qrPhone = o.optString("qrPhone", "");
        s.qrShow = o.optInt("qrShow", 2);
        s.cashMode = o.optInt("cashMode", 0);
        s.qrPhoneTop = o.optBoolean("qrPhoneTop", false);
        s.qrCaption = o.optString("qrCaption", "");
        s.qrCaptionTop = o.optBoolean("qrCaptionTop", false);
        s.fullscreenEdges = o.optBoolean("fullscreenEdges", false);
        s.colorScheme = o.optInt("colorScheme", 0);
        s.logShowWeek = o.optBoolean("logShowWeek", true);
        s.logShowMonth = o.optBoolean("logShowMonth", true);
        s.logShowYear = o.optBoolean("logShowYear", true);

        ArrayList<Integer> notes = intList(o.optJSONArray("notes"));
        if (!notes.isEmpty()) s.notes = notes;
        ArrayList<Integer> coins = intList(o.optJSONArray("coins"));
        if (!coins.isEmpty()) s.coins = coins;

        JSONArray items = o.optJSONArray("items");
        if (items != null) {
            ArrayList<ExpenseItem> list = new ArrayList<>();
            for (int i = 0; i < items.length(); i++) {
                JSONObject io = items.optJSONObject(i);
                if (io == null) continue;
                ExpenseItem it = new ExpenseItem();
                it.id = io.optString("id", C.uid());
                it.name = io.optString("name", "");
                it.category = io.optString("category", C.CAR);
                it.defaultAmount = io.optDouble("defaultAmount", 0);
                it.source = io.optString("source", C.CASH);
                it.everyShift = io.optBoolean("everyShift", false);
                it.dependsOnDistance = io.optBoolean("dependsOnDistance", false);
                it.system = io.optBoolean("system", false);
                list.add(it);
            }
            if (!list.isEmpty()) s.items = list;
        }
        boolean hasFuel = false;
        for (ExpenseItem i : s.items) if (i.system) hasFuel = true;
        if (!hasFuel) {
            ExpenseItem fuelItem = new ExpenseItem();
            fuelItem.name = "Топливо";
            fuelItem.category = C.CAR;
            fuelItem.dependsOnDistance = true;
            fuelItem.system = true;
            s.items.add(0, fuelItem);
        }

        JSONArray fuels = o.optJSONArray("fuels");
        if (fuels != null) {
            ArrayList<FuelType> list = new ArrayList<>();
            for (int i = 0; i < fuels.length(); i++) {
                JSONObject fo = fuels.optJSONObject(i);
                if (fo == null) continue;
                FuelType f = new FuelType();
                f.id = fo.optString("id", C.uid());
                f.name = fo.optString("name", "Топливо");
                f.unit = fo.optString("unit", "л");
                f.price = fo.optDouble("price", 0);
                f.normPer100 = fo.optDouble("normPer100", 0);
                f.tank = fo.optString("tank", "LIQUID");
                list.add(f);
            }
            if (!list.isEmpty()) s.fuels = list;
        }

        JSONArray parks = o.optJSONArray("parks");
        if (parks != null) {
            ArrayList<Park> list = new ArrayList<>();
            for (int i = 0; i < parks.length(); i++) {
                JSONObject po = parks.optJSONObject(i);
                if (po == null) continue;
                Park p = new Park();
                p.id = po.optString("id", C.uid());
                p.name = po.optString("name", "Парк");
                p.percent = po.optDouble("percent", 2);
                p.active = po.optBoolean("active", true);
                p.unwithdrawn = po.optDouble("unwithdrawn", 0);
                list.add(p);
            }
            s.parks = list;
        }

        JSONArray cars = o.optJSONArray("cars");
        if (cars != null) {
            ArrayList<Car> list = new ArrayList<>();
            for (int i = 0; i < cars.length(); i++) {
                JSONObject co = cars.optJSONObject(i);
                if (co == null) continue;
                Car c = new Car();
                c.id = co.optString("id", C.uid());
                c.brand = co.optString("brand", "");
                c.model = co.optString("model", "");
                c.plate = co.optString("plate", "");
                JSONArray fa = co.optJSONArray("fuels");
                if (fa != null) {
                    for (int k = 0; k < fa.length(); k++) {
                        JSONObject fo = fa.optJSONObject(k);
                        if (fo == null) continue;
                        CarFuel f = new CarFuel();
                        f.kind = fo.optString("kind", C.PETROL);
                        f.tank = fo.optDouble("tank", C.fuelDefaultTank(f.kind));
                        c.fuels.add(f);
                    }
                }
                if (c.fuels.isEmpty()) c.fuels.add(new CarFuel(C.PETROL));
                list.add(c);
            }
            s.cars = list;
        }
        s.currentCarId = o.optString("currentCarId", "");

        JSONArray cards = o.optJSONArray("cards");
        if (cards != null) {
            ArrayList<Card> list = new ArrayList<>();
            for (int i = 0; i < cards.length(); i++) {
                JSONObject co = cards.optJSONObject(i);
                if (co == null) continue;
                Card c = new Card();
                c.id = co.optString("id", C.uid());
                c.name = co.optString("name", "Карта");
                c.enabled = co.optBoolean("enabled", true);
                list.add(c);
            }
            s.cards = list;
        }

        // Ссылки сообщества задаются при сборке программы (метод defaults) и из файла не читаются.
        // Позже значения может подставлять сервер.

        JSONArray curs = o.optJSONArray("currencies");
        if (curs != null) {
            ArrayList<Currency> list = new ArrayList<>();
            for (int i = 0; i < curs.length(); i++) {
                JSONObject co = curs.optJSONObject(i);
                if (co == null) continue;
                Currency c = new Currency();
                c.code = co.optString("code", "KZT");
                c.symbol = co.optString("symbol", "₸");
                c.rate = co.optDouble("rate", 1);
                c.enabled = co.optBoolean("enabled", false);
                c.notes = intList(co.optJSONArray("notes"));
                c.coins = intList(co.optJSONArray("coins"));
                list.add(c);
            }
            if (!list.isEmpty()) s.currencies = list;
        } else {
            // Старый файл: номиналы были общие, теперь они у тенге.
            Currency kzt = s.currency("KZT");
            if (kzt != null) {
                if (!s.notes.isEmpty()) kzt.notes = new ArrayList<>(s.notes);
                if (!s.coins.isEmpty()) kzt.coins = new ArrayList<>(s.coins);
            }
        }
        return s;
    }

    private static ArrayList<Integer> intList(JSONArray a) {
        ArrayList<Integer> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            int v = a.optInt(i, 0);
            if (v > 0) out.add(v);
        }
        return out;
    }

    static JSONObject shiftToJson(Shift s) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", s.id);
        o.put("startedAt", s.startedAt);
        o.put("endedAt", s.endedAt);
        o.put("updatedAt", s.updatedAt);
        o.put("closed", s.closed);
        o.put("draft", s.draft);
        o.put("carId", s.carId);
        o.put("odoStart", s.odoStart);
        o.put("odoEnd", s.odoEnd);
        o.put("cashStart", cashToJson(s.cashStart));
        o.put("cashEnd", cashToJson(s.cashEnd));
        JSONArray pays = new JSONArray();
        for (Payment p : s.payments) pays.put(payToJson(p));
        o.put("payments", pays);

        JSONArray yandexTrips = new JSONArray();
        for (YandexTrip t : s.yandexTrips) {
            JSONObject to = new JSONObject();
            to.put("id", t.id);
            to.put("at", t.at);
            to.put("amount", t.amount);
            to.put("odo", t.odo);
            to.put("tripKm", t.tripKm);
            to.put("fuelLiters", t.fuelLiters);
            to.put("fuelCost", t.fuelCost);
            yandexTrips.put(to);
        }
        o.put("yandexTrips", yandexTrips);

        JSONArray paus = new JSONArray();
        for (Pause pa : s.pauses) {
            JSONObject po = new JSONObject();
            try {
                po.put("fromAt", pa.fromAt);
                po.put("fromOdo", pa.fromOdo);
                po.put("toAt", pa.toAt);
                po.put("toOdo", pa.toOdo);
            } catch (Exception ignored) {
            }
            paus.put(po);
        }
        o.put("pauses", paus);
        o.put("paused", s.paused);
        o.put("pauseOdo", s.pauseOdo);
        o.put("kaspi", s.kaspi);
        o.put("kaspiStart", s.kaspiStart);
        o.put("kaspiEnd", s.kaspiEnd);
        o.put("inDriver", s.inDriver);
        o.put("note", s.note);
        o.put("parkId", s.parkId);
        o.put("balanceStart", s.balanceStart);
        o.put("balanceEnd", s.balanceEnd);
        o.put("aggGross", s.aggGross);
        o.put("aggNetFact", s.aggNetFact);
        o.put("aggWithdrawn", s.aggWithdrawn);
        o.put("withdrawCardId", s.withdrawCardId);
        o.put("aggBalanceEnd", s.balanceEnd);

        JSONArray wa = new JSONArray();
        for (Withdrawal w : s.withdrawals) {
            JSONObject wo = new JSONObject();
            wo.put("cardId", w.cardId);
            wo.put("amount", w.amount);
            wa.put(wo);
        }
        o.put("withdrawals", wa);

        JSONArray ca = new JSONArray();
        for (CardAmount c : s.cardAmounts) {
            JSONObject co = new JSONObject();
            co.put("cardId", c.cardId);
            co.put("start", c.start);
            co.put("end", c.end);
            co.put("available", c.end);
            ca.put(co);
        }
        o.put("cardAmounts", ca);

        JSONArray ea = new JSONArray();
        for (Expense e : s.expenses) ea.put(expenseToJson(e));
        o.put("expenses", ea);
        return o;
    }

    static JSONObject expenseToJson(Expense e) throws Exception {
        JSONObject eo = new JSONObject();
        eo.put("id", e.id);
        eo.put("itemId", e.itemId);
        eo.put("name", e.name);
        eo.put("category", e.category);
        eo.put("amount", e.amount);
        eo.put("source", e.source);
        eo.put("cardId", e.cardId);
        eo.put("dependsOnDistance", e.dependsOnDistance);
        eo.put("system", e.system);
        eo.put("at", e.at);
        return eo;
    }

    static Expense expenseFrom(JSONObject eo) {
        Expense e = new Expense();
        e.id = eo.optString("id", C.uid());
        e.itemId = eo.optString("itemId", "");
        e.name = eo.optString("name", "");
        e.category = eo.optString("category", C.CAR);
        e.amount = eo.optDouble("amount", 0);
        e.source = eo.optString("source", C.CASH);
        e.cardId = eo.optString("cardId", "");
        e.dependsOnDistance = eo.optBoolean("dependsOnDistance", false);
        e.system = eo.optBoolean("system", false);
        e.at = eo.optLong("at", System.currentTimeMillis());
        return e;
    }

    static Shift shiftFrom(JSONObject o) {
        Shift s = new Shift();
        s.id = o.optString("id", C.uid());
        s.startedAt = o.optLong("startedAt", System.currentTimeMillis());
        s.endedAt = o.optLong("endedAt", 0);
        s.updatedAt = o.optLong("updatedAt", s.startedAt);
        s.closed = o.optBoolean("closed", false);
        s.draft = o.optBoolean("draft", false);
        s.carId = o.optString("carId", "");
        s.odoStart = o.optDouble("odoStart", 0);
        s.odoEnd = o.optDouble("odoEnd", 0);
        s.cashStart = cashFrom(o.optJSONObject("cashStart"));
        s.cashEnd = cashFrom(o.optJSONObject("cashEnd"));
        JSONArray paus = o.optJSONArray("pauses");
        if (paus != null) {
            for (int i = 0; i < paus.length(); i++) {
                JSONObject po = paus.optJSONObject(i);
                if (po == null) continue;
                Pause pa = new Pause();
                pa.fromAt = po.optLong("fromAt", 0);
                pa.fromOdo = po.optDouble("fromOdo", 0);
                pa.toAt = po.optLong("toAt", 0);
                pa.toOdo = po.optDouble("toOdo", 0);
                s.pauses.add(pa);
            }
        }
        s.paused = o.optBoolean("paused", false);
        s.pauseOdo = o.optDouble("pauseOdo", 0);

        JSONArray pays = o.optJSONArray("payments");
        if (pays != null) {
            for (int i = 0; i < pays.length(); i++) {
                JSONObject po = pays.optJSONObject(i);
                if (po != null) s.payments.add(payFrom(po));
            }
        }

        JSONArray yandexTrips = o.optJSONArray("yandexTrips");
        if (yandexTrips != null) {
            for (int i = 0; i < yandexTrips.length(); i++) {
                JSONObject to = yandexTrips.optJSONObject(i);
                if (to == null) continue;
                YandexTrip t = new YandexTrip();
                t.id = to.optString("id", t.id);
                t.at = to.optLong("at", 0);
                t.amount = to.optDouble("amount", 0);
                t.odo = to.optDouble("odo", 0);
                t.tripKm = to.optDouble("tripKm", 0);
                t.fuelLiters = to.optDouble("fuelLiters", 0);
                t.fuelCost = to.optDouble("fuelCost", 0);
                s.yandexTrips.add(t);
            }
        }

        // Файлы до 0.15 хранили только суммы: разворачиваем их в одну запись на карту и валюту.
        s.cashIncome = cashFrom(o.optJSONObject("cashIncome"));
        JSONObject ci = o.optJSONObject("cardIncome");
        if (ci != null) {
            Iterator<String> it = ci.keys();
            while (it.hasNext()) {
                String k = it.next();
                s.cardIncome.put(k, ci.optDouble(k, 0));
            }
        }
        if (s.payments.isEmpty()) {
            for (java.util.Map.Entry<String, java.util.LinkedHashMap<Integer, Integer>> e
                    : s.cashIncome.entrySet()) {
                Payment p = new Payment();
                p.source = C.CASH;
                p.currency = e.getKey();
                p.at = s.startedAt;
                p.denoms = e.getValue();
                p.amount = Calc.notesSum(p.denoms, null) + 0;
                double sum = 0;
                for (java.util.Map.Entry<Integer, Integer> d : p.denoms.entrySet()) {
                    sum += (double) d.getKey() * d.getValue();
                }
                p.amount = sum;
                if (p.amount > 0) s.payments.add(p);
            }
            for (java.util.Map.Entry<String, Double> e : s.cardIncome.entrySet()) {
                Payment p = new Payment();
                p.source = C.CARD;
                p.cardId = e.getKey();
                p.at = s.startedAt;
                p.amount = e.getValue() == null ? 0 : e.getValue();
                if (p.amount > 0) s.payments.add(p);
            }
            s.cashIncome.clear();
            s.cardIncome.clear();
        }
        s.kaspi = o.optDouble("kaspi", 0);
        s.kaspiStart = o.optDouble("kaspiStart", 0);
        s.kaspiEnd = o.optDouble("kaspiEnd", o.optDouble("kaspiAvailable", 0));
        s.inDriver = o.optDouble("inDriver", 0);
        s.note = o.optString("note", "");
        s.parkId = o.optString("parkId", "");
        s.balanceStart = o.optDouble("balanceStart", 0);
        s.balanceEnd = o.optDouble("balanceEnd", o.optDouble("aggBalanceEnd", 0));
        s.aggGross = o.optDouble("aggGross", 0);
        s.aggNetFact = o.optDouble("aggNetFact", 0);
        s.aggWithdrawn = o.optDouble("aggWithdrawn", 0);
        s.withdrawCardId = o.optString("withdrawCardId", "");

        JSONArray wa = o.optJSONArray("withdrawals");
        if (wa != null) {
            for (int i = 0; i < wa.length(); i++) {
                JSONObject wo = wa.optJSONObject(i);
                if (wo == null) continue;
                Withdrawal w = new Withdrawal();
                w.cardId = wo.optString("cardId", "");
                w.amount = wo.optDouble("amount", 0);
                s.withdrawals.add(w);
            }
        }

        JSONArray ca = o.optJSONArray("cardAmounts");
        if (ca != null) {
            for (int i = 0; i < ca.length(); i++) {
                JSONObject co = ca.optJSONObject(i);
                if (co == null) continue;
                CardAmount c = new CardAmount();
                c.cardId = co.optString("cardId", "");
                c.end = co.optDouble("end", co.optDouble("available", 0));
                c.start = co.optDouble("start", 0);
                s.cardAmounts.add(c);
            }
        }

        JSONArray ea = o.optJSONArray("expenses");
        if (ea != null) {
            for (int i = 0; i < ea.length(); i++) {
                JSONObject eo = ea.optJSONObject(i);
                if (eo == null) continue;
                Expense e = new Expense();
                e.id = eo.optString("id", C.uid());
                e.itemId = eo.optString("itemId", "");
                e.name = eo.optString("name", "");
                e.category = eo.optString("category", C.CAR);
                e.amount = eo.optDouble("amount", 0);
                e.source = eo.optString("source", C.CASH);
                e.cardId = eo.optString("cardId", "");
                e.dependsOnDistance = eo.optBoolean("dependsOnDistance", false);
                e.system = eo.optBoolean("system", false);
                e.at = eo.optLong("at", s.startedAt);
                s.expenses.add(e);
            }
        }
        return s;
    }

    private static JSONObject payToJson(Payment p) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", p.id);
            o.put("at", p.at);
            o.put("source", p.source);
            o.put("cardId", p.cardId);
            o.put("currency", p.currency);
            o.put("amount", p.amount);
            o.put("odo", p.odo);
            o.put("tripKm", p.tripKm);
            o.put("fuelLiters", p.fuelLiters);
            o.put("fuelCost", p.fuelCost);
            JSONObject d = new JSONObject();
            for (Integer k : p.denoms.keySet()) d.put(String.valueOf(k), p.denoms.get(k));
            o.put("denoms", d);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return o;
    }

    private static Payment payFrom(JSONObject o) {
        Payment p = new Payment();
        p.id = o.optString("id", C.uid());
        p.at = o.optLong("at", 0);
        p.source = o.optString("source", C.CASH);
        p.cardId = o.optString("cardId", "");
        p.currency = o.optString("currency", "KZT");
        p.amount = o.optDouble("amount", 0);
        p.odo = o.optDouble("odo", 0);
        p.tripKm = o.optDouble("tripKm", 0);
        p.fuelLiters = o.optDouble("fuelLiters", 0);
        p.fuelCost = o.optDouble("fuelCost", 0);
        JSONObject d = o.optJSONObject("denoms");
        if (d != null) {
            Iterator<String> it = d.keys();
            while (it.hasNext()) {
                String k = it.next();
                try {
                    p.denoms.put(Integer.parseInt(k), d.optInt(k, 0));
                } catch (Exception ignored) {
                }
            }
        }
        return p;
    }
    private static JSONObject cashToJson(LinkedHashMap<String, LinkedHashMap<Integer, Integer>> m)
            throws Exception {
        JSONObject out = new JSONObject();
        for (String cur : m.keySet()) out.put(cur, mapToJson(m.get(cur)));
        return out;
    }

    /** Читает и новый формат («KZT»: {номинал: число}), и старый (плоский, считался тенге). */
    private static LinkedHashMap<String, LinkedHashMap<Integer, Integer>> cashFrom(JSONObject o) {
        LinkedHashMap<String, LinkedHashMap<Integer, Integer>> out = new LinkedHashMap<>();
        if (o == null || o.length() == 0) return out;

        boolean flat = true;
        Iterator<String> probe = o.keys();
        while (probe.hasNext()) {
            try {
                Integer.parseInt(probe.next());
            } catch (Exception e) {
                flat = false;
                break;
            }
        }
        if (flat) {
            out.put("KZT", mapFrom(o));
            return out;
        }
        Iterator<String> it = o.keys();
        while (it.hasNext()) {
            String cur = it.next();
            JSONObject m = o.optJSONObject(cur);
            if (m != null) out.put(cur, mapFrom(m));
        }
        return out;
    }

    private static JSONObject mapToJson(LinkedHashMap<Integer, Integer> m) throws Exception {        JSONObject o = new JSONObject();
        for (Integer k : m.keySet()) o.put(String.valueOf(k), m.get(k));
        return o;
    }

    private static LinkedHashMap<Integer, Integer> mapFrom(JSONObject o) {
        LinkedHashMap<Integer, Integer> m = new LinkedHashMap<>();
        if (o == null) return m;
        ArrayList<Integer> keys = new ArrayList<>();
        Iterator<String> it = o.keys();
        while (it.hasNext()) {
            String k = it.next();
            try {
                keys.add(Integer.parseInt(k));
            } catch (Exception ignored) {
            }
        }
        java.util.Collections.sort(keys, java.util.Collections.reverseOrder());
        for (Integer k : keys) m.put(k, o.optInt(String.valueOf(k), 0));
        return m;
    }

    static JSONObject fuelToJson(FuelEntry f) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", f.id);
        o.put("shiftId", f.shiftId);
        o.put("fuelTypeId", f.fuelTypeId);
        o.put("at", f.at);
        o.put("updatedAt", f.updatedAt);
        o.put("liters", f.liters);
        o.put("price", f.price);
        o.put("amount", f.amount);
        o.put("odometer", f.odometer);
        o.put("full", f.full);
        o.put("source", f.source);
        o.put("cardId", f.cardId);
        return o;
    }

    static FuelEntry fuelFrom(JSONObject o) {
        FuelEntry f = new FuelEntry();
        f.id = o.optString("id", C.uid());
        f.shiftId = o.optString("shiftId", "");
        f.fuelTypeId = o.optString("fuelTypeId", "");
        f.at = o.optLong("at", System.currentTimeMillis());
        f.updatedAt = o.optLong("updatedAt", f.at);
        f.liters = o.optDouble("liters", 0);
        f.price = o.optDouble("price", 0);
        f.amount = o.optDouble("amount", f.liters * f.price);
        f.odometer = o.optDouble("odometer", 0);
        f.full = o.optBoolean("full", false);
        f.source = o.optString("source", C.CASH);
        f.cardId = o.optString("cardId", "");
        return f;
    }

    // ---------- импорт ----------

    static class ImportResult {
        int shiftsAdded, shiftsUpdated, fuelAdded, fuelUpdated;
        boolean settingsReplaced;
        String error = "";

        String report() {
            if (error != null && !error.isEmpty()) return error;
            return "Смен добавлено: " + shiftsAdded + ", обновлено: " + shiftsUpdated
                    + "\nЗаправок добавлено: " + fuelAdded + ", обновлено: " + fuelUpdated
                    + (settingsReplaced ? "\nНастройки заменены" : "");
        }
    }

    ImportResult importText(String text, boolean replaceSettings) {
        ImportResult r = new ImportResult();
        try {
            JSONObject root = new JSONObject(text);
            if (!root.has("shifts") && !root.has("settings")) {
                r.error = "Это не файл Монетницы";
                return r;
            }
            if (replaceSettings && root.has("settings")) {
                settings = settingsFrom(root.getJSONObject("settings"));
                r.settingsReplaced = true;
            }
            JSONArray sa = root.optJSONArray("shifts");
            if (sa != null) {
                for (int i = 0; i < sa.length(); i++) {
                    Shift in = shiftFrom(sa.getJSONObject(i));
                    Shift mine = findShift(in.id);
                    if (mine == null) {
                        shifts.add(in);
                        r.shiftsAdded++;
                    } else if (in.updatedAt > mine.updatedAt) {
                        int idx = shifts.indexOf(mine);
                        shifts.set(idx, in);
                        r.shiftsUpdated++;
                    }
                }
            }
            JSONArray fa = root.optJSONArray("fuel");
            if (fa != null) {
                for (int i = 0; i < fa.length(); i++) {
                    FuelEntry in = fuelFrom(fa.getJSONObject(i));
                    FuelEntry mine = null;
                    for (FuelEntry f : fuel) if (f.id.equals(in.id)) mine = f;
                    if (mine == null) {
                        fuel.add(in);
                        r.fuelAdded++;
                    } else if (in.updatedAt > mine.updatedAt) {
                        fuel.set(fuel.indexOf(mine), in);
                        r.fuelUpdated++;
                    }
                }
            }
            JSONArray oa = root.optJSONArray("expenses");
            if (oa != null) {
                for (int i = 0; i < oa.length(); i++) {
                    Expense in = expenseFrom(oa.getJSONObject(i));
                    boolean found = false;
                    for (Expense e : expenses) {
                        if (e.id.equals(in.id)) {
                            found = true;
                            break;
                        }
                    }
                    if (!found) expenses.add(in);
                }
            }
            save();
        } catch (Exception e) {
            r.error = "Не удалось прочитать файл: " + e.getMessage();
        }
        return r;
    }

    void reset() {
        settings = defaults();
        shifts = new ArrayList<>();
        fuel = new ArrayList<>();
        expenses = new ArrayList<>();
        save();
    }
}
