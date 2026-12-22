package com.xingxi.shousuiji;

import android.content.Context;
import android.graphics.Typeface;

/** The bundled book face (LXGW WenKai, SIL OFL); system serif as fallback. */
final class BookFont {
    private static Typeface face;

    private BookFont() {
    }

    static synchronized Typeface get(Context context) {
        if (face == null) {
            try {
                face = Typeface.createFromAsset(context.getAssets(),
                        "fonts/LXGWWenKai-Regular.ttf");
            } catch (Exception e) {
                face = Typeface.create("serif", Typeface.NORMAL);
            }
        }
        return face;
    }
}
