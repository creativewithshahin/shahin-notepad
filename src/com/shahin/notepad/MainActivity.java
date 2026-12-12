package com.shahin.notepad;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Shahin Notepad v2 — clean Mint Liquid Glass design.
 * Only the important things: notes, search, filters, checklist, photo,
 * pin/important, trash, share, and AI voice typing for long notes.
 */
public class MainActivity extends Activity {

    // palette (Design 1: pale mint glass, yellow accent, deep teal text)
    static final int INK = 0xFF173B2E;
    static final int INK_SOFT = 0xFF4A6B5E;
    static final int YELLOW = 0xFFFFE873;
    static final int TEAL = 0xFF1E7A5A;
    static final int DARK_PILL = 0xE61C2B26;
    static final int[] CARD_COLORS = {
            0xB3DFF2E4, 0xB3FFF6D8, 0xB3E4E0FA, 0xB3FCE3EC,
            0xB3DCEFFB, 0xB3FFE8D6, 0xB3E8F6DF, 0xB3F3E8FD};

    private Store store;
    private FrameLayout root;
    private String filter = "All Notes";
    private String query = "";

    // editor state
    private Store.Note editing;
    private EditText titleEt, bodyEt;
    private LinearLayout checklistBox;
    private ImageView photoView;

    // voice state
    private MediaRecorder recorder;
    private final List<File> segments = new ArrayList<>();
    private File currentSegment;
    private long recordStart, segmentStart;
    private boolean recording;
    private TextView voiceTimer;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private static final long SEGMENT_MS = 4 * 60 * 1000L; // rotate every 4 min for long dictation

    private static final int REQ_GALLERY = 11, REQ_CAMERA = 12, REQ_MIC = 13;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        seedIfEmpty();
        root = new FrameLayout(this);
        root.addView(new BgView(this), match());
        setContentView(root);
        showHome();
    }

    // ------------------------------------------------------------ helpers
    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(-1, -1);
    }
    LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    LinearLayout.LayoutParams lpM(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    GradientDrawable glass(int fill, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radius));
        g.setStroke(dp(1), 0x99FFFFFF);
        return g;
    }

    TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    /** Round glass icon button with a clean drawn icon. */
    FrameLayout iconBtn(String icon, int iconColor, int bg, int sizeDp, View.OnClickListener click) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(glass(bg, sizeDp / 2f));
        f.setLayoutParams(lp(dp(sizeDp), dp(sizeDp)));
        IconView iv = new IconView(this, icon, iconColor);
        int pad = dp(sizeDp * 0.26f);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
        p.setMargins(pad, pad, pad, pad);
        f.addView(iv, p);
        f.setOnClickListener(click);
        f.setClickable(true);
        return f;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    void setScreen(View content) {
        while (root.getChildCount() > 1) root.removeViewAt(1);
        root.addView(content, match());
    }

    String dateStr(long ms) {
        return new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(new Date(ms));
    }

    // ------------------------------------------------------------ seed
    void seedIfEmpty() {
        if (Prefs.seeded(this) || store.countAll() > 0) { Prefs.setSeeded(this); return; }
        addSeed("Shopping List", "- [x] Vegetables\n- [ ] Fruits\n- [ ] Grocery\n- [ ] Milk", false, true);
        addSeed("Thought of the day",
                "Embrace the moment and let your spirit soar.\n\nEvery day is a fresh start — embrace it with hope and courage.", true, false);
        addSeed("Voice Note",
                "Mic button-e chap diye lomba note bolun, AI sundor Bangla lekha baniye dibe.", false, false);
        addSeed("My Ideas", "- Notepad app\n- Keyboard app\n- Portfolio website", false, false);
        addSeed("Welcome to Shahin Notepad",
                "Shudhu dorkari jinish: note, checklist, photo, pin, important ar AI voice typing.\n\nNiche + diye notun note, mic diye voice note.", true, false);
        Prefs.setSeeded(this);
    }

    void addSeed(String title, String body, boolean fav, boolean pinned) {
        Store.Note n = new Store.Note();
        n.title = title; n.body = body; n.favourite = fav; n.pinned = pinned;
        store.insert(n);
    }

    // ------------------------------------------------------------ home
    void showHome() {
        editing = null;
        FrameLayout screen = new FrameLayout(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(18), dp(20), 0);

        // header: sunburst logo + settings
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        IconView logo = new IconView(this, "sunburst", Color.WHITE);
        head.addView(logo, lp(dp(52), dp(52)));
        View sp = new View(this);
        head.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        head.addView(iconBtn("grid", INK, 0x66FFFFFF, 52, v -> showSettings()));
        col.addView(head);

        TextView title = text("Your Notes", 40, INK, true);
        col.addView(title, lpM(-2, -2, 0, 6, 0, 0));
        col.addView(text("Shahin Notepad", 14, INK_SOFT, false), lpM(-2, -2, 2, 0, 0, 14));

        // search
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setBackground(glass(0x80FFFFFF, 28));
        searchRow.setPadding(dp(16), 0, dp(16), 0);
        IconView sIcon = new IconView(this, "search", INK_SOFT);
        searchRow.addView(sIcon, lp(dp(22), dp(22)));
        EditText search = new EditText(this);
        search.setHint("Search notes…");
        search.setHintTextColor(INK_SOFT);
        search.setTextColor(INK);
        search.setTextSize(16);
        search.setBackground(null);
        search.setSingleLine(true);
        search.setText(query);
        search.setSelection(query.length());
        searchRow.addView(search, new LinearLayout.LayoutParams(0, dp(52), 1));
        col.addView(searchRow);

        // filter chips
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setPadding(0, dp(14), 0, dp(14));
        String[] filters = {"All Notes", "To-Do", "Images", "Important"};
        for (String f : filters) {
            TextView chip = text(f, 15, INK, f.equals(filter));
            chip.setPadding(dp(20), dp(11), dp(20), dp(11));
            chip.setBackground(glass(f.equals(filter) ? YELLOW : 0x59FFFFFF, 24));
            chip.setOnClickListener(v -> { filter = f; showHome(); });
            chips.addView(chip, lpM(-2, -2, 0, 0, 10, 0));
        }
        hsv.addView(chips);
        col.addView(hsv);

        // cards: two masonry columns
        ScrollView sv = new ScrollView(this);
        LinearLayout cols = new LinearLayout(this);
        cols.setPadding(0, 0, 0, dp(120));
        LinearLayout left = new LinearLayout(this), right = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        right.setOrientation(LinearLayout.VERTICAL);
        cols.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        cols.addView(right, lpM(0, -2, 12, 0, 0, 0));
        right.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        ((LinearLayout.LayoutParams) right.getLayoutParams()).setMargins(dp(12), 0, 0, 0);

        List<Store.Note> notes = visibleNotes();
        if (notes.isEmpty()) {
            TextView empty = text("No notes here yet.\nTap + to write one.", 16, INK_SOFT, false);
            empty.setGravity(Gravity.CENTER);
            left.addView(empty, lpM(-1, -2, 0, 40, 0, 0));
        }
        for (int i = 0; i < notes.size(); i++) {
            View card = noteCard(notes.get(i));
            (i % 2 == 0 ? left : right).addView(card, lpM(-1, -2, 0, 0, 0, 12));
        }
        sv.addView(cols);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        screen.addView(col, match());

        // floating + / mic pill
        LinearLayout fab = new LinearLayout(this);
        fab.setGravity(Gravity.CENTER_VERTICAL);
        fab.setBackground(glass(DARK_PILL, 40));
        fab.setPadding(dp(8), dp(8), dp(8), dp(8));
        fab.addView(iconBtn("plus", INK, Color.WHITE, 60, v -> openEditor(null, false)));
        View gap = new View(this);
        fab.addView(gap, lp(dp(10), 1));
        fab.addView(iconBtn("mic", Color.WHITE, 0x33FFFFFF, 60, v -> openEditor(null, true)));
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(-2, -2);
        fp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        fp.setMargins(0, 0, 0, dp(26));
        screen.addView(fab, fp);

        setScreen(screen);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                String q = e.toString();
                if (!q.equals(query)) { query = q; refreshCardsOnly(); }
            }
        });
    }

    /** Rebuild home but keep search focus/cursor by re-showing (simple approach). */
    void refreshCardsOnly() {
        // Debounce-free simple refresh: only rebuild when query settles briefly.
        ui.removeCallbacksAndMessages("search");
        ui.postAtTime(() -> {
            String q = query;
            showHome();
            query = q;
        }, "search", android.os.SystemClock.uptimeMillis() + 450);
    }

    List<Store.Note> visibleNotes() {
        List<Store.Note> out = new ArrayList<>();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (Store.Note n : store.notes(false)) {
            if (filter.equals("To-Do") && !n.hasChecklist()) continue;
            if (filter.equals("Images") && n.imagePath.isEmpty()) continue;
            if (filter.equals("Important") && !n.favourite) continue;
            if (!q.isEmpty() && !(n.title + " " + n.body).toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(n);
        }
        return out;
    }

    View noteCard(Store.Note n) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(glass(CARD_COLORS[(int) (Math.abs(n.id) % CARD_COLORS.length)], 26));
        card.setPadding(dp(16), dp(16), dp(16), dp(14));

        if (!n.imagePath.isEmpty()) {
            Bitmap bm = BitmapFactory.decodeFile(n.imagePath);
            if (bm != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(bm);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setClipToOutline(true);
                card.addView(iv, lpM(-1, dp(120), 0, 0, 0, 10));
            }
        }

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text(n.title.isEmpty() ? "Untitled" : n.title, 19, INK, true);
        titleRow.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (n.pinned) {
            IconView pin = new IconView(this, "pin", TEAL);
            titleRow.addView(pin, lp(dp(18), dp(18)));
        }
        if (n.favourite) {
            IconView star = new IconView(this, "star", 0xFFE8A100);
            titleRow.addView(star, lpM(dp(18), dp(18), 4, 0, 0, 0));
        }
        card.addView(titleRow);

        // body preview: checklist lines get circle markers
        String[] lines = n.body.split("\n");
        int shown = 0;
        for (String line : lines) {
            if (shown >= 5) break;
            String s = line.trim();
            if (s.isEmpty()) continue;
            boolean check = s.startsWith("- [ ]") || s.startsWith("- [x]");
            boolean done = s.startsWith("- [x]");
            String label = check ? s.substring(5).trim() : s;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            if (check) {
                IconView c = new IconView(this, done ? "checkcircle" : "circle", done ? TEAL : INK_SOFT);
                row.addView(c, lp(dp(18), dp(18)));
            }
            TextView lt = text(label, 14.5f, done ? INK_SOFT : INK, false);
            lt.setMaxLines(check ? 1 : 3);
            lt.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(lt, lpM(0, -2, check ? 8 : 0, 0, 0, 0));
            ((LinearLayout.LayoutParams) lt.getLayoutParams()).weight = 1;
            card.addView(row, lpM(-1, -2, 0, 7, 0, 0));
            shown++;
            if (!check && s.length() > 90) break;
        }

        card.addView(text(dateStr(n.edited), 12, INK_SOFT, false), lpM(-2, -2, 0, 10, 0, 0));
        card.setOnClickListener(v -> openEditor(n, false));
        card.setOnLongClickListener(v -> { noteMenu(n, true); return true; });
        return card;
    }

    void noteMenu(Store.Note n, boolean fromHome) {
        String[] items = {
                n.pinned ? "Unpin" : "Pin",
                n.favourite ? "Remove from Important" : "Mark Important",
                "Share", "Delete"};
        new AlertDialog.Builder(this)
                .setTitle(n.title.isEmpty() ? "Note" : n.title)
                .setItems(items, (d, which) -> {
                    if (which == 0) { n.pinned = !n.pinned; store.update(n); }
                    else if (which == 1) { n.favourite = !n.favourite; store.update(n); }
                    else if (which == 2) { shareNote(n); return; }
                    else { n.trashed = true; store.update(n); toast("Moved to Trash"); }
                    if (fromHome) showHome(); else showHome();
                }).show();
    }

    void shareNote(Store.Note n) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, n.title);
        i.putExtra(Intent.EXTRA_TEXT, (n.title.isEmpty() ? "" : n.title + "\n\n") + n.body);
        startActivity(Intent.createChooser(i, "Share note"));
    }

    // ------------------------------------------------------------ editor
    void openEditor(Store.Note n, boolean startVoice) {
        editing = n;
        FrameLayout screen = new FrameLayout(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(18), dp(20), 0);

        LinearLayout head = new LinearLayout(this);
        head.addView(iconBtn("back", INK, 0x66FFFFFF, 52, v -> { saveEditor(); showHome(); }));
        View sp = new View(this);
        head.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        head.addView(iconBtn("dots", INK, 0x66FFFFFF, 52, v -> {
            saveEditor();
            if (editing != null) noteMenu(editing, false);
        }));
        col.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(18), 0, dp(130));

        photoView = new ImageView(this);
        photoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photoView.setVisibility(View.GONE);
        body.addView(photoView, lpM(-1, dp(210), 0, 0, 0, 16));
        if (n != null && !n.imagePath.isEmpty()) {
            Bitmap bm = BitmapFactory.decodeFile(n.imagePath);
            if (bm != null) { photoView.setImageBitmap(bm); photoView.setVisibility(View.VISIBLE); }
        }

        titleEt = new EditText(this);
        titleEt.setHint("Title");
        titleEt.setHintTextColor(0x804A6B5E);
        titleEt.setTextColor(INK);
        titleEt.setTextSize(30);
        titleEt.setTypeface(Typeface.DEFAULT_BOLD);
        titleEt.setBackground(null);
        titleEt.setPadding(0, 0, 0, dp(8));
        if (n != null) titleEt.setText(n.title);
        body.addView(titleEt);

        checklistBox = new LinearLayout(this);
        checklistBox.setOrientation(LinearLayout.VERTICAL);
        body.addView(checklistBox);

        bodyEt = new EditText(this);
        bodyEt.setHint("Write your note…");
        bodyEt.setHintTextColor(0x804A6B5E);
        bodyEt.setTextColor(INK);
        bodyEt.setTextSize(17.5f);
        bodyEt.setLineSpacing(0, 1.3f);
        bodyEt.setBackground(null);
        bodyEt.setGravity(Gravity.TOP);
        bodyEt.setMinLines(8);
        if (n != null) bodyEt.setText(n.body);
        body.addView(bodyEt);
        sv.addView(body);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        screen.addView(col, match());

        // floating dark glass toolbar: voice / camera / image / checklist
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(glass(DARK_PILL, 40));
        bar.setPadding(dp(8), dp(8), dp(8), dp(8));
        bar.addView(iconBtn("sparkle", INK, Color.WHITE, 56, v -> startVoiceTyping()));
        bar.addView(iconBtn("camera", Color.WHITE, 0x33FFFFFF, 56, v -> pickCamera()));
        bar.addView(iconBtn("image", Color.WHITE, 0x33FFFFFF, 56, v -> pickGallery()));
        bar.addView(iconBtn("list", Color.WHITE, 0x33FFFFFF, 56, v -> insertChecklist()));
        for (int i = 1; i < bar.getChildCount(); i++) {
            ((LinearLayout.LayoutParams) bar.getChildAt(i).getLayoutParams()).setMargins(dp(8), 0, 0, 0);
        }
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2);
        bp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        bp.setMargins(0, 0, 0, dp(26));
        screen.addView(bar, bp);

        setScreen(screen);
        renderChecklist();
        bodyEt.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { renderChecklist(); }
        });
        if (startVoice) ui.postDelayed(this::startVoiceTyping, 350);
        else if (n == null) { titleEt.requestFocus(); }
    }

    void renderChecklist() {
        if (checklistBox == null || bodyEt == null) return;
        checklistBox.removeAllViews();
        String[] lines = bodyEt.getText().toString().split("\n", -1);
        boolean any = false;
        for (int i = 0; i < lines.length; i++) {
            String s = lines[i].trim();
            if (!s.startsWith("- [ ]") && !s.startsWith("- [x]")) continue;
            any = true;
            final int idx = i;
            boolean done = s.startsWith("- [x]");
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(glass(done ? 0x664A6B5E : 0x80FFFFFF, 22));
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            IconView c = new IconView(this, done ? "checkcircle" : "circle",
                    done ? Color.WHITE : INK_SOFT);
            row.addView(c, lp(dp(24), dp(24)));
            TextView lt = text(s.substring(5).trim(), 16, done ? Color.WHITE : INK, false);
            row.addView(lt, lpM(0, -2, 10, 0, 0, 0));
            ((LinearLayout.LayoutParams) lt.getLayoutParams()).weight = 1;
            row.setOnClickListener(v -> toggleChecklistLine(idx));
            checklistBox.addView(row, lpM(-1, -2, 0, 0, 0, 8));
        }
        checklistBox.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    void toggleChecklistLine(int idx) {
        String[] lines = bodyEt.getText().toString().split("\n", -1);
        if (idx >= lines.length) return;
        String s = lines[idx];
        if (s.contains("- [ ]")) lines[idx] = s.replace("- [ ]", "- [x]");
        else if (s.contains("- [x]")) lines[idx] = s.replace("- [x]", "- [ ]");
        int sel = bodyEt.getSelectionStart();
        bodyEt.setText(String.join("\n", lines));
        bodyEt.setSelection(Math.min(sel, bodyEt.length()));
    }

    void insertChecklist() {
        int pos = Math.max(0, bodyEt.getSelectionStart());
        String cur = bodyEt.getText().toString();
        String insert = (pos > 0 && cur.charAt(pos - 1) != '\n' ? "\n" : "") + "- [ ] ";
        bodyEt.getText().insert(pos, insert);
        bodyEt.requestFocus();
    }

    /** Save current editor content; creates the note on first save. Returns true if saved. */
    boolean saveEditor() {
        if (titleEt == null || bodyEt == null) return false;
        String title = titleEt.getText().toString().trim();
        String body = bodyEt.getText().toString().trim();
        if (editing == null) {
            if (title.isEmpty() && body.isEmpty()) return false;
            editing = new Store.Note();
            editing.title = title; editing.body = body;
            store.insert(editing);
            return true;
        }
        editing.title = title; editing.body = body;
        store.update(editing);
        return true;
    }

    @Override public void onBackPressed() {
        if (recording) { stopVoiceTyping(); return; }
        if (editing != null || titleEt != null && root.getChildCount() > 1
                && bodyEt != null && bodyEt.isShown()) {
            saveEditor();
            titleEt = null; bodyEt = null;
            showHome();
        } else super.onBackPressed();
    }

    // ------------------------------------------------------------ photo
    void pickGallery() {
        Intent i = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        i.setType("image/*");
        startActivityForResult(i, REQ_GALLERY);
    }

    void pickCamera() {
        startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE), REQ_CAMERA);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        try {
            Bitmap bm = null;
            if (req == REQ_GALLERY && data.getData() != null) {
                try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                    bm = BitmapFactory.decodeStream(in);
                }
            } else if (req == REQ_CAMERA && data.getExtras() != null) {
                bm = (Bitmap) data.getExtras().get("data");
            }
            if (bm == null) { toast("Photo load holo na"); return; }
            // downscale to keep storage light
            int max = 1280;
            if (bm.getWidth() > max || bm.getHeight() > max) {
                float scale = (float) max / Math.max(bm.getWidth(), bm.getHeight());
                bm = Bitmap.createScaledBitmap(bm,
                        Math.round(bm.getWidth() * scale), Math.round(bm.getHeight() * scale), true);
            }
            File dir = new File(getFilesDir(), "photos");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, "photo_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream out = new FileOutputStream(f)) {
                bm.compress(Bitmap.CompressFormat.JPEG, 88, out);
            }
            saveEditor();
            if (editing == null) { editing = new Store.Note(); store.insert(editing); }
            editing.imagePath = f.getAbsolutePath();
            store.update(editing);
            if (photoView != null) {
                photoView.setImageBitmap(bm);
                photoView.setVisibility(View.VISIBLE);
            }
            toast("Photo added");
        } catch (Exception e) {
            toast("Photo add kora gelo na");
        }
    }

    // ------------------------------------------------------------ AI voice typing
    void startVoiceTyping() {
        if (recording) return;
        if (!Gemini.hasKey(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("AI Voice Typing")
                    .setMessage("Lomba note voice diye likhte age Settings-e apnar Gemini API key bosan. Key shudhu apnar phone-ei thakbe.")
                    .setPositiveButton("Settings", (d, w) -> { saveEditor(); showSettings(); })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        segments.clear();
        try {
            startSegment();
        } catch (Exception e) {
            toast("Recording shuru holo na");
            return;
        }
        recording = true;
        recordStart = System.currentTimeMillis();
        showVoiceOverlay();
        ui.postDelayed(voiceTick, 500);
    }

    void startSegment() throws Exception {
        File dir = new File(getCacheDir(), "voice");
        if (!dir.exists()) dir.mkdirs();
        currentSegment = new File(dir, "seg_" + System.currentTimeMillis() + ".m4a");
        recorder = new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioSamplingRate(16000);
        recorder.setAudioEncodingBitRate(64000);
        recorder.setOutputFile(currentSegment.getAbsolutePath());
        recorder.prepare();
        recorder.start();
        segmentStart = System.currentTimeMillis();
    }

    void finishSegment() {
        if (recorder != null) {
            try { recorder.stop(); } catch (Exception ignored) {}
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
        if (currentSegment != null && currentSegment.length() > 0) segments.add(currentSegment);
        currentSegment = null;
    }

    final Runnable voiceTick = new Runnable() {
        @Override public void run() {
            if (!recording) return;
            long elapsed = System.currentTimeMillis() - recordStart;
            if (voiceTimer != null) {
                voiceTimer.setText(String.format(Locale.US, "%02d:%02d",
                        elapsed / 60000, (elapsed / 1000) % 60));
            }
            // rotate segment so very long dictation keeps working
            if (System.currentTimeMillis() - segmentStart >= SEGMENT_MS) {
                finishSegment();
                try { startSegment(); } catch (Exception e) { stopVoiceTyping(); return; }
            }
            ui.postDelayed(this, 500);
        }
    };

    void showVoiceOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xB3173B2E);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(glass(0xE6FFFFFF, 32));
        box.setPadding(dp(28), dp(28), dp(28), dp(28));
        IconView mic = new IconView(this, "mic", TEAL);
        box.addView(mic, lp(dp(64), dp(64)));
        box.addView(text("Bolun… lomba note-o hobe", 18, INK, true), lpM(-2, -2, 0, 14, 0, 0));
        voiceTimer = text("00:00", 34, INK, true);
        box.addView(voiceTimer, lpM(-2, -2, 0, 6, 0, 4));
        box.addView(text("Shesh hole Stop chap din, AI sundor Bangla lekha baniye note-e bosiye dibe.",
                14, INK_SOFT, false), lpM(-2, -2, 0, 0, 0, 18));
        TextView stop = text("■  Stop", 18, Color.WHITE, true);
        stop.setGravity(Gravity.CENTER);
        stop.setBackground(glass(0xFFD64545, 28));
        stop.setPadding(dp(44), dp(15), dp(44), dp(15));
        stop.setOnClickListener(v -> stopVoiceTyping());
        box.addView(stop);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2);
        bp.gravity = Gravity.CENTER;
        bp.setMargins(dp(28), 0, dp(28), 0);
        overlay.addView(box, bp);
        overlay.setTag("voice_overlay");
        root.addView(overlay, match());
    }

    void hideVoiceOverlay() {
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            if ("voice_overlay".equals(root.getChildAt(i).getTag())) root.removeViewAt(i);
        }
        voiceTimer = null;
    }

    void stopVoiceTyping() {
        if (!recording) return;
        recording = false;
        ui.removeCallbacks(voiceTick);
        finishSegment();
        hideVoiceOverlay();
        if (segments.isEmpty()) { toast("Kichu record holo na"); return; }
        toast("AI lekha banacche… ektu opekkha korun");
        final List<File> toTranscribe = new ArrayList<>(segments);
        segments.clear();
        new Thread(() -> {
            StringBuilder result = new StringBuilder();
            String error = null;
            for (File f : toTranscribe) {
                try {
                    String part = Gemini.generateAudio(this, f, Gemini.PROMPT_BANGLA, "audio/mp4");
                    if (part != null && !part.trim().isEmpty()) {
                        if (result.length() > 0) result.append("\n\n");
                        result.append(part.trim());
                    }
                } catch (Exception e) {
                    error = e.getMessage();
                    break;
                } finally {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
            final String text = result.toString();
            final String err = error;
            ui.post(() -> {
                if (!text.isEmpty() && bodyEt != null) {
                    String cur = bodyEt.getText().toString().trim();
                    bodyEt.setText(cur.isEmpty() ? text : cur + "\n\n" + text);
                    bodyEt.setSelection(bodyEt.length());
                    saveEditor();
                    toast("Voice note lekha hoye geche ✓");
                } else if (err != null) {
                    toast(err);
                } else {
                    toast("Kotha bujha gelo na, abar try korun");
                }
            });
        }).start();
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(req, perms, grants);
        if (req == REQ_MIC && grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
            startVoiceTyping();
        } else if (req == REQ_MIC) {
            toast("Mic permission lagbe voice typing-er jonno");
        }
    }

    // ------------------------------------------------------------ settings + trash
    void showSettings() {
        FrameLayout screen = new FrameLayout(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(18), dp(20), dp(20));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(iconBtn("back", INK, 0x66FFFFFF, 52, v -> showHome()));
        head.addView(text("Settings", 28, INK, true), lpM(-2, -2, 16, 0, 0, 0));
        col.addView(head);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(glass(0xB3FFFFFF, 28));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        card.addView(text("AI Voice Typing", 19, INK, true));
        card.addView(text("Lomba note voice diye likhte apnar Gemini API key bosan. "
                + "Key encrypted hoye shudhu ei phone-ei thakbe.", 14, INK_SOFT, false),
                lpM(-1, -2, 0, 6, 0, 14));

        EditText keyEt = new EditText(this);
        keyEt.setHint(Gemini.hasKey(this) ? "Key saved ✓ (notun key dile bodle jabe)" : "Gemini API key");
        keyEt.setHintTextColor(INK_SOFT);
        keyEt.setTextColor(INK);
        keyEt.setTextSize(15);
        keyEt.setSingleLine(true);
        keyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyEt.setBackground(glass(0x80FFFFFF, 18));
        keyEt.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.addView(keyEt);

        EditText modelEt = new EditText(this);
        modelEt.setText(Gemini.model(this));
        modelEt.setHint("Model");
        modelEt.setHintTextColor(INK_SOFT);
        modelEt.setTextColor(INK);
        modelEt.setTextSize(15);
        modelEt.setSingleLine(true);
        modelEt.setBackground(glass(0x80FFFFFF, 18));
        modelEt.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.addView(modelEt, lpM(-1, -2, 0, 12, 0, 14));

        TextView status = text("", 14, TEAL, false);
        LinearLayout btnRow = new LinearLayout(this);
        TextView save = text("Save", 16, INK, true);
        save.setGravity(Gravity.CENTER);
        save.setBackground(glass(YELLOW, 24));
        save.setPadding(dp(30), dp(13), dp(30), dp(13));
        save.setOnClickListener(v -> {
            try {
                String k = keyEt.getText().toString().trim();
                if (!k.isEmpty()) Gemini.saveKey(this, k);
                Gemini.saveModel(this, modelEt.getText().toString());
                modelEt.setText(Gemini.model(this));
                keyEt.setText("");
                keyEt.setHint("Key saved ✓ (notun key dile bodle jabe)");
                status.setText("Saved ✓");
            } catch (Exception e) {
                status.setText("Save holo na: " + e.getMessage());
            }
        });
        TextView test = text("Key test", 16, INK, true);
        test.setGravity(Gravity.CENTER);
        test.setBackground(glass(0x80FFFFFF, 24));
        test.setPadding(dp(30), dp(13), dp(30), dp(13));
        test.setOnClickListener(v -> {
            status.setText("Testing…");
            new Thread(() -> {
                try {
                    Gemini.testKey(this);
                    ui.post(() -> status.setText("✓ Gemini key kaj korche (Model: "
                            + Gemini.model(this) + ")"));
                } catch (Exception e) {
                    ui.post(() -> status.setText("✗ " + e.getMessage()));
                }
            }).start();
        });
        btnRow.addView(save);
        btnRow.addView(test, lpM(-2, -2, 12, 0, 0, 0));
        card.addView(btnRow);
        card.addView(status, lpM(-1, -2, 0, 12, 0, 0));
        col.addView(card, lpM(-1, -2, 0, 22, 0, 0));

        // trash row
        LinearLayout trashRow = new LinearLayout(this);
        trashRow.setGravity(Gravity.CENTER_VERTICAL);
        trashRow.setBackground(glass(0xB3FFFFFF, 28));
        trashRow.setPadding(dp(20), dp(18), dp(20), dp(18));
        IconView ti = new IconView(this, "trash", INK);
        trashRow.addView(ti, lp(dp(26), dp(26)));
        trashRow.addView(text("Trash", 17, INK, true), lpM(0, -2, 14, 0, 0, 0));
        ((LinearLayout.LayoutParams) trashRow.getChildAt(1).getLayoutParams()).weight = 1;
        trashRow.addView(text(store.notes(true).size() + " notes", 14, INK_SOFT, false));
        trashRow.setOnClickListener(v -> showTrash());
        col.addView(trashRow, lpM(-1, -2, 0, 16, 0, 0));

        col.addView(text("Shahin Notepad v2.0\nMint Liquid Glass • AI voice typing",
                13, INK_SOFT, false), lpM(-2, -2, 4, 24, 0, 0));
        screen.addView(col, match());
        setScreen(screen);
    }

    void showTrash() {
        FrameLayout screen = new FrameLayout(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(18), dp(20), 0);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(iconBtn("back", INK, 0x66FFFFFF, 52, v -> showSettings()));
        head.addView(text("Trash", 28, INK, true), lpM(-2, -2, 16, 0, 0, 0));
        col.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(18), 0, dp(30));
        List<Store.Note> trashed = store.notes(true);
        if (trashed.isEmpty()) {
            list.addView(text("Trash khali.", 16, INK_SOFT, false));
        }
        for (Store.Note n : trashed) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(glass(0xB3FFFFFF, 24));
            row.setPadding(dp(18), dp(16), dp(14), dp(16));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(n.title.isEmpty() ? "Untitled" : n.title, 17, INK, true));
            texts.addView(text(dateStr(n.edited), 12.5f, INK_SOFT, false));
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(iconBtn("restore", TEAL, 0x80FFFFFF, 48, v -> {
                n.trashed = false; store.update(n); toast("Restored"); showTrash();
            }));
            row.addView(iconBtn("trash", 0xFFD64545, 0x80FFFFFF, 48, v ->
                    new AlertDialog.Builder(this)
                            .setTitle("Delete forever?")
                            .setMessage("Ei note ar ferot asbe na.")
                            .setPositiveButton("Delete", (d, w) -> {
                                store.deleteForever(n.id); showTrash();
                            })
                            .setNegativeButton("Cancel", null).show()));
            ((LinearLayout.LayoutParams) row.getChildAt(2).getLayoutParams()).setMargins(dp(8), 0, 0, 0);
            list.addView(row, lpM(-1, -2, 0, 0, 0, 12));
        }
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        screen.addView(col, match());
        setScreen(screen);
    }

    // ------------------------------------------------------------ drawn icons
    /** Clean vector-style icons drawn on canvas — no emoji clutter. */
    static final class IconView extends View {
        private final String type;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        IconView(android.content.Context c, String type, int color) {
            super(c);
            this.type = type;
            p.setColor(color);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, u = Math.min(w, h) / 24f;
            p.setStrokeWidth(2.1f * u);
            switch (type) {
                case "sunburst": {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.6f * u);
                    for (int i = 0; i < 12; i++) {
                        double a = i * Math.PI / 6;
                        cv.drawLine(cx + (float) Math.cos(a) * 3.5f * u,
                                cy + (float) Math.sin(a) * 3.5f * u,
                                cx + (float) Math.cos(a) * 10.5f * u,
                                cy + (float) Math.sin(a) * 10.5f * u, p);
                    }
                    break;
                }
                case "plus":
                    p.setStyle(Paint.Style.STROKE);
                    cv.drawLine(cx - 7 * u, cy, cx + 7 * u, cy, p);
                    cv.drawLine(cx, cy - 7 * u, cx, cy + 7 * u, p);
                    break;
                case "mic": {
                    p.setStyle(Paint.Style.FILL);
                    cv.drawRoundRect(new RectF(cx - 3.4f * u, cy - 9 * u, cx + 3.4f * u, cy + 3 * u),
                            3.4f * u, 3.4f * u, p);
                    p.setStyle(Paint.Style.STROKE);
                    Path arc = new Path();
                    arc.arcTo(new RectF(cx - 7 * u, cy - 4 * u, cx + 7 * u, cy + 7 * u), 0, 180);
                    cv.drawPath(arc, p);
                    cv.drawLine(cx, cy + 7 * u, cx, cy + 10.5f * u, p);
                    break;
                }
                case "search":
                    p.setStyle(Paint.Style.STROKE);
                    cv.drawCircle(cx - 2 * u, cy - 2 * u, 6.5f * u, p);
                    cv.drawLine(cx + 3 * u, cy + 3 * u, cx + 8.5f * u, cy + 8.5f * u, p);
                    break;
                case "grid": {
                    p.setStyle(Paint.Style.FILL);
                    float r = 2.1f * u, o = 5.2f * u;
                    cv.drawCircle(cx - o, cy - o, r, p);
                    cv.drawCircle(cx + o, cy - o, r, p);
                    cv.drawCircle(cx - o, cy + o, r, p);
                    cv.drawCircle(cx + o, cy + o, r, p);
                    break;
                }
                case "dots": {
                    p.setStyle(Paint.Style.FILL);
                    float r = 1.9f * u;
                    cv.drawCircle(cx - 6 * u, cy, r, p);
                    cv.drawCircle(cx, cy, r, p);
                    cv.drawCircle(cx + 6 * u, cy, r, p);
                    break;
                }
                case "back":
                    p.setStyle(Paint.Style.STROKE);
                    Path b = new Path();
                    b.moveTo(cx + 4 * u, cy - 8 * u);
                    b.lineTo(cx - 5 * u, cy);
                    b.lineTo(cx + 4 * u, cy + 8 * u);
                    cv.drawPath(b, p);
                    break;
                case "pin": {
                    p.setStyle(Paint.Style.FILL);
                    Path pin = new Path();
                    pin.moveTo(cx - 6 * u, cy - 8 * u);
                    pin.lineTo(cx + 6 * u, cy - 8 * u);
                    pin.lineTo(cx + 3.5f * u, cy + 1 * u);
                    pin.lineTo(cx + 1.2f * u, cy + 1 * u);
                    pin.lineTo(cx + 1.2f * u, cy + 9 * u);
                    pin.lineTo(cx - 1.2f * u, cy + 9 * u);
                    pin.lineTo(cx - 1.2f * u, cy + 1 * u);
                    pin.lineTo(cx - 3.5f * u, cy + 1 * u);
                    pin.close();
                    cv.drawPath(pin, p);
                    break;
                }
                case "star": {
                    p.setStyle(Paint.Style.FILL);
                    Path s = new Path();
                    for (int i = 0; i < 10; i++) {
                        double a = -Math.PI / 2 + i * Math.PI / 5;
                        float rad = (i % 2 == 0 ? 9.5f : 4.2f) * u;
                        float x = cx + (float) Math.cos(a) * rad;
                        float y = cy + (float) Math.sin(a) * rad;
                        if (i == 0) s.moveTo(x, y); else s.lineTo(x, y);
                    }
                    s.close();
                    cv.drawPath(s, p);
                    break;
                }
                case "trash":
                    p.setStyle(Paint.Style.STROKE);
                    cv.drawLine(cx - 8 * u, cy - 6 * u, cx + 8 * u, cy - 6 * u, p);
                    cv.drawLine(cx - 3 * u, cy - 9 * u, cx + 3 * u, cy - 9 * u, p);
                    Path bin = new Path();
                    bin.moveTo(cx - 6 * u, cy - 6 * u);
                    bin.lineTo(cx - 5 * u, cy + 9 * u);
                    bin.lineTo(cx + 5 * u, cy + 9 * u);
                    bin.lineTo(cx + 6 * u, cy - 6 * u);
                    cv.drawPath(bin, p);
                    cv.drawLine(cx, cy - 2 * u, cx, cy + 5 * u, p);
                    break;
                case "restore":
                    p.setStyle(Paint.Style.STROKE);
                    Path r = new Path();
                    r.arcTo(new RectF(cx - 8 * u, cy - 8 * u, cx + 8 * u, cy + 8 * u), -60, 300);
                    cv.drawPath(r, p);
                    Path ah = new Path();
                    ah.moveTo(cx + 8.5f * u, cy - 8.5f * u);
                    ah.lineTo(cx + 3.5f * u, cy - 8 * u);
                    ah.moveTo(cx + 8.5f * u, cy - 8.5f * u);
                    ah.lineTo(cx + 8 * u, cy - 3.5f * u);
                    cv.drawPath(ah, p);
                    break;
                case "camera":
                    p.setStyle(Paint.Style.STROKE);
                    cv.drawRoundRect(new RectF(cx - 9.5f * u, cy - 6.5f * u, cx + 9.5f * u, cy + 8 * u),
                            3 * u, 3 * u, p);
                    cv.drawCircle(cx, cy + 0.5f * u, 3.6f * u, p);
                    cv.drawLine(cx - 4 * u, cy - 6.5f * u, cx - 2.5f * u, cy - 9.5f * u, p);
                    cv.drawLine(cx - 2.5f * u, cy - 9.5f * u, cx + 2.5f * u, cy - 9.5f * u, p);
                    cv.drawLine(cx + 2.5f * u, cy - 9.5f * u, cx + 4 * u, cy - 6.5f * u, p);
                    break;
                case "image":
                    p.setStyle(Paint.Style.STROKE);
                    cv.drawRoundRect(new RectF(cx - 9 * u, cy - 8 * u, cx + 9 * u, cy + 8 * u),
                            3 * u, 3 * u, p);
                    p.setStyle(Paint.Style.FILL);
                    cv.drawCircle(cx - 4 * u, cy - 3.5f * u, 1.8f * u, p);
                    p.setStyle(Paint.Style.STROKE);
                    Path m = new Path();
                    m.moveTo(cx - 9 * u, cy + 6 * u);
                    m.lineTo(cx - 2.5f * u, cy - 0.5f * u);
                    m.lineTo(cx + 2 * u, cy + 3.5f * u);
                    m.lineTo(cx + 5 * u, cy + 0.5f * u);
                    m.lineTo(cx + 9 * u, cy + 5 * u);
                    cv.drawPath(m, p);
                    break;
                case "list":
                    p.setStyle(Paint.Style.STROKE);
                    for (int i = -1; i <= 1; i++) {
                        float y = cy + i * 6.5f * u;
                        cv.drawCircle(cx - 7 * u, y, 2.6f * u, p);
                        cv.drawLine(cx - 1.5f * u, y, cx + 8.5f * u, y, p);
                    }
                    break;
                case "sparkle": {
                    p.setStyle(Paint.Style.FILL);
                    Path s = new Path();
                    s.moveTo(cx, cy - 10 * u);
                    s.quadTo(cx + 1.8f * u, cy - 1.8f * u, cx + 10 * u, cy);
                    s.quadTo(cx + 1.8f * u, cy + 1.8f * u, cx, cy + 10 * u);
                    s.quadTo(cx - 1.8f * u, cy + 1.8f * u, cx - 10 * u, cy);
                    s.quadTo(cx - 1.8f * u, cy - 1.8f * u, cx, cy - 10 * u);
                    s.close();
                    cv.drawPath(s, p);
                    break;
                }
                case "circle":
                    p.setStyle(Paint.Style.STROKE);
                    cv.drawCircle(cx, cy, 8 * u, p);
                    break;
                case "checkcircle": {
                    p.setStyle(Paint.Style.FILL);
                    cv.drawCircle(cx, cy, 9 * u, p);
                    int saved = p.getColor();
                    p.setColor(Color.WHITE);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.4f * u);
                    Path ck = new Path();
                    ck.moveTo(cx - 4.5f * u, cy + 0.5f * u);
                    ck.lineTo(cx - 1.2f * u, cy + 4 * u);
                    ck.lineTo(cx + 5 * u, cy - 4.5f * u);
                    cv.drawPath(ck, p);
                    p.setColor(saved);
                    break;
                }
                default:
                    p.setStyle(Paint.Style.FILL);
                    cv.drawCircle(cx, cy, 4 * u, p);
            }
        }
    }

    /** Mint gradient background with soft light blobs, like Design 1. */
    static final class BgView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        BgView(android.content.Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, w * 0.4f, h,
                    new int[]{0xFFD8F0E0, 0xFFB9DFC9, 0xFF9CCDB2},
                    null, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p);
            p.setShader(null);
            p.setColor(0x40FFFFFF);
            cv.drawCircle(w * 0.88f, h * 0.10f, w * 0.42f, p);
            p.setColor(0x2EFFFFFF);
            cv.drawCircle(w * 0.05f, h * 0.55f, w * 0.36f, p);
            p.setColor(0x26FFE873);
            cv.drawCircle(w * 0.85f, h * 0.92f, w * 0.34f, p);
        }
    }
}
