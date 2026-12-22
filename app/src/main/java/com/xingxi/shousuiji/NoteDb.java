package com.xingxi.shousuiji;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class NoteDb extends SQLiteOpenHelper {
    private static final String DB_NAME = "shousui.db";
    private static final int DB_VERSION = 7;

    public static class Note {
        public long id;
        public String day;
        public long ts;
        public String text;
        public boolean done;
        public long remindAt;
        public boolean scanned;
    }

    public static class Memo {
        public long id;
        public String text;
        public String blocks;
        public long createdAt;
        public long updatedAt;
    }

    public NoteDb(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE notes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "day TEXT NOT NULL, "
                + "ts INTEGER NOT NULL, "
                + "text TEXT NOT NULL, "
                + "done INTEGER NOT NULL DEFAULT 0, "
                + "remind_at INTEGER NOT NULL DEFAULT 0, "
                + "auto_scanned INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE INDEX idx_notes_day ON notes(day, ts)");
        createMemosTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE notes ADD COLUMN remind_at INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE notes ADD COLUMN auto_scanned INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 4) {
            db.execSQL("UPDATE notes SET auto_scanned = 0 "
                    + "WHERE text LIKE '%本周%' OR text LIKE '%这周%' "
                    + "OR text LIKE '%本星期%' OR text LIKE '%这星期%' "
                    + "OR text LIKE '%本礼拜%' OR text LIKE '%这礼拜%'");
        }
        if (oldVersion < 5) {
            createMemosTable(db);
        }
        if (oldVersion >= 5) {
            if (oldVersion < 6) {
                db.execSQL("ALTER TABLE memos ADD COLUMN blocks TEXT NOT NULL DEFAULT ''");
            }
            if (oldVersion < 7) {
                db.execSQL("ALTER TABLE memos ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0");
                List<Long> ids = new ArrayList<>();
                Cursor c = db.rawQuery(
                        "SELECT id FROM memos ORDER BY updated_at DESC, id DESC", null);
                try {
                    while (c.moveToNext()) ids.add(c.getLong(0));
                } finally {
                    c.close();
                }
                for (int i = 0; i < ids.size(); i++) {
                    ContentValues v = new ContentValues();
                    v.put("sort_order", i);
                    db.update("memos", v, "id = ?",
                            new String[]{String.valueOf(ids.get(i))});
                }
            }
        }
    }

    private static void createMemosTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS memos ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "text TEXT NOT NULL, "
                + "blocks TEXT NOT NULL DEFAULT '', "
                + "created_at INTEGER NOT NULL, "
                + "updated_at INTEGER NOT NULL, "
                + "sort_order INTEGER NOT NULL DEFAULT 0)");
    }

    private static Note read(Cursor c) {
        Note n = new Note();
        n.id = c.getLong(0);
        n.day = c.getString(1);
        n.ts = c.getLong(2);
        n.text = c.getString(3);
        n.done = c.getInt(4) != 0;
        n.remindAt = c.getLong(5);
        n.scanned = c.getInt(6) != 0;
        return n;
    }

    public long add(String day, String text, long remindAt) {
        ContentValues v = new ContentValues();
        v.put("day", day);
        v.put("ts", System.currentTimeMillis());
        v.put("text", text);
        v.put("done", 0);
        v.put("remind_at", remindAt);
        v.put("auto_scanned", 1);
        return getWritableDatabase().insert("notes", null, v);
    }

    public List<Note> byDay(String day) {
        List<Note> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("notes",
                new String[]{"id", "day", "ts", "text", "done", "remind_at", "auto_scanned"},
                "day = ?", new String[]{day}, null, null, "ts ASC, id ASC");
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public List<Note> byRange(String startDay, String endDay) {
        List<Note> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("notes",
                new String[]{"id", "day", "ts", "text", "done", "remind_at", "auto_scanned"},
                "day >= ? AND day <= ?", new String[]{startDay, endDay}, null, null,
                "day ASC, ts ASC, id ASC");
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public List<Note> undoneBefore(String day, int limit) {
        List<Note> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("notes",
                new String[]{"id", "day", "ts", "text", "done", "remind_at", "auto_scanned"},
                "done = 0 AND day < ?", new String[]{day}, null, null,
                "day DESC, ts DESC", String.valueOf(limit));
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public void setDone(long id, boolean done) {
        ContentValues v = new ContentValues();
        v.put("done", done ? 1 : 0);
        getWritableDatabase().update("notes", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void updateText(long id, String text) {
        ContentValues v = new ContentValues();
        v.put("text", text);
        v.put("auto_scanned", 1);
        getWritableDatabase().update("notes", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void updateRemind(long id, long remindAt) {
        ContentValues v = new ContentValues();
        v.put("remind_at", remindAt);
        getWritableDatabase().update("notes", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void markScanned(long id, long remindAt) {
        ContentValues v = new ContentValues();
        v.put("remind_at", remindAt);
        v.put("auto_scanned", 1);
        getWritableDatabase().update("notes", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public List<Note> unscannedNotes() {
        List<Note> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("notes",
                new String[]{"id", "day", "ts", "text", "done", "remind_at", "auto_scanned"},
                "auto_scanned = 0", null, null, null, "ts ASC");
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public List<Note> futureReminders(long after) {
        List<Note> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("notes",
                new String[]{"id", "day", "ts", "text", "done", "remind_at", "auto_scanned"},
                "remind_at > ? AND done = 0", new String[]{String.valueOf(after)}, null, null,
                "remind_at ASC");
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    private static Memo readMemo(Cursor c) {
        Memo m = new Memo();
        m.id = c.getLong(0);
        m.text = c.getString(1);
        m.blocks = c.getString(2);
        m.createdAt = c.getLong(3);
        m.updatedAt = c.getLong(4);
        return m;
    }

    public List<Memo> listMemos() {
        List<Memo> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("memos",
                new String[]{"id", "text", "blocks", "created_at", "updated_at"},
                null, null, null, null, "sort_order ASC, updated_at DESC, id DESC");
        try {
            while (c.moveToNext()) out.add(readMemo(c));
        } finally {
            c.close();
        }
        return out;
    }

    public Memo getMemo(long id) {
        Cursor c = getReadableDatabase().query("memos",
                new String[]{"id", "text", "blocks", "created_at", "updated_at"},
                "id = ?", new String[]{String.valueOf(id)}, null, null, null, "1");
        try {
            return c.moveToFirst() ? readMemo(c) : null;
        } finally {
            c.close();
        }
    }

    public long insertMemo(String text) {
        long now = System.currentTimeMillis();
        return insertMemoWithTime(text, "", now, now);
    }

    public long insertMemoWithTime(String text, long createdAt, long updatedAt) {
        return insertMemoWithTime(text, "", createdAt, updatedAt);
    }

    public long insertMemoWithTime(String text, String blocks, long createdAt, long updatedAt) {
        SQLiteDatabase db = getWritableDatabase();
        long minOrder = Long.MAX_VALUE;
        Cursor c = db.rawQuery("SELECT MIN(sort_order) FROM memos", null);
        try {
            if (c.moveToFirst() && !c.isNull(0)) minOrder = c.getLong(0);
        } finally {
            c.close();
        }
        ContentValues v = new ContentValues();
        v.put("text", text);
        v.put("blocks", blocks == null ? "" : blocks);
        v.put("created_at", createdAt);
        v.put("updated_at", updatedAt);
        v.put("sort_order", minOrder == Long.MAX_VALUE ? 0L : minOrder - 1L);
        return db.insert("memos", null, v);
    }

    public void reorderMemos(List<Long> orderedIds) {
        if (orderedIds == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < orderedIds.size(); i++) {
                ContentValues v = new ContentValues();
                v.put("sort_order", i);
                db.update("memos", v, "id = ?",
                        new String[]{String.valueOf(orderedIds.get(i))});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void updateMemo(long id, String text) {
        ContentValues v = new ContentValues();
        v.put("text", text);
        v.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().update("memos", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void updateMemo(long id, String text, String blocks) {
        ContentValues v = new ContentValues();
        v.put("text", text);
        v.put("blocks", blocks == null ? "" : blocks);
        v.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().update("memos", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteMemo(long id) {
        getWritableDatabase().delete("memos", "id = ?", new String[]{String.valueOf(id)});
    }

    public void delete(long id) {
        getWritableDatabase().delete("notes", "id = ?", new String[]{String.valueOf(id)});
    }

    public boolean hasNotes(String day) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM notes WHERE day = ? LIMIT 1", new String[]{day});
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }
}
