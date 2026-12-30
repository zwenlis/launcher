package com.zwenlis.launcher;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final List<ResolveInfo> all = new ArrayList<>();
    private final Map<String, Bitmap> icons = new HashMap<>();
    private final Locale tr = new Locale("tr");
    private Pager pager;
    private LinearLayout pages, dots, dock;
    private SharedPreferences prefs;
    private AlertDialog dialog;
    private int page;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("dock", MODE_PRIVATE);

        LinearLayout root = column();
        root.setFitsSystemWindows(true);

        LinearLayout clock = column();
        clock.setBackground(panel(0x55000000, 28));
        clock.setPadding(dp(22), dp(10), dp(22), dp(14));
        TextClock time = new TextClock(this);
        time.setFormat24Hour("HH:mm");
        time.setFormat12Hour("HH:mm");
        time.setTextSize(54);
        time.setTextColor(Color.WHITE);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        TextClock date = new TextClock(this);
        date.setFormat24Hour("d MMMM EEEE");
        date.setFormat12Hour("d MMMM EEEE");
        date.setTextSize(16);
        date.setTextColor(Color.WHITE);
        clock.addView(time);
        clock.addView(date);
        root.addView(clock, margins(-1, -2, 16));

        pager = new Pager(this);
        pages = new LinearLayout(this);
        pager.addView(pages);
        root.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1));

        dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        root.addView(dots, new LinearLayout.LayoutParams(-1, dp(20)));

        TextView search = text("Ara", 15);
        search.setBackground(panel(0x55000000, 20));
        search.setPadding(dp(28), dp(7), dp(28), dp(7));
        search.setOnClickListener(v -> openSearch());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
        sp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(search, sp);

        dock = new LinearLayout(this);
        dock.setBackground(panel(0x66FFFFFF, 32));
        dock.setPadding(dp(8), dp(12), dp(8), dp(12));
        root.addView(dock, margins(-1, -2, 12));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        all.clear();
        for (ResolveInfo r : getPackageManager().queryIntentActivities(i, 0)) {
            if (!r.activityInfo.packageName.equals(getPackageName())) all.add(r);
        }
        Collections.sort(all, new ResolveInfo.DisplayNameComparator(getPackageManager()));
        pager.post(this::draw);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (dialog != null) dialog.dismiss();
        goTo(0);
    }

    @Override
    public void onBackPressed() { goTo(0); }

    private Set<String> dockApps() {
        Set<String> saved = prefs.getStringSet("apps", null);
        if (saved != null) return new HashSet<>(saved);
        Set<String> result = new HashSet<>();
        Intent[] defaults = {
            new Intent(Intent.ACTION_DIAL),
            new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            new Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")),
            new Intent("android.media.action.STILL_IMAGE_CAMERA")
        };
        for (Intent i : defaults) {
            ResolveInfo r = getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (r != null) result.add(r.activityInfo.packageName);
        }
        return result;
    }

    private void draw() {
        Set<String> fixed = dockApps();
        List<ResolveInfo> rest = new ArrayList<>();
        dock.removeAllViews();
        for (ResolveInfo r : all) {
            if (fixed.contains(r.activityInfo.packageName) && dock.getChildCount() < 4) {
                dock.addView(cell(r, false), new LinearLayout.LayoutParams(0, -2, 1));
            } else {
                rest.add(r);
            }
        }

        int rows = Math.max(1, pager.getHeight() / dp(96));
        int per = rows * 4;
        int count = Math.max(1, (rest.size() + per - 1) / per);
        pages.removeAllViews();
        for (int p = 0; p < count; p++) {
            LinearLayout one = column();
            for (int y = 0; y < rows; y++) {
                LinearLayout row = new LinearLayout(this);
                for (int x = 0; x < 4; x++) {
                    int n = p * per + y * 4 + x;
                    View v = n < rest.size() ? cell(rest.get(n), true) : new View(this);
                    row.addView(v, new LinearLayout.LayoutParams(0, -1, 1));
                }
                one.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
            }
            pages.addView(one, new LinearLayout.LayoutParams(pager.getWidth(), pager.getHeight()));
        }
        page = Math.min(page, count - 1);
        drawDots();
        pager.post(() -> pager.scrollTo(page * pager.getWidth(), 0));
    }

    private void drawDots() {
        dots.removeAllViews();
        for (int p = 0; p < pages.getChildCount(); p++) {
            View d = new View(this);
            d.setBackground(panel(p == page ? Color.WHITE : 0x66FFFFFF, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(7), dp(7));
            lp.setMargins(dp(4), 0, dp(4), 0);
            dots.addView(d, lp);
        }
    }

    private void goTo(int p) {
        page = Math.max(0, Math.min(p, pages.getChildCount() - 1));
        pager.smoothScrollTo(page * pager.getWidth(), 0);
        drawDots();
    }

    private View cell(final ResolveInfo r, boolean label) {
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER);
        final ImageView img = new ImageView(this);
        img.setImageBitmap(icon(r));
        box.addView(img, new LinearLayout.LayoutParams(dp(60), dp(60)));
        if (label) {
            TextView t = text(r.loadLabel(getPackageManager()).toString(), 12);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setShadowLayer(4, 0, 1, Color.BLACK);
            t.setPadding(dp(4), dp(5), dp(4), 0);
            box.addView(t);
        }
        box.setOnClickListener(v -> {
            img.animate().scaleX(0.85f).scaleY(0.85f).setDuration(80).withEndAction(() -> {
                img.setScaleX(1);
                img.setScaleY(1);
                open(r);
            });
        });
        box.setOnLongClickListener(v -> {
            Set<String> s = dockApps();
            String name = r.activityInfo.packageName;
            if (!s.remove(name)) {
                if (dock.getChildCount() >= 4) {
                    Toast.makeText(this, "Alt çubuk dolu, önce birine basılı tut", Toast.LENGTH_SHORT).show();
                    return true;
                }
                s.add(name);
            }
            prefs.edit().putStringSet("apps", s).apply();
            draw();
            return true;
        });
        return box;
    }

    private Bitmap icon(ResolveInfo r) {
        String key = r.activityInfo.packageName + "/" + r.activityInfo.name;
        Bitmap done = icons.get(key);
        if (done != null) return done;

        int s = dp(60);
        Bitmap square = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(square);
        Drawable d = r.loadIcon(getPackageManager());
        if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            for (Drawable layer : new Drawable[]{a.getBackground(), a.getForeground()}) {
                if (layer == null) continue;
                layer.setBounds(-s / 4, -s / 4, s + s / 4, s + s / 4);
                layer.draw(c);
            }
        } else {
            c.drawColor(Color.WHITE);
            d.setBounds(s / 10, s / 10, s - s / 10, s - s / 10);
            d.draw(c);
        }
        Bitmap round = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(round).drawRoundRect(new RectF(0, 0, s, s), s * 0.26f, s * 0.26f, paint);
        icons.put(key, round);
        return round;
    }

    private void open(ResolveInfo r) {
        startActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(r.activityInfo.packageName, r.activityInfo.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void openSearch() {
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        Context ctx = b.getContext();
        LinearLayout box = column();
        EditText input = new EditText(ctx);
        input.setHint("Uygulama ara");
        input.setSingleLine(true);
        ListView list = new ListView(ctx);
        final ArrayAdapter<String> names = new ArrayAdapter<>(ctx, android.R.layout.simple_list_item_1);
        final List<ResolveInfo> found = new ArrayList<>();
        final Runnable filter = () -> {
            String q = input.getText().toString().toLowerCase(tr);
            found.clear();
            names.clear();
            for (ResolveInfo r : all) {
                String n = r.loadLabel(getPackageManager()).toString();
                if (n.toLowerCase(tr).contains(q)) {
                    found.add(r);
                    names.add(n);
                }
            }
        };
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) { filter.run(); }
            public void afterTextChanged(Editable e) {}
        });
        list.setAdapter(names);
        list.setOnItemClickListener((p, v, i, id) -> {
            dialog.dismiss();
            open(found.get(i));
        });
        box.addView(input);
        box.addView(list);
        filter.run();
        dialog = b.setView(box).show();
    }

    private class Pager extends HorizontalScrollView {
        Pager(Context c) {
            super(c);
            setHorizontalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                int moved = getScrollX() - page * getWidth();
                int next = page;
                if (moved > getWidth() / 6) next++;
                else if (moved < -getWidth() / 6) next--;
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.onTouchEvent(cancel);
                cancel.recycle();
                goTo(next);
                return true;
            }
            return super.onTouchEvent(e);
        }
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private LinearLayout.LayoutParams margins(int w, int h, int m) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(m), dp(m), dp(m), dp(m));
        return p;
    }

    private GradientDrawable panel(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
