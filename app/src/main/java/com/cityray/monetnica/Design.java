package com.cityray.monetnica;

/**
 * Дизайн-токены в духе Material 3, сведённые в одно место.
 *
 * Источники (проверены 11.12.2026):
 * - android/skills, skills/cars/android-for-cars-parked-apps — обязательные кнопки «назад»,
 *   защита от системных панелей, запрет жёсткой ориентации без проверки возможностей экрана;
 * - hamen/material-3-skill, references/typography-and-shape.md — шкала шрифтов, радиусы, уровни.
 *
 * Шкала шрифтов: Display 36, Headline 32, Title Large 22, Title Medium 16,
 * Body Large 16, Body Medium 14, Label 14/12/11.
 * Радиусы: карточка 12, поле и чип 8, кнопка — полная (высота/2), диалог 28.
 */
final class Design {

    private Design() {
    }

    // Отступы: сетка 4 dp, шаги 8/12/16/24/32.
    static final int S1 = 4;
    static final int S2 = 8;
    static final int S3 = 12;
    static final int S4 = 16;
    static final int S6 = 24;
    static final int S8 = 32;

    // Радиусы, dp.
    static final int R_FIELD = 8;
    static final int R_CARD = 12;
    static final int R_CHIP = 12;
    static final int R_TILE = 16;
    static final int R_DIALOG = 28;
    static final int R_BUTTON = 24;

    // Типографика: телефон / автомобиль (sp).
    static final int T_TITLE = 22;
    static final int T_TITLE_CAR = 30;
    static final int T_CARD_TITLE = 17;
    static final int T_CARD_TITLE_CAR = 26;
    static final int T_BODY = 16;
    static final int T_BODY_CAR = 24;
    static final int T_MUTED = 14;
    static final int T_MUTED_CAR = 22;
    static final int T_BIG = 32;
    static final int T_BIG_CAR = 46;
    static final int T_BUTTON = 16;
    static final int T_BUTTON_CAR = 23;
}
