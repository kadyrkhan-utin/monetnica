package com.cityray.monetnica;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Данные: выгрузка, загрузка, удаление. */
public class SettingsDataActivity extends Activity {

    private static final int REQ_EXPORT = 21;
    private static final int REQ_IMPORT = 22;

    private Store store;
    private LinearLayout box;
    private String pendingExport = null;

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

    private void render() {
        box = Ui.screen(this, "Данные", -1);
        LinearLayout c = Ui.card(this);
        c.addView(Ui.h2(this, "Обмен между устройствами"));
        c.addView(Ui.muted(this, "Выгрузите файл на одном устройстве и загрузите на другом. "
                + "Смены объединяются по номеру, дубли не появляются."));

        Button export = Ui.ghost(this, "Выгрузить файл", v -> exportDialog());
        Ui.addButton(c, export);
        Button imp = Ui.ghost(this, "Загрузить файл", v -> importDialog());
        Ui.addButton(c, imp);
        Button reset = Ui.danger(this, "Удалить все данные", v -> Ui.confirm(this,
                "Удалить все данные?",
                "Все смены, заправки и настройки исчезнут с этого устройства. Перед удалением лучше выгрузить файл.",
                "Удалить", () -> {
                    store.reset();
                    Ui.info(this, "Данные удалены", "Программа вернулась к состоянию первого запуска.");
                    render();
                }));
        Ui.addButton(c, reset);
        box.addView(c);
    }

    private void exportDialog() {
        pendingExport = store.exportText();
        String name = "Monetnica-" + Fmt.date(System.currentTimeMillis()).replace(".", "-") + ".json";
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, name);
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            saveToAppFolder(name);
        }
    }

    private void saveToAppFolder(String name) {
        String text = pendingExport == null ? store.exportText() : pendingExport;

        // Сначала пробуем открытые «Загрузки»: оттуда файл легко достать.
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            try {
                android.content.ContentValues v = new android.content.ContentValues();
                v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/json");
                v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_DOWNLOADS + "/Монетница");
                Uri uri = getContentResolver().insert(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri != null) {
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        os.write(text.getBytes(StandardCharsets.UTF_8));
                        os.close();
                        Ui.info(this, "Файл сохранён",
                                "Папка «Загрузки → Монетница».\nФайл: " + name);
                        return;
                    }
                }
            } catch (Exception ignored) {
            }
        }

        try {
            File dir = getExternalFilesDir(null);
            if (dir == null) dir = getFilesDir();
            File f = new File(dir, name);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(text.getBytes(StandardCharsets.UTF_8));
            fos.close();
            Ui.info(this, "Файл сохранён", "Путь: " + f.getAbsolutePath()
                    + "\n\nПередайте его на другое устройство и загрузите там.");
        } catch (Exception e) {
            Ui.info(this, "Не удалось сохранить файл",
                    "Папка недоступна: " + e.getMessage() + "\nПопробуйте выгрузить через системный выбор файла.");
        }
    }

    private void importDialog() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            Ui.info(this, "Нет выбора файлов",
                    "На устройстве не нашлось приложения для выбора файла.");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (req == REQ_EXPORT) {
            try {
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) throw new Exception("нет доступа к файлу");
                os.write((pendingExport == null ? store.exportText() : pendingExport)
                        .getBytes(StandardCharsets.UTF_8));
                os.close();
                Ui.info(this, "Файл выгружен", "Теперь его можно передать на другое устройство.");
            } catch (Exception e) {
                Ui.info(this, "Не удалось записать файл",
                        "Что случилось: " + e.getMessage() + "\nЧто делать: выберите другую папку и повторите.");
            }
            return;
        }

        if (req == REQ_IMPORT) {
            try {
                InputStream is = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] tmp = new byte[8192];
                int n;
                while ((n = is.read(tmp)) > 0) buf.write(tmp, 0, n);
                is.close();
                askImportMode(new String(buf.toByteArray(), StandardCharsets.UTF_8));
            } catch (Exception e) {
                Ui.info(this, "Не удалось прочитать файл",
                        "Что случилось: " + e.getMessage() + "\nЧто делать: выберите файл Монетницы (JSON).");
            }
        }
    }

    private void askImportMode(final String text) {
        Ui.dialog(this)
                .setTitle("Загрузить данные")
                .setMessage("Смены и заправки объединятся с текущими. Заменить ещё и настройки?")
                .setNegativeButton("Отмена", null)
                .setNeutralButton("Только смены", (d, w) -> runImport(text, false))
                .setPositiveButton("С настройками", (d, w) -> runImport(text, true))
                .show();
    }

    private void runImport(String text, boolean withSettings) {
        Store.ImportResult r = store.importText(text, withSettings);
        if (r.error != null && !r.error.isEmpty()) {
            Ui.info(this, "Не получилось", r.error);
        } else {
            Ui.info(this, "Готово", r.report());
        }
        render();
    }
}
