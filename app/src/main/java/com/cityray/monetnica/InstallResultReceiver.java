package com.cityray.monetnica;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/** Результат установки обновления из системного установщика. */
public class InstallResultReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS,
                PackageInstaller.STATUS_FAILURE);

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirm);
                } catch (Exception e) {
                    Ui.toast(context, "Не удалось открыть установщик");
                }
            }
            return;
        }
        if (status == PackageInstaller.STATUS_SUCCESS) return;

        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        Ui.toast(context, "Установка не завершена" + (msg == null ? "" : ": " + msg));
    }
}
