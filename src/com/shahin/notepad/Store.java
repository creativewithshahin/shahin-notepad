package com.shahin.notepad;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** Simple local note storage. Schema kept identical to v1 so existing notes survive the update. */
public final class Store extends SQLiteOpenHelper {

    public static final class Note {
        public long id;
        public String title = "", body = "", imagePath = "";
        public boolean pinned, favourite, trashed;
        public long created, edited;
        public boolean hasChecklist() { return body.contains("- [ ]") || body.contains("- [x]"); }
    }

    private static Store instance;
    public static synchronized Store get(Context c) {
        if (instance == null) instance = new Store(c.getApplicationContext());
        return instance;
    }

    private Store(Context c) { super(c, "shahin_notes.db", null, 1); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT,body TEXT,category TEXT,tags TEXT,color TEXT,"
                + "image TEXT,audio TEXT,link TEXT,"
                + "pinned INTEGER,fav INTEGER,locked INTEGER,archived INTEGER,trashed INTEGER,"
                + "created INTEGER,edited INTEGER,reminder INTEGER)");
        db.execSQL("CREATE TABLE categories(name TEXT PRIMARY KEY)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {}

    private ContentValues values(Note n) {
        ContentValues v = new ContentValues();
        v.put("title", n.title); v.put("body", n.body); v.put("image", n.imagePath);
        v.put("pinned", n.pinned ? 1 : 0); v.put("fav", n.favourite ? 1 : 0);
        v.put("trashed", n.trashed ? 1 : 0);
        v.put("created", n.created); v.put("edited", n.edited);
        return v;
    }

    public long insert(Note n) {
        long now = System.currentTimeMillis();
        if (n.created == 0) n.created = now;
        n.edited = now;
        n.id = getWritableDatabase().insert("notes", null, values(n));
        return n.id;
    }

    public void update(Note n) {
        n.edited = System.currentTimeMillis();
        getWritableDatabase().update("notes", values(n), "id=?",
                new String[]{String.valueOf(n.id)});
    }

    public void deleteForever(long id) {
        getWritableDatabase().delete("notes", "id=?", new String[]{String.valueOf(id)});
    }

    private Note read(Cursor c) {
        Note n = new Note();
        n.id = c.getLong(0);
        n.title = nz(c.getString(1)); n.body = nz(c.getString(2));
        n.imagePath = nz(c.getString(6));
        n.pinned = c.getInt(9) == 1; n.favourite = c.getInt(10) == 1;
        n.trashed = c.getInt(13) == 1;
        n.created = c.getLong(14); n.edited = c.getLong(15);
        return n;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    public List<Note> notes(boolean trashed) {
        List<Note> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("notes", null,
                trashed ? "trashed=1" : "trashed=0", null, null, null,
                "pinned DESC, edited DESC")) {
            while (c.moveToNext()) out.add(read(c));
        }
        return out;
    }

    public int countAll() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM notes", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }
}
