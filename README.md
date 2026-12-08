# Монетница 0.5

Учёт смены таксиста: наличные по номиналам, Kaspi, Яндекс Про с разбором удержаний,
расходы по категориям, одометр и чистая прибыль. Один APK ставится и на планшет в автомобиле
(Android 11), и на телефон с новой Android.

Исходники: <https://github.com/kadyrkhan-utin/monetnica> — публичный репозиторий, ветка `main`.

## Что нового в 0.5

| Что | Как работает |
|---|---|
| Обновление из репозитория | адрес обновлений зашит в программу, настраивать ничего не нужно |
| Проверка при запуске | читает `update.json` из репозитория, сравнивает `versionCode` |
| Карточка на главной | «Доступно обновление 0.6» и кнопка «Обновить» |
| Установка | скачивание, проверка SHA-256, системный установщик, данные сохраняются |
| Свой адрес | суперпользователь может переопределить; кнопка «Вернуть адрес репозитория» |
| Публикация релиза | `tools/publish_update.py` копирует APK в `apk/` и переписывает `update.json` |

## Как выпустить обновление

1. Поднять версию в `app/build.gradle`: `versionCode` +1, `versionName`.
2. Собрать: `gradle assembleRelease` → `app/build/outputs/apk/release/Monetnica-<версия>.apk`.
3. Опубликовать:

```powershell
python tools/publish_update.py --notes "что нового, одной строкой"
git add apk update.json
git commit -m "release: 0.6"
git push
```

4. Через несколько минут GitHub отдаст новый файл. Программа увидит его при следующем запуске.

Скрипт кладёт APK в `apk/`, считает SHA-256 и пишет `update.json` с адресом
`https://raw.githubusercontent.com/kadyrkhan-utin/monetnica/main/apk/Monetnica-<версия>.apk`.
Файлы в `apk/` не попадают под общее правило `*.apk` из `.gitignore` — для папки сделано исключение.

Что нужно один раз разрешить на телефоне: «Установка неизвестных приложений» для Монетницы.
Программа сама предложит открыть этот пункт настроек.

## Имя файла и версия

Имя задаётся в `app/build.gradle` (`applicationVariants`): `Monetnica-<versionName>[-debug].apk`.
Сейчас `versionCode 5`, `versionName 0.5`.

## Сборка

Связка: **Gradle 8.9 + AGP 8.7.3 + JDK 17**, `compileSdk 35`, `targetSdk 35`, `minSdk 24`.

```powershell
$g = "$env:LOCALAPPDATA\Tools\gradle-8.9\bin\gradle.bat"
cd apps/monetnica
& $g assembleRelease
# результат: app/build/outputs/apk/release/Monetnica-0.5.apk
```

`targetSdk 35` нужен, иначе Play Защита блокирует установку на Android 13+
([документация Google](https://developers.google.com/android/play-protect/warning-dev-guidance)).

## Подпись

- ключ: `%LOCALAPPDATA%\Tools\keys\monetnica-release.jks` (вне репозитория, сделать копию);
- путь и пароли: `apps/monetnica/keystore.properties` (в git не попадает);
- без этого ключа обновление у уже установивших не встанет.

## Проверка расчётов без телефона

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File logic-test\run.ps1
```

Сейчас: **61 проверка, 0 провалов**.

## Где лежат данные

`/data/data/com.cityray.monetnica/files/monetnica.json`. Обмен между устройствами —
«Настройки → Данные → Выгрузить/Загрузить файл», слияние по `id`.

## Экраны и дизайн

Карта экранов, состояния и аудит — `design/screens.md`.
Правила — `docs/agent/MOBILE-DESIGN.md` основного проекта.

## Что не сделано

- проверка экранов на телефоне и ГУ (устройств на ноутбуке нет);
- облачная синхронизация между устройствами (сейчас только файл);
- регистрация, соглашение о передаче данных, удаление данных по требованию;
- реферальные «плюшки» за два контакта, общая статистика сообщества.
