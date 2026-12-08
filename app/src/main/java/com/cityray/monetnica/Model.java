package com.cityray.monetnica;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;

/**
 * Модель данных «Монетницы»: справочники, смена, расходы, топливо, агрегатор.
 * Никаких вычислений здесь нет — только структура (расчёты в {@link Calc}).
 */
final class C {
    // Категории расходов
    static final String CAR = "CAR";         // затраты на автомобиль
    static final String DRIVER = "DRIVER";   // затраты на водителя
    static final String FINE = "FINE";       // штрафы
    static final String SERVICE = "SERVICE"; // комиссия службы (старый режим)
    static final String AGG = "AGG";         // удержания агрегатора

    // Источник денег
    static final String CASH = "CASH";
    static final String CARD = "CARD";
    static final String AGG_BALANCE = "AGG_BALANCE"; // баланс Яндекс Про

    // Режим заправки
    static final String FUEL_FULL = "FULL";
    static final String FUEL_PORTIONS = "PORTIONS";
    static final String FUEL_LAMP = "LAMP";

    // Виды ссылок сообщества
    static final String L_WHATSAPP = "WHATSAPP";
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
        if (AGG_BALANCE.equals(s)) return "баланс " + "агрегатора";
        return "наличные";
    }

    static String fuelModeName(String m) {
        if (FUEL_PORTIONS.equals(m)) return "Заливаю по 10-20 литров";
        if (FUEL_LAMP.equals(m)) return "Заправляюсь, когда загорится лампочка";
        return "Заправляюсь до полного каждую смену";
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
    boolean dependsOnDistance = false;
    boolean system = false;
    long at = System.currentTimeMillis();
}

/** Вид топлива. */
class FuelType {
    String id = C.uid();
    String name = "Бензин";
    String unit = "л";
    double price = 0;
    double normPer100 = 0;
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
    String cardId = ""; // если source == CARD
}

/** Таксопарк: агрегатор платит через парк, у парка может остаться невыведенный остаток. */
class Park {
    String id = C.uid();
    String name = "";
    boolean active = true;
    double unwithdrawn = 0;
}

/** Карта водителя для фиксации остатка в конце смены. */
class Card {
    String id = C.uid();
    String name = "";
    boolean enabled = true;
}

/** Остаток на карте, зафиксированный в смене. */
class CardAmount {
    String cardId = "";
    double available = 0;
}

/** Ссылка сообщества: зашита в программу, правит суперпользователь. */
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

    double odoStart = 0;
    double odoEnd = 0;

    LinkedHashMap<Integer, Integer> cashStart = new LinkedHashMap<>();
    LinkedHashMap<Integer, Integer> cashEnd = new LinkedHashMap<>();

    double kaspi = 0;          // переводы Kaspi за смену
    double kaspiAvailable = 0; // «На Kaspi доступно» в конце (сверка)

    String note = "";
    ArrayList<Expense> expenses = new ArrayList<>();

    // Агрегатор
    String parkId = "";
    double aggGross = 0;      // оплата от пассажиров за смену
    double aggNetFact = 0;    // «Начислено по заказам» из приложения (сверка)
    double aggWithdrawn = 0;  // списано с баланса при выводе
    double aggBalanceEnd = 0; // баланс на конец

    ArrayList<CardAmount> cardAmounts = new ArrayList<>();

    CardAmount card(String cardId) {
        for (CardAmount c : cardAmounts) if (c.cardId.equals(cardId)) return c;
        return null;
    }
}

/** Настройки программы. */
class Settings {
    // Ставки агрегатора, % от суммы оплаты пассажира
    boolean aggEnabled = true;
    String aggName = "Яндекс Про";
    double aggService = 10.75;
    double aggVat = 1.7;
    double aggPark = 2;
    double aggSocial = 4;
    double aggWithdraw = 1.1; // комиссия партнёра при выводе, % от суммы

    double commissionPercent = 0; // старый режим, оставлен для чтения старых файлов

    String communityUrl = "";
    String superPin = "";
    String updateUrl = ""; // адрес файла обновлений JSON; пусто — проверка выключена
    String fuelMode = C.FUEL_FULL;
    boolean showConsumption = true;
    boolean showCostPerKm = true;

    double servicePerKm = 0;
    double tiresPerKm = 0;
    double amortPerKm = 0;

    float uiScale = 1f;
    String orientation = "auto"; // auto | portrait | landscape

    ArrayList<Integer> notes = new ArrayList<>();
    ArrayList<Integer> coins = new ArrayList<>();

    ArrayList<ExpenseItem> items = new ArrayList<>();
    ArrayList<FuelType> fuels = new ArrayList<>();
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

    ArrayList<Card> enabledCards() {
        ArrayList<Card> out = new ArrayList<>();
        for (Card c : cards) if (c.enabled) out.add(c);
        return out;
    }
}
