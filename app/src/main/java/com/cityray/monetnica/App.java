package com.cityray.monetnica;

import android.app.Application;

/** Точка входа: включает запись журнала ошибок до запуска экранов. */
public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Diag.install(this);
    }
}
