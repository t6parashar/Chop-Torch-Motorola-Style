// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int[] MINUTES = {0, 1, 5, 10, 30};
    /** Code, own name, English name, a letter only that language is known by, picture. */
    private static final Object[][] LANGS = {
        {"en", "English", "English", "A", R.drawable.lang_en},
        {"hi", "हिन्दी", "Hindi", "अ", R.drawable.lang_hi},
        {"mr", "मराठी", "Marathi", "ळ", R.drawable.lang_mr},
        {"pa", "ਪੰਜਾਬੀ", "Punjabi", "ਪ", R.drawable.lang_pa},
        {"ta", "தமிழ்", "Tamil", "த", R.drawable.lang_ta},
        {"te", "తెలుగు", "Telugu", "తె", R.drawable.lang_te},
    };

    private SharedPreferences prefs;
    private String lang;
    private Context words; // resources in the chosen language
    private boolean picking;
    private Hero hero;
    private Button test;
    private Slider bar;
    private TextView level, chopSub;
    private View chopCard, batteryCard;
    private LinearLayout minutes;
    private TextView[] facts;
    private Dialog sheet;
    private boolean practising;
    private int shownCount;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            show();
            getWindow().getDecorView().postDelayed(this, 120);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Prefs.get(this);
        lang = prefs.getString(Prefs.LANG, null);
        if (lang == null || b != null && b.getBoolean("picking")) pickLanguage(); else home();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("picking", picking);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh.run();
        if (prefs.getBoolean(Prefs.ENABLED, false)) startForegroundService(new Intent(this, ChopService.class));
    }

    @Override protected void onPause() {
        super.onPause();
        getWindow().getDecorView().removeCallbacks(refresh);
        if (sheet != null) sheet.dismiss();
    }

    @Override public void onBackPressed() {
        if (picking && lang != null) home(); else super.onBackPressed();
    }

    // ---- Language screen: only the six buttons, no words in any one language

    private void pickLanguage() {
        picking = true;
        LinearLayout root = page();
        root.setPadding(dp(16), dp(20), dp(16), dp(20));
        for (int i = 0; i < LANGS.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.addView(languageCard(LANGS[i]), side(0, 5));
            row.addView(languageCard(LANGS[i + 1]), side(5, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1);
            lp.topMargin = i == 0 ? 0 : dp(10);
            root.addView(row, lp);
        }
    }

    private LinearLayout.LayoutParams side(int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
        lp.leftMargin = dp(left);
        lp.rightMargin = dp(right);
        return lp;
    }

    private View languageCard(Object[] l) {
        final String code = (String) l[0];
        boolean on = code.equals(lang);
        int main = on ? R.color.white : R.color.text, soft = on ? R.color.on_brand_sub : R.color.sub;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(14));
        c.setBackground(round(on ? R.color.brand : R.color.card, on ? 34 : 26, true));
        c.setMinimumHeight(dp(150));

        LinearLayout top = new LinearLayout(this);
        top.addView(icon((Integer) l[4], on ? R.color.beam : R.color.accent), new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView letter = label(code, (String) l[3], 28, 700, soft);
        letter.setGravity(Gravity.END);
        top.addView(letter, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(top);
        c.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        c.addView(label(code, (String) l[1], 25, 700, main));
        c.addView(label("en", (String) l[2], 15, 400, soft));

        c.setContentDescription(l[1] + ", " + l[2]);
        c.setSelected(on);
        as(c, Button.class, null);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tick(v);
                lang = code;
                prefs.edit().putString(Prefs.LANG, code).apply();
                home();
            }
        });
        return c;
    }

    // ---- Main screen

    private void home() {
        picking = false;
        Configuration conf = new Configuration(getResources().getConfiguration());
        conf.setLocale(new Locale(lang, "IN"));
        words = createConfigurationContext(conf);

        LinearLayout root = page();
        root.setPadding(dp(14), dp(12), dp(14), dp(24));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(6), 0, dp(2), 0);
        head.addView(label("en", "Chop Torch", 23, 700, R.color.text), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout change = new LinearLayout(this);
        change.setGravity(Gravity.CENTER_VERTICAL);
        change.setPadding(dp(14), 0, dp(16), 0);
        change.setMinimumHeight(dp(48));
        change.setBackground(round(R.color.card, 24, true));
        change.addView(icon(R.drawable.ic_globe, R.color.text), new LinearLayout.LayoutParams(dp(20), dp(20)));
        String own = "";
        for (Object[] l : LANGS) if (l[0].equals(lang)) own = (String) l[1];
        TextView name = text(own, 16, 600, R.color.text);
        name.setPadding(dp(8), 0, 0, 0);
        change.addView(name);
        change.setContentDescription(own + ", " + str(R.string.lang));
        as(change, Button.class, null);
        change.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickLanguage(); }
        });
        head.addView(change);
        root.addView(head);

        hero = new Hero(this);
        hero.setTypeface(Fonts.get(this, lang, 600));
        add(root, hero);

        toggle(root, 0, R.string.master, 0, Prefs.ENABLED, false);

        test = button(R.color.beam, R.color.beam_ink);
        test.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (ChopService.running != null) ChopService.running.testTorch();
                show();
            }
        });
        add(root, test);

        batteryCard = row(root, R.drawable.ic_battery, R.string.bat, R.string.bats);
        as(batteryCard, Button.class, null);
        batteryCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askBattery(); }
        });

        sensitivity(root);

        LinearLayout set = row(root, R.drawable.ic_torch, R.string.my, R.string.mys);
        chopCard = set;
        chopSub = (TextView) ((LinearLayout) set.getChildAt(1)).getChildAt(1);
        as(set, Button.class, null);
        set.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSheet(); }
        });

        toggle(root, R.drawable.ic_vibrate, R.string.vib, R.string.vibs, Prefs.VIBRATE, true);
        toggle(root, R.drawable.ic_pocket, R.string.poc, R.string.pocs, Prefs.POCKET, true);
        autoOff(root);
        help(root);
        madeInIndia(root);
        show();
    }

    private void sensitivity(LinearLayout root) {
        LinearLayout c = card(root);
        LinearLayout head = heading(R.drawable.ic_sliders, R.string.sens);
        level = label("en", "", 18, 700, R.color.on_accent);
        level.setGravity(Gravity.CENTER);
        level.setBackground(round(R.color.accent, 14, false));
        head.addView(level, new LinearLayout.LayoutParams(dp(42), dp(32)));
        c.addView(head);
        bar = new Slider(this);
        bar.setMax(10);
        bar.setProgress(prefs.getInt(Prefs.SENSITIVITY, 5));
        bar.setContentDescription(str(R.string.sens));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar v, int p, boolean user) {
                if (!user) return;
                tick(v);
                prefs.edit().putInt(Prefs.SENSITIVITY, p).apply();
                level.setText(String.valueOf(p));
            }
            @Override public void onStartTrackingTouch(SeekBar v) { }
            @Override public void onStopTrackingTouch(SeekBar v) { }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        c.addView(bar, lp);
        LinearLayout ends = new LinearLayout(this);
        ends.setPadding(0, dp(4), 0, 0);
        ends.addView(text(str(R.string.hard), 15, 400, R.color.sub), new LinearLayout.LayoutParams(0, -2, 1));
        TextView soft = text(str(R.string.soft), 15, 400, R.color.sub);
        soft.setGravity(Gravity.END);
        ends.addView(soft, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(ends);
    }

    private void autoOff(LinearLayout root) {
        LinearLayout c = card(root);
        c.addView(heading(R.drawable.ic_timer, R.string.auto));
        minutes = new LinearLayout(this);
        minutes.setPadding(0, dp(14), 0, 0);
        for (int i = 0; i < MINUTES.length; i++) {
            final int m = MINUTES[i];
            TextView t = text(m == 0 ? str(R.string.never) : m + "\n" + str(R.string.min), 15, 600, R.color.text);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(56));
            t.setPadding(dp(2), dp(4), dp(2), dp(4));
            as(t, android.widget.RadioButton.class, new Check() {
                @Override public boolean on() { return prefs.getInt(Prefs.AUTO_OFF, 5) == m; }
            });
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    tick(v);
                    prefs.edit().putInt(Prefs.AUTO_OFF, m).apply();
                    showMinutes();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, i == 0 ? 1.4f : 1);
            lp.leftMargin = i == 0 ? 0 : dp(3);
            minutes.addView(t, lp);
        }
        c.addView(minutes);
        showMinutes();
    }

    private void showMinutes() {
        for (int i = 0; i < MINUTES.length; i++) {
            TextView t = (TextView) minutes.getChildAt(i);
            boolean on = prefs.getInt(Prefs.AUTO_OFF, 5) == MINUTES[i];
            float big = dp(26), small = dp(8), l = on || i == 0 ? big : small, r = on || i == MINUTES.length - 1 ? big : small;
            GradientDrawable g = new GradientDrawable();
            g.setColor(getColor(on ? R.color.accent : R.color.tone));
            g.setCornerRadii(new float[] {l, l, r, r, r, r, l, l});
            t.setBackground(g);
            t.setTextColor(getColor(on ? R.color.on_accent : R.color.text));
        }
    }

    private void help(LinearLayout root) {
        LinearLayout c = card(root);
        LinearLayout head = heading(R.drawable.ic_help, R.string.fix_title);
        final ImageView arrow = icon(R.drawable.ic_down, R.color.sub);
        head.addView(arrow, new LinearLayout.LayoutParams(dp(24), dp(24)));
        c.addView(head);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(40), dp(10), 0, 0);
        int[] names = {R.string.f_bg, R.string.f_bat, R.string.f_flash, R.string.f_chop, R.string.f_fast, R.string.f_pocket};
        facts = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            LinearLayout line = new LinearLayout(this);
            line.setPadding(0, dp(6), 0, dp(6));
            line.addView(text(str(names[i]), 16, 400, R.color.text), new LinearLayout.LayoutParams(0, -2, 1));
            facts[i] = text("", 16, 700, R.color.accent);
            facts[i].setPadding(dp(10), 0, 0, 0);
            line.addView(facts[i]);
            list.addView(line);
        }
        list.setVisibility(View.GONE);
        c.addView(list);
        as(c, Button.class, null);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean open = list.getVisibility() == View.GONE;
                list.setVisibility(open ? View.VISIBLE : View.GONE);
                arrow.animate().rotation(open ? 180 : 0).setDuration(200);
            }
        });
    }

    private void madeInIndia(LinearLayout root) {
        LinearLayout pics = new LinearLayout(this);
        pics.setGravity(Gravity.CENTER);
        pics.setPadding(0, dp(26), 0, dp(8));
        ImageView flag = icon(R.drawable.flag_india, 0);
        FrameLayout edge = new FrameLayout(this); // a thin edge, so the white band shows on a white screen
        edge.setPadding(1, 1, 1, 1);
        edge.setBackgroundColor(getColor(R.color.tone));
        edge.addView(flag, new FrameLayout.LayoutParams(dp(42), dp(28)));
        pics.addView(edge);
        root.addView(pics);
        TextView made = text(str(R.string.made), 16, 600, R.color.text), open = text(str(R.string.open), 14, 400, R.color.sub);
        made.setGravity(Gravity.CENTER);
        open.setGravity(Gravity.CENTER);
        root.addView(made);
        root.addView(open);
    }

    /** Shows what the service is doing now. Runs a few times a second while the app is open. */
    private void show() {
        if (picking) return;
        ChopService s = ChopService.running;
        boolean on = prefs.getBoolean(Prefs.ENABLED, false), lit = s != null && s.torchOn(), free = unrestricted();
        hero.set(lit, on, str(lit ? R.string.lit : on ? R.string.ready : R.string.off));
        put(test, str(lit ? R.string.testoff : R.string.test));
        dim(test, s != null);
        batteryCard.setVisibility(on && !free ? View.VISIBLE : View.GONE);
        chopCard.setVisibility(s != null && !s.canPractice() ? View.GONE : View.VISIBLE);
        dim(chopCard, s != null);
        put(chopSub, str(prefs.contains(Prefs.BASE) ? R.string.myok : R.string.mys));
        int p = prefs.getInt(Prefs.SENSITIVITY, 5);
        if (!bar.isPressed() && bar.getProgress() != p) bar.setProgress(p);
        put(level, String.valueOf(p));

        String yes = "OK", no = "–";
        put(facts[0], s != null ? yes : no);
        put(facts[1], free ? yes : no);
        put(facts[2], s == null || !s.hasFlash() ? no : s.torchError.isEmpty() ? yes : s.torchError);
        put(facts[3], s != null && s.sensorAlive() ? yes : no);
        put(facts[4], s == null ? no : String.format(Locale.ENGLISH, "%.1f / %.1f", s.fastest(), s.needed()));
        put(facts[5], s == null || !s.hasProximity() ? no : s.covered() ? str(R.string.covered) : yes);

        if (practising) {
            int n = s == null ? -1 : s.practiceCount();
            if (n < 0) { practising = false; if (s == null) sheet.dismiss(); else fillSheet(3); }
            else if (n != shownCount) fillSheet(n);
        }
    }

    private static void put(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
    private static void dim(View v, boolean on) { v.setEnabled(on); v.setAlpha(on ? 1 : 0.45f); }

    // ---- Set your own chop

    private void openSheet() {
        ChopService s = ChopService.running;
        if (s == null || !s.canPractice() || sheet != null) return;
        sheet = new Dialog(this, R.style.Sheet);
        sheet.getWindow().setGravity(Gravity.BOTTOM);
        sheet.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                if (practising && ChopService.running != null) ChopService.running.cancelPractice();
                practising = false;
                sheet = null;
            }
        });
        startPractice(s);
        sheet.show();
        sheet.getWindow().setLayout(-1, -2);
    }

    private void startPractice(ChopService s) {
        s.startPractice();
        practising = true;
        fillSheet(0);
    }

    private void fillSheet(int count) {
        shownCount = count;
        boolean done = count >= 3;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(20), dp(28), dp(20), dp(24));
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(R.color.bg));
        float r = dp(32);
        g.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        c.setBackground(g);
        TextView title = text(str(done ? R.string.done : R.string.s1), 25, 700, R.color.text);
        TextView sub = text(str(done ? R.string.dones : R.string.s2), 17, 400, R.color.sub);
        title.setGravity(Gravity.CENTER);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(8), 0, dp(20));
        c.addView(title);
        c.addView(sub);
        LinearLayout dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        for (int i = 1; i <= 3; i++) {
            FrameLayout f = new FrameLayout(this);
            boolean ok = count >= i;
            f.setBackground(round(ok ? R.color.beam : R.color.card, ok ? 32 : 20, false));
            if (ok) f.addView(icon(R.drawable.ic_check, R.color.beam_ink), new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
            else f.addView(label("en", String.valueOf(i), 23, 700, R.color.sub), new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(64));
            lp.leftMargin = lp.rightMargin = dp(6);
            dots.addView(f, lp);
        }
        dots.setContentDescription(count + " / 3");
        dots.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        c.addView(dots);
        c.addView(new View(this), new LinearLayout.LayoutParams(1, dp(12)));

        if (done) {
            Button ok = button(R.color.accent, R.color.on_accent);
            ok.setText(str(R.string.ok));
            ok.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { sheet.dismiss(); }
            });
            add(c, ok);
        }
        Button second = button(R.color.tone, R.color.text);
        second.setText(str(done ? R.string.redo : R.string.close));
        second.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ChopService s = ChopService.running;
                if (practising || s == null) sheet.dismiss(); else startPractice(s);
            }
        });
        add(c, second);
        if (prefs.contains(Prefs.BASE)) {
            Button reset = button(R.color.bg, R.color.accent);
            reset.setText(str(R.string.reset));
            reset.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().remove(Prefs.BASE).putInt(Prefs.SENSITIVITY, 5).apply();
                    sheet.dismiss();
                }
            });
            add(c, reset);
        }
        sheet.setContentView(c);
    }

    // ---- Battery permission

    private boolean unrestricted() {
        return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
    }

    private void askBattery() {
        Uri pkg = Uri.parse("package:" + getPackageName());
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg));
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg));
        }
    }

    // ---- Building blocks

    private interface Check { boolean on(); }

    private void toggle(LinearLayout root, int icon, int name, int detail, final String key, final boolean def) {
        LinearLayout c = row(root, icon, name, detail);
        if (icon == 0) {
            c.setBackground(round(R.color.tone, 34, true));
            c.setPadding(dp(22), dp(18), dp(18), dp(18));
        }
        final SwitchMark mark = new SwitchMark(this);
        mark.set(prefs.getBoolean(key, def), false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = dp(14);
        c.addView(mark, lp);
        as(c, Switch.class, new Check() {
            @Override public boolean on() { return prefs.getBoolean(key, def); }
        });
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !prefs.getBoolean(key, def);
                tick(v);
                prefs.edit().putBoolean(key, on).apply();
                mark.set(on, true);
                if (key.equals(Prefs.ENABLED)) {
                    Intent i = new Intent(MainActivity.this, ChopService.class);
                    if (on) {
                        startForegroundService(i);
                        if (!unrestricted()) askBattery();
                    } else stopService(i);
                }
                show();
            }
        });
    }

    private LinearLayout page() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root);
        setContentView(scroll);
        return root;
    }

    /** A card with an icon, a name and a line under it. */
    private LinearLayout row(LinearLayout root, int icon, int name, int detail) {
        LinearLayout c = new LinearLayout(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(round(R.color.card, 24, true));
        if (icon != 0) c.addView(icon(icon, R.color.accent), new LinearLayout.LayoutParams(dp(26), dp(26)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(icon == 0 ? 0 : dp(14), 0, 0, 0);
        words.addView(text(str(name), icon == 0 ? 20 : 18, icon == 0 ? 700 : 600, R.color.text));
        if (detail != 0) words.addView(text(str(detail), 15, 400, R.color.sub));
        c.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        add(root, c);
        return c;
    }

    private LinearLayout card(LinearLayout root) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        c.setBackground(round(R.color.card, 24, false));
        add(root, c);
        return c;
    }

    private LinearLayout heading(int icon, int name) {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.addView(icon(icon, R.color.accent), new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView t = text(str(name), 18, 600, R.color.text);
        t.setPadding(dp(14), 0, dp(8), 0);
        h.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        return h;
    }

    private void add(LinearLayout root, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        root.addView(v, lp);
    }

    private Button button(int fill, int ink) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setIncludeFontPadding(false);
        b.setStateListAnimator(null);
        b.setTextSize(18);
        b.setTextColor(getColor(ink));
        b.setTypeface(Fonts.get(this, lang, 700));
        b.setMinHeight(dp(56));
        b.setPadding(dp(20), dp(8), dp(20), dp(8));
        b.setBackground(round(fill, 28, true));
        return b;
    }

    private ImageView icon(int res, int tint) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        if (tint != 0) v.setColorFilter(getColor(tint));
        return v;
    }

    private TextView text(String s, int sp, int weight, int color) { return label(lang, s, sp, weight, color); }

    private TextView label(String language, String s, int sp, int weight, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(getColor(color));
        t.setTypeface(Fonts.get(this, language, weight));
        t.setIncludeFontPadding(false);
        t.setTextLocale(new Locale(language, "IN"));
        return t;
    }

    private Drawable round(int color, int radius, boolean ripple) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(color));
        g.setCornerRadius(dp(radius));
        if (!ripple) return g;
        return new RippleDrawable(ColorStateList.valueOf(getColor(R.color.accent) & 0x33FFFFFF), g, null);
    }

    /** Tells screen readers what a drawn control is. */
    private static void as(View v, final Class<?> kind, final Check check) {
        v.setFocusable(true);
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(kind.getName());
                if (check != null) { info.setCheckable(true); info.setChecked(check.on()); }
            }
        });
    }

    private static void tick(View v) { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
    private String str(int id) { return words.getString(id); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
