# Передача работы: ГУ и ноутбук\n\nМОНЕТНИЦА — ПЕРЕДАЧА РАБОТЫ АГЕНТУ НА ГУ (от 15.12.2026)
========================================================

Прочитай этот файл целиком перед первой задачей. Ноутбук и ГУ теперь равноправны:
выпускать версию может любой из вас, а шлюз безопасности — облачная сборка GitHub Actions.


1. ЧТО СДЕЛАНО НА НОУТБУКЕ
--------------------------
- В GitHub добавлены четыре секрета подписи:
  ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD.
  Ключ и пароли в git не попали; локальный keystore.properties остался только на ноутбуке.
- Проверен workflow .github/workflows/android-release.yml: при push в main он собирает APK,
  подписывает его и (если versionCode больше, чем в update.json) коммитит apk/ и update.json.
- Выпущена версия 0.38 (versionCode 39), подпись CN=Monetnica 10kz, APK 195 205 байт.
  Облако само закоммитило "release: 0.38 [skip ci]"; ноутбук подтянул это через git pull.
- Правила совместной работы записаны в docs/agent/WORKFLOW.md (раздел 7) и в скилле
  cityray-mobile-engineering (оба файла — в корне проекта Cityray на ноутбуке).


2. КАК ТЕПЕРЬ ВЫПУСКАТЬ ВЕРСИЮ (с любого устройства, в том числе с ГУ)
---------------------------------------------------------------------
1) Перед работой — "git pull --rebase" в apps/monetnica.
2) Внести правку.
3) Поднять versionCode на 1 и versionName в app/build.gradle (пример: было 39/0.38 -> 40/0.39).
4) Коммит с текстом для водителя: облако берёт заголовок коммита в "notes" обновления.
   Пример: "fix: 0.39 — правильно считает сдачу на купюрах 200 ₸".
5) "git push origin main".
6) Облако за 1-3 минуты соберёт, подпишет и опубликует APK; через несколько минут
   программа на ГУ сама увидит обновление (или «Настройки → О программе → Проверить обновление»).
7) Сделать "git pull": в main появится коммит "release: X [skip ci]".

Если push отклонён (кто-то успел раньше):
  git pull --rebase
  взять versionCode = update.json.versionCode + 1 (а не тот, что был у тебя)
  git commit --amend
  git push

ВАЖНО:
- publish_update.py руками не запускать: публикацией занимается облако.
- Сборку на ГУ делать не нужно: Android SDK и JDK там нет. Шлюз — облако; если сборка
  упала, ничего не публикуется, версия остаётся прежней.
- Секреты и ключ не выводить в чат и не коммитить.


3. ПЕРВАЯ ЗАДАЧА — ВКЛЮЧИТЬ ЛОГИЧЕСКИЕ ТЕСТЫ В ОБЛАКЕ
------------------------------------------------------
Сейчас облако проверяет только компиляцию. Нужно, чтобы на каждом push (любая ветка)
запускались 72 проверки logic-test, а публикация шла только из main.
Полное описание — в файле tasks/TASK-ci-tests.md (корень проекта Cityray).

Кратко, что поменять в .github/workflows/android-release.yml:
- триггер: branches: ["**"]
- после установки Android SDK 35 добавить шаг:

      - name: Logic tests
        run: |
          set -euo pipefail
          JSON_JAR="$RUNNER_TEMP/json-20231013.jar"
          curl -fsSL -o "$JSON_JAR" https://repo1.maven.org/maven2/org/json/json/20231013/json-20231013.jar
          AJ="$ANDROID_HOME/platforms/android-35/android.jar"
          SRC=app/src/main/java/com/cityray/monetnica
          mkdir -p "$RUNNER_TEMP/lt"
          javac -encoding UTF-8 -cp "$AJ:$JSON_JAR" -d "$RUNNER_TEMP/lt" \
            "$SRC/Model.java" "$SRC/Calc.java" "$SRC/Fmt.java" "$SRC/Store.java" logic-test/LogicTest.java
          java -cp "$RUNNER_TEMP/lt:$JSON_JAR:$AJ" com.cityray.monetnica.LogicTest

- публикация только из main:

      - name: Publish update
        if: steps.signing.outputs.signing_ready == 'true' && github.ref == 'refs/heads/main'

Важно: push изменений workflow с ноутбука отклоняется — у токена ноутбука нет права `workflow`.
У тебя (ГУ) deploy key для push уже работает, поэтому это делаешь ты.После правки:
push в main, дождаться Actions, убедиться, что шаг Logic tests зелёный и публикации нет
(версию не поднимаем).


4. ПРАВИЛА ОБЩЕНИЯ ДВУХ АГЕНТОВ
-------------------------------
- Git — единственный канал передачи кода. Отдельные отчёты в tmp не нужны.
- Один файл одновременно не правим: кто запушил первым — тот и прав, второй делает rebase.
- Версия и update.json: их меняет тот, кто в данный момент выпускает версию.
- Выгрузки и скриншоты от водителя: агент, который их получил, переносит в
  analysis/device-reports/<дата>-<тема>/ или apps/monetnica/design/screenshots/<дата>/,
  после разбора tmp/ остаётся пустой.
- Инструкции и журнал — в корне проекта Cityray: docs/agent/WORKFLOW.md, docs/agent/JOURNAL.md.


5. ЧТО ПРОВЕРИТЬ ПОСЛЕ ОБНОВЛЕНИЯ НА ГУ
---------------------------------------
- В шапке главной версия v0.38 (или новее).
- Все смены и настройки на месте — обновление ставится поверх, monetnica.json не трогается.
- Карточка «Доступно обновление» показывает текст, который агент написал в заголовке коммита.
