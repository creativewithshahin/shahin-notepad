package com.shahin.notepad;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Shahin Notes v1 — AI Purple Liquid Glass design (Design 3) with the
 * full notepad toolset of Design 4 plus researched extras:
 * templates, daily journal, archive/trash, reminders, backup export,
 * voice notes, photo attach, PIN lock and Gemini AI tools.
 */
public final class MainActivity extends Activity {
    private static final int REQ_IMAGE = 41, REQ_CAMERA = 42, REQ_EXPORT = 43;
    private static final int REQ_RECORD = 51, REQ_NOTIF = 52;

    private Store store;
    private String screen = "home";
    private String filterCat = "All";
    private String query = "";
    private boolean unlockedSession = false;
    private Store.Note editing;
    private EditText edTitle, edBody, edTags, edLink;
    private TextView edMeta;
    private LinearLayout checklistBox;
    private MediaRecorder recorder;
    private File recordingFile;
    private MediaPlayer player;
    private boolean recording = false;
    private Store.Note pendingVoiceNote;

    // ------------------------------------------------------------- helpers
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private int accent() {
        switch (Prefs.get(this).getString(Prefs.ACCENT, "purple")) {
            case "blue": return Color.parseColor("#38BDF8");
            case "mint": return Color.parseColor("#34D399");
            case "orange": return Color.parseColor("#FB923C");
            case "pink": return Color.parseColor("#F472B6");
            default: return Color.parseColor("#A855F7");
        }
    }

    private int accentDeep() {
        switch (Prefs.get(this).getString(Prefs.ACCENT, "purple")) {
            case "blue": return Color.parseColor("#0B2A4A");
            case "mint": return Color.parseColor("#06392B");
            case "orange": return Color.parseColor("#4A2408");
            case "pink": return Color.parseColor("#4A1030");
            default: return Color.parseColor("#2A1160");
        }
    }

    private GradientDrawable glass(int fillAlpha, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radiusDp));
        g.setColor(Color.argb(fillAlpha, 255, 255, 255));
        g.setStroke(dp(1), Color.argb(70, 255, 255, 255));
        return g;
    }

    private GradientDrawable solid(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radiusDp));
        g.setColor(color);
        return g;
    }

    private LinearLayout rootLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#3B1D8F"), accentDeep(),
                        Color.parseColor("#160B33"), Color.parseColor("#0D0620")});
        root.setBackground(bg);
        root.setPadding(dp(18), dp(16), dp(18), dp(14));
        return root;
    }

    private ScrollView scroll(View child) {
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.addView(child, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return s;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dp(2), 1.05f);
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top); p.bottomMargin = dp(bottom);
        return p;
    }

    private Button bigButton(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(17);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setMinHeight(dp(58));
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        b.setBackground(primary ? solid(accent(), 20) : glass(38, 20));
        return b;
    }

    private Button chip(String label, boolean selected) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setMinHeight(dp(48));
        b.setPadding(dp(18), dp(8), dp(18), dp(8));
        b.setBackground(selected ? solid(accent(), 24) : glass(30, 24));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.rightMargin = dp(8);
        b.setLayoutParams(p);
        return b;
    }

    private EditText input(String hint, String value, boolean multi) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setHintTextColor(Color.argb(150, 255, 255, 255));
        e.setTextColor(Color.WHITE);
        e.setTextSize(17);
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        e.setBackground(glass(30, 18));
        if (multi) {
            e.setGravity(Gravity.TOP | Gravity.START);
            e.setMinLines(8);
        } else {
            e.setSingleLine(true);
        }
        return e;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private String fmtDate(long t) {
        if (t == 0) return "";
        long diff = System.currentTimeMillis() - t;
        if (diff < 60_000) return "just now";
        if (diff < 3_600_000) return (diff / 60_000) + "m ago";
        if (diff < 86_400_000) return (diff / 3_600_000) + "h ago";
        return new SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(new Date(t));
    }

    // ------------------------------------------------------------- lifecycle
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        store = Store.get(this);
        seedIfNeeded();
        long openId = getIntent() == null ? 0 : getIntent().getLongExtra("open_note", 0);
        if (Prefs.pinEnabled(this) && !unlockedSession) {
            showLock(openId);
        } else if (!Prefs.get(this).getBoolean(Prefs.ONBOARDED, false)) {
            showOnboarding();
        } else if (openId > 0 && store.byId(openId) != null) {
            openEditor(store.byId(openId));
        } else {
            showHome();
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if ("editor".equals(screen) && editing != null && edTitle != null) saveEditor(false);
    }

    @Override public void onBackPressed() {
        if ("editor".equals(screen)) { saveEditor(false); showHome(); }
        else if (!"home".equals(screen)) showHome();
        else super.onBackPressed();
    }

    private void seedIfNeeded() {
        if (Prefs.seeded(this)) return;
        Prefs.setSeeded(this);
        long now = System.currentTimeMillis();
        Object[][] seeds = {
                {"Project Alpha Ideas", "Review the plan and update everything before the meeting.\n\nAction Items\n☐ Email the team about the update\n☑ Draft the first version\n☐ Schedule follow-up", "Work", "important,project", true, false},
                {"Grocery List", "☐ Milk\n☐ Eggs\n☐ Sourdough bread\n☐ Rice\n☐ Tea", "Personal", "shopping", false, false},
                {"Meeting Notes", "Discuss the new design feedback.\n\n☐ Send summary to everyone\n☐ Book next meeting", "Work", "meeting", true, false},
                {"Travel Journal ✈️", "Places I want to visit and memories from trips will live here.", "Travel", "travel", false, true},
                {"Class Summary 📚", "Use the AI button in the editor to summarise any class note in one tap.", "Education", "study,ai", false, false},
                {"আমার প্রথম নোট", "এটা তোমার personal notepad। বাংলায় লিখতে পারো, voice দিয়েও note বানাতে পারো। AI দিয়ে summary, rewrite আর Bangla↔English translation-ও হবে।", "Personal", "bangla,welcome", false, true},
        };
        for (int i = 0; i < seeds.length; i++) {
            Store.Note n = new Store.Note();
            n.title = (String) seeds[i][0];
            n.body = (String) seeds[i][1];
            n.category = (String) seeds[i][2];
            n.tags = (String) seeds[i][3];
            n.pinned = (Boolean) seeds[i][4];
            n.favourite = (Boolean) seeds[i][5];
            n.created = now - (seeds.length - i) * 3_600_000L;
            store.insert(n);
        }
    }

    // ------------------------------------------------------------- lock
    private void showLock(long openId) {
        screen = "lock";
        LinearLayout root = rootLayout();
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(text("🔐", 54, Color.WHITE, false), lp(-2, -2, 70, 6));
        root.addView(text("Shahin Notes locked", 26, Color.WHITE, true), lp(-2, -2, 0, 4));
        root.addView(text("PIN দিয়ে unlock করো", 16, Color.argb(190, 255, 255, 255), false),
                lp(-2, -2, 0, 22));
        EditText pin = input("PIN", "", false);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setGravity(Gravity.CENTER);
        root.addView(pin, lp(-1, -2, 0, 14));
        Button unlock = bigButton("Unlock", true);
        unlock.setOnClickListener(v -> {
            if (Prefs.checkPin(this, pin.getText().toString().trim())) {
                unlockedSession = true;
                if (openId > 0 && store.byId(openId) != null) openEditor(store.byId(openId));
                else if (!Prefs.get(this).getBoolean(Prefs.ONBOARDED, false)) showOnboarding();
                else showHome();
            } else toast("ভুল PIN। আবার চেষ্টা করো।");
        });
        root.addView(unlock, lp(-1, -2, 0, 0));
        setContentView(scroll(root));
    }

    private void askPin(String title, Runnable onOk) {
        if (!Prefs.pinEnabled(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("PIN set করা নেই")
                    .setMessage("Locked note খুলতে আগে Settings থেকে PIN set করো।")
                    .setPositiveButton("Settings", (d, w) -> showSettings())
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        EditText pin = input("PIN", "", false);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle(title).setView(pin)
                .setPositiveButton("Unlock", (d, w) -> {
                    if (Prefs.checkPin(this, pin.getText().toString().trim())) onOk.run();
                    else toast("ভুল PIN।");
                })
                .setNegativeButton("Cancel", null).show();
    }

    // ------------------------------------------------------------- onboarding
    private void showOnboarding() {
        screen = "onboard";
        LinearLayout root = rootLayout();
        root.addView(text("✨  " + Gemini.model(this), 14, Color.WHITE, true), lp(-2, -2, 6, 18));
        String[][] roles = {
                {"🎓", "Student", "Class notes, summaries, study plans"},
                {"💼", "Worker", "Meetings, tasks, project notes"},
                {"💻", "Freelancer", "Clients, ideas, invoices, plans"},
                {"🔍", "Other", "Personal notes for everything"},
        };
        String current = Prefs.get(this).getString(Prefs.ROLE, "");
        for (int i = 0; i < roles.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 2, roles.length); j++) {
                String[] r = roles[j];
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(16), dp(16), dp(16), dp(16));
                card.setBackground(r[1].equals(current) ? solid(accent(), 26) : glass(42, 26));
                card.addView(text(r[0], 42, Color.WHITE, false));
                card.addView(text(r[1], 20, Color.WHITE, true), lp(-2, -2, 8, 2));
                card.addView(text(r[2], 13, Color.argb(200, 255, 255, 255), false));
                card.setOnClickListener(v -> {
                    Prefs.get(this).edit().putString(Prefs.ROLE, r[1]).apply();
                    showOnboarding();
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(168), 1);
                p.rightMargin = dp(j == i ? 10 : 0);
                p.bottomMargin = dp(12);
                row.addView(card, p);
            }
            root.addView(row);
        }
        root.addView(text("Choose Your\nSmart Role", 38, Color.WHITE, true), lp(-2, -2, 14, 6));
        root.addView(text("Choose your style so AI smartly personalizes notes to match your workflow.",
                16, Color.argb(200, 255, 255, 255), false), lp(-2, -2, 0, 20));
        Button next = bigButton("Start  →", true);
        next.setOnClickListener(v -> {
            Prefs.get(this).edit().putBoolean(Prefs.ONBOARDED, true).apply();
            if (Prefs.get(this).getString(Prefs.ROLE, "").isEmpty())
                Prefs.get(this).edit().putString(Prefs.ROLE, "Other").apply();
            showHome();
        });
        root.addView(next, lp(-1, -2, 0, 8));
        Button skip = bigButton("Skip", false);
        skip.setOnClickListener(v -> {
            Prefs.get(this).edit().putBoolean(Prefs.ONBOARDED, true).apply();
            showHome();
        });
        root.addView(skip, lp(-1, -2, 0, 0));
        setContentView(scroll(root));
    }

    // ------------------------------------------------------------- home
    private LinearLayout topBar(String pill) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView p = text("✨  " + pill, 14, Color.WHITE, true);
        p.setPadding(dp(16), dp(10), dp(16), dp(10));
        p.setBackground(glass(38, 24));
        bar.addView(p);
        View sp = new View(this);
        bar.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        Button settings = chip("⚙️", false);
        settings.setOnClickListener(v -> showSettings());
        bar.addView(settings);
        TextView avatar = text("S", 18, Color.WHITE, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(solid(accent(), 24));
        bar.addView(avatar, new LinearLayout.LayoutParams(dp(48), dp(48)));
        return bar;
    }

    private void showHome() {
        screen = "home";
        editing = null;
        LinearLayout root = rootLayout();
        root.addView(topBar(Gemini.model(this)), lp(-1, -2, 0, 16));
        String role = Prefs.get(this).getString(Prefs.ROLE, "Other");
        root.addView(text("Hey, smarter\nnotes start with AI", 34, Color.WHITE, true), lp(-2, -2, 0, 4));
        root.addView(text(role + " workspace  •  " + store.notes(0, null).size() + " notes",
                15, Color.argb(190, 255, 255, 255), false), lp(-2, -2, 0, 16));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText search = input("🔍  Search notes, tags…", query, false);
        searchRow.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        Button go = chip("Search", true);
        go.setOnClickListener(v -> { query = search.getText().toString().trim(); showHome(); });
        searchRow.addView(go);
        root.addView(searchRow, lp(-1, -2, 0, 12));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        List<String> cats = new ArrayList<>();
        cats.add("All"); cats.add("⭐ Favourites"); cats.addAll(store.categories());
        for (String c : cats) {
            Button ch = chip(c, c.equals(filterCat));
            ch.setOnClickListener(v -> { filterCat = c; showHome(); });
            chips.addView(ch);
        }
        hs.addView(chips);
        root.addView(hs, lp(-1, -2, 0, 18));

        root.addView(sectionTitle("AI Note Agent", "Templates →", v -> showTemplates()));
        LinearLayout agentRow = new LinearLayout(this);
        agentRow.setOrientation(LinearLayout.HORIZONTAL);
        agentRow.addView(agentCard("✈️", "Travel Journal", "Trip plans &\nmemories",
                () -> newFromTemplate("Travel Journal", "Travel",
                        "📍 Place:\n📅 Date:\n\nPlan:\n☐ \n\nMemories:\n")), agentLp(true));
        agentRow.addView(agentCard("📚", "Class Summary", "AI summary\nready notes",
                () -> newFromTemplate("Class Summary", "Education",
                        "Topic:\n\nKey points:\n- \n\nQuestions:\n- \n\n(AI button দিয়ে summary করো)")), agentLp(false));
        root.addView(agentRow, lp(-1, -2, 0, 6));
        LinearLayout agentRow2 = new LinearLayout(this);
        agentRow2.setOrientation(LinearLayout.HORIZONTAL);
        agentRow2.addView(agentCard("🤝", "Meeting Notes", "Agenda, decisions\naction items",
                () -> newFromTemplate("Meeting Notes", "Work",
                        "Agenda:\n- \n\nDecisions:\n- \n\nAction Items\n☐ \n☐ ")), agentLp(true));
        agentRow2.addView(agentCard("🌙", "Daily Journal", "Today's thoughts\n& gratitude",
                () -> newFromTemplate("Journal — " + new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(new Date()),
                        "Personal", "আজ কেমন গেল:\n\nশিখলাম:\n\nকালকের plan:\n☐ ")), agentLp(false));
        root.addView(agentRow2, lp(-1, -2, 0, 18));

        root.addView(sectionTitle("Knowledge Hub", "Categories →", v -> showCategories()));
        List<Store.Note> notes = filteredNotes();
        if (notes.isEmpty()) {
            root.addView(text("কোনো note পাওয়া যায়নি। নিচের ✏️ button দিয়ে নতুন note বানাও।",
                    16, Color.argb(200, 255, 255, 255), false), lp(-2, -2, 10, 10));
        }
        for (Store.Note n : notes) root.addView(noteCard(n));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(8), dp(8), dp(8), dp(8));
        nav.setBackground(glass(46, 30));
        nav.addView(navBtn("🎙️\nVoice", v -> startVoiceNote()));
        nav.addView(navBtn("✏️\nNew Note", v -> openEditor(new Store.Note())));
        nav.addView(navBtn("📷\nPhoto", v -> pickPhotoForNewNote()));
        nav.addView(navBtn("🗂️\nCategories", v -> showCategories()));
        root.addView(nav, lp(-1, -2, 16, 0));
        setContentView(scroll(root));
    }

    private LinearLayout.LayoutParams agentLp(boolean first) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(132), 1);
        if (first) p.rightMargin = dp(10);
        return p;
    }

    private LinearLayout agentCard(String icon, String title, String sub, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(glass(52, 26));
        card.addView(text(icon + "  " + title, 17, Color.WHITE, true));
        card.addView(text(sub, 14, Color.argb(205, 255, 255, 255), false), lp(-2, -2, 8, 0));
        card.setOnClickListener(v -> action.run());
        return card;
    }

    private LinearLayout sectionTitle(String title, String action, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text(title, 21, Color.WHITE, true));
        View sp = new View(this);
        row.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        TextView a = text(action, 14, Color.argb(210, 255, 255, 255), false);
        a.setPadding(dp(10), dp(10), dp(4), dp(10));
        a.setOnClickListener(l);
        row.addView(a);
        row.setLayoutParams(lp(-1, -2, 0, 10));
        return row;
    }

    private Button navBtn(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(14);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setMinHeight(dp(64));
        b.setBackground(glass(26, 24));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.leftMargin = dp(4); p.rightMargin = dp(4);
        b.setLayoutParams(p);
        return b;
    }

    private List<Store.Note> filteredNotes() {
        String sort = Prefs.get(this).getString(Prefs.SORT, "edited");
        List<Store.Note> out = new ArrayList<>();
        String q = query.toLowerCase(Locale.ROOT);
        for (Store.Note n : store.notes(0, sort)) {
            if ("⭐ Favourites".equals(filterCat) && !n.favourite) continue;
            if (!"All".equals(filterCat) && !"⭐ Favourites".equals(filterCat)
                    && !filterCat.equals(n.category)) continue;
            if (!q.isEmpty()) {
                String hay = (n.title + " " + n.body + " " + n.tags + " " + n.category)
                        .toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            out.add(n);
        }
        return out;
    }

    private LinearLayout noteCard(Store.Note n) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(glass(n.pinned ? 62 : 40, 26));
        String badges = (n.pinned ? "📌 " : "") + (n.favourite ? "⭐ " : "")
                + (n.locked ? "🔒 " : "") + (n.audioPath.isEmpty() ? "" : "🎙️ ")
                + (n.imagePath.isEmpty() ? "" : "📷 ")
                + (n.reminder > System.currentTimeMillis() ? "⏰ " : "");
        card.addView(text(badges + (n.title.isEmpty() ? "Untitled" : n.title), 20, Color.WHITE, true));
        String preview = n.locked ? "🔒 Locked note — PIN দিয়ে খুলো"
                : n.body.replaceAll("\\s+", " ").trim();
        if (preview.length() > 130) preview = preview.substring(0, 130) + "…";
        if (!preview.isEmpty())
            card.addView(text(preview, 15, Color.argb(205, 255, 255, 255), false), lp(-2, -2, 6, 0));
        card.addView(text(n.category.toUpperCase(Locale.ROOT)
                        + (n.tags.isEmpty() ? "" : "  •  " + n.tags)
                        + "   " + fmtDate(n.edited) + "  •  " + n.wordCount() + " words",
                12, Color.argb(165, 255, 255, 255), true), lp(-2, -2, 10, 0));
        card.setLayoutParams(lp(-1, -2, 0, 12));
        card.setOnClickListener(v -> {
            if (n.locked) askPin("Locked note", () -> openEditor(n));
            else openEditor(n);
        });
        card.setOnLongClickListener(v -> { noteMenu(n); return true; });
        return card;
    }

    private void newFromTemplate(String title, String category, String body) {
        Store.Note n = new Store.Note();
        n.title = title; n.category = category; n.body = body;
        openEditor(n);
    }

    // ------------------------------------------------------------- editor
    private void openEditor(Store.Note n) {
        screen = "editor";
        editing = n;
        LinearLayout root = rootLayout();
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Button back = chip("← Back", false);
        back.setOnClickListener(v -> { saveEditor(false); showHome(); });
        bar.addView(back);
        View sp = new View(this);
        bar.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        Button share = chip("↗ Share", false);
        share.setOnClickListener(v -> { syncEditor(); shareNote(editing); });
        bar.addView(share);
        Button menu = chip("⋮", false);
        menu.setOnClickListener(v -> { syncEditor(); noteMenu(editing); });
        bar.addView(menu);
        root.addView(bar, lp(-1, -2, 0, 12));

        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        Button catBtn = chip("🗂️ " + n.category, true);
        catBtn.setOnClickListener(v -> chooseCategory());
        metaRow.addView(catBtn);
        Button pinBtn = chip(n.pinned ? "📌 Pinned" : "📌 Pin", n.pinned);
        pinBtn.setOnClickListener(v -> { editing.pinned = !editing.pinned; syncEditor(); openEditor(editing); });
        metaRow.addView(pinBtn);
        Button favBtn = chip(n.favourite ? "⭐" : "☆", n.favourite);
        favBtn.setOnClickListener(v -> { editing.favourite = !editing.favourite; syncEditor(); openEditor(editing); });
        metaRow.addView(favBtn);
        Button lockBtn = chip(n.locked ? "🔒 Locked" : "🔓 Lock", n.locked);
        lockBtn.setOnClickListener(v -> { editing.locked = !editing.locked; syncEditor(); openEditor(editing); });
        metaRow.addView(lockBtn);
        HorizontalScrollView mhs = new HorizontalScrollView(this);
        mhs.setHorizontalScrollBarEnabled(false);
        mhs.addView(metaRow);
        root.addView(mhs, lp(-1, -2, 0, 8));

        edMeta = text("", 13, Color.argb(180, 255, 255, 255), false);
        root.addView(edMeta, lp(-2, -2, 0, 10));

        edTitle = input("Title", n.title, false);
        edTitle.setTextSize(26);
        edTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(edTitle, lp(-1, -2, 0, 10));

        if (!n.imagePath.isEmpty()) {
            Bitmap bmp = decodeScaled(n.imagePath, 1000);
            if (bmp != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(bmp);
                iv.setAdjustViewBounds(true);
                iv.setBackground(glass(30, 22));
                iv.setPadding(dp(6), dp(6), dp(6), dp(6));
                root.addView(iv, lp(-1, -2, 0, 10));
            }
        }
        if (!n.audioPath.isEmpty()) {
            Button play = bigButton("▶️  Voice note শোনো", false);
            play.setOnClickListener(v -> playAudio(n.audioPath));
            root.addView(play, lp(-1, -2, 0, 10));
        }

        edBody = input("এখানে লেখো…", n.body, true);
        edBody.setMinHeight(dp(300));
        root.addView(edBody, lp(-1, -2, 0, 10));

        HorizontalScrollView fhs = new HorizontalScrollView(this);
        fhs.setHorizontalScrollBarEnabled(false);
        LinearLayout fmt = new LinearLayout(this);
        fmt.setOrientation(LinearLayout.HORIZONTAL);
        String[][] tools = {
                {"B", "**", "**"}, {"I", "*", "*"}, {"U", "__", "__"},
                {"H", "\n# ", ""}, {"• List", "\n- ", ""}, {"☐ Task", "\n☐ ", ""},
                {"❝ Quote", "\n> ", ""}, {"— Line", "\n---\n", ""},
        };
        for (String[] t : tools) {
            Button b = chip(t[0], false);
            b.setOnClickListener(v -> insertFormat(t[1], t[2]));
            fmt.addView(b);
        }
        fhs.addView(fmt);
        root.addView(fhs, lp(-1, -2, 0, 12));

        checklistBox = new LinearLayout(this);
        checklistBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(checklistBox);
        refreshChecklist();
        edBody.setOnFocusChangeListener((v, has) -> { if (!has) refreshChecklist(); });

        edTags = input("Tags (comma দিয়ে: work, important)", n.tags, false);
        root.addView(edTags, lp(-1, -2, 6, 10));
        edLink = input("🔗 Reference link (optional)", n.link, false);
        root.addView(edLink, lp(-1, -2, 0, 14));

        Button ai = bigButton("✨  AI Tools — Summary • Rewrite • Translate", true);
        ai.setOnClickListener(v -> { syncEditor(); aiMenu(); });
        root.addView(ai, lp(-1, -2, 0, 10));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        Button voice = bigButton(recording ? "⏹️ Stop" : "🎙️ Voice", false);
        voice.setOnClickListener(v -> {
            if (recording) stopVoiceNote();
            else { syncEditor(); pendingVoiceNote = editing; startRecording(); }
        });
        row1.addView(voice, new LinearLayout.LayoutParams(0, -2, 1));
        Button photo = bigButton("📷 Photo", false);
        photo.setOnClickListener(v -> { syncEditor(); pickPhoto(); });
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, -2, 1);
        pp.leftMargin = dp(10);
        row1.addView(photo, pp);
        root.addView(row1, lp(-1, -2, 0, 10));

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        Button remind = bigButton(editing.reminder > System.currentTimeMillis()
                ? "⏰ " + fmtDate(editing.reminder) : "⏰ Reminder", false);
        remind.setOnClickListener(v -> { syncEditor(); pickReminder(); });
        row2.addView(remind, new LinearLayout.LayoutParams(0, -2, 1));
        Button save = bigButton("💾 Save", true);
        save.setOnClickListener(v -> { saveEditor(true); showHome(); });
        LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(0, -2, 1);
        sp2.leftMargin = dp(10);
        row2.addView(save, sp2);
        root.addView(row2, lp(-1, -2, 0, 0));

        updateMeta();
        setContentView(scroll(root));
    }

    private void updateMeta() {
        if (edMeta == null || editing == null) return;
        String s = editing.id == 0 ? "New note" : "Edited " + fmtDate(editing.edited);
        edMeta.setText(s + "  •  " + editing.wordCount() + " words"
                + (editing.reminder > System.currentTimeMillis()
                ? "  •  ⏰ " + new SimpleDateFormat("d MMM h:mm a", Locale.ENGLISH)
                .format(new Date(editing.reminder)) : ""));
    }

    private void syncEditor() {
        if (editing == null || edTitle == null) return;
        editing.title = edTitle.getText().toString().trim();
        editing.body = edBody.getText().toString();
        editing.tags = edTags.getText().toString().trim();
        editing.link = edLink.getText().toString().trim();
    }

    private void saveEditor(boolean announce) {
        if (editing == null) return;
        syncEditor();
        if (editing.title.isEmpty() && editing.body.trim().isEmpty()
                && editing.imagePath.isEmpty() && editing.audioPath.isEmpty()) {
            if (editing.id > 0) { /* keep existing, just update */ }
            else return;
        }
        if (editing.id == 0) store.insert(editing);
        else store.update(editing);
        updateMeta();
        if (announce) toast("💾 Note save হয়েছে");
    }

    private void insertFormat(String before, String after) {
        int start = Math.max(0, edBody.getSelectionStart());
        int end = Math.max(start, edBody.getSelectionEnd());
        String sel = edBody.getText().subSequence(start, end).toString();
        edBody.getText().replace(start, end, before + sel + after);
        edBody.setSelection(start + before.length() + sel.length());
        edBody.requestFocus();
    }

    private void refreshChecklist() {
        if (checklistBox == null || edBody == null) return;
        checklistBox.removeAllViews();
        String[] lines = edBody.getText().toString().split("\n", -1);
        boolean any = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (!line.startsWith("☐") && !line.startsWith("☑")) continue;
            if (!any) {
                checklistBox.addView(text("Action Items", 18, Color.WHITE, true), lp(-2, -2, 4, 6));
                any = true;
            }
            final int idx = i;
            CheckBox cb = new CheckBox(this);
            cb.setText(line.substring(1).trim());
            cb.setTextSize(16);
            cb.setTextColor(Color.WHITE);
            cb.setChecked(line.startsWith("☑"));
            cb.setMinHeight(dp(52));
            cb.setBackground(glass(30, 16));
            cb.setPadding(dp(12), dp(8), dp(12), dp(8));
            cb.setOnCheckedChangeListener((btn, checked) -> {
                String[] ls = edBody.getText().toString().split("\n", -1);
                if (idx < ls.length) {
                    ls[idx] = ls[idx].replaceFirst(checked ? "☐" : "☑", checked ? "☑" : "☐");
                    edBody.setText(String.join("\n", ls));
                }
            });
            checklistBox.addView(cb, lp(-1, -2, 0, 8));
        }
    }

    private void chooseCategory() {
        List<String> cats = store.categories();
        new AlertDialog.Builder(this)
                .setTitle("Category বেছে নাও")
                .setItems(cats.toArray(new String[0]), (d, w) -> {
                    syncEditor();
                    editing.category = cats.get(w);
                    openEditor(editing);
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void noteMenu(Store.Note n) {
        String[] items = {
                n.pinned ? "📌 Unpin" : "📌 Pin",
                n.favourite ? "⭐ Unfavourite" : "⭐ Favourite",
                n.locked ? "🔓 Unlock note" : "🔒 Lock note",
                "📋 Copy text", "↗ Share", "🗂️ Duplicate",
                n.archived ? "📤 Unarchive" : "📦 Archive",
                n.trashed ? "♻️ Restore" : "🗑️ Move to Trash",
        };
        new AlertDialog.Builder(this)
                .setTitle(n.title.isEmpty() ? "Untitled" : n.title)
                .setItems(items, (d, w) -> {
                    switch (w) {
                        case 0: n.pinned = !n.pinned; break;
                        case 1: n.favourite = !n.favourite; break;
                        case 2: n.locked = !n.locked; break;
                        case 3: copyNote(n); return;
                        case 4: shareNote(n); return;
                        case 5:
                            Store.Note copy = n.copy();
                            copy.title = n.title + " (copy)";
                            store.insert(copy);
                            toast("Duplicate তৈরি হয়েছে");
                            refreshCurrent();
                            return;
                        case 6: n.archived = !n.archived; break;
                        case 7: n.trashed = !n.trashed; if (!n.trashed) n.archived = false; break;
                    }
                    if (n.id == 0) store.insert(n); else store.update(n);
                    refreshCurrent();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void refreshCurrent() {
        switch (screen) {
            case "categories": showCategories(); break;
            case "archive": showListScreen(1); break;
            case "trash": showListScreen(2); break;
            case "editor": openEditor(editing); break;
            default: showHome();
        }
    }

    private void copyNote(Store.Note n) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("note",
                n.title + "\n\n" + n.body));
        toast("📋 Copy হয়েছে");
    }

    private void shareNote(Store.Note n) {
        String text = n.title + "\n\n" + n.body
                + (n.link.isEmpty() ? "" : "\n\n" + n.link);
        Intent i = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, n.title)
                .putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, "Share note"));
    }

    private Bitmap decodeScaled(String path, int maxW) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int sample = 1;
            while (o.outWidth / sample > maxW) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, o2);
        } catch (Exception e) { return null; }
    }

    // ------------------------------------------------------------- categories & lists
    private void showCategories() {
        screen = "categories";
        LinearLayout root = rootLayout();
        root.addView(topBar("Categories"), lp(-1, -2, 0, 14));
        root.addView(text("Categories", 34, Color.WHITE, true));
        root.addView(text("Organize your secure life", 15, Color.argb(190, 255, 255, 255), false),
                lp(-2, -2, 2, 16));
        List<String> cats = store.categories();
        for (int i = 0; i < cats.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 2, cats.size()); j++) {
                String cat = cats.get(j);
                int defIdx = -1;
                for (int k = 0; k < Store.DEFAULT_CATEGORIES.length; k++)
                    if (Store.DEFAULT_CATEGORIES[k].equals(cat)) defIdx = k;
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(16), dp(16), dp(16), dp(16));
                card.setBackground(glass(44, 26));
                card.addView(text((defIdx >= 0 ? Store.CATEGORY_ICONS[defIdx] : "🗂️")
                        + "    " + store.countInCategory(cat), 16, Color.WHITE, true));
                card.addView(text(cat, 20, Color.WHITE, true), lp(-2, -2, 14, 2));
                card.addView(text(defIdx >= 0 ? Store.CATEGORY_SUBS[defIdx] : "Custom category",
                        13, Color.argb(195, 255, 255, 255), false));
                card.setOnClickListener(v -> { filterCat = cat; query = ""; showHome(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(142), 1);
                if (j == i) p.rightMargin = dp(10);
                p.bottomMargin = dp(12);
                row.addView(card, p);
            }
            root.addView(row);
        }
        Button create = bigButton("＋  Create New Category", false);
        create.setOnClickListener(v -> {
            EditText name = input("Category name", "", false);
            new AlertDialog.Builder(this).setTitle("New Category").setView(name)
                    .setPositiveButton("Create", (d, w) -> {
                        String s = name.getText().toString().trim();
                        if (!s.isEmpty()) { store.addCategory(s); showCategories(); }
                    })
                    .setNegativeButton("Cancel", null).show();
        });
        root.addView(create, lp(-1, -2, 4, 12));
        root.addView(bottomNav());
        setContentView(scroll(root));
    }

    private LinearLayout bottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(dp(8), dp(8), dp(8), dp(8));
        nav.setBackground(glass(46, 30));
        nav.addView(navBtn("🏠\nHome", v -> showHome()));
        nav.addView(navBtn("📦\nArchive", v -> showListScreen(1)));
        nav.addView(navBtn("🗑️\nTrash", v -> showListScreen(2)));
        nav.addView(navBtn("⚙️\nSettings", v -> showSettings()));
        return nav;
    }

    private void showListScreen(int state) {
        screen = state == 1 ? "archive" : "trash";
        LinearLayout root = rootLayout();
        root.addView(topBar(state == 1 ? "Archive" : "Trash"), lp(-1, -2, 0, 14));
        root.addView(text(state == 1 ? "📦 Archive" : "🗑️ Trash", 32, Color.WHITE, true),
                lp(-2, -2, 0, 14));
        List<Store.Note> notes = store.notes(state, null);
        if (notes.isEmpty())
            root.addView(text("এখানে কিছু নেই।", 16, Color.argb(200, 255, 255, 255), false),
                    lp(-2, -2, 8, 12));
        for (Store.Note n : notes) {
            root.addView(noteCard(n));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Button restore = chip("♻️ Restore", true);
            restore.setOnClickListener(v -> {
                n.trashed = false; n.archived = false; store.update(n); showListScreen(state);
            });
            row.addView(restore);
            if (state == 2) {
                Button del = chip("❌ Delete forever", false);
                del.setOnClickListener(v -> new AlertDialog.Builder(this)
                        .setTitle("Delete forever?")
                        .setMessage("এই note আর ফেরত আসবে না।")
                        .setPositiveButton("Delete", (d, w) -> {
                            store.deleteForever(n.id); showListScreen(state);
                        })
                        .setNegativeButton("Cancel", null).show());
                row.addView(del);
            }
            root.addView(row, lp(-1, -2, 0, 14));
        }
        root.addView(bottomNav());
        setContentView(scroll(root));
    }

    private void showTemplates() {
        screen = "templates";
        LinearLayout root = rootLayout();
        root.addView(topBar("Templates"), lp(-1, -2, 0, 14));
        root.addView(text("Templates", 32, Color.WHITE, true), lp(-2, -2, 0, 14));
        String[][] t = {
                {"✈️ Travel Journal", "Travel", "📍 Place:\n📅 Date:\n\nPlan:\n☐ \n\nMemories:\n"},
                {"📚 Class Summary", "Education", "Topic:\n\nKey points:\n- \n\nQuestions:\n- "},
                {"🤝 Meeting Notes", "Work", "Agenda:\n- \n\nDecisions:\n- \n\nAction Items\n☐ "},
                {"🌙 Daily Journal", "Personal", "আজ কেমন গেল:\n\nশিখলাম:\n\nকালকের plan:\n☐ "},
                {"🛒 Shopping List", "Personal", "☐ \n☐ \n☐ "},
                {"💡 Idea Note", "Personal", "Idea:\n\nকেন ভালো:\n\nপরের step:\n☐ "},
                {"💰 Expense Note", "Finance", "Date:\nItem:\nAmount: ৳\nNote:"},
                {"🎯 Goal Plan", "Personal", "Goal:\n\nDeadline:\n\nSteps:\n☐ \n☐ \n☐ "},
        };
        for (String[] x : t) {
            Button b = bigButton(x[0], false);
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setOnClickListener(v -> newFromTemplate(
                    x[0].substring(x[0].indexOf(' ') + 1), x[1], x[2]));
            root.addView(b, lp(-1, -2, 0, 10));
        }
        root.addView(bottomNav());
        setContentView(scroll(root));
    }

    // ------------------------------------------------------------- settings
    private void showSettings() {
        screen = "settings";
        LinearLayout root = rootLayout();
        root.addView(topBar("Settings"), lp(-1, -2, 0, 14));
        root.addView(text("⚙️ Settings", 32, Color.WHITE, true), lp(-2, -2, 0, 16));

        root.addView(text("Smart Role", 19, Color.WHITE, true), lp(-2, -2, 0, 8));
        LinearLayout roles = new LinearLayout(this);
        roles.setOrientation(LinearLayout.HORIZONTAL);
        String curRole = Prefs.get(this).getString(Prefs.ROLE, "Other");
        for (String r : new String[]{"Student", "Worker", "Freelancer", "Other"}) {
            Button b = chip(r, r.equals(curRole));
            b.setOnClickListener(v -> {
                Prefs.get(this).edit().putString(Prefs.ROLE, r).apply(); showSettings();
            });
            roles.addView(b);
        }
        HorizontalScrollView rhs = new HorizontalScrollView(this);
        rhs.setHorizontalScrollBarEnabled(false);
        rhs.addView(roles);
        root.addView(rhs, lp(-1, -2, 0, 18));

        root.addView(text("✨ Gemini AI", 19, Color.WHITE, true), lp(-2, -2, 0, 6));
        root.addView(text(Gemini.hasKey(this)
                        ? "API key save আছে (encrypted, শুধু এই ফোনে)। নতুন key দিলে replace হবে।"
                        : "AI tools চালাতে তোমার নিজের Gemini API key বসাও। Key encrypted হয়ে শুধু এই ফোনেই থাকবে।",
                14, Color.argb(200, 255, 255, 255), false), lp(-2, -2, 0, 10));
        EditText keyIn = input("Gemini API key", "", false);
        keyIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(keyIn, lp(-1, -2, 0, 10));
        EditText modelIn = input("Model", Gemini.model(this), false);
        root.addView(modelIn, lp(-1, -2, 0, 10));
        Button saveKey = bigButton("💾 Save key & model", true);
        saveKey.setOnClickListener(v -> {
            try {
                String k = keyIn.getText().toString().trim();
                if (!k.isEmpty()) Gemini.saveKey(this, k);
                Gemini.saveModel(this, modelIn.getText().toString());
                toast("Save হয়েছে। Model: " + Gemini.model(this));
                showSettings();
            } catch (Exception e) {
                toast("Save করা গেল না: " + e.getMessage());
            }
        });
        root.addView(saveKey, lp(-1, -2, 0, 10));
        Button testKey = bigButton("🧪 Key test করো", false);
        testKey.setOnClickListener(v -> {
            toast("Test হচ্ছে…");
            new Thread(() -> {
                try {
                    String r = Gemini.testKey(this);
                    runOnUiThread(() -> toast("✓ Gemini key কাজ করছে (Model: "
                            + Gemini.model(this) + ") " + r));
                } catch (Exception e) {
                    runOnUiThread(() -> toast("✗ " + e.getMessage()));
                }
            }).start();
        });
        root.addView(testKey, lp(-1, -2, 0, 18));

        root.addView(text("🔐 PIN Lock", 19, Color.WHITE, true), lp(-2, -2, 0, 6));
        root.addView(text(Prefs.pinEnabled(this)
                        ? "App lock ON আছে। App খুললে PIN লাগবে।"
                        : "App lock OFF। PIN set করলে app আর locked note খুলতে PIN লাগবে।",
                14, Color.argb(200, 255, 255, 255), false), lp(-2, -2, 0, 10));
        EditText pinIn = input("নতুন PIN (কমপক্ষে 4 digit)", "", false);
        pinIn.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        root.addView(pinIn, lp(-1, -2, 0, 10));
        LinearLayout pinRow = new LinearLayout(this);
        pinRow.setOrientation(LinearLayout.HORIZONTAL);
        Button setPin = bigButton("PIN set করো", true);
        setPin.setOnClickListener(v -> {
            String p = pinIn.getText().toString().trim();
            if (p.length() < 4) { toast("PIN কমপক্ষে 4 digit হতে হবে"); return; }
            Prefs.setPin(this, p);
            unlockedSession = true;
            toast("🔐 PIN set হয়েছে");
            showSettings();
        });
        pinRow.addView(setPin, new LinearLayout.LayoutParams(0, -2, 1));
        if (Prefs.pinEnabled(this)) {
            Button offPin = bigButton("Lock OFF", false);
            offPin.setOnClickListener(v -> askPin("PIN দিয়ে lock বন্ধ করো", () -> {
                Prefs.clearPin(this); toast("Lock বন্ধ হয়েছে"); showSettings();
            }));
            LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(0, -2, 1);
            op.leftMargin = dp(10);
            pinRow.addView(offPin, op);
        }
        root.addView(pinRow, lp(-1, -2, 0, 18));

        root.addView(text("🎨 Accent colour", 19, Color.WHITE, true), lp(-2, -2, 0, 8));
        LinearLayout accents = new LinearLayout(this);
        accents.setOrientation(LinearLayout.HORIZONTAL);
        String curAccent = Prefs.get(this).getString(Prefs.ACCENT, "purple");
        String[][] acc = {{"purple", "🟣 Purple"}, {"blue", "🔵 Blue"}, {"mint", "🟢 Mint"},
                {"orange", "🟠 Orange"}, {"pink", "🩷 Pink"}};
        for (String[] a : acc) {
            Button b = chip(a[1], a[0].equals(curAccent));
            b.setOnClickListener(v -> {
                Prefs.get(this).edit().putString(Prefs.ACCENT, a[0]).apply(); showSettings();
            });
            accents.addView(b);
        }
        HorizontalScrollView ahs = new HorizontalScrollView(this);
        ahs.setHorizontalScrollBarEnabled(false);
        ahs.addView(accents);
        root.addView(ahs, lp(-1, -2, 0, 18));

        root.addView(text("↕️ Sort notes", 19, Color.WHITE, true), lp(-2, -2, 0, 8));
        LinearLayout sorts = new LinearLayout(this);
        sorts.setOrientation(LinearLayout.HORIZONTAL);
        String curSort = Prefs.get(this).getString(Prefs.SORT, "edited");
        String[][] so = {{"edited", "Recently edited"}, {"created", "Newest"},
                {"oldest", "Oldest"}, {"title", "Title A–Z"}};
        for (String[] s : so) {
            Button b = chip(s[1], s[0].equals(curSort));
            b.setOnClickListener(v -> {
                Prefs.get(this).edit().putString(Prefs.SORT, s[0]).apply(); showSettings();
            });
            sorts.addView(b);
        }
        HorizontalScrollView shs = new HorizontalScrollView(this);
        shs.setHorizontalScrollBarEnabled(false);
        shs.addView(sorts);
        root.addView(shs, lp(-1, -2, 0, 18));

        Button backup = bigButton("💾 Backup — সব note export করো", false);
        backup.setOnClickListener(v -> exportBackup());
        root.addView(backup, lp(-1, -2, 0, 10));
        Button archive = bigButton("📦 Archive", false);
        archive.setOnClickListener(v -> showListScreen(1));
        root.addView(archive, lp(-1, -2, 0, 10));
        Button trash = bigButton("🗑️ Trash", false);
        trash.setOnClickListener(v -> showListScreen(2));
        root.addView(trash, lp(-1, -2, 0, 16));
        root.addView(text("Shahin Notes v1.0 — personal AI notepad\nDesign: AI Purple Liquid Glass",
                13, Color.argb(160, 255, 255, 255), false), lp(-2, -2, 0, 12));
        root.addView(bottomNav());
        setContentView(scroll(root));
    }

    // ------------------------------------------------------------- AI tools
    private void aiMenu() {
        String[] items = {
                "📝 Summary বানাও", "✨ লেখা সুন্দর করে সাজাও (rewrite)",
                "🇬🇧 Bangla → English translate", "🇧🇩 English → Bangla translate",
                "🏷️ Title + tags সাজেস্ট করো", "✅ Action items বের করো",
                "🎙️ Voice note থেকে লেখা বানাও",
        };
        new AlertDialog.Builder(this)
                .setTitle("✨ AI Tools")
                .setItems(items, (d, w) -> {
                    if (!Gemini.hasKey(this)) {
                        new AlertDialog.Builder(this)
                                .setTitle("Gemini key লাগবে")
                                .setMessage("AI tools চালাতে Settings-এ তোমার Gemini API key বসাও।")
                                .setPositiveButton("Settings", (dd, ww) -> showSettings())
                                .setNegativeButton("Cancel", null).show();
                        return;
                    }
                    String body = editing.body.trim();
                    switch (w) {
                        case 0: runAi("Summarise this note clearly in the same language as the note. "
                                + "Use short bullet points for key points. Output only the summary.\n\n" + body,
                                "summary"); break;
                        case 1: runAi("Rewrite this note neatly: fix spelling and grammar, add proper "
                                + "punctuation and paragraphs, keep the same language and meaning, "
                                + "do not shorten. Output only the rewritten note.\n\n" + body, "replace"); break;
                        case 2: runAi("Translate this note into natural English. Keep formatting and "
                                + "checklist lines. Output only the translation.\n\n" + body, "append"); break;
                        case 3: runAi("Translate this note into natural Bangla. Keep formatting and "
                                + "checklist lines. Output only the translation.\n\n" + body, "append"); break;
                        case 4: runAi("For this note, output exactly two lines:\nTITLE: <short title>\n"
                                + "TAGS: <3-5 comma separated tags>\n\n" + body, "titleTags"); break;
                        case 5: runAi("Extract action items / to-dos from this note as checklist lines "
                                + "starting with ☐ . Output only the checklist lines.\n\n" + body, "append"); break;
                        case 6: transcribeVoice(); break;
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void runAi(String prompt, String mode) {
        toast("✨ AI কাজ করছে…");
        new Thread(() -> {
            try {
                String out = Gemini.generateText(this, prompt);
                runOnUiThread(() -> applyAi(out, mode));
            } catch (Exception e) {
                runOnUiThread(() -> toast("✗ " + e.getMessage()));
            }
        }).start();
    }

    private void applyAi(String out, String mode) {
        syncEditor();
        switch (mode) {
            case "replace":
                editing.body = out;
                break;
            case "titleTags":
                for (String line : out.split("\n")) {
                    if (line.startsWith("TITLE:")) editing.title = line.substring(6).trim();
                    if (line.startsWith("TAGS:")) editing.tags = line.substring(5).trim();
                }
                break;
            case "summary":
                editing.body = editing.body + "\n\n—— ✨ AI Summary ——\n" + out;
                break;
            default:
                editing.body = editing.body + "\n\n" + out;
        }
        if (editing.id == 0) store.insert(editing); else store.update(editing);
        toast("✨ AI হয়ে গেছে");
        openEditor(editing);
    }

    private void transcribeVoice() {
        if (editing.audioPath.isEmpty()) {
            toast("এই note-এ voice note নেই। আগে 🎙️ Voice দিয়ে record করো।");
            return;
        }
        toast("🎙️ Voice থেকে লেখা হচ্ছে…");
        File f = new File(editing.audioPath);
        new Thread(() -> {
            try {
                String out = Gemini.generateAudio(this, f,
                        "Transcribe this speech neatly in the language spoken (Bangla or English), "
                                + "with proper punctuation. Output only the text.", "audio/mp4");
                runOnUiThread(() -> applyAi(out, "append"));
            } catch (Exception e) {
                runOnUiThread(() -> toast("✗ " + e.getMessage()));
            }
        }).start();
    }

    // ------------------------------------------------------------- voice
    private void startVoiceNote() {
        Store.Note n = new Store.Note();
        n.title = "Voice Note 🎙️";
        n.category = "Personal";
        pendingVoiceNote = n;
        startRecording();
    }

    private void startRecording() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD);
            return;
        }
        try {
            File dir = new File(getFilesDir(), "voice");
            dir.mkdirs();
            recordingFile = new File(dir, "voice_" + System.currentTimeMillis() + ".m4a");
            recorder = new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioEncodingBitRate(96000);
            recorder.setAudioSamplingRate(44100);
            recorder.setOutputFile(recordingFile.getAbsolutePath());
            recorder.prepare();
            recorder.start();
            recording = true;
            toast("🎙️ Recording হচ্ছে… থামাতে আবার Voice/Stop চাপো");
            if (pendingVoiceNote != null && pendingVoiceNote.id == 0
                    && !"editor".equals(screen)) {
                openEditor(pendingVoiceNote);
            } else if ("editor".equals(screen)) {
                openEditor(editing);
            }
        } catch (Exception e) {
            recording = false;
            toast("Record শুরু করা গেল না: " + e.getMessage());
        }
    }

    private void stopVoiceNote() {
        try {
            if (recorder != null) { recorder.stop(); recorder.release(); }
        } catch (Exception ignored) {}
        recorder = null;
        recording = false;
        Store.Note target = pendingVoiceNote != null ? pendingVoiceNote : editing;
        if (target != null && recordingFile != null && recordingFile.exists()) {
            target.audioPath = recordingFile.getAbsolutePath();
            if (target.body == null || target.body.trim().isEmpty())
                target.body = "🎙️ Voice note — শুনতে উপরের play button চাপো। "
                        + "AI Tools থেকে লেখায় বদলাতে পারো।";
            editing = target;
            if (editing.id == 0) store.insert(editing); else store.update(editing);
            toast("🎙️ Voice note save হয়েছে");
            openEditor(editing);
        }
        pendingVoiceNote = null;
    }

    private void playAudio(String path) {
        try {
            if (player != null) { player.release(); player = null; }
            player = new MediaPlayer();
            player.setDataSource(path);
            player.prepare();
            player.start();
            toast("▶️ বাজছে…");
        } catch (Exception e) {
            toast("Voice note বাজানো গেল না");
        }
    }

    // ------------------------------------------------------------- photo
    private void pickPhotoForNewNote() {
        Store.Note n = new Store.Note();
        n.title = "Photo Note 📷";
        editing = n;
        pickPhoto();
    }

    private void pickPhoto() {
        String[] items = {"🖼️ Gallery থেকে নাও", "📸 Camera দিয়ে তোলো"};
        new AlertDialog.Builder(this).setTitle("Photo যোগ করো")
                .setItems(items, (d, w) -> {
                    if (w == 0) {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                .setType("image/*")
                                .addCategory(Intent.CATEGORY_OPENABLE);
                        startActivityForResult(i, REQ_IMAGE);
                    } else {
                        startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE), REQ_CAMERA);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private File copyToAppStorage(InputStream in, String prefix, String ext) throws Exception {
        File dir = new File(getFilesDir(), "images");
        dir.mkdirs();
        File out = new File(dir, prefix + System.currentTimeMillis() + ext);
        try (OutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) os.write(buf, 0, r);
        }
        return out;
    }

    // ------------------------------------------------------------- reminder & backup
    private void pickReminder() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.HOUR_OF_DAY, 1);
        new DatePickerDialog(this, (view, y, m, day) -> {
            new TimePickerDialog(this, (v2, h, min) -> {
                Calendar when = Calendar.getInstance();
                when.set(y, m, day, h, min, 0);
                if (when.getTimeInMillis() <= System.currentTimeMillis()) {
                    toast("সময়টা পার হয়ে গেছে, ভবিষ্যতের সময় দাও");
                    return;
                }
                syncEditor();
                editing.reminder = when.getTimeInMillis();
                if (editing.id == 0) store.insert(editing); else store.update(editing);
                scheduleReminder(editing);
                toast("⏰ Reminder set: " + new SimpleDateFormat("d MMM h:mm a", Locale.ENGLISH)
                        .format(when.getTime()));
                openEditor(editing);
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void scheduleReminder(Store.Note n) {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(this, ReminderReceiver.class)
                .putExtra("title", n.title)
                .putExtra("note_id", n.id);
        PendingIntent pi = PendingIntent.getBroadcast(this, (int) n.id, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (Build.VERSION.SDK_INT >= 31 && am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.reminder, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.reminder, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.reminder, pi);
        }
    }

    private void exportBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType("text/plain")
                .addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE, "shahin-notes-backup.txt");
        startActivityForResult(i, REQ_EXPORT);
    }

    private String backupText() {
        StringBuilder sb = new StringBuilder("Shahin Notes backup — ")
                .append(new Date()).append("\n\n");
        for (int state = 0; state <= 1; state++) {
            for (Store.Note n : store.notes(state, null)) {
                sb.append("==============================\n")
                        .append(n.title).append("\n")
                        .append("Category: ").append(n.category)
                        .append(" | Tags: ").append(n.tags)
                        .append(state == 1 ? " | Archived" : "").append("\n\n")
                        .append(n.body).append("\n\n");
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------- results
    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null) return;
        try {
            if (req == REQ_IMAGE && data.getData() != null) {
                Uri uri = data.getData();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    File f = copyToAppStorage(in, "img_", ".jpg");
                    if (editing == null) editing = new Store.Note();
                    editing.imagePath = f.getAbsolutePath();
                    if (editing.id == 0) store.insert(editing); else store.update(editing);
                    toast("📷 Photo যোগ হয়েছে");
                    openEditor(editing);
                }
            } else if (req == REQ_CAMERA && data.getExtras() != null) {
                Bitmap bmp = (Bitmap) data.getExtras().get("data");
                if (bmp != null) {
                    File dir = new File(getFilesDir(), "images");
                    dir.mkdirs();
                    File f = new File(dir, "cam_" + System.currentTimeMillis() + ".jpg");
                    try (OutputStream os = new FileOutputStream(f)) {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 90, os);
                    }
                    if (editing == null) editing = new Store.Note();
                    editing.imagePath = f.getAbsolutePath();
                    if (editing.id == 0) store.insert(editing); else store.update(editing);
                    toast("📷 Photo যোগ হয়েছে");
                    openEditor(editing);
                }
            } else if (req == REQ_EXPORT && data.getData() != null) {
                try (OutputStream os = getContentResolver().openOutputStream(data.getData())) {
                    os.write(backupText().getBytes(StandardCharsets.UTF_8));
                }
                toast("💾 Backup save হয়েছে");
            }
        } catch (Exception e) {
            toast("সমস্যা হয়েছে: " + e.getMessage());
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(req, perms, grants);
        if (req == REQ_RECORD && grants.length > 0
                && grants[0] == PackageManager.PERMISSION_GRANTED) {
            startRecording();
        } else if (req == REQ_RECORD) {
            toast("Microphone permission না দিলে voice note হবে না");
        }
    }
}
