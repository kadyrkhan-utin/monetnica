package com.cityray.monetnica;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;

/** Модель данных «Монетницы»: гараж, смена, расходы, топливо, агрегатор. */
final class C {
    // Категории расходов
    static final String CAR = "CAR";
    static final String DRIVER = "DRIVER";
    static final String FINE = "FINE";
    static final String SERVICE = "SERVICE";
    static final String AGG = "AGG";

    // Источник денег
    static final String CASH = "CASH";
    static final String CARD = "CARD";
    static final String AGG_BALANCE = "AGG_BALANCE";

    // Режим заправки
    static final String FUEL_FULL = "FULL";
    static final String FUEL_PORTIONS = "PORTIONS";
    static final String FUEL_LAMP = "LAMP";

    // Виды топлива автомобиля
    static final String PETROL = "PETROL";
    static final String DIESEL = "DIESEL";
    static final String GAS = "GAS";
    static final String ELECTRIC = "ELECTRIC";
    static final String HYDROGEN = "HYDROGEN";

    static final String[] FUEL_KINDS = {PETROL, DIESEL, GAS, ELECTRIC, HYDROGEN};

    // Виды ссылок сообщества
    static final String L_WHATSAPP = "WHATSAPP";
    /** Заправка без оплаты: литры записываются, деньги ниоткуда не списываются. */
    static final String NONE = "NONE";
    static final String L_TELEGRAM = "TELEGRAM";
    static final String L_INSTAGRAM = "INSTAGRAM";
    static final String L_YOUTUBE = "YOUTUBE";
    static final String L_TIKTOK = "TIKTOK";
    static final String L_SITE = "SITE";
    static final String L_PHONE = "PHONE";

    static final String[] CATEGORIES = {CAR, DRIVER, FINE};
    static final String[] LINK_KINDS = {L_WHATSAPP, L_TELEGRAM, L_INSTAGRAM,
            L_YOUTUBE, L_TIKTOK, L_SITE, L_PHONE};

    static String catName(String c) {
        if (CAR.equals(c)) return "Автомобиль";
        if (DRIVER.equals(c)) return "Водитель";
        if (FINE.equals(c)) return "Штрафы";
        if (SERVICE.equals(c)) return "Комиссия службы";
        if (AGG.equals(c)) return "Агрегатор";
        return "Прочее";
    }

    static String srcName(String s) {
        if (CARD.equals(s)) return "карта";
        if (AGG_BALANCE.equals(s)) return "баланс агрегатора";
        return "наличные";
    }

    static String fuelModeName(String m) {
        if (FUEL_PORTIONS.equals(m)) return "Заливаю по 10-20 литров";
        if (FUEL_LAMP.equals(m)) return "Заправляюсь, когда загорится лампочка";
        return "Заправляюсь до полного каждую смену";
    }

    static String fuelName(String kind) {
        if (DIESEL.equals(kind)) return "Дизель";
        if (GAS.equals(kind)) return "Газ";
        if (ELECTRIC.equals(kind)) return "Электричество";
        if (HYDROGEN.equals(kind)) return "Водород";
        return "Бензин";
    }

    /** Единица объёма: литры для жидкого топлива, кВт·ч для заряда, кг для водорода. */
    static String fuelUnit(String kind) {
        if (ELECTRIC.equals(kind)) return "кВт·ч";
        if (HYDROGEN.equals(kind)) return "кг";
        return "л";
    }

    /** Типичный объём: бак 50 л, заряд 60 кВт·ч, баллон 5,6 кг. */
    static double fuelDefaultTank(String kind) {
        if (DIESEL.equals(kind)) return 60;
        if (GAS.equals(kind)) return 80;
        if (ELECTRIC.equals(kind)) return 60;
        if (HYDROGEN.equals(kind)) return 5.6;
        return 50;
    }

    static String linkKindName(String k) {
        if (L_WHATSAPP.equals(k)) return "WhatsApp";
        if (L_TELEGRAM.equals(k)) return "Telegram";
        if (L_INSTAGRAM.equals(k)) return "Instagram";
        if (L_YOUTUBE.equals(k)) return "YouTube";
        if (L_TIKTOK.equals(k)) return "TikTok";
        if (L_SITE.equals(k)) return "Сайт";
        if (L_PHONE.equals(k)) return "Телефон";
        return "Ссылка";
    }

    static String uid() {
        return UUID.randomUUID().toString();
    }
}

/** Топливо автомобиля: вид и объём бака (баллона, батареи). */
class CarFuel {
    String kind = C.PETROL;
    double tank = 50;

    CarFuel() {
    }

    CarFuel(String kind) {
        this.kind = kind;
        this.tank = C.fuelDefaultTank(kind);
    }

    String unit() {
        return C.fuelUnit(kind);
    }
}

/** Автомобиль в гараже. */
class Car {
    String id = C.uid();
    String brand = "";
    String model = "";
    String plate = "";
    ArrayList<CarFuel> fuels = new ArrayList<>();

    String title() {
        String t = (brand + " " + model).trim();
        if (!plate.isEmpty()) t += " · " + plate;
        return t;
    }

    CarFuel fuel(String kind) {
        for (CarFuel f : fuels) if (f.kind.equals(kind)) return f;
        return null;
    }
}

/** Статья расхода из настроек. */
class ExpenseItem {
    String id = C.uid();
    String name = "";
    String category = C.CAR;
    double defaultAmount = 0;
    String source = C.CASH;
    boolean everyShift = false;
    boolean dependsOnDistance = false;
    boolean system = false;
}

/** Фактический расход внутри смены. */
class Expense {
    String id = C.uid();
    String itemId = "";
    String name = "";
    String category = C.CAR;
    double amount = 0;
    String source = C.CASH;
    String cardId = ""; // если source == CARD
    boolean dependsOnDistance = false;
    boolean system = false;
    long at = System.currentTimeMillis();
}

/** Вид топлива для журнала заправок. */
class FuelType {
    String id = C.uid();
    String name = "Бензин";
    String unit = "л";
    double price = 0;
    double normPer100 = 0;
    /** Бак: LIQUID, GAS, ELECTRIC, HYDROGEN. Сорта бензина живут в одном баке. */
    String tank = "LIQUID";
}

/** Заправка. */
class FuelEntry {
    String id = C.uid();
    String shiftId = "";
    String fuelTypeId = "";
    long at = System.currentTimeMillis();
    long updatedAt = System.currentTimeMillis();
    double liters = 0;
    double price = 0;
    double amount = 0;
    double odometer = 0;
    boolean full = false;
    String source = C.CASH;
    String cardId = "";
}

/** Таксопарк: берёт свой процент с заказов. */
class Park {
    String id = C.uid();
    String name = "";
    double percent = 2;      // процент, который забирает парк
    boolean active = true;
    double unwithdrawn = 0;  // не выведено из старого парка
}

/** Карта водителя. */
class Card {
    String id = C.uid();
    String name = "";   // название банка
    boolean enabled = true;
}

/** Валюта кассы: код, знак, курс к тенге и свои номиналы. */
class Currency {
    String code = "KZT";
    String symbol = "₸";
    double rate = 1;          // сколько тенге за одну единицу
    boolean enabled = false;
    ArrayList<Integer> notes = new ArrayList<>();
    ArrayList<Integer> coins = new ArrayList<>();

    String title() {
        return code + " " + symbol;
    }
}

/** Остаток на карте в смене: на начало и на конец. */
class CardAmount {
    String cardId = "";
    double start = 0;
    double end = 0;
}

/** Вывод денег с баланса агрегатора на карту. */
class Withdrawal {
    String cardId = "";
    double amount = 0;
}

/** Ссылка сообщества. */
class Link {
    String id = C.uid();
    String kind = C.L_WHATSAPP;
    String title = "";
    String url = "";
    boolean builtIn = false;
    boolean visible = true;
}

/** Смена. */
class Shift {
    String id = C.uid();
    long startedAt = System.currentTimeMillis();
    long endedAt = 0;
    long updatedAt = System.currentTimeMillis();
    boolean closed = false;
    /** Черновик мастера начала смены: ещё не смена, пока водитель не дошёл до конца. */
    boolean draft = false;

    String carId = "";

    double odoStart = 0;
    double odoEnd = 0;

    /** Касса по валютам: код валюты -> номинал -> количество. */
    LinkedHashMap<String, LinkedHashMap<Integer, Integer>> cashStart = new LinkedHashMap<>();
    LinkedHashMap<String, LinkedHashMap<Integer, Integer>> cashEnd = new LinkedHashMap<>();

    LinkedHashMap<Integer, Integer> cash(String currency, boolean end) {
        LinkedHashMap<String, LinkedHashMap<Integer, Integer>> src = end ? cashEnd : cashStart;
        LinkedHashMap<Integer, Integer> m = src.get(currency);
        if (m == null) {
            m = new LinkedHashMap<>();
            src.put(currency, m);
        }
        return m;
    }

    /** Начало новой смены подставляет купюры и монеты, которые остались в конце прошлой. */
    void inheritStartCash(Shift previous) {
        if (previous == null) return;
        cashStart.clear();
        for (java.util.Map.Entry<String, LinkedHashMap<Integer, Integer>> e
                : previous.cashEnd.entrySet()) {
            cashStart.put(e.getKey(), new LinkedHashMap<>(e.getValue()));
        }
    }

    double kaspi = 0;          // переводы Kaspi за смену
    double kaspiStart = 0;     // «На Kaspi доступно» на начало
    double kaspiEnd = 0;       // «На Kaspi доступно» на конец

    double inDriver = 0;       // пополнение InDriver за смену

    String note = "";
    ArrayList<Expense> expenses = new ArrayList<>();

    // Агрегатор и парк
    String parkId = "";
    double balanceStart = 0;   // баланс Яндекс Про на начало
    double balanceEnd = 0;     // баланс Яндекс Про на конец
    double aggGross = 0;       // оплата от пассажиров за смену
    double aggNetFact = 0;     // «Начислено по заказам»
    double aggWithdrawn = 0;   // сколько выведено (списано с баланса)
    String withdrawCardId = "";

    ArrayList<Withdrawal> withdrawals = new ArrayList<>();
    ArrayList<CardAmount> cardAmounts = new ArrayList<>();

    /** Все приходы за смену: каждая запись отдельно, чтобы её можно было проверить и поправить. */
    ArrayList<Payment> payments = new ArrayList<>();

    /** Поездки, оплаченные картой на кошелёк Яндекс Про: справочный счётчик для проверки. */
    ArrayList<YandexTrip> yandexTrips = new ArrayList<>();

    /** Остановки смены: «сойти с линии» и вернуться, чтобы отделить личный пробег. */
    ArrayList<Pause> pauses = new ArrayList<>();
    boolean paused;
    double pauseOdo;

    /** Старые файлы хранили только итоги; оставлено для чтения и переноса. */
    LinkedHashMap<String, Double> cardIncome = new LinkedHashMap<>();
    LinkedHashMap<String, LinkedHashMap<Integer, Integer>> cashIncome = new LinkedHashMap<>();

    ArrayList<Payment> cashPayments() {
        ArrayList<Payment> out = new ArrayList<>();
        for (Payment p : payments) if (C.CASH.equals(p.source)) out.add(p);
        return out;
    }

    ArrayList<Payment> cardPayments(String cardId) {
        ArrayList<Payment> out = new ArrayList<>();
        for (Payment p : payments) {
            if (C.CARD.equals(p.source) && cardId.equals(p.cardId)) out.add(p);
        }
        return out;
    }

    double cashIncomeSum(String currency) {
        double sum = 0;
        for (Payment p : payments) {
            if (C.CASH.equals(p.source) && p.currency.equals(currency)) sum += p.amount;
        }
        return sum;
    }

    double cardIncomeFor(String cardId) {
        double sum = 0;
        for (Payment p : payments) {
            if (C.CARD.equals(p.source) && cardId.equals(p.cardId)) sum += p.amount;
        }
        return sum;
    }

    double cashIncomeTotal(double rate) {
        double sum = 0;
        for (Payment p : payments) {
            if (C.CASH.equals(p.source)) sum += p.amount * rate;
        }
        return sum;
    }

    void addPayment(Payment p) {
        if (p.at == 0) p.at = System.currentTimeMillis();
        payments.add(p);
        updatedAt = System.currentTimeMillis();
    }

    double withdrawnFor(String cardId) {
        double v = 0;
        for (Withdrawal w : withdrawals) if (w.cardId.equals(cardId)) v += w.amount;
        return v;
    }

    void recalcWithdrawn() {
        double v = 0;
        for (Withdrawal w : withdrawals) v += w.amount;
        aggWithdrawn = v;
    }

    CardAmount card(String cardId) {
        for (CardAmount c : cardAmounts) if (c.cardId.equals(cardId)) return c;
        return null;
    }

    CardAmount cardOrCreate(String cardId) {
        CardAmount c = card(cardId);
        if (c == null) {
            c = new CardAmount();
            c.cardId = cardId;
            cardAmounts.add(c);
        }
        return c;
    }
}

/** Настройки программы. */
class Settings {
    boolean aggEnabled = true;
    String aggName = "Яндекс Про";
    double aggService = 10.75;
    double aggVat = 1.7;
    double aggPark = 2;
    double aggSocial = 4;
    double aggWithdraw = 1.1;
    /** При включённом чекбоксе заправка с баланса агрегатора не уменьшает чистую прибыль. */
    boolean excludeAggFuelFromProfit = true;
    /** Показывать одометр и расчёт поездки при приёме оплаты. */
    boolean tripCalcEnabled = true;

    double commissionPercent = 0; // старый режим

    String communityUrl = "";
    String superPin = "";
    String updateUrl = "";

    String fuelMode = C.FUEL_FULL;
    boolean showConsumption = true;
    boolean showCostPerKm = true;

    double servicePerKm = 0;
    double tiresPerKm = 0;
    double amortPerKm = 0;

    float uiScale = 1f;
    String orientation = "auto";
    boolean showTabLabels = true;   // подписи под иконками нижнего меню
    boolean showMainShift = true;   // показывать на главной блок «Смена идёт»
    boolean showMainQr = true;      // показывать кнопку QR на главной
    boolean showMainWhatsapp = true; // показывать соцсети на главной
    boolean showMainTotals = true;   // показывать блок «Итоги» на главной
    boolean showMainAmounts = true;  // показывать суммы на кнопках добавления
    /** Порядок блоков главной: tiles, qr, shift, totals. */
    ArrayList<String> mainOrder = new ArrayList<>();
    String qrPhone = "";             // номер для экрана QR, только цифры
    int qrShow = 2;                  // 0 — только QR, 1 — только номер, 2 — QR и номер
    int cashMode = 0;                // 0 — ввод по номиналам, 1 — расчёт со сдачей
    boolean qrPhoneTop = false;      // номер сверху или снизу от QR
    String qrCaption = "";           // подпись рядом с номером, например kaspi.kz
    boolean qrCaptionTop = false;    // подпись над номером или под ним
    boolean fullscreenEdges = false; // рисовать в скруглённые углы и вырез (ALWAYS вместо NEVER)
    int colorScheme = 0;            // 0 зелёная, 1 синяя, 2 фиолетовая, 3 оранжевая

    boolean logShowWeek = true;     // маска номеров в журнале смен
    boolean logShowMonth = true;
    boolean logShowYear = true;

    String currentCarId = "";

    ArrayList<Integer> notes = new ArrayList<>();
    ArrayList<Integer> coins = new ArrayList<>();
    ArrayList<Currency> currencies = new ArrayList<>();

    ArrayList<ExpenseItem> items = new ArrayList<>();
    ArrayList<FuelType> fuels = new ArrayList<>();
    ArrayList<Car> cars = new ArrayList<>();
    ArrayList<Park> parks = new ArrayList<>();
    ArrayList<Card> cards = new ArrayList<>();
    ArrayList<Link> links = new ArrayList<>();

    ExpenseItem itemById(String id) {
        for (ExpenseItem i : items) if (i.id.equals(id)) return i;
        return null;
    }

    FuelType fuelById(String id) {
        for (FuelType f : fuels) if (f.id.equals(id)) return f;
        return null;
    }

    Park parkById(String id) {
        for (Park p : parks) if (p.id.equals(id)) return p;
        return null;
    }

    Card cardById(String id) {
        for (Card c : cards) if (c.id.equals(id)) return c;
        return null;
    }

    Car carById(String id) {
        for (Car c : cars) if (c.id.equals(id)) return c;
        return null;
    }

    Currency currency(String code) {
        for (Currency c : currencies) if (c.code.equals(code)) return c;
        return null;
    }

    /** Включённые валюты; если ни одна не включена — только тенге. */
    ArrayList<Currency> enabledCurrencies() {
        ArrayList<Currency> out = new ArrayList<>();
        for (Currency c : currencies) if (c.enabled) out.add(c);
        if (out.isEmpty()) {
            Currency kzt = currency("KZT");
            if (kzt != null) out.add(kzt);
        }
        return out;
    }

    double rate(String code) {
        Currency c = currency(code);
        return c == null || c.rate <= 0 ? 1 : c.rate;
    }

    /** Знак валюты для подписи суммы. */
    String symbol(String code) {
        Currency c = currency(code);
        return c == null ? code : c.symbol;
    }

    ArrayList<Card> enabledCards() {
        ArrayList<Card> out = new ArrayList<>();
        for (Card c : cards) if (c.enabled) out.add(c);
        return out;
    }

    /** Купюра или монета — по номиналу. 500 и выше считаем купюрами. */
    static boolean isNote(int denom) {
        return denom >= 500;
    }
}

/** Один приход: наличными по номиналам или перевод на карту. */
class Payment {
    String id = C.uid();
    long at = System.currentTimeMillis();
    String source = C.CASH; // CASH или CARD
    String cardId = "";
    String currency = "KZT";
    double amount = 0;
    /** Расчёт поездки: показание одометра, км, литры и стоимость топлива (0 — не считали). */
    double odo = 0;
    double tripKm = 0;
    double fuelLiters = 0;
    double fuelCost = 0;
    LinkedHashMap<Integer, Integer> denoms = new LinkedHashMap<>();
}
/** Оплата поездки Яндекс Про до удержаний. В доход смены не входит. */
class YandexTrip {
    String id = C.uid();
    long at = System.currentTimeMillis();
    double amount = 0;
    /** Расчёт поездки: показание одометра, км, литры и стоимость топлива (0 — не считали). */
    double odo = 0;
    double tripKm = 0;
    double fuelLiters = 0;
    double fuelCost = 0;
}

/** Остановка смены: на каком одометре сошли с линии и на каком вернулись. */
class Pause {
    long fromAt = System.currentTimeMillis();
    double fromOdo;
    long toAt;
    double toOdo;

    double distance() {
        return toOdo > fromOdo ? toOdo - fromOdo : 0;
    }
}