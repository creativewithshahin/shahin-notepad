package com.shahin.notepad;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public final class Store extends SQLiteOpenHelper {
    public static final String[] DEFAULT_CATEGORIES = {
            "Personal", "Work", "Finance", "Health", "Passwords", "Travel", "Education"
    };
    public static final String[] CATEGORY_ICONS = {"👤", "💼", "💳", "🩺", "🔑", "✈️", "🎓"};
    public static final String[] CATEGORY_SUBS = {
            "Diaries, reflections…", "Projects, meetings…", "Bank accounts, taxes",
            "Prescriptions, records", "All your secure credentials",
            "Itineraries, tickets", "Courses, certificates"
    };

    public static final class Note {
        public long id;
        public String title = "", body = "", category = "Personal", tags = "";
        public String color = "purple", imagePath = "", audioPath = "", link = "";
        public boolean pinned, favourite, locked, archived, trashed;
        public long created, edited, reminder;
        public Note copy() {
            Note n = new Note();
            n.title = title; n.body = body; n.category = category; n.tags = tags;
            n.color = color; n.imagePath = imagePath; n.audioPath = audioPath; n.link = link;
            n.pinned = pinned; n.favourite = favourite; n.locked = locked;
            n.reminder = reminder;
            return n;
        }
        public int wordCount() {
            String t = (title + " " + body).trim();
            if (t.isEmpty()) return 0;
            return t.split("\\s+").length;
        }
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
        v.put("title", n.title); v.put("body", n.body); v.put("category", n.category);
        v.put("tags", n.tags); v.put("color", n.color); v.put("image", n.imagePath);
        v.put("audio", n.audioPath); v.put("link", n.link);
        v.put("pinned", n.pinned ? 1 : 0); v.put("fav", n.favourite ? 1 : 0);
        v.put("locked", n.locked ? 1 : 0); v.put("archived", n.archived ? 1 : 0);
        v.put("trashed", n.trashed ? 1 : 0);
        v.put("created", n.created); v.put("edited", n.edited); v.put("reminder", n.reminder);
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
        n.category = nz(c.getString(3)); n.tags = nz(c.getString(4));
        n.color = nz(c.getString(5)); n.imagePath = nz(c.getString(6));
        n.audioPath = nz(c.getString(7)); n.link = nz(c.getString(8));
        n.pinned = c.getInt(9) == 1; n.favourite = c.getInt(10) == 1;
        n.locked = c.getInt(11) == 1; n.archived = c.getInt(12) == 1;
        n.trashed = c.getInt(13) == 1;
        n.created = c.getLong(14); n.edited = c.getLong(15); n.reminder = c.getLong(16);
        return n;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    /** state: 0 active, 1 archived, 2 trashed */
    public List<Note> notes(int state, String sort) {
        String where = state == 1 ? "archived=1 AND trashed=0"
                : state == 2 ? "trashed=1" : "archived=0 AND trashed=0";
        String order;
        switch (sort == null ? "" : sort) {
            case "created": order = "pinned DESC, created DESC"; break;
            case "title": order = "pinned DESC, title COLLATE NOCASE ASC"; break;
            case "oldest": order = "pinned DESC, edited ASC"; break;
            default: order = "pinned DESC, edited DESC";
        }
        List<Note> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("notes", null, where, null, null, null, order)) {
            while (c.moveToNext()) out.add(read(c));
        }
        return out;
    }

    public Note byId(long id) {
        try (Cursor c = getReadableDatabase().query("notes", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? read(c) : null;
        }
    }

    public List<String> categories() {
        List<String> out = new ArrayList<>();
        for (String d : DEFAULT_CATEGORIES) out.add(d);
        try (Cursor c = getReadableDatabase().query("categories", null, null, null, null, null, "name")) {
            while (c.moveToNext()) {
                String name = c.getString(0);
                if (!out.contains(name)) out.add(name);
            }
        }
        return out;
    }

    public void addCategory(String name) {
        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        getWritableDatabase().insertWithOnConflict("categories", null, v,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    public int countInCategory(String category) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM notes WHERE category=? AND trashed=0",
                new String[]{category})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }
}
