package com.xingxi.shousuiji;

import android.app.Application;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.util.Date;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        installCrashLogger();
        L10n.init(this);
    }

    private void installCrashLogger() {
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    File dir = getExternalFilesDir(null);
                    if (dir != null) {
                        if (!dir.exists()) dir.mkdirs();
                        File out = new File(dir, "crash.txt");
                        try (FileOutputStream fos = new FileOutputStream(out, true);
                             PrintWriter pw = new PrintWriter(fos)) {
                            pw.println("----- " + new Date() + " -----");
                            e.printStackTrace(pw);
                            pw.flush();
                        }
                    }
                } catch (Throwable ignored) {
                }
                if (previous != null) previous.uncaughtException(t, e);
            }
        });
    }
}
