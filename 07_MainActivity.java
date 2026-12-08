package com.nothinglauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    static final int BG = 0xFF0A0A0A, CARD = 0xFF16181D, CIRCLE = 0xFF1E201D,
            RED = 0xFFD71921, WHITE = 0xFFF2F2F2;
    static final int REQ_IMG = 1;

    static class AppItem {
        String label, pkg;
        Drawable icon;
        ComponentName cn;
    }

    PackageManager pm;
    SharedPreferences prefs;
    FrameLayout root;
    LinearLayout home, drawer;
    DotClockView clock;
    TextView dateTv;
    ImageView photo;
    GridLayout pinnedGrid;
    TextView[] labels = new TextView[4];
    TextView[] pcts = new TextView[4];
    DotBar[] bars = new DotBar[4];
    GridView grid;
    EditText search;
    AppAdapter adapter;
    List<AppItem> allApps = new ArrayList<>();
    boolean drawerOpen = false;
    GestureDetector gd;
    Handler handler = new Handler(Looper.getMainLooper());
    Runnable tick = new Runnable() {
        public void run() {
            updateTime();
            handler.postDelayed(this, 1000);
        }
    };

    // ---------- helpers ----------
    int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    TextView mono(int sp) {
        TextView t = new TextView(this);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextColor(WHITE);
        t.setTextSize(sp);
        return t;
    }

    ImageView circleIcon(Drawable dr) {
        ImageView iv = new ImageView(this);
        iv.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(CIRCLE);
        iv.setBackground(g);
        if (dr != null) iv.setImageDrawable(dr);
        return iv;
    }

    // ---------- lifecycle ----------
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pm = getPackageManager();
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
        Window w = getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);

        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        buildHome();
        buildDrawer();
        setContentView(root);

        gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (a == null || e == null) return false;
                float dy = e.getY() - a.getY();
                float dx = e.getX() - a.getX();
                boolean vertical = Math.abs(dy) > dp(80) && Math.abs(dy) > Math.abs(dx) * 1.5f
                        && Math.abs(vy) > 600;
                if (!vertical) return false;
                if (!drawerOpen) {
                    openDrawer();
                    return true;
                }
                if (dy > 0 && grid.getFirstVisiblePosition() == 0) {
                    closeDrawer();
                    return true;
                }
                return false;
            }
        });
        loadPhoto();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        gd.onTouchEvent(ev);
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (Intent.ACTION_MAIN.equals(intent.getAction())) closeDrawer();
    }

    @Override
    public void onBackPressed() {
        if (drawerOpen) closeDrawer();
    }

    // ---------- home ----------
    void buildHome() {
        home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setPadding(dp(20), dp(40), dp(20), dp(16));

        LinearLayout top = new LinearLayout(this);
        clock = new DotClockView(this);
        top.addView(clock, new LinearLayout.LayoutParams(0, dp(190), 1f));

        photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setBackground(rounded(CARD, 24));
        photo.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(24));
            }
        });
        photo.setClipToOutline(true);
        photo.setOnClickListener(v -> pickImage());
        top.addView(photo, new LinearLayout.LayoutParams(dp(150), dp(150)));
        home.addView(top, new LinearLayout.LayoutParams(-1, -2));

        dateTv = mono(13);
        dateTv.setPadding(0, dp(6), 0, dp(14));
        home.addView(dateTv);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(CARD, 24));
        card.setPadding(dp(18), dp(14), dp(18), dp(14));
        for (int i = 0; i < 4; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            labels[i] = mono(13);
            row.addView(labels[i], new LinearLayout.LayoutParams(dp(95), -2));
            bars[i] = new DotBar(this);
            row.addView(bars[i], new LinearLayout.LayoutParams(0, dp(14), 1f));
            pcts[i] = mono(13);
            pcts[i].setGravity(Gravity.END);
            row.addView(pcts[i], new LinearLayout.LayoutParams(dp(48), -2));
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
            rl.topMargin = dp(i == 0 ? 0 : 14);
            card.addView(row, rl);
        }
        home.addView(card, new LinearLayout.LayoutParams(-1, -2));

        pinnedGrid = new GridLayout(this);
        pinnedGrid.setColumnCount(4);
        LinearLayout.LayoutParams pg = new LinearLayout.LayoutParams(-1, -2);
        pg.topMargin = dp(14);
        home.addView(pinnedGrid, pg);

        home.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));
        home.addView(buildDock(), new LinearLayout.LayoutParams(-1, -2));
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));
    }

    LinearLayout buildDock() {
        LinearLayout d = new LinearLayout(this);
        d.setGravity(Gravity.CENTER);
        d.setBackground(rounded(CARD, 36));
        d.setPadding(dp(6), dp(10), dp(6), dp(10));
        Intent[] intents = {
            new Intent(Intent.ACTION_DIAL),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
            new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        };
        for (Intent in : intents) {
            final Intent fi = in;
            ImageView iv = circleIcon(null);
            ResolveInfo ri = pm.resolveActivity(in, 0);
            if (ri != null) iv.setImageDrawable(ri.loadIcon(pm));
            iv.setOnClickListener(v -> {
                try {
                    startActivity(fi);
                } catch (Exception e) {
                    Toast.makeText(this, "App not found", Toast.LENGTH_SHORT).show();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(60), dp(60));
            lp.setMargins(dp(6), 0, dp(6), 0);
            d.addView(iv, lp);
        }
        return d;
    }

    void updateTime() {
        Calendar c = Calendar.getInstance();
        c.setFirstDayOfWeek(Calendar.MONDAY);
        c.setMinimalDaysInFirstWeek(4);
        int h = c.get(Calendar.HOUR_OF_DAY);
        if (!android.text.format.DateFormat.is24HourFormat(this)) {
            h = h % 12;
            if (h == 0) h = 12;
        }
        clock.setTime(h, c.get(Calendar.MINUTE));

        Locale loc = Locale.getDefault();
        Date now = c.getTime();
        dateTv.setText(new SimpleDateFormat("EEEE, d MMMM", loc).format(now));

        double dayF = (c.get(Calendar.HOUR_OF_DAY) * 3600000.0
                + c.get(Calendar.MINUTE) * 60000.0
                + c.get(Calendar.SECOND) * 1000.0) / 86400000.0;
        int dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Monday = 0
        double[] f = {
            dayF,
            (dow + dayF) / 7.0,
            (c.get(Calendar.DAY_OF_MONTH) - 1 + dayF) / c.getActualMaximum(Calendar.DAY_OF_MONTH),
            (c.get(Calendar.DAY_OF_YEAR) - 1 + dayF) / c.getActualMaximum(Calendar.DAY_OF_YEAR)
        };
        String[] n = {
            new SimpleDateFormat("EEEE", loc).format(now).toUpperCase(loc),
            "WEEK " + c.get(Calendar.WEEK_OF_YEAR),
            new SimpleDateFormat("MMMM", loc).format(now).toUpperCase(loc),
            String.valueOf(c.get(Calendar.YEAR))
        };
        for (int i = 0; i < 4; i++) {
            labels[i].setText(n[i]);
            bars[i].set((float) f[i]);
            pcts[i].setText((int) (f[i] * 100) + "%");
        }
    }

    // ---------- photo ----------
    void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, REQ_IMG);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMG && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
            prefs.edit().putString("photo", uri.toString()).apply();
            loadPhoto();
        }
    }

    void loadPhoto() {
        String s = prefs.getString("photo", null);
        if (s == null) return;
        try {
            Uri uri = Uri.parse(s);
            InputStream is = getContentResolver().openInputStream(uri);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(is, null, o);
            is.close();
            int sample = 1;
            while (o.outWidth / sample > 1000) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            is = getContentResolver().openInputStream(uri);
            Bitmap bmp = BitmapFactory.decodeStream(is, null, o);
            is.close();
            photo.setImageBitmap(bmp);
        } catch (Exception e) {
            Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- drawer ----------
    void buildDrawer() {
        drawer = new LinearLayout(this);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackgroundColor(BG);
        drawer.setPadding(dp(16), dp(40), dp(16), 0);
        drawer.setClickable(true);
        drawer.setVisibility(View.GONE);

        adapter = new AppAdapter();

        search = new EditText(this);
        search.setHint("Search apps");
        search.setHintTextColor(0xFF777A7F);
        search.setTextColor(WHITE);
        search.setTypeface(Typeface.MONOSPACE);
        search.setSingleLine(true);
        search.setBackground(rounded(CARD, 28));
        search.setPadding(dp(20), dp(12), dp(20), dp(12));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { adapter.filter(s.toString()); }
            public void afterTextChanged(Editable e) { }
        });
        drawer.addView(search, new LinearLayout.LayoutParams(-1, -2));

        grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(10));
        grid.setSelector(android.R.color.transparent);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> launch(adapter.shown.get(pos)));
        grid.setOnItemLongClickListener((p, v, pos, id) -> {
            appMenu(adapter.shown.get(pos));
            return true;
        });
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, 0, 1f);
        gl.topMargin = dp(12);
        drawer.addView(grid, gl);
        root.addView(drawer, new FrameLayout.LayoutParams(-1, -1));
    }

    void openDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        drawer.setVisibility(View.VISIBLE);
        drawer.setTranslationY(root.getHeight());
        drawer.animate().translationY(0).setDuration(220).start();
    }

    void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
        search.setText("");
        drawer.animate().translationY(root.getHeight()).setDuration(200)
                .withEndAction(() -> {
                    if (!drawerOpen) drawer.setVisibility(View.GONE);
                }).start();
    }

    class AppAdapter extends BaseAdapter {
        List<AppItem> shown = new ArrayList<>();

        void filter(String q) {
            q = q.toLowerCase().trim();
            shown.clear();
            for (AppItem a : allApps) {
                if (q.isEmpty() || a.label.toLowerCase().contains(q)) shown.add(a);
            }
            notifyDataSetChanged();
        }

        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int i, View v, ViewGroup parent) {
            LinearLayout l;
            if (v == null) {
                l = new LinearLayout(MainActivity.this);
                l.setOrientation(LinearLayout.VERTICAL);
                l.setGravity(Gravity.CENTER_HORIZONTAL);
                l.setPadding(dp(2), dp(6), dp(2), dp(6));
                l.addView(new ImageView(MainActivity.this), new LinearLayout.LayoutParams(dp(52), dp(52)));
                TextView t = new TextView(MainActivity.this);
                t.setTextColor(WHITE);
                t.setTextSize(11);
                t.setSingleLine(true);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setGravity(Gravity.CENTER);
                t.setPadding(0, dp(4), 0, 0);
                l.addView(t);
            } else {
                l = (LinearLayout) v;
            }
            AppItem a = shown.get(i);
            ((ImageView) l.getChildAt(0)).setImageDrawable(a.icon);
            ((TextView) l.getChildAt(1)).setText(a.label);
            return l;
        }
    }

    // ---------- apps ----------
    void loadApps() {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(i, 0);
        allApps.clear();
        for (ResolveInfo r : list) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            AppItem a = new AppItem();
            a.label = r.loadLabel(pm).toString();
            a.pkg = r.activityInfo.packageName;
            a.icon = r.loadIcon(pm);
            a.cn = new ComponentName(a.pkg, r.activityInfo.name);
            allApps.add(a);
        }
        Collections.sort(allApps, (x, y) -> x.label.compareToIgnoreCase(y.label));
        adapter.filter(search.getText().toString());
        refreshPinned();
    }

    AppItem find(String pkg) {
        for (AppItem a : allApps) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    void launch(AppItem a) {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        i.setComponent(a.cn);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open app", Toast.LENGTH_SHORT).show();
        }
        closeDrawer();
    }

    void appMenu(AppItem a) {
        new AlertDialog.Builder(this).setTitle(a.label)
                .setItems(new String[]{"Add to home", "App info", "Uninstall"}, (d, which) -> {
                    if (which == 0) pin(a.pkg);
                    else if (which == 1) appInfo(a.pkg);
                    else startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg)));
                }).show();
    }

    void appInfo(String pkg) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
        startActivity(i);
    }

    // ---------- pinned apps ----------
    List<String> getPinned() {
        List<String> l = new ArrayList<>();
        String s = prefs.getString("pinned", "");
        if (!s.isEmpty()) l.addAll(Arrays.asList(s.split(",")));
        return l;
    }

    void savePinned(List<String> l) {
        prefs.edit().putString("pinned", TextUtils.join(",", l)).apply();
    }

    void pin(String pkg) {
        List<String> l = getPinned();
        if (l.contains(pkg)) return;
        if (l.size() >= 8) {
            Toast.makeText(this, "Home is full (8 apps)", Toast.LENGTH_SHORT).show();
            return;
        }
        l.add(pkg);
        savePinned(l);
        refreshPinned();
        closeDrawer();
    }

    void unpin(String pkg) {
        List<String> l = getPinned();
        l.remove(pkg);
        savePinned(l);
        refreshPinned();
    }

    void refreshPinned() {
        pinnedGrid.removeAllViews();
        for (String pkg : getPinned()) {
            final AppItem a = find(pkg);
            if (a == null) continue;
            ImageView iv = circleIcon(a.icon);
            iv.setOnClickListener(v -> launch(a));
            iv.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this).setTitle(a.label)
                        .setItems(new String[]{"Remove from home", "App info"}, (d, which) -> {
                            if (which == 0) unpin(a.pkg);
                            else appInfo(a.pkg);
                        }).show();
                return true;
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(60);
            lp.height = dp(60);
            lp.setMargins(dp(8), dp(6), dp(8), dp(6));
            pinnedGrid.addView(iv, lp);
        }
    }

    // ---------- dot progress bar ----------
    static class DotBar extends View {
        static final int N = 20;
        float frac;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotBar(Context c) { super(c); }

        void set(float f) {
            frac = Math.max(0f, Math.min(1f, f));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float sp = w / N;
            float r = Math.min(sp * 0.3f, h / 2f);
            int filled = (int) (frac * N);
            for (int i = 0; i < N; i++) {
                int col;
                if (i < filled) col = 0xFFF2F2F2;
                else if (i == filled && frac >= 0.9f && frac < 1f) col = RED;
                else col = 0xFF4A4C50;
                p.setColor(col);
                c.drawCircle(sp * i + sp / 2f, h / 2f, r, p);
            }
        }
    }
}
