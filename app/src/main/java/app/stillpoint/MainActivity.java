package app.stillpoint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.telecom.TelecomManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int INK = Color.rgb(16, 24, 32);
    private static final int PAPER = Color.rgb(232, 228, 218);
    private static final int ACCENT = Color.rgb(127, 176, 156);

    private static final int PICK_WALLPAPER = 1;

    private Bitmap wallpaper;

    private enum Screen { HOME, ALL, HIDDEN }

    private static final class Entry {
        final String key, pkg, name;
        Entry(String key, String pkg, String name) { this.key = key; this.pkg = pkg; this.name = name; }
    }

    private SharedPreferences prefs;
    private final List<Entry> apps = new ArrayList<>();
    private Screen screen = Screen.HOME;
    private CountDownTimer countdown;
    private AlertDialog dialog;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("stillpoint", MODE_PRIVATE);
        loadWallpaper();
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        show(screen);
    }

    @Override protected void onStop() {
        super.onStop();
        closeDialog();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        closeDialog();
        show(Screen.HOME);
    }

    @Override public void onBackPressed() {
        show(Screen.HOME); // a home screen never exits
    }

    private void loadApps() {
        apps.clear();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo info : getPackageManager().queryIntentActivities(query, 0)) {
            String pkg = info.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            String key = new ComponentName(pkg, info.activityInfo.name).flattenToString();
            String name = prefs.getString("name:" + key, info.loadLabel(getPackageManager()).toString());
            apps.add(new Entry(key, pkg, name));
        }
        apps.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
    }

    // ---- screens ----

    private void show(Screen next) {
        screen = next;
        LinearLayout root = column();
        root.setFitsSystemWindows(true);
        int pad = dp(28);
        root.setPadding(pad, pad, pad, pad);
        if (next == Screen.HOME) buildHome(root); else buildList(root, next == Screen.HIDDEN);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(INK);
        if (wallpaper != null) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageBitmap(wallpaper);
            frame.addView(image, new FrameLayout.LayoutParams(-1, -1));
            View shade = new View(this);
            shade.setBackgroundColor(Color.argb(140, 0, 0, 0)); // keeps text readable
            frame.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        }
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));
        setContentView(frame);
    }

    private void buildHome(LinearLayout root) {
        TextClock clock = new TextClock(this);
        clock.setTextSize(56);
        clock.setTextColor(PAPER);
        clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        root.addView(clock);
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        date.setTextColor(ACCENT);
        root.addView(date);

        String today = LocalDate.now().toString();
        String saved = today.equals(prefs.getString("intentionDay", "")) ? prefs.getString("intention", "") : "";
        TextView intention = text(saved.isEmpty() ? "What matters today?" : saved, 20, PAPER);
        intention.setOnClickListener(v -> editIntention(saved));
        root.addView(intention);

        LinearLayout list = column();
        list.setPadding(0, dp(32), 0, 0);
        for (Entry app : apps) {
            if (flag("fav", app) && !flag("hidden", app)) list.addView(appRow(app));
        }
        if (list.getChildCount() == 0) {
            list.addView(text("Open All apps, then hold an app to add it here.", 16, ACCENT));
        }
        root.addView(scroll(list), new LinearLayout.LayoutParams(-1, 0, 1));

        long left = prefs.getLong("focusUntil", 0) - System.currentTimeMillis();
        TextView focus = text(left > 0 ? "Focusing · " + ((left + 59999) / 60000) + " min left" : "Start focus", 18, ACCENT);
        focus.setOnClickListener(v -> { if (focusing()) endFocusEarly(); else chooseFocus(); });
        root.addView(focus);
        TextView all = text("All apps", 18, PAPER);
        all.setOnClickListener(v -> show(Screen.ALL));
        root.addView(all);
        TextView background = text("Wallpaper", 14, ACCENT);
        background.setOnClickListener(v -> wallpaperMenu());
        root.addView(background);
    }

    private void buildList(LinearLayout root, boolean hidden) {
        TextView back = text(hidden ? "← Hidden apps" : "← All apps", 16, ACCENT);
        back.setOnClickListener(v -> show(Screen.HOME));
        root.addView(back);
        EditText search = new EditText(this);
        search.setHint("Search");
        search.setSingleLine(true);
        search.setTextColor(PAPER);
        search.setHintTextColor(ACCENT);
        root.addView(search);
        LinearLayout list = column();
        root.addView(scroll(list), new LinearLayout.LayoutParams(-1, 0, 1));
        fill(list, "", hidden);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { fill(list, s.toString(), hidden); }
        });
    }

    private void fill(LinearLayout list, String query, boolean hidden) {
        list.removeAllViews();
        String q = query.trim().toLowerCase(Locale.getDefault());
        for (Entry app : apps) {
            if (flag("hidden", app) == hidden && app.name.toLowerCase(Locale.getDefault()).contains(q)) {
                list.addView(appRow(app));
            }
        }
        if (!hidden && q.isEmpty()) {
            TextView link = text("Hidden apps", 14, ACCENT);
            link.setOnClickListener(v -> show(Screen.HIDDEN));
            list.addView(link);
        }
    }

    private TextView appRow(Entry app) {
        TextView row = text(app.name, 24, PAPER);
        row.setOnClickListener(v -> tap(app));
        row.setOnLongClickListener(v -> { menu(app); return true; });
        return row;
    }

    // ---- opening, with the new rules ----

    private void tap(Entry app) {
        TelecomManager telecom = getSystemService(TelecomManager.class);
        boolean phone = telecom != null && app.pkg.equals(telecom.getDefaultDialerPackage());
        int limit = prefs.getInt("limit:" + app.key, 0);
        switch (Rules.decide(focusing(), flag("fav", app), phone, flag("pause", app), opensToday(app), limit)) {
            case OPEN:
                open(app);
                break;
            case PAUSE:
                countdownDialog(8, "Take a breath", "Why are you opening " + app.name + "?", "Open", () -> open(app));
                break;
            case BLOCKED_BY_FOCUS:
                toast("Focus is on. Only favourites and the phone open.");
                break;
            case BLOCKED_BY_LIMIT:
                toast(app.name + ": all " + limit + " opens used today.");
                break;
        }
    }

    private void open(Entry app) {
        Intent launch = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName.unflattenFromString(app.key))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(launch);
            prefs.edit().putInt("count:" + app.key, opensToday(app) + 1)
                    .putString("day:" + app.key, LocalDate.now().toString()).apply();
            show(Screen.HOME);
        } catch (RuntimeException e) {
            toast("Could not open " + app.name);
        }
    }

    private int opensToday(Entry app) {
        boolean today = LocalDate.now().toString().equals(prefs.getString("day:" + app.key, ""));
        return today ? prefs.getInt("count:" + app.key, 0) : 0;
    }

    /** A dialog whose confirm button unlocks only after the countdown. */
    private void countdownDialog(int seconds, String title, String message, String confirm, Runnable then) {
        closeDialog();
        dialog = new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton(confirm, (d, w) -> then.run())
                .setNegativeButton("Never mind", null)
                .setOnDismissListener(d -> { if (countdown != null) countdown.cancel(); })
                .show();
        View button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        button.setEnabled(false);
        TextView label = (TextView) button;
        countdown = new CountDownTimer(seconds * 1000L, 250) {
            @Override public void onTick(long ms) { label.setText(confirm + " (" + ((ms + 999) / 1000) + ")"); }
            @Override public void onFinish() { label.setText(confirm); label.setEnabled(true); }
        }.start();
    }

    private boolean focusing() {
        return prefs.getLong("focusUntil", 0) > System.currentTimeMillis();
    }

    private void chooseFocus() {
        int[] minutes = {15, 25, 50, 90};
        new AlertDialog.Builder(this).setTitle("Focus for")
                .setItems(new String[]{"15 minutes", "25 minutes", "50 minutes", "90 minutes"}, (d, i) -> {
                    prefs.edit().putLong("focusUntil", System.currentTimeMillis() + minutes[i] * 60000L).apply();
                    show(Screen.HOME);
                }).show();
    }

    private void endFocusEarly() {
        countdownDialog(20, "End focus early?", "You set this time aside.", "End focus", () -> {
            prefs.edit().remove("focusUntil").apply();
            show(Screen.HOME);
        });
    }

    // ---- per-app settings ----

    private void menu(Entry app) {
        if (focusing()) { toast("App settings are locked during focus."); return; }
        String[] items = {
                flag("fav", app) ? "Remove from favourites" : "Add to favourites",
                flag("hidden", app) ? "Unhide" : "Hide",
                "Rename",
                flag("pause", app) ? "Turn off mindful pause" : "Turn on mindful pause",
                "Daily open limit"
        };
        new AlertDialog.Builder(this).setTitle(app.name).setItems(items, (d, i) -> {
            if (i == 0) toggle("fav", app);
            else if (i == 1) toggle("hidden", app);
            else if (i == 2) rename(app);
            else if (i == 3) toggle("pause", app);
            else chooseLimit(app);
        }).show();
    }

    private void rename(Entry app) {
        EditText input = new EditText(this);
        input.setText(app.name);
        new AlertDialog.Builder(this).setTitle("Rename").setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    String name = input.getText().toString().trim();
                    SharedPreferences.Editor edit = prefs.edit();
                    if (name.isEmpty()) edit.remove("name:" + app.key); else edit.putString("name:" + app.key, name);
                    edit.apply();
                    loadApps();
                    show(screen);
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void chooseLimit(Entry app) {
        int[] limits = {0, 3, 5, 10, 20};
        new AlertDialog.Builder(this).setTitle("Opens per day")
                .setItems(new String[]{"No limit", "3", "5", "10", "20"},
                        (d, i) -> prefs.edit().putInt("limit:" + app.key, limits[i]).apply())
                .show();
    }

    // ---- intention and wallpaper ----

    private void editIntention(String current) {
        EditText input = new EditText(this);
        input.setText(current);
        input.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("Today's intention").setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    prefs.edit().putString("intention", input.getText().toString().trim())
                            .putString("intentionDay", LocalDate.now().toString()).apply();
                    show(Screen.HOME);
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void wallpaperMenu() {
        new AlertDialog.Builder(this).setTitle("Wallpaper")
                .setItems(new String[]{"Choose a picture", "Remove"}, (d, i) -> {
                    if (i == 0) {
                        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                        try {
                            startActivityForResult(pick, PICK_WALLPAPER);
                        } catch (RuntimeException e) {
                            toast("No file picker found");
                        }
                    } else {
                        prefs.edit().remove("wallpaper").apply();
                        wallpaper = null;
                        show(Screen.HOME);
                    }
                }).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_WALLPAPER || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            // Keep read access to this one picture after a restart.
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException e) {
            toast("This picture may not survive a restart");
        }
        prefs.edit().putString("wallpaper", uri.toString()).apply();
        loadWallpaper();
        show(Screen.HOME);
    }

    private void loadWallpaper() {
        wallpaper = null;
        String saved = prefs.getString("wallpaper", null);
        if (saved == null) return;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        try {
            wallpaper = ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(getContentResolver(), Uri.parse(saved)),
                    (decoder, info, source) -> // shrink large photos to save memory
                            decoder.setTargetSampleSize(Math.max(1, info.getSize().getHeight() / screenHeight)));
        } catch (Exception e) {
            toast("Could not load the wallpaper");
        }
    }

    // ---- helpers ----

    private boolean flag(String kind, Entry app) { return prefs.getBoolean(kind + ":" + app.key, false); }

    private void toggle(String kind, Entry app) {
        prefs.edit().putBoolean(kind + ":" + app.key, !flag(kind, app)).apply();
        show(screen);
    }

    private void closeDialog() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private ScrollView scroll(View child) {
        ScrollView view = new ScrollView(this);
        view.addView(child);
        return view;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(0, dp(10), 0, dp(10));
        return view;
    }

    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
