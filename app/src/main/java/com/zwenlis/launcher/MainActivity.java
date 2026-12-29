package com.zwenlis.launcher;

import android.app.Activity;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final List<ResolveInfo> all = new ArrayList<>();
    private final List<ResolveInfo> shown = new ArrayList<>();
    private BaseAdapter adapter;
    private EditText search;
    private LinearLayout dock;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("dock", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(12), dp(12), dp(12), dp(12));

        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(18));
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup p) { return icon(shown.get(i), true); }
        };
        grid.setAdapter(adapter);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));

        search = new EditText(this);
        search.setHint("Uygulama ara");
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xCCFFFFFF);
        search.setBackground(panel());
        search.setPadding(dp(18), dp(12), dp(18), dp(12));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            public void afterTextChanged(Editable e) {}
        });
        root.addView(search, new LinearLayout.LayoutParams(-1, -2));

        dock = new LinearLayout(this);
        dock.setBackground(panel());
        dock.setPadding(0, dp(10), 0, dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        root.addView(dock, lp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        all.clear();
        all.addAll(getPackageManager().queryIntentActivities(i, 0));
        Collections.sort(all, new ResolveInfo.DisplayNameComparator(getPackageManager()));
        filter();
        drawDock();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        search.setText("");
    }

    @Override
    public void onBackPressed() { search.setText(""); }

    private void filter() {
        Locale tr = new Locale("tr");
        String q = search.getText().toString().toLowerCase(tr);
        shown.clear();
        for (ResolveInfo r : all) {
            if (r.loadLabel(getPackageManager()).toString().toLowerCase(tr).contains(q)) shown.add(r);
        }
        adapter.notifyDataSetChanged();
    }

    private void drawDock() {
        dock.removeAllViews();
        Set<String> saved = prefs.getStringSet("apps", new HashSet<String>());
        for (ResolveInfo r : all) {
            if (saved.contains(r.activityInfo.packageName) && dock.getChildCount() < 4) {
                dock.addView(icon(r, false), new LinearLayout.LayoutParams(0, -2, 1));
            }
        }
        dock.setVisibility(dock.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private View icon(final ResolveInfo r, boolean label) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView img = new ImageView(this);
        img.setImageDrawable(r.loadIcon(getPackageManager()));
        box.addView(img, new LinearLayout.LayoutParams(dp(54), dp(54)));

        if (label) {
            TextView t = new TextView(this);
            t.setText(r.loadLabel(getPackageManager()));
            t.setTextColor(Color.WHITE);
            t.setTextSize(12);
            t.setShadowLayer(4, 0, 1, Color.BLACK);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            box.addView(t);
        }

        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .setClassName(r.activityInfo.packageName, r.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }
        });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                Set<String> s = new HashSet<>(prefs.getStringSet("apps", new HashSet<String>()));
                String name = r.activityInfo.packageName;
                if (!s.remove(name)) {
                    if (s.size() >= 4) {
                        Toast.makeText(MainActivity.this, "Alt çubuk dolu", Toast.LENGTH_SHORT).show();
                        return true;
                    }
                    s.add(name);
                }
                prefs.edit().putStringSet("apps", s).apply();
                drawDock();
                return true;
            }
        });
        return box;
    }

    private GradientDrawable panel() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x66000000);
        g.setCornerRadius(dp(24));
        return g;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
