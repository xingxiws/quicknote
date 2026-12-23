package com.xingxi.shousuiji;

import android.app.Application;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        L10n.init(this);
    }
}
