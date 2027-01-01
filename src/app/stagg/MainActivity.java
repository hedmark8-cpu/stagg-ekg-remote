package app.stagg;
import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
  static float textScale = 1.0f;
  static boolean monoTemp = false, bleFallback = false, bleOnly = false;
  static int kettleColorIdx = 0;
  TextView verLbl;
  boolean bleReqForOnly;
  boolean useBle() { return bleOnly || (bleFallback && Watch.activeBle != null && Watch.activeBle.isFresh()); }
  boolean canSchedule() {
    if (useBle()) {
      KettleBle b = Watch.activeBle;
      return b != null && b.isConnected() && b.supportsLegacyCli();
    }
    return k.legacy;
  }
  static final int REQ_BLE = 42;
  static int BG = 0xff1e090e, CARD = 0xff2e1916, LINE = 0xff543226, FG = 0xffeae3d5, DIM = 0xff90897f, WOOD = 0xff9a7455, KEY = 0xff3d241e, BRONZE = 0xff7d5d44, RED = 0xffc45348, BTN_FG = 0xff1e090e, STOP_FG = 0xffeae3d5;
  static int NAV_LINE = 0xff3a2c24, FAV_LINE = 0xff70553e, HANDLE = 0xff6e584a, CANC_BG = 0xff4a2723, CANC_FG = 0xfff2a89f, DUR_BG = 0xff3d2f22, DUR_FG = 0xffe4c49e, CORAL = 0xffe8a093;
  static final Kettle k = Watch.k;
  final Handler net = Watch.net;
  Handler ui = new Handler();
  TextView status, statusNote, note, conn;
  Button link, findBtn;
  boolean scanning;
  LinearLayout heat;
  ImageView heatIcon;
  TextView heatLabel;
  TextView holdVal, themeHint;
  TextView[] unitBtns = new TextView[2], fmtBtns = new TextView[2], themeBtns = new TextView[3];
  LinearLayout amoledRow;
  FrameLayout amoledTrack;
  View amoledThumb, monoThumb, readyThumb, idleThumb, wifiThumb, notifThumb, punThumb;
  View bleThumb, bleOnlyThumb;
  FrameLayout monoTrack, bleTrack, bleOnlyTrack, readyTrack, idleTrack, wifiTrack, notifTrack, punTrack;
  LinearLayout punRow;
  View punDiv;
  android.net.ConnectivityManager.NetworkCallback uiWifiCb;
  boolean wifiWarnActive;
  static final String NO_WIFI_MSG = "Connect to Wi-Fi to reach the kettle";
  int eggTaps, colorEggTaps, customEggTaps;
  long lastEggTap, lastColorEggTap, lastCustomEggTap;
  LinearLayout kettleColorRow, crashLogRow;
  View kettleColorDiv, crashLogDiv;
  TextView kettleColorVal;
  String readyPun = "Ready";
  static final String[] READY_PUNS = {
    "Standing brew", "Ready to pour", "Steeped in patience", "Grounds for boiling",
    "Brew-tifully ready", "Ready, set, pour", "Espresso-ly ready", "Waiting for your grounds",
    "Bean ready", "Ready to perk up", "No rush, just pour", "At your pour-posal",
    "All steamed up and nowhere to go", "Ready to blow off steam", "Chillin' till you say boil",
    "Ready to get hot under the collar", "Waiting to turn up the heat",
    "Born to brew", "Ready to spill", "Good to go, Joe", "Standing steam",
    "Primed to pour", "Just add beans", "Locked and brewed", "Water you waiting for?",
    "Pour decisions await", "Calm before the boil", "At your mug's service",
    "Sip happens soon", "Ready to rise and grind", "Ready to get steamed",
    "Awaiting a roast call", "Idle hands, warm plans", "Ready to spill the tea",
    "Here for a brew time", "Keeping my cool (for now)", "Ready to flow",
    "Still warmer than your ex", "Probably needs coffee", "Ready when you're upright",
    "Don't just stare, tap Heat", "Waiting on your caffeine fix"
  };
  View connDot;
  EditText ip, entry;
  LinearLayout favRow, presetList, historyList, navBar;
  LinearLayout schedCard;
  ClockIcon schedIcon;
  TextView schedTitle, schedSub, schedCancel, histClear;
  boolean shownC = true;
  Dial dial;
  String busy;
  boolean schedPending, holdBusy;
  int holdPending = -1;
  View tabPrepare, tabPresets, tabHistory, settings;
  ImageView[] navIcons = new ImageView[3];
  TextView[] navLabels = new TextView[3];
  int activeTab = 0; // 0 prepare, 1 presets, 2 history
  boolean visible;
  interface Job { String run() throws Exception; }

  int usableHeightPx() {
    if (Build.VERSION.SDK_INT >= 30) {
      android.view.WindowMetrics wm = getWindowManager().getCurrentWindowMetrics();
      android.graphics.Insets bars = wm.getWindowInsets().getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars());
      return wm.getBounds().height() - bars.top - bars.bottom;
    }
    int h = getResources().getDisplayMetrics().heightPixels;
    int sId = getResources().getIdentifier("status_bar_height", "dimen", "android");
    int nId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
    int sH = sId > 0 ? getResources().getDimensionPixelSize(sId) : 0;
    int nH = nId > 0 ? getResources().getDimensionPixelSize(nId) : 0;
    return h - sH - nH;
  }

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

  void styleAccentEditText(EditText et) {
    if (et == null) return;
    et.setHighlightColor((WOOD & 0x00ffffff) | 0x66000000);
    et.setSelectAllOnFocus(true);
    if (Build.VERSION.SDK_INT >= 29) {
      try {
        GradientDrawable cur = new GradientDrawable();
        cur.setColor(WOOD);
        cur.setSize(dp(2), dp(22));
        et.setTextCursorDrawable(cur);
        android.graphics.drawable.Drawable h = et.getTextSelectHandle();
        if (h != null) { h = h.mutate(); h.setTint(WOOD); et.setTextSelectHandle(h); }
        android.graphics.drawable.Drawable hl = et.getTextSelectHandleLeft();
        if (hl != null) { hl = hl.mutate(); hl.setTint(WOOD); et.setTextSelectHandleLeft(hl); }
        android.graphics.drawable.Drawable hr = et.getTextSelectHandleRight();
        if (hr != null) { hr = hr.mutate(); hr.setTint(WOOD); et.setTextSelectHandleRight(hr); }
      } catch (Throwable ignored) {}
    }
  }

  int rippleColor() {
    boolean lightBg = (0.299 * ((BG >> 16) & 255) + 0.587 * ((BG >> 8) & 255) + 0.114 * (BG & 255)) > 140;
    return (WOOD & 0x00ffffff) | (lightBg ? 0x32000000 : 0x38000000);
  }

  int rippleColorFor(android.graphics.drawable.Drawable content) {
    if (content instanceof GradientDrawable) {
      ColorStateList csl = ((GradientDrawable) content).getColor();
      if (csl != null && csl.getDefaultColor() == WOOD) {
        return (BTN_FG & 0x00ffffff) | 0x33000000;
      }
    }
    return rippleColor();
  }

  RippleDrawable rippleRounded(android.graphics.drawable.Drawable content, float radiusDp) {
    GradientDrawable mask = new GradientDrawable();
    mask.setColor(0xffffffff);
    mask.setCornerRadius(dp(radiusDp));
    return new RippleDrawable(ColorStateList.valueOf(rippleColorFor(content)), content, mask);
  }

  GradientDrawable unwrapBg(View v) {
    android.graphics.drawable.Drawable bg = v.getBackground();
    if (bg instanceof RippleDrawable && ((RippleDrawable) bg).getNumberOfLayers() > 0) {
      bg = ((RippleDrawable) bg).getDrawable(0);
    }
    return (bg instanceof GradientDrawable) ? (GradientDrawable) bg : null;
  }

  final Runnable clearNote = new Runnable() { public void run() {
    if (note != null && note.getVisibility() == View.VISIBLE) {
      note.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
        public void run() { note.setText(""); note.setVisibility(View.GONE); }
      }).start();
    }
    if (statusNote != null && statusNote.getVisibility() == View.VISIBLE) {
      statusNote.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
        public void run() { statusNote.setText(""); statusNote.setVisibility(View.INVISIBLE); }
      }).start();
    }
  }};

  boolean onWifi() {
    try {
      android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
      android.net.Network n = cm.getActiveNetwork();
      if (n == null) return false;
      android.net.NetworkCapabilities cap = cm.getNetworkCapabilities(n);
      return cap != null && cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);
    } catch (Exception e) { return true; }
  }

  void showPersistentNote(String m) {
    ui.removeCallbacks(clearNote);
    boolean inSettings = settings != null && settings.getVisibility() == View.VISIBLE;
    if (inSettings) {
      if (note != null) { note.setText(""); note.setAlpha(0f); note.setVisibility(View.GONE); }
      if (statusNote != null) { statusNote.setText(""); statusNote.setAlpha(0f); statusNote.setVisibility(View.INVISIBLE); }
      return;
    }
    boolean onPrepare = activeTab == 0;
    if (onPrepare && statusNote != null) {
      if (note != null) { note.setText(""); note.setAlpha(0f); note.setVisibility(View.GONE); }
      statusNote.setText(m);
      statusNote.setAlpha(1f);
      statusNote.setVisibility(View.VISIBLE);
    } else if (note != null) {
      if (statusNote != null) { statusNote.setText(""); statusNote.setAlpha(0f); statusNote.setVisibility(View.INVISIBLE); }
      note.setText(m);
      note.setAlpha(1f);
      note.setVisibility(View.VISIBLE);
    }
  }

  void syncWifiBanner() {
    if (!onWifi() && !useBle()) {
      wifiWarnActive = true;
      showPersistentNote(NO_WIFI_MSG);
    } else if (wifiWarnActive) {
      wifiWarnActive = false;
      ui.removeCallbacks(clearNote);
      clearNote.run();
    }
  }

    void setNote(String s) {
    String m = s == null ? "" : s;
    ui.removeCallbacks(clearNote);
    if (note != null) note.animate().cancel();
    if (statusNote != null) statusNote.animate().cancel();
    if (m.length() == 0) {
      if (note != null) { note.setText(""); note.setAlpha(0f); note.setVisibility(View.GONE); }
      if (statusNote != null) { statusNote.setText(""); statusNote.setAlpha(0f); statusNote.setVisibility(View.INVISIBLE); }
      return;
    }
    boolean onPrepare = activeTab == 0 && settings != null && settings.getVisibility() != View.VISIBLE;
    if (onPrepare && statusNote != null) {
      if (note != null) { note.setText(""); note.setAlpha(0f); note.setVisibility(View.GONE); }
      statusNote.setText(m);
      statusNote.setVisibility(View.VISIBLE);
      statusNote.animate().alpha(1f).setDuration(140).start();
    } else if (note != null) {
      if (statusNote != null) { statusNote.setText(""); statusNote.setAlpha(0f); statusNote.setVisibility(View.INVISIBLE); }
      note.setText(m);
      note.setVisibility(View.VISIBLE);
      note.animate().alpha(1f).setDuration(140).start();
    }
    if (!onWifi() && !useBle()) {
      wifiWarnActive = true;
    } else {
      ui.postDelayed(clearNote, 3200);
    }
  }

  final Runnable poll = new Runnable() { public void run() {
    if (Watch.closeApp) { Watch.closeApp = false; finishAndRemoveTask(); return; }
    if (visible) { render(); if (Watch.alert != null) { setNote(Watch.alert); Watch.alert = null; } }
    ui.postDelayed(this, 1000);
  }};

  void exec(final Job j) {
    net.post(new Runnable() { public void run() {
      String m = null; boolean failed = false;
      try { m = j.run(); } catch (Exception e) { failed = true; m = e.getMessage(); }
      final String msg = m; final boolean bad = failed;
      ui.post(new Runnable() { public void run() {
        render();
        if (msg != null) setNote(msg);
        else if (!bad && (note.getText().toString().startsWith("failed to") || (statusNote != null && statusNote.getText().toString().startsWith("failed to")))) setNote("");
      }});
    }});
  }

  static String fmt(double c) {
    if (Double.isNaN(c)) return "--";
    if (!k.celsius) return Math.round(c * 1.8 + 32) + "°F";
    double r = Math.round(c * 2) / 2.0;
    return (r == Math.floor(r) ? String.valueOf((long) r) : String.format("%.1f", r)) + "°C";
  }

  boolean is24h() {
    SharedPreferences p = getPreferences(0);
    if (p.contains("time24")) return p.getBoolean("time24", false);
    return android.text.format.DateFormat.is24HourFormat(this);
  }

  Runnable timeFmt(final boolean use24) { return new Runnable() { public void run() {
    getPreferences(0).edit().putBoolean("time24", use24).apply();
    render();
    if (activeTab == 2) showHistory();
  }}; }

  String fmtTime(int h, int m) {
    if (is24h()) return String.format("%02d:%02d", h, m);
    int h12 = h % 12; if (h12 == 0) h12 = 12;
    return String.format("%d:%02d %s", h12, m, h < 12 ? "AM" : "PM");
  }

  String themeMode() {
    String m = getPreferences(0).getString("theme", "auto");
    if (!"light".equals(m) && !"dark".equals(m)) return "auto";
    return m;
  }

  boolean amoledOn() { return getPreferences(0).getBoolean("amoled", false); }
  boolean notifyReadyOn() { return getSharedPreferences("settings", 0).getBoolean("notifyReady", true); }
  void setNotifyReady(boolean on) {
    getSharedPreferences("settings", 0).edit().putBoolean("notifyReady", on).apply();
    render();
  }
  boolean idleTimeoutOn() { return getSharedPreferences("settings", 0).getBoolean("idleTimeout", true); }
  void setIdleTimeout(boolean on) {
    getSharedPreferences("settings", 0).edit().putBoolean("idleTimeout", on).apply();
    if (on) Watch.touch(this);
    render();
  }
  boolean statusNotifOn() { return getSharedPreferences("settings", 0).getBoolean("statusNotif", true); }
  void setStatusNotif(boolean on) {
    getSharedPreferences("settings", 0).edit().putBoolean("statusNotif", on).apply();
    if (Watch.connected || Watch.k.monitoring) {
      try { startService(new Intent(this, Watch.class).setAction("notif")); } catch (IllegalStateException ignored) {}
    }
    render();
  }
    boolean eggUnlocked() { return getSharedPreferences("settings", 0).getBoolean("eggUnlocked", false); }
  boolean kettleColorUnlocked() { return getSharedPreferences("settings", 0).getBoolean("kettleColorUnlocked", false); }
  boolean customKettleUnlocked() { return kettleColorUnlocked() && getSharedPreferences("settings", 0).getBoolean("customKettleUnlocked", false); }
  boolean funReadyOn() { return eggUnlocked() && getSharedPreferences("settings", 0).getBoolean("funReady", false); }
  void pickReadyPun() {
    readyPun = READY_PUNS[new java.util.Random().nextInt(READY_PUNS.length)];
  }
  void setFunReady(boolean on) {
    getSharedPreferences("settings", 0).edit().putBoolean("funReady", on).apply();
    if (on) pickReadyPun();
    render();
  }
    boolean closeOffWifiOn() { return getSharedPreferences("settings", 0).getBoolean("closeOffWifi", false); }
  double displaySchedC() {
    double kettleC = !Double.isNaN(k.schedC) ? k.schedC : (k.schedF - 32) / 1.8;
    SharedPreferences sp = getSharedPreferences("settings", 0);
    if (k.schedOn > 0 && sp.contains("schedIntendedC")) {
      int hm = sp.getInt("schedIntendedHM", -1);
      double ic = sp.getFloat("schedIntendedC", Float.NaN);
      if (hm == (k.schedHour * 60 + k.schedMin) && !Double.isNaN(ic) && Math.abs(ic - kettleC) <= 0.65) {
        return ic;
      }
    }
    return kettleC;
  }

  void setCloseOffWifi(boolean on) {
    getSharedPreferences("settings", 0).edit().putBoolean("closeOffWifi", on).apply();
    render();
  }

  void styleSwitch(FrameLayout track, View thumb, boolean on) {
    if (track == null || thumb == null) return;
    GradientDrawable trBg = new GradientDrawable();
    trBg.setColor(KEY);
    trBg.setCornerRadius(dp(10));
    track.setBackground(trBg);
    GradientDrawable thBg = new GradientDrawable();
    thBg.setShape(GradientDrawable.RECTANGLE);
    thBg.setCornerRadius(dp(7));
    thBg.setColor(on ? WOOD : CARD);
    if (!on) thBg.setStroke(dp(1), LINE);
    thumb.setBackground(thBg);
    FrameLayout.LayoutParams tlp = (FrameLayout.LayoutParams) thumb.getLayoutParams();
    tlp.gravity = (on ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL;
    thumb.setLayoutParams(tlp);
  }

  boolean systemDark() {
    return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
  }

  void applyTheme() {
    String mode = themeMode();
    String eff = "auto".equals(mode) ? (systemDark() ? "dark" : "light") : mode;
    if ("light".equals(eff)) {
      // Flat White + Mocha Chocolate text + Frappe Caramel accent
      BG = 0xffeae3d5; CARD = 0xfff5f0e6; LINE = 0xffcfc6b6; FG = 0xff543226; DIM = 0xff7d5d44;
      WOOD = 0xff9a7455; KEY = 0xffddd5c7; BRONZE = 0xff7d5d44; RED = 0xffb8433a;
      BTN_FG = 0xfff5f0e6; STOP_FG = 0xfff5f0e6;
      NAV_LINE = 0xffcfc6b6; FAV_LINE = 0xffada28e; HANDLE = 0xffada28e;
      CANC_BG = 0xfff4dcd9; CANC_FG = 0xff9e3229; DUR_BG = 0xffe6ddd0; DUR_FG = 0xff543226; CORAL = 0xffa84336;
    } else if (amoledOn()) {
      // Pure Black + Long Black cards + Flat White text + Frappe Caramel accent
      BG = 0xff000000; CARD = 0xff1e090e; LINE = 0xff2e1916; FG = 0xffeae3d5; DIM = 0xff90897f;
      WOOD = 0xff9a7455; KEY = 0xff2a1715; BRONZE = 0xff7d5d44; RED = 0xffb8433a;
      BTN_FG = 0xff1e090e; STOP_FG = 0xffeae3d5;
      NAV_LINE = 0xff2e1916; FAV_LINE = 0xff543226; HANDLE = 0xff543226;
      CANC_BG = 0xff3a1d1b; CANC_FG = 0xfff0a39c; DUR_BG = 0xff2a1916; DUR_FG = 0xffd7b189; CORAL = 0xffe09a8e;
    } else {
      // Long Black + Espresso Brown cards + Flat White text + Frappe Caramel accent
      BG = 0xff1e090e; CARD = 0xff2e1916; LINE = 0xff543226; FG = 0xffeae3d5; DIM = 0xff90897f;
      WOOD = 0xff9a7455; KEY = 0xff3d241e; BRONZE = 0xff7d5d44; RED = 0xffc45348;
      BTN_FG = 0xff1e090e; STOP_FG = 0xffeae3d5;
      NAV_LINE = 0xff543226; FAV_LINE = 0xff7d5d44; HANDLE = 0xff7d5d44;
      CANC_BG = 0xff4a2723; CANC_FG = 0xfff2a89f; DUR_BG = 0xff3d241e; DUR_FG = 0xffe4c49e; CORAL = 0xffe8a093;
    }
    Window w = getWindow();
    if (w != null) {
      w.setStatusBarColor(BG);
      w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
      w.setNavigationBarColor(CARD);
      int flags = 0;
      if ("light".equals(eff)) {
        if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
      }
      w.getDecorView().setSystemUiVisibility(flags);
    }
  }

  void fastRecreate() {
    getWindow().setWindowAnimations(0);
    recreate();
    overridePendingTransition(0, 0);
  }

  void setThemeMode(String mode) {
    if (mode.equals(themeMode())) return;
    getPreferences(0).edit().putString("theme", mode).putBoolean("reopenSettings", true).apply();
    fastRecreate();
  }

  void setAmoled(boolean on) {
    if (on == amoledOn()) return;
    getPreferences(0).edit().putBoolean("amoled", on).putBoolean("reopenSettings", true).apply();
    fastRecreate();
  }

  void styleSeg(TextView[] btns, int active) {
    for (int i = 0; i < btns.length; i++) {
      if (btns[i] == null) continue;
      boolean on = i == active;
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(on ? WOOD : 0x00000000);
      bg.setCornerRadius(dp(9));
      btns[i].setBackground(rippleRounded(bg, 9));
      btns[i].setTextColor(on ? BG : DIM);
      btns[i].setTypeface(on ? App.FONT_BOLD : App.FONT_REG);
    }
  }

  LinearLayout segTrack(TextView[] target, String[] labels, final Runnable[] actions) {
    LinearLayout track = new LinearLayout(this);
    track.setOrientation(0);
    track.setPadding(dp(3), dp(3), dp(3), dp(3));
    GradientDrawable tb = new GradientDrawable();
    tb.setColor(KEY); tb.setCornerRadius(dp(12));
    track.setBackground(tb);
    for (int i = 0; i < labels.length; i++) {
      final int idx = i;
      TextView b = new TextView(this);
      b.setText(labels[i]); b.setTextSize(13); b.setGravity(Gravity.CENTER);
      b.setPadding(dp(12), dp(8), dp(12), dp(8));
      b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { actions[idx].run(); } });
      target[i] = b;
      track.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
    }
    return track;
  }

  LinearLayout settingsCard(LinearLayout parent, String heading) {
    TextView h = new TextView(this);
    h.setText(heading); h.setTextSize(13); h.setTextColor(DIM); h.setTypeface(App.FONT_BOLD);
    LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
    hl.setMargins(dp(4), dp(16), dp(4), dp(6));
    parent.addView(h, hl);
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(1);
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(CARD); bg.setCornerRadius(dp(16)); bg.setStroke(dp(1), LINE);
    card.setBackground(bg);
    parent.addView(card, new LinearLayout.LayoutParams(-1, -2));
    return card;
  }

  void render() {
    syncWifiBanner();
    boolean on = Watch.connected;
    link.setText(on ? "Disconnect" : "Connect");
    GradientDrawable lkBg = new GradientDrawable();
    lkBg.setColor(on ? KEY : WOOD); lkBg.setCornerRadius(dp(14));
    link.setBackground(rippleRounded(lkBg, 14)); link.setTextColor(on ? FG : BG);
    if (connDot != null) {
      GradientDrawable dd = new GradientDrawable();
      dd.setShape(GradientDrawable.OVAL);
      boolean bleLive = Watch.activeBle != null && Watch.activeBle.isFresh();
      dd.setColor(on && (Watch.error == null || bleLive) ? WOOD : Watch.error != null ? RED : DIM);
      connDot.setBackground(dd);
    }
    if (bleOnly) {
      KettleBle b = Watch.activeBle;
      if (!on) conn.setText("BLE only \u00b7 Not connected");
      else if (b != null && b.isFresh()) {
        String mac = b.deviceAddress != null && b.deviceAddress.length() > 0 ? " \u00b7 " + b.deviceAddress : "";
        conn.setText("Connected via BLE" + mac);
      } else conn.setText(Watch.error != null ? Watch.error : "Connecting via BLE\u2026");
    } else if (bleFallback && on && Watch.activeBle != null && Watch.activeBle.isFresh()) {
      String mac = Watch.activeBle.deviceAddress != null && Watch.activeBle.deviceAddress.length() > 0 ? " \u00b7 " + Watch.activeBle.deviceAddress : "";
      conn.setText("Connected via BLE fallback" + mac);
    } else {
      conn.setText(!onWifi() ? "Not on Wi-Fi \u00b7 connect to reach kettle" : !on ? "Not connected" : Watch.error != null ? "Can't reach the kettle" : "Connected to " + k.host);
    }
    if (ip != null) {
      boolean bleConn = on && (bleOnly || (bleFallback && Watch.activeBle != null && Watch.activeBle.isFresh()));
      ip.setEnabled(!bleConn);
      ip.setAlpha(bleConn ? 0.45f : 1f);
    }
    if (verLbl != null) {
      String fw = "";
      if (on && Watch.activeBle != null && Watch.activeBle.firmware != null && Watch.activeBle.firmware.length() > 0) fw = Watch.activeBle.firmware;
      else if (on && k.firmware != null && k.firmware.length() > 0) fw = k.firmware;
      verLbl.setText(fw.length() > 0 ? ("v0.4.22 \u00b7 FW " + fw) : "v0.4.22");
    }
    styleSeg(unitBtns, k.celsius ? 0 : 1);
    styleSeg(fmtBtns, is24h() ? 1 : 0);
    String tm = themeMode();
    int tIdx = "light".equals(tm) ? 1 : "dark".equals(tm) ? 2 : 0;
    styleSeg(themeBtns, tIdx);
    if (themeHint != null) themeHint.setText("auto".equals(tm) ? (systemDark() ? "System (Dark)" : "System (Light)") : "");
    styleSwitch(amoledTrack, amoledThumb, amoledOn());
    if (amoledRow != null) amoledRow.setAlpha("light".equals(tm) ? 0.45f : 1f);
    if (monoTrack != null) styleSwitch(monoTrack, monoThumb, monoTemp);
    if (bleTrack != null) styleSwitch(bleTrack, bleThumb, bleFallback);
    if (bleOnlyTrack != null) styleSwitch(bleOnlyTrack, bleOnlyThumb, bleOnly);
    styleSwitch(readyTrack, readyThumb, notifyReadyOn());
    styleSwitch(idleTrack, idleThumb, idleTimeoutOn());
    styleSwitch(notifTrack, notifThumb, statusNotifOn());
    if (punRow != null) {
      boolean unlocked = eggUnlocked();
      punRow.setVisibility(unlocked ? View.VISIBLE : View.GONE);
      if (punDiv != null) punDiv.setVisibility(unlocked ? View.VISIBLE : View.GONE);
      styleSwitch(punTrack, punThumb, funReadyOn());
    }
    if (kettleColorRow != null) {
      boolean cUnlocked = kettleColorUnlocked();
      kettleColorRow.setVisibility(cUnlocked ? View.VISIBLE : View.GONE);
      if (kettleColorDiv != null) kettleColorDiv.setVisibility(cUnlocked ? View.VISIBLE : View.GONE);
      if (kettleColorVal != null) {
        if (kettleColorIdx == Dial.CUSTOM_IDX && customKettleUnlocked()) {
          kettleColorVal.setText("Custom");
        } else {
          int ci = Math.max(0, Math.min(Dial.KETTLE_COLOR_NAMES.length - 1, kettleColorIdx));
          kettleColorVal.setText(Dial.KETTLE_COLOR_NAMES[ci]);
        }
      }
    }
    if (crashLogRow != null) {
      boolean hasCrash = getSharedPreferences("crash", 0).getString("report", null) != null;
      crashLogRow.setVisibility(hasCrash ? View.VISIBLE : View.GONE);
      if (crashLogDiv != null) crashLogDiv.setVisibility(hasCrash ? View.VISIBLE : View.GONE);
    }
    boolean hot = on && k.active();
    heatLabel.setText(busy != null ? busy : !hot ? "Heat" : (k.cooling() ? "Cooling" : k.heating() ? "Heating" : "Holding") + " \u00b7 tap to stop");
    int hfg = hot ? STOP_FG : BTN_FG;
    heatLabel.setTextColor(hfg);
    heatIcon.setImageResource(getResources().getIdentifier(hot ? "stop" : "flame", "drawable", getPackageName()));
    heatIcon.setColorFilter(hfg);
    heatIcon.setVisibility(busy != null ? View.GONE : View.VISIBLE);
    GradientDrawable _hbg = unwrapBg(heat); if (_hbg != null) _hbg.setColor(hot ? RED : WOOD);
    heat.setAlpha(busy != null ? 0.5f : 1);

    if (!on || !canSchedule()) {
      schedCard.setVisibility(View.GONE);
    } else {
      schedCard.setVisibility(View.VISIBLE);
      if (k.schedOn > 0) {
        schedIcon.setColor(WOOD);
        schedIcon.setTime(k.schedHour, k.schedMin);
        schedTitle.setText(fmtTime(k.schedHour, k.schedMin) + " \u00b7 " + fmt(displaySchedC()));
        String sHold = k.hold >= 0 ? (" \u00b7 Hold " + (k.hold == 0 ? "off" : k.hold + "m")) : "";
        schedSub.setText(schedPending ? "Saving\u2026" : (k.schedOn == 2 ? "Daily" : "Once") + sHold);
        schedCard.setAlpha(schedPending ? 0.65f : 1f);
        schedCancel.setVisibility(schedPending ? View.GONE : View.VISIBLE);
      } else {
        schedIcon.setColor(DIM);
        schedIcon.setTime(12, 20);
        schedCard.setAlpha(schedPending ? 0.65f : 1f);
        schedTitle.setText("Add schedule");
        schedSub.setText(schedPending ? "Cancelling\u2026" : "Heat automatically at a set time");
        schedCancel.setVisibility(View.GONE);
      }
    }

    if (!dial.dragging) showGoal();
    if (!on) {
      status.setText("Not connected");
      boolean hasIp = ip != null && ip.getText().toString().trim().length() > 0;
      dial.small = scanning ? "Searching for kettle…" : (hasIp ? "Tap here to connect" : "Tap to find kettle");
      dial.smallAccent = true;
      dial.mode = 0;
      dial.invalidate();
      return;
    }
    dial.smallAccent = false;
    if (shownC != k.celsius) { shownC = k.celsius; showPresets(); if (activeTab == 2) showHistory(); }
    dial.small = Double.isNaN(k.temp) ? "Off base" : "Water " + fmt(k.temp);
    dial.temp = k.temp;
    dial.mode = Watch.error != null || Double.isNaN(k.temp) || k.menu ? 0 : k.heating() ? 1 : k.active() ? 2 : 0;
    if (holdVal != null) {
      View row = (View) holdVal.getParent();
      int defH = getDefaultHold();
      if (row != null) {
        row.setVisibility(View.VISIBLE);
        row.setAlpha(1f);
        row.setEnabled(!holdBusy);
      }
      int hShow = holdBusy && holdPending >= 0 ? holdPending : defH;
      holdVal.setText(hShow < 0 ? "Set" : (hShow == 0 ? "Off" : hShow + " min"));
      holdVal.setTextColor(FG);
    }
    long holdRem = k.holdRemainingMs();
    String holdStatus = holdRem > 0 ? ("Holding \u00b7 " + Kettle.formatHoldLeft(holdRem)) : "Holding";
    String stTxt = k.lost || Watch.error != null ? "No connection" : Double.isNaN(k.temp) ? "Off base" : k.menu ? "In menu" : k.cooling() ? "Cooling" : k.heating() ? "Heating" : k.active() ? holdStatus : k.ready() ? (funReadyOn() ? readyPun : "Ready") : k.state;
    status.setText(stTxt);
  }

  void showSettings(boolean prefs) {
    setNote("");
    settings.setVisibility(prefs ? View.VISIBLE : View.GONE);
    navBar.setVisibility(prefs ? View.GONE : View.VISIBLE);
    if (prefs) {
      tabPrepare.setVisibility(View.GONE);
      tabPresets.setVisibility(View.GONE);
      tabHistory.setVisibility(View.GONE);
      if (wifiWarnActive) showPersistentNote(NO_WIFI_MSG);
    } else {
      switchTab(activeTab);
    }
  }

  void switchTab(int idx) {
    setNote("");
    activeTab = idx;
    settings.setVisibility(View.GONE);
    navBar.setVisibility(View.VISIBLE);
    tabPrepare.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
    if (wifiWarnActive) showPersistentNote(NO_WIFI_MSG);
    tabPresets.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
    tabHistory.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
    for (int i = 0; i < 3; i++) {
      int c = i == idx ? WOOD : DIM;
      navIcons[i].setColorFilter(c);
      navLabels[i].setTextColor(c);
      navLabels[i].setTypeface(i == idx ? App.FONT_BOLD : App.FONT_REG);
    }
    if (idx == 1) showPresetsPage();
    if (idx == 2) showHistory();
  }

  LinearLayout page(LinearLayout root) {
    LinearLayout l = new LinearLayout(this); l.setOrientation(1); root.addView(l, -1, -2); return l;
  }

  void round(Button b, int sizeDp) {
    int d = dp(sizeDp);
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(d, d);
    l.setMargins(dp(8), dp(4), dp(8), dp(4));
    l.gravity = Gravity.CENTER_VERTICAL;
    b.setLayoutParams(l);
    b.setPadding(0, 0, 0, 0);
    b.setMinWidth(0); b.setMinimumWidth(0);
    b.setMinHeight(0); b.setMinimumHeight(0);
    b.setIncludeFontPadding(false);
    b.setLineSpacing(0, 0.92f);
    b.setGravity(Gravity.CENTER);
    GradientDrawable _rbg = unwrapBg(b); if (_rbg != null) { _rbg.setCornerRadius(d); b.setBackground(rippleRounded(_rbg, sizeDp / 2f)); }
    CharSequence t = b.getText();
    if ("\u2212".equals(t) || "+".equals(t)) {
      final boolean isPlus = "+".equals(t);
      final float halfLen = dp(7);
      final float strokeW = dp(2.1f);
      final android.graphics.Paint sp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
      sp.setColor(FG);
      sp.setStyle(android.graphics.Paint.Style.STROKE);
      sp.setStrokeWidth(strokeW);
      sp.setStrokeCap(android.graphics.Paint.Cap.ROUND);
      b.setContentDescription(isPlus ? "Increase temperature" : "Decrease temperature");
      b.setText("");
      b.setForeground(new android.graphics.drawable.Drawable() {
        @Override public void draw(android.graphics.Canvas c) {
          android.graphics.Rect r = getBounds();
          float cx = r.exactCenterX(), cy = r.exactCenterY();
          sp.setColor(FG);
          c.drawLine(cx - halfLen, cy, cx + halfLen, cy, sp);
          if (isPlus) c.drawLine(cx, cy - halfLen, cx, cy + halfLen, sp);
        }
        @Override public void setAlpha(int a) { sp.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { sp.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
      });
    }
  }

  void idle() { ui.post(new Runnable() { public void run() { busy = null; render(); } }); }

  void heatPreset(final double c, final int ph) {
    if (!Watch.connected) { setNote("Connect to the kettle first"); return; }
    Watch.alert = null;
    Watch.touch(MainActivity.this);
    ui.removeCallbacks(commit);
    pending = k.snap(c); edits++; showGoal();
    busy = "Starting\u2026";
    render();
    final int mine = edits;
    exec(new Job() { public String run() throws Exception {
      try {
        if (useBle()) {
          KettleBle b = Watch.activeBle;
          if (b == null || !b.isConnected()) return "Wait for BLE connection first";
          int effH = ph >= 0 ? ph : getDefaultHold();
          b.writeTarget(c);
          if (effH >= 0 && effH != k.hold && b.supportsLegacyCli()) { b.setHold(effH); k.hold = effH; }
          settle(mine);
          return b.sendPower(true) ? null : "BLE power command not available on this firmware";
        }
        int effH = ph >= 0 ? ph : getDefaultHold();
        k.setTarget(c);
        if (effH >= 0 && k.legacy && effH != k.hold) k.setHold(effH);
        settle(mine);
        k.heat();
        return null;
      } finally { idle(); }
    }});
  }

  void heatNow() {
      if (!Watch.connected) { setNote("Connect to the kettle first"); return; }
      Watch.alert = null;
      Watch.touch(MainActivity.this);
      ui.removeCallbacks(commit);
      busy = "Starting\u2026";
      final double first = pending; final int mine = edits;
      exec(new Job() { public String run() throws Exception {
        try {
          if (useBle()) {
            KettleBle b = Watch.activeBle;
            if (b == null || !b.isConnected()) return "Wait for BLE connection first";
            int effH = getDefaultHold();
            if (!Double.isNaN(first)) try { b.writeTarget(first); } finally { settle(mine); }
            if (effH >= 0 && effH != k.hold && b.supportsLegacyCli()) { b.setHold(effH); k.hold = effH; }
            return b.sendPower(true) ? "Heating via BLE" : "BLE power command not available on this firmware";
          }
          int effH = getDefaultHold();
          if (!Double.isNaN(first)) try { k.setTarget(first); } finally { settle(mine); }
          if (effH >= 0 && k.legacy && effH != k.hold) k.setHold(effH);
          k.heat(); k.readStatus(); return "Watching until it switches off";
        } finally { idle(); }
      } });
      watch();
  }

  TextView text(LinearLayout p, String s, int size, int color) {
    TextView t = new TextView(this);
    t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER);
    p.addView(t, -1, -2);
    return t;
  }

  LinearLayout row(LinearLayout p) { LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); p.addView(r, -1, -2); return r; }

  Button button(LinearLayout row, String s, int bg, final Runnable r) {
    Button b = new Button(this);
    b.setText(s); b.setAllCaps(false); b.setTextSize(17); b.setTextColor(bg == WOOD ? BTN_FG : FG);
    GradientDrawable d = new GradientDrawable(); d.setColor(bg); d.setCornerRadius(dp(18));
    b.setBackground(rippleRounded(d, 18)); b.setStateListAnimator(null);
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(58), 1);
    l.setMargins(dp(4), dp(4), dp(4), dp(4));
    row.addView(b, l);
    b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      setNote("");
      if (r != null) r.run();
    }});
    return b;
  }

  void send(final Job j) {
    if (!Watch.connected) { setNote("Connect to the kettle first"); return; }
    Watch.touch(this);
    exec(j);
  }

  Runnable step(final int by) { return new Runnable() { public void run() {
    if (!Watch.connected) { setNote("Connect to the kettle first"); return; }
    choose(k.next(Double.isNaN(pending) ? k.target : pending, by));
  }}; }

  /** Text as Celsius, or NaN (with a message) if it isn't usable. */
  double parse(String text) {
    double v;
    try { v = Double.parseDouble(text.trim().replace(',', '.')); }
    catch (NumberFormatException e) { v = Double.NaN; }
    double c = k.celsius ? v : (v - 32) / 1.8;
    if (!(c >= 40 && c <= 100)) { setNote("Enter a temperature from " + (k.celsius ? "40 to 100 °C" : "104 to 212 °F")); return Double.NaN; }
    return c;
  }

  double pending = Double.NaN; // chosen but not yet confirmed by the kettle
  int edits;
  final Runnable commit = new Runnable() { public void run() {
    final double c = pending; final int mine = edits;
    if (Double.isNaN(c)) return;
    send(new Job() { public String run() throws Exception {
      try {
        if (useBle()) {
          KettleBle b = Watch.activeBle;
          if (b == null || !b.isConnected()) return "Wait for BLE connection first";
          return b.writeTarget(c) ? null : "BLE target write not available on this firmware";
        }
        k.setTarget(c); return null;
      }
      finally { settle(mine); }
    }});
  }};

  void settle(final int mine) {
    ui.post(new Runnable() { public void run() { if (mine == edits) { pending = Double.NaN; showGoal(); } }});
  }

  void showGoal() {
    dial.waiting = !Double.isNaN(pending);
    dial.goal = dial.waiting ? pending : Watch.connected ? k.target : Double.NaN;
    dial.big = Double.isNaN(dial.goal) ? "--" : fmt(dial.goal);
    dial.invalidate();
  }

  void choose(double c) {
    if (!Watch.connected) { setNote("Connect to the kettle first"); return; }
    pending = k.snap(c); edits++;
    if (Math.abs(pending - c) > 0.25) setNote("Closest the kettle accepts: " + fmt(pending));
    Watch.touch(this);
    showGoal();
    ui.removeCallbacks(commit); ui.postDelayed(commit, 250);
  }

  static final String DEFAULTS = "80.0\t\t1\n85.0\t\t1\n93.0\t\t1\n100.0\tBoil\t1\n";

  /** Each preset is {celsius, name, fav("1"|"0")}. Backward compatible with older versions. */
  ArrayList<String[]> presets() {
    SharedPreferences p = getPreferences(0);
    String all = p.getString("list", null);
    if (all == null) {
      all = "";
      for (String c : new String[]{"80.0", "85.0", "93.0", "100.0"})
        all += c + "\t" + p.getString("bname_" + c, c.equals("100.0") ? "Boil" : "") + "\t1\n";
      for (String c : p.getString("presets", "").split(","))
        if (c.length() > 0) all += c + "\t" + p.getString("name_" + c, "") + "\t0\n";
    }
    ArrayList<String[]> list = new ArrayList<String[]>();
    int idx = 0;
    for (String line : all.split("\n")) {
      String[] e = line.split("\t", 4);
      double c;
      try { c = Double.parseDouble(e[0]); } catch (NumberFormatException x) { continue; }
      if (c >= 40 && c <= 100 && list.size() < 8) {
        String name = e.length > 1 ? e[1] : "";
        String fav = e.length > 2 ? e[2] : (idx < 4 ? "1" : "0");
        String holdMin = e.length > 3 ? e[3].trim() : "-1";
        list.add(new String[]{e[0], name, fav, holdMin});
        idx++;
      }
    }
    return list;
  }

  void store(ArrayList<String[]> list) {
    String all = "";
    for (String[] e : list) {
      String name = e[1].replaceAll("\\s+", " ").trim();
      String fav = e.length > 2 ? e[2] : "0";
      String holdMin = e.length > 3 ? e[3] : "-1";
      all += e[0] + "\t" + name + "\t" + fav + "\t" + holdMin + "\n";
    }
    getPreferences(0).edit().putString("list", all).apply();
    showPresets();
    if (activeTab == 1) showPresetsPage();
  }

  static int parseHold(String s) {
    try { return Integer.parseInt(s.trim()); } catch (Exception e) { return -1; }
  }

  int getDefaultHold() {
    SharedPreferences sp = getSharedPreferences("settings", 0);
    if (sp.contains("defaultHold")) return sp.getInt("defaultHold", -1);
    return k.hold >= 0 ? k.hold : -1;
  }

  void setDefaultHold(int min) {
    getSharedPreferences("settings", 0).edit().putInt("defaultHold", min).apply();
  }

  static String fmtHold(int min) {
    if (min < 0) return "Default";
    return min == 0 ? "Off" : min + " min";
  }

  void applyPresetHold(final int hMin) {
    final int effH = hMin >= 0 ? hMin : getDefaultHold();
    if (effH < 0 || !Watch.connected || !canSchedule()) return;
    send(new Job() { public String run() throws Exception {
      if (useBle()) {
        KettleBle b = Watch.activeBle;
        if (b == null || !b.isConnected()) return "Wait for BLE connection first";
        b.setHold(effH); k.hold = effH; return null;
      }
      k.setHold(effH); return null;
    } });
  }

  int countFavs(ArrayList<String[]> list) {
    int n = 0;
    for (String[] e : list) if ("1".equals(e[2])) n++;
    return n;
  }

  /** Shows strictly up to 4 favourite presets in a 2x2 grid on the Prepare page. */
  /** Indices sorted with favourites first, each group hottest to coolest. */
  ArrayList<Integer> sortedPresetIndices(final ArrayList<String[]> list) {
    ArrayList<Integer> order = new ArrayList<Integer>();
    for (int i = 0; i < list.size(); i++) order.add(i);
    java.util.Collections.sort(order, new java.util.Comparator<Integer>() {
      public int compare(Integer a, Integer b) {
        boolean fa = "1".equals(list.get(a)[2]);
        boolean fb = "1".equals(list.get(b)[2]);
        if (fa != fb) return fa ? -1 : 1;
        double ta = Double.parseDouble(list.get(a)[0]);
        double tb = Double.parseDouble(list.get(b)[0]);
        return Double.compare(tb, ta);
      }
    });
    return order;
  }

  void showPresets() {
    favRow.removeAllViews();
    final ArrayList<String[]> list = presets();
    ArrayList<Integer> sorted = sortedPresetIndices(list);
    ArrayList<Integer> favIdx = new ArrayList<Integer>();
    for (int i = 0; i < sorted.size() && favIdx.size() < 4; i++) {
      int idx = sorted.get(i);
      if ("1".equals(list.get(idx)[2])) favIdx.add(idx);
    }
    if (favIdx.size() == 0) {
      for (int i = 0; i < sorted.size() && favIdx.size() < 4; i++) favIdx.add(sorted.get(i));
    }
    if (favIdx.size() == 0) {
      TextView empty = new TextView(this);
      empty.setText("No favourites yet \u2014 open Presets to add one");
      empty.setTextSize(13); empty.setTextColor(DIM); empty.setGravity(Gravity.CENTER);
      empty.setPadding(0, dp(14), 0, dp(14));
      favRow.addView(empty, new LinearLayout.LayoutParams(-1, -2));
      return;
    }
    LinearLayout r = null;
    for (int kIdx = 0; kIdx < favIdx.size(); kIdx++) {
      if (kIdx % 2 == 0) {
        r = new LinearLayout(this);
        r.setOrientation(0);
        favRow.addView(r, -1, -2);
      }
      final int at = favIdx.get(kIdx);
      final double c = Double.parseDouble(list.get(at)[0]);
      final int ph = parseHold(list.get(at)[3]);
      String hTag = ph < 0 ? "" : (ph == 0 ? "Hold off" : "Hold " + ph + "m");
      Chip b = new Chip(this, list.get(at)[1], fmt(c), hTag, CARD);
      int chipH = Math.round(usableHeightPx() / getResources().getDisplayMetrics().density) >= 820 ? 60 : 56;
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(chipH), 1);
      l.setMargins(kIdx % 2 == 0 ? 0 : dp(4), dp(4), kIdx % 2 == 1 ? 0 : dp(4), dp(4));
      r.addView(b, l);
      b.playListener = new Chip.PlayListener() { public void onPlay() {
        setNote(""); heatPreset(c, ph);
      }};
      b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        setNote(""); choose(c); applyPresetHold(ph);
      }});
      b.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { edit(at); return true; } });
    }
    if (favIdx.size() % 2 == 1 && r != null) {
      int chipH = Math.round(usableHeightPx() / getResources().getDisplayMetrics().density) >= 820 ? 60 : 56;
      LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(chipH), 1);
      sp.setMargins(dp(4), dp(4), 0, dp(4));
      r.addView(new View(this), sp);
    }
  }

  /** Wraps a list card so swiping left reveals Delete and removes it past the threshold. */
  FrameLayout swipeWrap(final View card, final Runnable onDelete) {
    final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
    final FrameLayout delBg = new FrameLayout(this);
    GradientDrawable dbg = new GradientDrawable();
    dbg.setColor(CANC_BG);
    dbg.setCornerRadius(dp(16));
    delBg.setBackground(dbg);
    delBg.setVisibility(View.INVISIBLE);

    final TextView delLbl = new TextView(this);
    delLbl.setText("Delete");
    delLbl.setTextSize(14);
    delLbl.setTextColor(CANC_FG);
    delLbl.setTypeface(App.FONT_BOLD);
    delLbl.setAlpha(0.35f);
    final FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
    dlp.setMargins(0, 0, dp(22), 0);
    delBg.addView(delLbl, dlp);

    final FrameLayout wrap = new FrameLayout(this) {
      float downX, downY;
      boolean swiping;
      int side;

      void alignLabel(float tx) {
        int want = tx > 0f ? -1 : 1;
        if (want != side) {
          side = want;
          if (want < 0) {
            dlp.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
            dlp.setMargins(dp(22), 0, 0, 0);
          } else {
            dlp.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
            dlp.setMargins(0, 0, dp(22), 0);
          }
          delLbl.setLayoutParams(dlp);
        }
      }

      @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
          downX = e.getRawX(); downY = e.getRawY(); swiping = false;
        } else if (a == MotionEvent.ACTION_MOVE) {
          float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
          if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.35f) {
            swiping = true;
            alignLabel(dx);
            delBg.setVisibility(View.VISIBLE);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            return true;
          }
        }
        return false;
      }

      @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_MOVE) {
          float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
          if (!swiping && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.35f) {
            swiping = true;
            delBg.setVisibility(View.VISIBLE);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
          }
          if (swiping) {
            alignLabel(dx);
            card.setTranslationX(dx);
            delBg.setVisibility(Math.abs(dx) > 1f ? View.VISIBLE : View.INVISIBLE);
            float p = Math.min(1f, Math.abs(dx) / Math.max(1f, dp(96)));
            delLbl.setAlpha(0.35f + 0.65f * p);
            return true;
          }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
          if (swiping) {
            swiping = false;
            float tx = card.getTranslationX();
            float threshold = Math.max(dp(96), getWidth() * 0.34f);
            if (a == MotionEvent.ACTION_UP && Math.abs(tx) >= threshold) {
              float endX = tx > 0f ? getWidth() : -getWidth();
              card.animate().translationX(endX).alpha(0f).setDuration(180).withEndAction(new Runnable() {
                public void run() { onDelete.run(); }
              }).start();
            } else {
              card.animate().translationX(0f).setDuration(180).withEndAction(new Runnable() {
                public void run() { delBg.setVisibility(View.INVISIBLE); }
              }).start();
              delLbl.animate().alpha(0.35f).setDuration(180).start();
            }
            return true;
          }
        }
        return super.onTouchEvent(e);
      }
    };

    wrap.setClipChildren(true);
    wrap.addView(delBg, new FrameLayout.LayoutParams(-1, -1));
    wrap.addView(card, new FrameLayout.LayoutParams(-1, -2));
    return wrap;
  }

  /** Renders the full Presets management tab. */
  void showPresetsPage() {
    presetList.removeAllViews();
    final ArrayList<String[]> list = presets();
    ArrayList<Integer> order = sortedPresetIndices(list);
    for (int i = 0; i < order.size(); i++) {
      final int at = order.get(i);
      final String[] e = list.get(at);
      final double c = Double.parseDouble(e[0]);
      final boolean isFav = "1".equals(e[2]);

      LinearLayout card = new LinearLayout(this);
      card.setOrientation(0);
      card.setGravity(Gravity.CENTER_VERTICAL);
      card.setPadding(dp(14), dp(12), dp(12), dp(12));
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(CARD);
      bg.setStroke(dp(1), isFav ? FAV_LINE : LINE);
      bg.setCornerRadius(dp(16));
      card.setClickable(true);
      card.setBackground(rippleRounded(bg, 16));

      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, dp(4), 0, dp(6));

      ImageView star = new ImageView(this);
      star.setImageResource(getResources().getIdentifier(isFav ? "star_filled" : "nav_presets", "drawable", getPackageName()));
      if (!isFav) star.setColorFilter(DIM);
      star.setPadding(dp(4), dp(4), dp(10), dp(4));
      star.setContentDescription(isFav ? "Remove from favourites" : "Add to favourites");
      star.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        ArrayList<String[]> cur = presets();
        boolean nowFav = "1".equals(cur.get(at)[2]);
        if (!nowFav && countFavs(cur) >= 4) {
          setNote("Only 4 favourites fit on Prepare. Unstar one first.");
          return;
        }
        cur.get(at)[2] = nowFav ? "0" : "1";
        store(cur);
      }});
      card.addView(star, new LinearLayout.LayoutParams(dp(36), dp(36)));

      LinearLayout info = new LinearLayout(this);
      info.setOrientation(1);
      TextView t1 = new TextView(this);
      t1.setText(e[1].length() > 0 ? e[1] : "Preset " + (i + 1));
      t1.setTextSize(15); t1.setTextColor(FG); t1.setTypeface(App.FONT_BOLD);
      TextView t2 = new TextView(this);
      int eHold = parseHold(e.length > 3 ? e[3] : "-1");
      String hTag = eHold >= 0 ? (" \u00b7 Hold " + (eHold == 0 ? "off" : eHold + "m")) : "";
      t2.setText((isFav ? "Favourite" : "Tap to edit") + hTag);
      t2.setTextSize(12); t2.setTextColor(isFav ? WOOD : DIM);
      info.addView(t1); info.addView(t2);
      card.addView(info, new LinearLayout.LayoutParams(0, -2, 1));

      TextView tempTv = new TextView(this);
      tempTv.setText(fmt(c));
      tempTv.setTextSize(20); tempTv.setTextColor(FG); tempTv.setTypeface(App.FONT_BOLD);
      tempTv.setPadding(dp(8), 0, dp(6), 0);
      card.addView(tempTv);

      card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        setNote(""); edit(at);
      }});

      LinearLayout rowWrap = new LinearLayout(this);
      rowWrap.setOrientation(0);
      rowWrap.setBaselineAligned(false);
      rowWrap.addView(card, new LinearLayout.LayoutParams(0, -2, 1));

      final int pHold = eHold;
      FrameLayout playBtn = new FrameLayout(this);
      GradientDrawable pBg = new GradientDrawable();
      pBg.setColor(WOOD);
      pBg.setCornerRadius(dp(16));
      playBtn.setClickable(true);
      playBtn.setBackground(rippleRounded(pBg, 16));
      playBtn.setMinimumWidth(dp(54));
      playBtn.setMinimumHeight(dp(48));
      playBtn.setContentDescription("Start heating " + (e[1].length() > 0 ? e[1] : fmt(c)));
      ImageView playIc = new ImageView(this);
      playIc.setImageResource(getResources().getIdentifier("play", "drawable", getPackageName()));
      playIc.setColorFilter(BTN_FG);
      playBtn.addView(playIc, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
      playBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        switchTab(0);
        heatPreset(c, pHold);
      }});
      LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(dp(54), -1);
      pbLp.setMargins(dp(8), 0, 0, 0);
      rowWrap.addView(playBtn, pbLp);

      presetList.addView(swipeWrap(rowWrap, new Runnable() { public void run() {
        ArrayList<String[]> cur = presets();
        if (at >= 0 && at < cur.size()) { cur.remove(at); store(cur); setNote("Preset deleted"); }
      }}), clp);
    }
  }

  /** Renders the History tab showing start temp, set temp, and time to reach target. */
  void showHistory() {
    historyList.removeAllViews();
    ArrayList<History.Entry> runs = History.load(this);
    histClear.setVisibility(runs.size() > 0 ? View.VISIBLE : View.GONE);

    if (runs.size() == 0) {
      LinearLayout empty = new LinearLayout(this);
      empty.setOrientation(1);
      empty.setGravity(Gravity.CENTER);
      empty.setPadding(dp(24), dp(64), dp(24), dp(24));
      ImageView ic = new ImageView(this);
      ic.setImageResource(getResources().getIdentifier("nav_history", "drawable", getPackageName()));
      ic.setColorFilter(DIM);
      ic.setAlpha(0.5f);
      empty.addView(ic, new LinearLayout.LayoutParams(dp(44), dp(44)));
      TextView t1 = new TextView(this);
      t1.setText("No heating history yet");
      t1.setTextSize(16); t1.setTextColor(FG); t1.setGravity(Gravity.CENTER);
      t1.setPadding(0, dp(12), 0, dp(4));
      TextView t2 = new TextView(this);
      t2.setText("Start a brew from Prepare to log start temperature, set temperature, and how long it took.");
      t2.setTextSize(13); t2.setTextColor(DIM); t2.setGravity(Gravity.CENTER);
      empty.addView(t1); empty.addView(t2);
      historyList.addView(empty, -1, -2);
      return;
    }

    final SimpleDateFormat df = new SimpleDateFormat(is24h() ? "MMM d \u00b7 HH:mm" : "MMM d \u00b7 h:mm a", Locale.getDefault());
    for (final History.Entry e : runs) {
      final boolean done = "Completed".equalsIgnoreCase(e.outcome);
      LinearLayout card = new LinearLayout(this);
      card.setOrientation(0);
      card.setGravity(Gravity.CENTER_VERTICAL);
      card.setPadding(dp(16), dp(14), dp(16), dp(14));
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(CARD);
      bg.setStroke(dp(1), LINE);
      bg.setCornerRadius(dp(16));
      card.setBackground(bg);

      LinearLayout left = new LinearLayout(this);
      left.setOrientation(1);
      TextView temps = new TextView(this);
      temps.setText(fmt(e.startC) + "  \u2192  " + fmt(e.targetC));
      temps.setTextSize(18); temps.setTextColor(FG); temps.setTypeface(App.FONT_BOLD);
      TextView meta = new TextView(this);
      meta.setText(e.outcome + " \u00b7 " + df.format(new Date(e.when)));
      meta.setTextSize(12); meta.setTextColor(done ? DIM : CORAL);
      meta.setPadding(0, dp(2), 0, 0);
      left.addView(temps); left.addView(meta);
      card.addView(left, new LinearLayout.LayoutParams(0, -2, 1));

      TextView dur = new TextView(this);
      dur.setText(History.fmtDuration(e.seconds));
      dur.setTextSize(14); dur.setTextColor(done ? WOOD : DIM); dur.setTypeface(App.FONT_BOLD);
      dur.setPadding(dp(12), dp(6), dp(12), dp(6));
      GradientDrawable db = new GradientDrawable();
      db.setColor(done ? DUR_BG : KEY);
      db.setCornerRadius(dp(12));
      dur.setBackground(db);
      card.addView(dur, -2, -2);

      card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showRunDetail(e); } });
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, dp(4), 0, dp(6));
      historyList.addView(swipeWrap(card, new Runnable() { public void run() {
        History.remove(MainActivity.this, e.when); showHistory(); setNote("History entry deleted");
      }}), clp);
    }
  }

  void showRunDetail(History.Entry e) {
    final boolean done = "Completed".equalsIgnoreCase(e.outcome);
    SimpleDateFormat df = new SimpleDateFormat(is24h() ? "MMM d, yyyy \u00b7 HH:mm" : "MMM d, yyyy \u00b7 h:mm a", Locale.getDefault());
    LinearLayout box = new LinearLayout(this); box.setOrientation(1);
    final Dialog d = bottomSheet(box);

    LinearLayout hdr = row(box);
    TextView title = new TextView(this);
    title.setText(fmt(e.startC) + "  \u2192  " + fmt(e.targetC));
    title.setTextSize(20); title.setTextColor(FG); title.setTypeface(App.FONT_BOLD);
    hdr.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

    TextView badge = new TextView(this);
    badge.setText(e.outcome);
    badge.setTextSize(12); badge.setTypeface(App.FONT_BOLD);
    badge.setTextColor(done ? DUR_FG : CANC_FG);
    badge.setPadding(dp(10), dp(5), dp(10), dp(5));
    GradientDrawable bbg = new GradientDrawable();
    bbg.setColor(done ? DUR_BG : CANC_BG);
    bbg.setCornerRadius(dp(12));
    badge.setBackground(bbg);
    hdr.addView(badge, -2, -2);

    TextView sub = text(box, df.format(new Date(e.when)), 12, DIM);
    sub.setGravity(Gravity.LEFT);
    sub.setPadding(0, dp(2), 0, dp(12));

    // Stats strip
    LinearLayout stats = new LinearLayout(this);
    stats.setOrientation(0);
    GradientDrawable sbg = new GradientDrawable(); sbg.setColor(BG); sbg.setCornerRadius(dp(14));
    stats.setBackground(sbg); stats.setPadding(dp(8), dp(10), dp(8), dp(10));
    String[][] cols = {
      {"Start", fmt(e.startC)},
      {"Target", fmt(e.targetC)},
      {done ? "Time to target" : "Ran for", History.fmtDuration(e.seconds)}
    };
    for (String[] col : cols) {
      LinearLayout cell = new LinearLayout(this); cell.setOrientation(1); cell.setGravity(Gravity.CENTER);
      TextView lbl = new TextView(this); lbl.setText(col[0]); lbl.setTextSize(11); lbl.setTextColor(DIM); lbl.setGravity(Gravity.CENTER);
      TextView val = new TextView(this); val.setText(col[1]); val.setTextSize(16); val.setTextColor(FG); val.setTypeface(App.FONT_BOLD); val.setGravity(Gravity.CENTER);
      cell.addView(lbl); cell.addView(val);
      stats.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
    }
    box.addView(stats, -1, -2);

    BoilChart chart = new BoilChart(this, e.curve, e.targetC, k.celsius);
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
    clp.setMargins(0, dp(12), 0, dp(8));
    box.addView(chart, clp);

    button(row(box), "Close", KEY, new Runnable() { public void run() { d.dismiss(); } });
    showSheet(d);
  }

  EditText field(LinearLayout p, String hint, String value) {
    EditText e = new EditText(this);
    e.setSingleLine(); e.setHint(hint); e.setText(value);
    styleAccentEditText(e);
    e.setTextColor(FG); e.setHintTextColor(DIM); e.setTextSize(15);
    e.setPadding(dp(14), dp(11), dp(14), dp(11));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(KEY); bg.setCornerRadius(dp(12));
    e.setBackground(bg);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.setMargins(0, dp(4), 0, dp(10));
    p.addView(e, lp);
    return e;
  }

  void edit(final int at) {
    final ArrayList<String[]> list = presets();
    LinearLayout box = new LinearLayout(this); box.setOrientation(1);
    final Dialog dlg = bottomSheet(box);

    // Header row: title + circular close X
    LinearLayout head = new LinearLayout(this);
    head.setOrientation(0); head.setGravity(Gravity.CENTER_VERTICAL);
    head.setPadding(0, 0, 0, dp(12));
    TextView title = new TextView(this);
    title.setText("Edit preset"); title.setTextSize(20); title.setTextColor(FG); title.setTypeface(App.FONT_BOLD);
    head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    box.addView(head, -1, -2);

    TextView nLbl = new TextView(this);
    nLbl.setText("Name"); nLbl.setTextSize(12); nLbl.setTextColor(DIM); nLbl.setTypeface(App.FONT_BOLD);
    box.addView(nLbl, -2, -2);
    final EditText name = field(box, "Optional label (e.g. Coffee)", list.get(at)[1]);
    name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);

    double c = Double.parseDouble(list.get(at)[0]);
    final double[] tempChoice = {c};
    LinearLayout tRow = new LinearLayout(this);
    tRow.setOrientation(0); tRow.setGravity(Gravity.CENTER_VERTICAL);
    tRow.setPadding(dp(14), dp(11), dp(14), dp(11));
    GradientDrawable tRowBg = new GradientDrawable();
    tRowBg.setColor(BG); tRowBg.setCornerRadius(dp(14)); tRowBg.setStroke(dp(1), LINE);
    tRow.setClickable(true); tRow.setBackground(rippleRounded(tRowBg, 14));
    LinearLayout tCol = new LinearLayout(this); tCol.setOrientation(1);
    TextView tLbl = new TextView(this);
    tLbl.setText("Temperature"); tLbl.setTextSize(14); tLbl.setTextColor(FG);
    tCol.addView(tLbl, -2, -2);
    TextView tSub = new TextView(this);
    tSub.setText("Tap to adjust"); tSub.setTextSize(11); tSub.setTextColor(DIM);
    tCol.addView(tSub, -2, -2);
    tRow.addView(tCol, new LinearLayout.LayoutParams(0, -2, 1));
    final TextView tPill = new TextView(this);
    tPill.setText(fmt(tempChoice[0])); tPill.setTextSize(13); tPill.setTextColor(FG); tPill.setTypeface(App.FONT_BOLD);
    tPill.setPadding(dp(12), dp(6), dp(12), dp(6));
    GradientDrawable tpBg = new GradientDrawable(); tpBg.setColor(KEY); tpBg.setCornerRadius(dp(10));
    tPill.setBackground(tpBg);
    tRow.addView(tPill, -2, -2);
    ImageView tEdit = new ImageView(this);
    tEdit.setImageResource(getResources().getIdentifier("edit", "drawable", getPackageName()));
    tEdit.setColorFilter(DIM);
    LinearLayout.LayoutParams teLp = new LinearLayout.LayoutParams(dp(16), dp(16));
    teLp.setMargins(dp(8), 0, 0, 0);
    tRow.addView(tEdit, teLp);
    tRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      pickTemp(tempChoice[0], false, new TempCallback() { public void picked(double pickedC) {
        tempChoice[0] = pickedC;
        tPill.setText(fmt(pickedC));
      }});
    }});
    LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(-1, -2);
    trLp.setMargins(0, dp(4), 0, dp(8));
    box.addView(tRow, trLp);

    // Per-preset Hold duration selector
    final int[] holdChoice = {parseHold(list.get(at).length > 3 ? list.get(at)[3] : "-1")};
    LinearLayout hRow = new LinearLayout(this);
    hRow.setOrientation(0); hRow.setGravity(Gravity.CENTER_VERTICAL);
    hRow.setPadding(dp(14), dp(11), dp(14), dp(11));
    GradientDrawable hRowBg = new GradientDrawable();
    hRowBg.setColor(BG); hRowBg.setCornerRadius(dp(14)); hRowBg.setStroke(dp(1), LINE);
    hRow.setClickable(true); hRow.setBackground(rippleRounded(hRowBg, 14));
    LinearLayout hCol = new LinearLayout(this); hCol.setOrientation(1);
    TextView hLbl = new TextView(this);
    hLbl.setText("Hold duration"); hLbl.setTextSize(14); hLbl.setTextColor(FG);
    hCol.addView(hLbl, -2, -2);
    TextView hSub = new TextView(this);
    hSub.setText("Applied when tapping this preset"); hSub.setTextSize(11); hSub.setTextColor(DIM);
    hCol.addView(hSub, -2, -2);
    hRow.addView(hCol, new LinearLayout.LayoutParams(0, -2, 1));
    final TextView hPill = new TextView(this);
    hPill.setText(fmtHold(holdChoice[0])); hPill.setTextSize(13); hPill.setTextColor(FG); hPill.setTypeface(App.FONT_BOLD);
    hPill.setPadding(dp(12), dp(6), dp(12), dp(6));
    GradientDrawable hpBg = new GradientDrawable(); hpBg.setColor(KEY); hpBg.setCornerRadius(dp(10));
    hPill.setBackground(hpBg);
    hRow.addView(hPill, -2, -2);
    final int[] holdSteps = {-1, 0, 15, 30, 45, 60};
    hRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      int pos = 0;
      for (int i = 0; i < holdSteps.length; i++) if (holdSteps[i] == holdChoice[0]) pos = i;
      holdChoice[0] = holdSteps[(pos + 1) % holdSteps.length];
      hPill.setText(fmtHold(holdChoice[0]));
    }});
    LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(-1, -2);
    hrLp.setMargins(0, dp(2), 0, dp(8));
    box.addView(hRow, hrLp);

    // Schedule this temperature action row
    LinearLayout when = new LinearLayout(this);
    when.setOrientation(0); when.setGravity(Gravity.CENTER_VERTICAL);
    when.setPadding(dp(14), dp(12), dp(14), dp(12));
    GradientDrawable wBg = new GradientDrawable();
    wBg.setColor(BG); wBg.setCornerRadius(dp(14)); wBg.setStroke(dp(1), LINE);
    when.setClickable(true); when.setBackground(rippleRounded(wBg, 14));
    ImageView wIc = new ImageView(this);
    wIc.setImageResource(getResources().getIdentifier("clock", "drawable", getPackageName()));
    wIc.setColorFilter(WOOD);
    LinearLayout.LayoutParams wiLp = new LinearLayout.LayoutParams(dp(18), dp(18));
    wiLp.setMargins(0, 0, dp(10), 0);
    when.addView(wIc, wiLp);
    TextView wTxt = new TextView(this);
    wTxt.setText("Schedule this temperature"); wTxt.setTextSize(14); wTxt.setTextColor(FG);
    when.addView(wTxt, new LinearLayout.LayoutParams(0, -2, 1));
    TextView wArr = new TextView(this);
    wArr.setText("\u203a"); wArr.setTextSize(20); wArr.setTextColor(DIM);
    when.addView(wArr, -2, -2);
    when.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      dlg.dismiss(); schedule(tempChoice[0], holdChoice[0]);
    }});
    LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-1, -2);
    wl.setMargins(0, dp(4), 0, dp(16));
    box.addView(when, wl);

    // Bottom actions: Delete (danger pill) + Save (primary WOOD button)
    LinearLayout actions = new LinearLayout(this);
    actions.setOrientation(0);
    TextView del = new TextView(this);
    del.setText("Delete"); del.setTextSize(15); del.setTextColor(CANC_FG);
    del.setTypeface(App.FONT_BOLD); del.setGravity(Gravity.CENTER);
    GradientDrawable dBg = new GradientDrawable(); dBg.setColor(CANC_BG); dBg.setCornerRadius(dp(16));
    del.setClickable(true); del.setBackground(rippleRounded(dBg, 16));
    del.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      dlg.dismiss();
      list.remove(at); store(list); setNote("Preset deleted");
    }});
    LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(0, dp(52), 1);
    delLp.setMargins(0, 0, dp(6), 0);
    actions.addView(del, delLp);

    TextView save = new TextView(this);
    save.setText("Save"); save.setTextSize(15); save.setTextColor(BTN_FG);
    save.setTypeface(App.FONT_BOLD); save.setGravity(Gravity.CENTER);
    GradientDrawable sBg = new GradientDrawable(); sBg.setColor(WOOD); sBg.setCornerRadius(dp(16));
    save.setClickable(true); save.setBackground(rippleRounded(sBg, 16));
    save.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      list.get(at)[0] = Double.toString(tempChoice[0]);
      list.get(at)[1] = name.getText().toString().replace('\t', ' ').trim();
      list.get(at)[3] = Integer.toString(holdChoice[0]);
      store(list);
      dlg.dismiss();
    }});
    LinearLayout.LayoutParams savLp = new LinearLayout.LayoutParams(0, dp(52), 2);
    savLp.setMargins(dp(6), 0, 0, 0);
    actions.addView(save, savLp);
    box.addView(actions, -1, -2);

    showSheet(dlg);
  }

  void confirmReset() {
    LinearLayout box = new LinearLayout(this); box.setOrientation(1);
    final Dialog d = bottomSheet(box);
    TextView title = text(box, "Reset presets?", 19, FG);
    title.setTypeface(App.FONT_BOLD);
    TextView sub = text(box, "This restores 80, 85, 93 and Boil (100\u00b0C) and removes all other presets and names.", 14, DIM);
    sub.setPadding(0, dp(8), 0, dp(18));
    LinearLayout actions = row(box);
    Button yes = button(actions, "Reset", RED, new Runnable() { public void run() {
      d.dismiss();
      getPreferences(0).edit().putString("list", DEFAULTS).apply();
      showPresets(); if (activeTab == 1) showPresetsPage(); setNote("Presets reset");
    }});
    yes.setTextColor(FG);
    button(actions, "Cancel", KEY, new Runnable() { public void run() { d.dismiss(); }});
    showSheet(d);
  }

  void showKettleColorPicker() {
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(1);
    box.setPadding(dp(20), dp(14), dp(20), dp(20));

    TextView title = new TextView(this);
    title.setText("Kettle colour");
    title.setTextSize(19); title.setTextColor(FG); title.setTypeface(App.FONT_BOLD);
    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, -2);
    tLp.setMargins(0, 0, 0, dp(10));
    box.addView(title, tLp);

    ScrollView sv = new ScrollView(this);
    LinearLayout list = new LinearLayout(this);
    list.setOrientation(1);
    sv.addView(list, new FrameLayout.LayoutParams(-1, -2));

    final Dialog d = bottomSheet(box);
    final int kbId = getResources().getIdentifier("kettle_body", "drawable", getPackageName());
    final int kaId = getResources().getIdentifier("kettle_accent", "drawable", getPackageName());
    final int koId = getResources().getIdentifier("kettle_outline", "drawable", getPackageName());
    final int bgLum = (int) (0.299 * ((BG >> 16) & 255) + 0.587 * ((BG >> 8) & 255) + 0.114 * (BG & 255));

    for (int i = 0; i < Dial.KETTLE_COLOR_NAMES.length; i++) {
      final int idx = i;
      boolean sel = (idx == kettleColorIdx);
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(0); row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(dp(12), dp(10), dp(12), dp(10));
      GradientDrawable rbg = new GradientDrawable();
      rbg.setCornerRadius(dp(12));
      rbg.setColor(sel ? KEY : 0x00000000);
      row.setClickable(true);
      row.setBackground(rippleRounded(rbg, 12));

      FrameLayout swatch = new FrameLayout(this);
      int bCol = idx == 0 ? WOOD : Dial.KETTLE_BODY[idx];
      int hCol = idx == 0 ? WOOD : Dial.KETTLE_HANDLE[idx];
      int outCol = 0;
      if (idx > 0) {
        if (bgLum < 128) outCol = Dial.KETTLE_OUTLINE[idx];
        else {
          int lum = (int) (0.299 * ((bCol >> 16) & 255) + 0.587 * ((bCol >> 8) & 255) + 0.114 * (bCol & 255));
          if (lum > 200) outCol = 0x44000000;
        }
      }
      if (outCol != 0 && koId != 0) {
        ImageView ov = new ImageView(this);
        ov.setImageDrawable(getResources().getDrawable(koId, null).mutate());
        ov.setColorFilter(outCol, android.graphics.PorterDuff.Mode.SRC_IN);
        swatch.addView(ov, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
      }
      if (kbId != 0) {
        ImageView bv = new ImageView(this);
        bv.setImageDrawable(getResources().getDrawable(kbId, null).mutate());
        bv.setColorFilter(bCol, android.graphics.PorterDuff.Mode.SRC_IN);
        swatch.addView(bv, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
      }
      if (kaId != 0) {
        ImageView hv = new ImageView(this);
        hv.setImageDrawable(getResources().getDrawable(kaId, null).mutate());
        hv.setColorFilter(hCol, android.graphics.PorterDuff.Mode.SRC_IN);
        swatch.addView(hv, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
      }
      LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(44), dp(44));
      swLp.setMargins(0, 0, dp(12), 0);
      row.addView(swatch, swLp);

      TextView name = new TextView(this);
      name.setText(Dial.KETTLE_COLOR_NAMES[idx]);
      name.setTextSize(15);
      name.setTextColor(sel ? WOOD : FG);
      name.setTypeface(sel ? App.FONT_BOLD : App.FONT_REG);
      row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

      if (sel) {
        TextView dot = new TextView(this);
        dot.setText("✓");
        dot.setTextSize(16); dot.setTextColor(WOOD); dot.setTypeface(App.FONT_BOLD);
        row.addView(dot, -2, -2);
      }

      row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        kettleColorIdx = idx;
        getSharedPreferences("settings", 0).edit().putInt("kettleColorIdx", idx).apply();
        if (dial != null) dial.invalidate();
        render();
        d.dismiss();
      }});
      LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
      rl.setMargins(0, 0, 0, dp(2));
      list.addView(row, rl);
    }

    if (customKettleUnlocked()) {
      boolean sel = (kettleColorIdx == Dial.CUSTOM_IDX);
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(0); row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(dp(12), dp(10), dp(12), dp(10));
      GradientDrawable rbg = new GradientDrawable();
      rbg.setCornerRadius(dp(12));
      rbg.setColor(sel ? KEY : 0x00000000);
      row.setClickable(true);
      row.setBackground(rippleRounded(rbg, 12));

      FrameLayout swatch = new FrameLayout(this);
      int bCol = Dial.customBody;
      int hCol = Dial.customHandle == 0 ? Dial.customBody : Dial.customHandle;
      int outCol = Dial.outlineFor(bCol, BG);
      if (outCol != 0 && koId != 0) {
        ImageView ov = new ImageView(this);
        ov.setImageDrawable(getResources().getDrawable(koId, null).mutate());
        ov.setColorFilter(outCol, android.graphics.PorterDuff.Mode.SRC_IN);
        swatch.addView(ov, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
      }
      if (kbId != 0) {
        ImageView bv = new ImageView(this);
        bv.setImageDrawable(getResources().getDrawable(kbId, null).mutate());
        bv.setColorFilter(bCol, android.graphics.PorterDuff.Mode.SRC_IN);
        swatch.addView(bv, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
      }
      if (kaId != 0) {
        ImageView hv = new ImageView(this);
        hv.setImageDrawable(getResources().getDrawable(kaId, null).mutate());
        hv.setColorFilter(hCol, android.graphics.PorterDuff.Mode.SRC_IN);
        swatch.addView(hv, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
      }
      LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(44), dp(44));
      swLp.setMargins(0, 0, dp(12), 0);
      row.addView(swatch, swLp);

      LinearLayout col = new LinearLayout(this); col.setOrientation(1);
      TextView nm = new TextView(this);
      nm.setText("Fellow Designer"); nm.setTextSize(15);
      nm.setTextColor(sel ? WOOD : FG);
      nm.setTypeface(sel ? App.FONT_BOLD : App.FONT_REG);
      col.addView(nm, -2, -2);
      TextView sb = new TextView(this);
      sb.setText("Curated body & accent palette"); sb.setTextSize(12); sb.setTextColor(DIM);
      col.addView(sb, -2, -2);
      row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));

      TextView editTxt = new TextView(this);
      editTxt.setText(sel ? "Edit" : "Choose");
      editTxt.setTextSize(13); editTxt.setTextColor(WOOD); editTxt.setTypeface(App.FONT_BOLD);
      row.addView(editTxt, -2, -2);

      row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        d.dismiss();
        showCustomKettleColorPicker();
      }});
      LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
      rl.setMargins(0, dp(4), 0, dp(2));
      list.addView(row, rl);
    }

    int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.58f);
    box.addView(sv, new LinearLayout.LayoutParams(-1, maxH));
    showSheet(d);
  }

  void showCustomKettleColorPicker() {
    final int[] selBody = { Dial.customBody };
    final int[] selHandle = { Dial.customHandle };

    LinearLayout box = new LinearLayout(this);
    box.setOrientation(1);
    box.setPadding(dp(20), dp(12), dp(20), dp(18));

    TextView title = new TextView(this);
    title.setText("Fellow Designer");
    title.setTextSize(19); title.setTextColor(FG); title.setTypeface(App.FONT_BOLD);
    box.addView(title, -1, -2);

    TextView sub = new TextView(this);
    sub.setText("Fellow-inspired matte bodies & natural accents");
    sub.setTextSize(12); sub.setTextColor(DIM);
    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
    slp.setMargins(0, dp(2), 0, dp(10));
    box.addView(sub, slp);

    final int kbId = getResources().getIdentifier("kettle_body", "drawable", getPackageName());
    final int kaId = getResources().getIdentifier("kettle_accent", "drawable", getPackageName());
    final int koId = getResources().getIdentifier("kettle_outline", "drawable", getPackageName());

    final FrameLayout preview = new FrameLayout(this);
    GradientDrawable pvBg = new GradientDrawable();
    pvBg.setColor(BG); pvBg.setCornerRadius(dp(16)); pvBg.setStroke(dp(1), LINE);
    preview.setBackground(pvBg);
    final ImageView pvOut = new ImageView(this);
    final ImageView pvBody = new ImageView(this);
    final ImageView pvAcc = new ImageView(this);
    if (koId != 0) preview.addView(pvOut, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));
    if (kbId != 0) preview.addView(pvBody, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));
    if (kaId != 0) preview.addView(pvAcc, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));
    LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(-1, dp(110));
    pvLp.setMargins(0, 0, 0, dp(10));
    box.addView(preview, pvLp);

    final TextView pickedLbl = new TextView(this);
    pickedLbl.setTextSize(12); pickedLbl.setTextColor(DIM); pickedLbl.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
    plp.setMargins(0, 0, 0, dp(10));
    box.addView(pickedLbl, plp);

    final View[] bodyViews = new View[Dial.CUSTOM_BODY_COLORS.length];
    final View[] accViews = new View[Dial.CUSTOM_ACCENT_COLORS.length];

    final Runnable syncPreview = new Runnable() { public void run() {
      int bCol = selBody[0];
      int hCol = selHandle[0] == 0 ? bCol : selHandle[0];
      int outCol = Dial.outlineFor(bCol, BG);
      if (koId != 0) {
        if (outCol != 0) {
          pvOut.setVisibility(View.VISIBLE);
          pvOut.setImageDrawable(getResources().getDrawable(koId, null).mutate());
          pvOut.setColorFilter(outCol, android.graphics.PorterDuff.Mode.SRC_IN);
        } else pvOut.setVisibility(View.GONE);
      }
      if (kbId != 0) {
        pvBody.setImageDrawable(getResources().getDrawable(kbId, null).mutate());
        pvBody.setColorFilter(bCol, android.graphics.PorterDuff.Mode.SRC_IN);
      }
      if (kaId != 0) {
        pvAcc.setImageDrawable(getResources().getDrawable(kaId, null).mutate());
        pvAcc.setColorFilter(hCol, android.graphics.PorterDuff.Mode.SRC_IN);
      }
      String bName = "Custom", aName = "Custom";
      for (int i = 0; i < Dial.CUSTOM_BODY_COLORS.length; i++) {
        boolean sel = Dial.CUSTOM_BODY_COLORS[i] == bCol;
        if (sel) bName = Dial.CUSTOM_BODY_NAMES[i];
        GradientDrawable g = (GradientDrawable) bodyViews[i].getBackground();
        g.setStroke(dp(sel ? 3 : 1), sel ? WOOD : LINE);
      }
      for (int i = 0; i < Dial.CUSTOM_ACCENT_COLORS.length; i++) {
        boolean sel = Dial.CUSTOM_ACCENT_COLORS[i] == selHandle[0];
        if (sel) aName = Dial.CUSTOM_ACCENT_NAMES[i];
        GradientDrawable g = (GradientDrawable) accViews[i].getBackground();
        g.setStroke(dp(sel ? 3 : 1), sel ? WOOD : LINE);
        if (Dial.CUSTOM_ACCENT_COLORS[i] == 0) g.setColor(bCol);
      }
      pickedLbl.setText(selHandle[0] == 0 ? bName : (bName + " + " + aName));
    }};

    ScrollView sv = new ScrollView(this);
    LinearLayout inner = new LinearLayout(this); inner.setOrientation(1);
    sv.addView(inner, new FrameLayout.LayoutParams(-1, -2));

    TextView bHdr = new TextView(this);
    bHdr.setText("Body"); bHdr.setTextSize(13); bHdr.setTextColor(FG); bHdr.setTypeface(App.FONT_BOLD);
    LinearLayout.LayoutParams bhLp = new LinearLayout.LayoutParams(-1, -2);
    bhLp.setMargins(0, dp(2), 0, dp(6));
    inner.addView(bHdr, bhLp);

    for (int r = 0; r < 4; r++) {
      LinearLayout row = new LinearLayout(this); row.setOrientation(0);
      for (int c = 0; c < 4; c++) {
        final int idx = r * 4 + c;
        View sw = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Dial.CUSTOM_BODY_COLORS[idx]);
        g.setStroke(dp(1), LINE);
        sw.setBackground(g);
        sw.setContentDescription(Dial.CUSTOM_BODY_NAMES[idx]);
        sw.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
          selBody[0] = Dial.CUSTOM_BODY_COLORS[idx];
          syncPreview.run();
        }});
        bodyViews[idx] = sw;
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(0, dp(42), 1);
        swLp.setMargins(dp(5), dp(4), dp(5), dp(4));
        row.addView(sw, swLp);
      }
      inner.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    TextView aHdr = new TextView(this);
    aHdr.setText("Handle & lid pull"); aHdr.setTextSize(13); aHdr.setTextColor(FG); aHdr.setTypeface(App.FONT_BOLD);
    LinearLayout.LayoutParams ahLp = new LinearLayout.LayoutParams(-1, -2);
    ahLp.setMargins(0, dp(12), 0, dp(6));
    inner.addView(aHdr, ahLp);

    for (int r = 0; r < 2; r++) {
      LinearLayout row = new LinearLayout(this); row.setOrientation(0);
      for (int c = 0; c < 5; c++) {
        final int idx = r * 5 + c;
        View sw = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        int col = Dial.CUSTOM_ACCENT_COLORS[idx];
        g.setColor(col == 0 ? selBody[0] : col);
        g.setStroke(dp(1), LINE);
        sw.setBackground(g);
        sw.setContentDescription(Dial.CUSTOM_ACCENT_NAMES[idx]);
        sw.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
          selHandle[0] = Dial.CUSTOM_ACCENT_COLORS[idx];
          syncPreview.run();
        }});
        accViews[idx] = sw;
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(0, dp(38), 1);
        swLp.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.addView(sw, swLp);
      }
      inner.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    syncPreview.run();
    int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.40f);
    box.addView(sv, new LinearLayout.LayoutParams(-1, maxH));

    final Dialog d = bottomSheet(box);
    TextView saveBtn = new TextView(this);
    saveBtn.setText("Apply finish");
    saveBtn.setTextSize(15); saveBtn.setTextColor(BTN_FG); saveBtn.setTypeface(App.FONT_BOLD);
    saveBtn.setGravity(Gravity.CENTER);
    GradientDrawable sbBg = new GradientDrawable(); sbBg.setColor(WOOD); sbBg.setCornerRadius(dp(16));
    saveBtn.setClickable(true); saveBtn.setBackground(rippleRounded(sbBg, 16));
    saveBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      Dial.customBody = selBody[0];
      Dial.customHandle = selHandle[0];
      kettleColorIdx = Dial.CUSTOM_IDX;
      getSharedPreferences("settings", 0).edit()
        .putInt("customKettleBody", selBody[0])
        .putInt("customKettleHandle", selHandle[0])
        .putInt("kettleColorIdx", Dial.CUSTOM_IDX)
        .apply();
      if (dial != null) dial.invalidate();
      render();
      d.dismiss();
    }});
    LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(-1, dp(50));
    btnLp.setMargins(0, dp(12), 0, 0);
    box.addView(saveBtn, btnLp);

    showSheet(d);
  }

  void showCrashLogSheet() {
    final String rep = getSharedPreferences("crash", 0).getString("report", null);
    if (rep == null) { setNote("No crash log saved"); return; }
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(1);
    box.setPadding(dp(20), dp(14), dp(20), dp(20));
    TextView title = new TextView(this);
    title.setText("Last crash log"); title.setTextSize(19); title.setTextColor(FG); title.setTypeface(App.FONT_BOLD);
    box.addView(title, -1, -2);
    ScrollView sv = new ScrollView(this);
    TextView tv = new TextView(this);
    tv.setText(rep); tv.setTextSize(11); tv.setTextColor(DIM); tv.setTextIsSelectable(true);
    tv.setPadding(0, dp(10), 0, dp(10));
    sv.addView(tv, new FrameLayout.LayoutParams(-1, -2));
    int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.45f);
    box.addView(sv, new LinearLayout.LayoutParams(-1, maxH));
    final Dialog d = bottomSheet(box);
    LinearLayout actions = new LinearLayout(this); actions.setOrientation(0);
    TextView clr = new TextView(this);
    clr.setText("Clear"); clr.setTextSize(15); clr.setTextColor(CANC_FG); clr.setTypeface(App.FONT_BOLD);
    clr.setGravity(Gravity.CENTER);
    GradientDrawable cBg = new GradientDrawable(); cBg.setColor(CANC_BG); cBg.setCornerRadius(dp(14));
    clr.setClickable(true); clr.setBackground(rippleRounded(cBg, 14));
    clr.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      getSharedPreferences("crash", 0).edit().clear().apply();
      render();
      d.dismiss();
      setNote("Crash log cleared");
    }});
    LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(48), 1);
    cLp.setMargins(0, 0, dp(6), 0);
    actions.addView(clr, cLp);
    TextView copy = new TextView(this);
    copy.setText("Copy log"); copy.setTextSize(15); copy.setTextColor(BTN_FG); copy.setTypeface(App.FONT_BOLD);
    copy.setGravity(Gravity.CENTER);
    GradientDrawable cpBg = new GradientDrawable(); cpBg.setColor(WOOD); cpBg.setCornerRadius(dp(14));
    copy.setClickable(true); copy.setBackground(rippleRounded(cpBg, 14));
    copy.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
      if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("Stagg EKG Remote crash log", rep));
      setNote("Crash log copied");
      d.dismiss();
    }});
    LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(0, dp(48), 2);
    cpLp.setMargins(dp(6), 0, 0, 0);
    actions.addView(copy, cpLp);
    LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(-1, -2);
    aLp.setMargins(0, dp(10), 0, 0);
    box.addView(actions, aLp);
    showSheet(d);
  }

  Dialog bottomSheet(LinearLayout content) {
    final Dialog d = new Dialog(this, android.R.style.Theme_Material_Dialog);
    d.requestWindowFeature(Window.FEATURE_NO_TITLE);
    final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
    final LinearLayout wrap = new LinearLayout(this) {
      float downX, downY;
      boolean dragging;

      @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
          downX = e.getRawX(); downY = e.getRawY(); dragging = false;
        } else if (a == MotionEvent.ACTION_MOVE) {
          float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
          if (dy > slop && Math.abs(dy) > Math.abs(dx) * 1.3f) {
            dragging = true;
            return true;
          }
        }
        return false;
      }

      @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
          downX = e.getRawX(); downY = e.getRawY(); dragging = false;
          return true;
        } else if (a == MotionEvent.ACTION_MOVE) {
          float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
          if (!dragging && dy > slop && Math.abs(dy) > Math.abs(dx) * 1.3f) dragging = true;
          if (dragging) {
            setTranslationY(Math.max(0f, dy));
            return true;
          }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
          if (dragging) {
            dragging = false;
            float threshold = Math.max(dp(90), getHeight() * 0.25f);
            if (a == MotionEvent.ACTION_UP && getTranslationY() >= threshold) {
              animate().translationY(getHeight()).alpha(0f).setDuration(180).withEndAction(new Runnable() {
                public void run() { d.dismiss(); }
              }).start();
            } else {
              animate().translationY(0f).setDuration(180).start();
            }
            return true;
          }
        }
        return super.onTouchEvent(e);
      }
    };
    wrap.setOrientation(1);
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(CARD);
    float rad = dp(24);
    bg.setCornerRadii(new float[]{rad, rad, rad, rad, 0, 0, 0, 0});
    wrap.setBackground(bg);
    wrap.setPadding(dp(20), dp(12), dp(20), dp(28));

    View handle = new View(this);
    GradientDrawable hb = new GradientDrawable();
    hb.setColor(HANDLE); hb.setCornerRadius(dp(3));
    handle.setBackground(hb);
    LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(40), dp(4));
    hp.gravity = Gravity.CENTER_HORIZONTAL;
    hp.setMargins(0, 0, 0, dp(16));
    wrap.addView(handle, hp);
    wrap.addView(content, -1, -2);

    d.setContentView(wrap);
    Window w = d.getWindow();
    if (w != null) {
      w.setBackgroundDrawable(new ColorDrawable(0));
      w.setGravity(Gravity.BOTTOM);
      w.setLayout(-1, -2);
      w.setWindowAnimations(android.R.style.Animation_InputMethod);
      w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    return d;
  }

  void showSheet(Dialog d) {
    d.show();
    Window w = d.getWindow();
    if (w != null) w.setLayout(-1, -2);
  }

  TextView pillChip(String label, boolean active) {
    TextView tv = new TextView(this);
    tv.setText(label);
    tv.setTextSize(13);
    tv.setTextColor(active ? BTN_FG : FG);
    tv.setPadding(dp(14), dp(8), dp(14), dp(8));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(active ? WOOD : KEY);
    bg.setCornerRadius(dp(20));
    tv.setBackground(bg);
    return tv;
  }

  interface TempCallback { void picked(double c); }

  void panel() {
    double start = !Double.isNaN(pending) ? pending : (Watch.connected && !Double.isNaN(k.target) ? k.target : 93.0);
    pickTemp(start, true, new TempCallback() { public void picked(double c) { choose(c); } });
  }

  /** Reusable custom bottom sheet for picking a temperature (used by Dial and Schedule). */
  void pickTemp(double start, boolean allowPresetSave, final TempCallback cb) {
    LinearLayout box = new LinearLayout(this); box.setOrientation(1);
    final Dialog d = bottomSheet(box);

    LinearLayout hdr = row(box);
    TextView title = new TextView(this);
    title.setText(allowPresetSave ? "Set temperature" : "Brew temperature");
    title.setTextSize(19); title.setTextColor(FG); title.setTypeface(App.FONT_BOLD);
    hdr.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

    final double[] val = {k.snap(Double.isNaN(start) ? 93.0 : start)};

    final TextView readout = text(box, fmt(val[0]), 46, FG);
    readout.setTypeface(App.FONT_BOLD);
    readout.setPadding(0, dp(8), 0, dp(2));
    final TextView sheetNote = new TextView(this);
    sheetNote.setTextSize(13); sheetNote.setTextColor(FG); sheetNote.setGravity(Gravity.CENTER);
    sheetNote.setPadding(dp(16), dp(10), dp(16), dp(10));
    GradientDrawable snBg = new GradientDrawable();
    snBg.setColor(CARD); snBg.setCornerRadius(dp(18)); snBg.setStroke(dp(1), LINE);
    sheetNote.setBackground(snBg);
    sheetNote.setElevation(dp(6));
    sheetNote.setVisibility(View.GONE);
    sheetNote.setAlpha(0f);

    readout.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (!kettleColorUnlocked() || monoTemp) { customEggTaps = 0; return; }
      long now = android.os.SystemClock.uptimeMillis();
      if (now - lastCustomEggTap > 3000) customEggTaps = 0;
      lastCustomEggTap = now;
      customEggTaps++;
      if (customEggTaps == 20) {
        customEggTaps = 0;
        boolean was = customKettleUnlocked();
        getSharedPreferences("settings", 0).edit().putBoolean("customKettleUnlocked", true).apply();
        String msg = was ? "Fellow Designer already unlocked!" : "Easter egg unlocked: Fellow Designer";
        sheetNote.setText(msg);
        sheetNote.setVisibility(View.VISIBLE);
        sheetNote.animate().cancel();
        sheetNote.animate().alpha(1f).setDuration(180).start();
        ui.postDelayed(new Runnable() { public void run() {
          sheetNote.animate().alpha(0f).setDuration(250).withEndAction(new Runnable() { public void run() {
            sheetNote.setVisibility(View.GONE);
          }}).start();
        }}, 3200);
        render();
      }
    }});

    final TextView hint = text(box, "Slide or tap − / + to adjust", 12, DIM);
    hint.setPadding(0, 0, 0, dp(10));

    entry = new EditText(this);
    entry.setSingleLine();
    entry.setHint(k.celsius ? "40 to 100 \u00b0C" : "104 to 212 \u00b0F");
    entry.setTextColor(FG); entry.setHintTextColor(DIM);
    entry.setGravity(Gravity.CENTER); entry.setTextSize(32);
    entry.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    entry.setVisibility(View.GONE);
    box.addView(entry, -1, -2);

    final TempBar bar = new TempBar(this);
    bar.setValue(val[0]);
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
    bp.setMargins(0, dp(4), 0, dp(4));
    box.addView(bar, bp);

    final boolean[] typing = {false};
    final Runnable sync = new Runnable() { public void run() {
      readout.setText(fmt(val[0]));
      bar.setValue(val[0]);
    }};

    bar.listener = new TempBar.Listener() {
      public void change(double c) {
        val[0] = k.snap(c);
        readout.setText(fmt(val[0]));
      }
    };

    // Direct text entry removed per user preference: use slider or - / + steppers.

    LinearLayout stepRow = row(box);
    stepRow.setGravity(Gravity.CENTER);
    stepRow.setPadding(0, dp(4), 0, dp(8));
    Button minus = button(stepRow, "\u2212", KEY, new Runnable() { public void run() {
      val[0] = k.next(val[0], -1); sync.run();
    }});
    round(minus, 48);
    TextView stepLbl = new TextView(this);
    stepLbl.setText(k.celsius ? "0.5 \u00b0C step" : "1 \u00b0F step");
    stepLbl.setTextSize(13); stepLbl.setTextColor(DIM);
    stepLbl.setPadding(dp(18), 0, dp(18), 0);
    stepRow.addView(stepLbl);
    Button plus = button(stepRow, "+", KEY, new Runnable() { public void run() {
      val[0] = k.next(val[0], 1); sync.run();
    }});
    round(plus, 48);

    ArrayList<String[]> list = presets();
    if (list.size() > 0) {
      HorizontalScrollView hs = new HorizontalScrollView(this);
      hs.setHorizontalScrollBarEnabled(false);
      LinearLayout strip = new LinearLayout(this);
      strip.setOrientation(0);
      strip.setPadding(0, dp(4), 0, dp(12));
      ArrayList<Integer> chipOrder = sortedPresetIndices(list);
      for (int ci = 0; ci < chipOrder.size(); ci++) {
        String[] item = list.get(chipOrder.get(ci));
        final double pc = Double.parseDouble(item[0]);
        final int ph = parseHold(item.length > 3 ? item[3] : "-1");
        String label = item[1].length() > 0 ? item[1] + " " + fmt(pc) : fmt(pc);
        TextView chip = pillChip(label, false);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.setMargins(0, 0, dp(8), 0);
        strip.addView(chip, cp);
        chip.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
          val[0] = k.snap(pc);
          if (typing[0]) {
            typing[0] = false;
            entry.setVisibility(View.GONE);
            readout.setVisibility(View.VISIBLE);
            hint.setVisibility(View.VISIBLE);
          }
          sync.run();
          if (allowPresetSave) applyPresetHold(ph);
        }});
      }
      hs.addView(strip);
      box.addView(hs, -1, -2);
    }

    LinearLayout actions = row(box);
    Button ok = button(actions, allowPresetSave ? "Set" : "Done", WOOD, new Runnable() { public void run() {
      double target = val[0];
      if (typing[0]) {
        target = parse(entry.getText().toString());
        if (Double.isNaN(target)) return;
      }
      d.dismiss();
      cb.picked(target);
    }});
    GradientDrawable _obg = unwrapBg(ok); if (_obg != null) { _obg.setCornerRadius(dp(29)); ok.setBackground(rippleRounded(_obg, 29)); }
    if (allowPresetSave) {
      button(actions, "Save preset", KEY, new Runnable() { public void run() {
        double target = val[0];
        if (typing[0]) {
          target = parse(entry.getText().toString());
          if (Double.isNaN(target)) return;
        }
        ArrayList<String[]> pl = presets();
        if (pl.size() >= 8) { setNote("8 presets is the limit. Edit or delete one in Presets."); d.dismiss(); return; }
        String fav = countFavs(pl) < 4 ? "1" : "0";
        pl.add(new String[]{Double.toString(target), "", fav});
        d.dismiss(); store(pl); edit(pl.size() - 1);
      }});
    }
        LinearLayout.LayoutParams snLp = new LinearLayout.LayoutParams(-2, -2);
    snLp.gravity = Gravity.CENTER_HORIZONTAL;
    snLp.setMargins(0, dp(10), 0, 0);
    box.addView(sheetNote, snLp);
    showSheet(d);
  }

  /** Clean minimal scheduler matching the reference layout: Start in / Start at, grouped info card with editable Temp sub-menu, single CTA pill. */
  void schedule(final double initial) { schedule(initial, -1); }

  void schedule(final double initial, final int initialHold) {
    if (!Watch.connected || !canSchedule()) { setNote("Connect to the kettle first"); return; }
    LinearLayout box = new LinearLayout(this); box.setOrientation(1);
    final Dialog d = bottomSheet(box);

    // Header: "Schedule" + circular X close button
    LinearLayout hdr = row(box);
    hdr.setPadding(0, 0, 0, dp(14));
    TextView title = new TextView(this);
    title.setText("Schedule heating"); title.setTextSize(19); title.setTextColor(FG); title.setTypeface(App.FONT_BOLD);
    hdr.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

    final double[] tempC = {k.snap(Double.isNaN(initial) ? 93.0 : initial)};
    final int[] holdChoice = {initialHold >= 0 ? initialHold : (k.hold >= 0 ? k.hold : -1)};
    final boolean[] inMode = {false};
    final boolean[] daily = {false};
    final boolean is24 = is24h();

    // Segmented pill toggle: Start in | Start at
    LinearLayout kindRow = new LinearLayout(this);
    kindRow.setOrientation(0);
    GradientDrawable kr = new GradientDrawable(); kr.setColor(BG); kr.setCornerRadius(dp(14));
    kindRow.setBackground(kr); kindRow.setPadding(dp(3), dp(3), dp(3), dp(3));
    final Button inBtn = new Button(this), atBtn = new Button(this);
    inBtn.setText("Start in"); inBtn.setAllCaps(false); inBtn.setTextSize(14); inBtn.setStateListAnimator(null);
    inBtn.setPadding(0, 0, 0, 0); inBtn.setMinHeight(0); inBtn.setMinimumHeight(0); inBtn.setGravity(Gravity.CENTER); inBtn.setIncludeFontPadding(false);
    atBtn.setText("Start at"); atBtn.setAllCaps(false); atBtn.setTextSize(14); atBtn.setStateListAnimator(null);
    atBtn.setPadding(0, 0, 0, 0); atBtn.setMinHeight(0); atBtn.setMinimumHeight(0); atBtn.setGravity(Gravity.CENTER); atBtn.setIncludeFontPadding(false);
    final GradientDrawable ib = new GradientDrawable(), ab = new GradientDrawable();
    ib.setCornerRadius(dp(10)); ab.setCornerRadius(dp(10));
    inBtn.setBackground(ib); atBtn.setBackground(ab);
    kindRow.addView(inBtn, new LinearLayout.LayoutParams(0, dp(38), 1));
    kindRow.addView(atBtn, new LinearLayout.LayoutParams(0, dp(38), 1));
    LinearLayout.LayoutParams krp = new LinearLayout.LayoutParams(-1, -2);
    krp.setMargins(0, 0, 0, dp(14));
    box.addView(kindRow, krp);

    // Start in wheels (00 h .. 12 h | 00 min .. 59 min)
    String[] durH = new String[13];
    for (int i = 0; i < durH.length; i++) durH[i] = String.format("%02d h", i);
    String[] durM = new String[60];
    for (int i = 0; i < 60; i++) durM[i] = String.format("%02d min", i);
    final LinearLayout inWheels = new LinearLayout(this);
    inWheels.setOrientation(0); inWheels.setGravity(Gravity.CENTER);
    inWheels.setPadding(dp(4), dp(4), dp(4), dp(12));
    final WheelPicker dhw = new WheelPicker(this, durH, 0, false);
    inWheels.addView(dhw, new LinearLayout.LayoutParams(0, -2, 1));
    final WheelPicker dmw = new WheelPicker(this, durM, 30, true);
    inWheels.addView(dmw, new LinearLayout.LayoutParams(0, -2, 1));
    box.addView(inWheels, -1, -2);

    // Start at wheels (Hour / Min [/ AM-PM])
    String[] hours = new String[is24 ? 24 : 12];
    for (int i = 0; i < hours.length; i++) hours[i] = is24 ? String.format("%02d", i) : String.valueOf(i + 1);
    String[] mins = new String[60];
    for (int i = 0; i < 60; i++) mins[i] = String.format("%02d", i);
    int defH = k.schedOn > 0 ? k.schedHour : 7;
    int defM = k.schedOn > 0 ? k.schedMin : 0;

    inWheels.setVisibility(View.GONE);
    final LinearLayout atWheels = new LinearLayout(this);
    atWheels.setOrientation(0); atWheels.setGravity(Gravity.CENTER);
    atWheels.setPadding(dp(4), dp(4), dp(4), dp(12));
    final WheelPicker hw = new WheelPicker(this, hours, is24 ? defH : ((defH % 12 == 0 ? 12 : defH % 12) - 1), true);
    atWheels.addView(hw, new LinearLayout.LayoutParams(0, -2, 1));
    TextView colon = new TextView(this);
    colon.setText(":"); colon.setTextSize(26); colon.setTextColor(FG); colon.setTypeface(App.FONT_BOLD);
    colon.setPadding(dp(2), 0, dp(2), 0);
    atWheels.addView(colon);
    final WheelPicker mw = new WheelPicker(this, mins, defM, true);
    atWheels.addView(mw, new LinearLayout.LayoutParams(0, -2, 1));
    final WheelPicker ap = is24 ? null : new WheelPicker(this, new String[]{"AM", "PM"}, defH < 12 ? 0 : 1, false);
    if (ap != null) atWheels.addView(ap, new LinearLayout.LayoutParams(0, -2, 1));
    atWheels.setVisibility(View.VISIBLE);
    box.addView(atWheels, -1, -2);

    // Optional manual digit entry rows for both Start in and Start at
    final boolean[] typingTime = {false};
    final int[] typedAmPm = {defH < 12 ? 0 : 1};

    final EditText inHE = new EditText(this), inME = new EditText(this);
    final EditText atHE = new EditText(this), atME = new EditText(this);
    EditText[] timeFields = {inHE, inME, atHE, atME};
    for (EditText tf : timeFields) {
      tf.setInputType(InputType.TYPE_CLASS_NUMBER);
      tf.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2)});
      tf.setGravity(Gravity.CENTER);
      tf.setTextSize(26);
      tf.setTextColor(FG);
      tf.setTypeface(App.FONT_BOLD);
      tf.setPadding(dp(8), dp(10), dp(8), dp(10));
      GradientDrawable tfBg = new GradientDrawable();
      tfBg.setColor(BG); tfBg.setCornerRadius(dp(14)); tfBg.setStroke(dp(1), LINE);
      tf.setBackground(tfBg);
      styleAccentEditText(tf);
    }

    final LinearLayout inTypeRow = new LinearLayout(this);
    inTypeRow.setOrientation(0); inTypeRow.setGravity(Gravity.CENTER);
    inTypeRow.setPadding(dp(4), dp(16), dp(4), dp(12));
    inTypeRow.addView(inHE, new LinearLayout.LayoutParams(dp(72), -2));
    TextView ihLbl = new TextView(this); ihLbl.setText("h"); ihLbl.setTextSize(16); ihLbl.setTextColor(DIM); ihLbl.setPadding(dp(8), 0, dp(16), 0);
    inTypeRow.addView(ihLbl);
    inTypeRow.addView(inME, new LinearLayout.LayoutParams(dp(72), -2));
    TextView imLbl = new TextView(this); imLbl.setText("min"); imLbl.setTextSize(16); imLbl.setTextColor(DIM); imLbl.setPadding(dp(8), 0, 0, 0);
    inTypeRow.addView(imLbl);
    inTypeRow.setVisibility(View.GONE);
    box.addView(inTypeRow, -1, -2);

    final LinearLayout atTypeRow = new LinearLayout(this);
    atTypeRow.setOrientation(0); atTypeRow.setGravity(Gravity.CENTER);
    atTypeRow.setPadding(dp(4), dp(16), dp(4), dp(12));
    atTypeRow.addView(atHE, new LinearLayout.LayoutParams(dp(72), -2));
    TextView tCol = new TextView(this); tCol.setText(":"); tCol.setTextSize(26); tCol.setTextColor(FG); tCol.setTypeface(App.FONT_BOLD); tCol.setPadding(dp(10), 0, dp(10), 0);
    atTypeRow.addView(tCol);
    atTypeRow.addView(atME, new LinearLayout.LayoutParams(dp(72), -2));
    final TextView apToggle = is24 ? null : new TextView(this);
    if (apToggle != null) {
      apToggle.setText(typedAmPm[0] == 0 ? "AM" : "PM");
      apToggle.setTextSize(15); apToggle.setTextColor(FG); apToggle.setTypeface(App.FONT_BOLD);
      apToggle.setGravity(Gravity.CENTER);
      apToggle.setPadding(dp(14), dp(12), dp(14), dp(12));
      GradientDrawable apBg = new GradientDrawable();
      apBg.setColor(KEY); apBg.setCornerRadius(dp(14)); apBg.setStroke(dp(1), LINE);
      apToggle.setClickable(true); apToggle.setBackground(rippleRounded(apBg, 14));
      LinearLayout.LayoutParams apLp = new LinearLayout.LayoutParams(-2, -2);
      apLp.setMargins(dp(12), 0, 0, 0);
      atTypeRow.addView(apToggle, apLp);
    }
    atTypeRow.setVisibility(View.GONE);
    box.addView(atTypeRow, -1, -2);

    final TextView typeToggle = new TextView(this);
    typeToggle.setText("Type time instead");
    typeToggle.setTextSize(13); typeToggle.setTextColor(WOOD); typeToggle.setTypeface(App.FONT_BOLD);
    typeToggle.setGravity(Gravity.CENTER);
    typeToggle.setPadding(dp(12), dp(2), dp(12), dp(12));
    typeToggle.setClickable(true);
    typeToggle.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    box.addView(typeToggle, -1, -2);

    // Grouped 2-row card: Heating starts / Temperature (tappable sub-menu with pencil icon)
    LinearLayout infoCard = new LinearLayout(this);
    infoCard.setOrientation(1);
    GradientDrawable icBg = new GradientDrawable();
    icBg.setColor(BG); icBg.setStroke(dp(1), LINE); icBg.setCornerRadius(dp(16));
    infoCard.setBackground(icBg);
    infoCard.setPadding(dp(16), dp(2), dp(16), dp(2));

    LinearLayout rStarts = row(infoCard);
    rStarts.setPadding(0, dp(14), 0, dp(14));
    TextView sLbl = new TextView(this); sLbl.setText("Starts at"); sLbl.setTextSize(15); sLbl.setTextColor(DIM);
    rStarts.addView(sLbl, new LinearLayout.LayoutParams(0, -2, 1));
    final TextView sVal = new TextView(this); sVal.setTextSize(15); sVal.setTextColor(FG); sVal.setTypeface(App.FONT_BOLD);
    rStarts.addView(sVal, -2, -2);

    View sep = new View(this); sep.setBackgroundColor(LINE);
    infoCard.addView(sep, new LinearLayout.LayoutParams(-1, dp(1)));

    LinearLayout rTemp = row(infoCard);
    rTemp.setPadding(0, dp(14), 0, dp(14));
    TextView tLbl = new TextView(this); tLbl.setText("Temperature"); tLbl.setTextSize(15); tLbl.setTextColor(DIM);
    rTemp.addView(tLbl, new LinearLayout.LayoutParams(0, -2, 1));
    final TextView tVal = new TextView(this); tVal.setTextSize(15); tVal.setTextColor(FG); tVal.setTypeface(App.FONT_BOLD);
    rTemp.addView(tVal, -2, -2);
    ImageView tPencil = new ImageView(this);
    tPencil.setImageResource(getResources().getIdentifier("edit", "drawable", getPackageName()));
    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(16), dp(16));
    plp.setMargins(dp(8), 0, 0, 0);
    rTemp.addView(tPencil, plp);

    View sep2 = new View(this); sep2.setBackgroundColor(LINE);
    infoCard.addView(sep2, new LinearLayout.LayoutParams(-1, dp(1)));

    LinearLayout rHold = row(infoCard);
    rHold.setPadding(0, dp(14), 0, dp(14));
    rHold.setClickable(true);
    rHold.setBackground(rippleRounded(new GradientDrawable(), 10));
    TextView hLbl = new TextView(this); hLbl.setText("Hold duration"); hLbl.setTextSize(15); hLbl.setTextColor(DIM);
    rHold.addView(hLbl, new LinearLayout.LayoutParams(0, -2, 1));
    final TextView hVal = new TextView(this);
    hVal.setTextSize(13); hVal.setTextColor(FG); hVal.setTypeface(App.FONT_BOLD);
    hVal.setPadding(dp(12), dp(5), dp(12), dp(5));
    GradientDrawable hvBg = new GradientDrawable(); hvBg.setColor(KEY); hvBg.setCornerRadius(dp(10));
    hVal.setBackground(hvBg);
    rHold.addView(hVal, -2, -2);

    LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(-1, -2);
    icLp.setMargins(0, dp(4), 0, dp(4));
    box.addView(infoCard, icLp);

    // Once / Daily toggle (only visible for Start at)
    final LinearLayout modeRow = new LinearLayout(this);
    modeRow.setOrientation(0);
    GradientDrawable mr = new GradientDrawable(); mr.setColor(BG); mr.setCornerRadius(dp(14));
    modeRow.setBackground(mr); modeRow.setPadding(dp(3), dp(3), dp(3), dp(3));
    final Button onceBtn = new Button(this), dailyBtn = new Button(this);
    onceBtn.setText("Once"); onceBtn.setAllCaps(false); onceBtn.setTextSize(14); onceBtn.setStateListAnimator(null);
    onceBtn.setPadding(0, 0, 0, 0); onceBtn.setMinHeight(0); onceBtn.setMinimumHeight(0); onceBtn.setGravity(Gravity.CENTER); onceBtn.setIncludeFontPadding(false);
    dailyBtn.setText("Daily"); dailyBtn.setAllCaps(false); dailyBtn.setTextSize(14); dailyBtn.setStateListAnimator(null);
    dailyBtn.setPadding(0, 0, 0, 0); dailyBtn.setMinHeight(0); dailyBtn.setMinimumHeight(0); dailyBtn.setGravity(Gravity.CENTER); dailyBtn.setIncludeFontPadding(false);
    final GradientDrawable ob = new GradientDrawable(), db = new GradientDrawable();
    ob.setCornerRadius(dp(10)); db.setCornerRadius(dp(10));
    onceBtn.setBackground(ob); dailyBtn.setBackground(db);
    modeRow.addView(onceBtn, new LinearLayout.LayoutParams(0, dp(38), 1));
    modeRow.addView(dailyBtn, new LinearLayout.LayoutParams(0, dp(38), 1));
    LinearLayout.LayoutParams mrp = new LinearLayout.LayoutParams(-1, -2);
    mrp.setMargins(0, dp(16), 0, 0);
    modeRow.setVisibility(View.GONE);
    box.addView(modeRow, mrp);

    TextView warn = text(box, "Fill the kettle first. App safety checks don't cover scheduled heating.", 12, DIM);
    warn.setPadding(0, dp(14), 0, dp(12));

    // Single full-width primary pill button ("Schedule once" / "Schedule daily")
    final Button goBtn = button(row(box), "Save schedule", WOOD, null);
    GradientDrawable _gbg = unwrapBg(goBtn); if (_gbg != null) { _gbg.setCornerRadius(dp(28)); goBtn.setBackground(rippleRounded(_gbg, 28)); }
    goBtn.setTypeface(App.FONT_BOLD);

    final int[] computeTargetHM = new int[2];
    final Runnable refresh = new Runnable() { public void run() {
      Calendar now = Calendar.getInstance();
      Calendar target = Calendar.getInstance();
      if (inMode[0]) {
        int rh = dhw.index, rm = dmw.index;
        if (typingTime[0]) {
          try { rh = Integer.parseInt(inHE.getText().toString().trim()); } catch (Exception ignored) { rh = 0; }
          try { rm = Integer.parseInt(inME.getText().toString().trim()); } catch (Exception ignored) { rm = 0; }
          rh = Math.max(0, Math.min(12, rh));
          rm = Math.max(0, Math.min(59, rm));
        }
        int addMin = rh * 60 + rm;
        if (addMin < 1) addMin = 1;
        target.add(Calendar.MINUTE, addMin);
      } else {
        int h, mm;
        if (typingTime[0]) {
          int th = is24 ? 7 : 7, tm = 0;
          try { th = Integer.parseInt(atHE.getText().toString().trim()); } catch (Exception ignored) { th = 0; }
          try { tm = Integer.parseInt(atME.getText().toString().trim()); } catch (Exception ignored) { tm = 0; }
          if (is24) {
            h = Math.max(0, Math.min(23, th));
          } else {
            int h12 = Math.max(1, Math.min(12, th == 0 ? 12 : th));
            h = (h12 % 12) + (typedAmPm[0] == 1 ? 12 : 0);
          }
          mm = Math.max(0, Math.min(59, tm));
        } else {
          h = is24 ? hw.index : ((hw.index + 1) % 12) + (ap.index == 1 ? 12 : 0);
          mm = mw.index;
        }
        target.set(Calendar.HOUR_OF_DAY, h);
        target.set(Calendar.MINUTE, mm);
        target.set(Calendar.SECOND, 0);
        if (!target.after(now)) target.add(Calendar.DAY_OF_YEAR, 1);
      }
      computeTargetHM[0] = target.get(Calendar.HOUR_OF_DAY);
      computeTargetHM[1] = target.get(Calendar.MINUTE);
      boolean tomorrow = target.get(Calendar.DAY_OF_YEAR) != now.get(Calendar.DAY_OF_YEAR);
      String prefix = (!inMode[0] && daily[0]) ? "Daily at " : (tomorrow ? "Tomorrow at " : "Today at ");
      sVal.setText(prefix + fmtTime(computeTargetHM[0], computeTargetHM[1]));
      tVal.setText(fmt(tempC[0]));
      hVal.setText(fmtHold(holdChoice[0]));
      goBtn.setText("Save schedule");
    }};

    final Runnable paintKind = new Runnable() { public void run() {
      ib.setColor(inMode[0] ? WOOD : 0);
      inBtn.setTextColor(inMode[0] ? BTN_FG : DIM);
      ab.setColor(inMode[0] ? 0 : WOOD);
      atBtn.setTextColor(inMode[0] ? DIM : BTN_FG);
      inWheels.setVisibility(inMode[0] && !typingTime[0] ? View.VISIBLE : View.GONE);
      atWheels.setVisibility(!inMode[0] && !typingTime[0] ? View.VISIBLE : View.GONE);
      inTypeRow.setVisibility(inMode[0] && typingTime[0] ? View.VISIBLE : View.GONE);
      atTypeRow.setVisibility(!inMode[0] && typingTime[0] ? View.VISIBLE : View.GONE);
      typeToggle.setText(typingTime[0] ? "Use scroll wheels" : "Type time instead");
      modeRow.setVisibility(inMode[0] ? View.GONE : View.VISIBLE);
      refresh.run();
    }};

    final Runnable paintMode = new Runnable() { public void run() {
      ob.setColor(daily[0] ? 0 : WOOD);
      onceBtn.setTextColor(daily[0] ? DIM : BTN_FG);
      db.setColor(daily[0] ? WOOD : 0);
      dailyBtn.setTextColor(daily[0] ? BTN_FG : DIM);
      refresh.run();
    }};

    rTemp.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      pickTemp(tempC[0], false, new TempCallback() { public void picked(double c) {
        tempC[0] = k.snap(c);
        refresh.run();
      }});
    }});

    final int[] holdSteps = {-1, 0, 15, 30, 45, 60};
    rHold.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      int pos = 0;
      for (int i = 0; i < holdSteps.length; i++) if (holdSteps[i] == holdChoice[0]) pos = i;
      holdChoice[0] = holdSteps[(pos + 1) % holdSteps.length];
      hVal.setText(fmtHold(holdChoice[0]));
    }});

    WheelPicker.Listener wl = new WheelPicker.Listener() { public void selected(int idx) { refresh.run(); } };
    hw.listener = wl; mw.listener = wl; if (ap != null) ap.listener = wl;
    dhw.listener = wl; dmw.listener = wl;

    android.text.TextWatcher tw = new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence cs, int st, int co, int af) {}
      public void onTextChanged(CharSequence cs, int st, int be, int co) { if (typingTime[0]) refresh.run(); }
      public void afterTextChanged(android.text.Editable ed) {}
    };
    inHE.addTextChangedListener(tw); inME.addTextChangedListener(tw);
    atHE.addTextChangedListener(tw); atME.addTextChangedListener(tw);
    if (apToggle != null) apToggle.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      typedAmPm[0] = typedAmPm[0] == 0 ? 1 : 0;
      apToggle.setText(typedAmPm[0] == 0 ? "AM" : "PM");
      refresh.run();
    }});
    typeToggle.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (!typingTime[0]) {
        typingTime[0] = true;
        inHE.setText(String.format("%02d", dhw.index));
        inME.setText(String.format("%02d", dmw.index));
        int hDisp = is24 ? hw.index : (hw.index + 1);
        atHE.setText(is24 ? String.format("%02d", hDisp) : String.valueOf(hDisp));
        atME.setText(String.format("%02d", mw.index));
        if (ap != null && apToggle != null) { typedAmPm[0] = ap.index; apToggle.setText(typedAmPm[0] == 0 ? "AM" : "PM"); }
        paintKind.run();
        EditText focusTarget = inMode[0] ? inHE : atHE;
        focusTarget.requestFocus();
        focusTarget.selectAll();
      } else {
        try { dhw.index = Math.max(0, Math.min(12, Integer.parseInt(inHE.getText().toString().trim()))); } catch (Exception ignored) {}
        try { dmw.index = Math.max(0, Math.min(59, Integer.parseInt(inME.getText().toString().trim()))); } catch (Exception ignored) {}
        try {
          int th = Integer.parseInt(atHE.getText().toString().trim());
          hw.index = is24 ? Math.max(0, Math.min(23, th)) : (Math.max(1, Math.min(12, th == 0 ? 12 : th)) - 1);
        } catch (Exception ignored) {}
        try { mw.index = Math.max(0, Math.min(59, Integer.parseInt(atME.getText().toString().trim()))); } catch (Exception ignored) {}
        if (ap != null) ap.index = typedAmPm[0];
        dhw.invalidate(); dmw.invalidate(); hw.invalidate(); mw.invalidate(); if (ap != null) ap.invalidate();
        typingTime[0] = false;
        paintKind.run();
      }
    }});
    inBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { inMode[0] = true; paintKind.run(); }});
    atBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { inMode[0] = false; paintKind.run(); }});
    onceBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { daily[0] = false; paintMode.run(); }});
    dailyBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { daily[0] = true; paintMode.run(); }});
    goBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      refresh.run();
      final int fh = computeTargetHM[0], fm = computeTargetHM[1];
      final double fc = tempC[0];
      final boolean fd = !inMode[0] && daily[0];
      final int fhMin = holdChoice[0];
      d.dismiss();
      final int prevOn = k.schedOn, prevH = k.schedHour, prevM = k.schedMin, prevF = k.schedF, prevHold = k.hold;
      final double prevC = k.schedC;
      k.schedOn = fd ? 2 : 1; k.schedHour = fh; k.schedMin = fm; k.schedC = fc; k.schedF = (int) Math.round(fc * 1.8 + 32);
      if (fhMin >= 0) k.hold = fhMin;
      schedPending = true;
      render();
      send(new Job() { public String run() throws Exception {
        boolean holdChanged = false;
        try {
          if (useBle()) {
            KettleBle b = Watch.activeBle;
            if (b == null || !b.isConnected()) throw new Exception("Wait for BLE connection first");
            if (!b.supportsLegacyCli()) throw new Exception("Scheduling over BLE not supported on this firmware");
            if (fhMin >= 0 && fhMin != prevHold) {
              b.setHold(fhMin);
              holdChanged = true;
            }
            if (!b.setSchedule(fh, fm, fc, fd)) throw new Exception("Couldn't send schedule over BLE");
            double exactTarget = Math.round(fc * 2.0) / 2.0;
            getSharedPreferences("settings", 0).edit()
              .putFloat("schedIntendedC", (float) exactTarget)
              .putInt("schedIntendedHM", fh * 60 + fm)
              .apply();
            return "Schedule sent via BLE";
          }
          if (fhMin >= 0 && fhMin != prevHold) {
            k.setHold(fhMin);
            holdChanged = true;
          }
          k.setSchedule(fh, fm, fc, fd);
          double exactTarget = Math.round(fc * 2.0) / 2.0;
          getSharedPreferences("settings", 0).edit()
            .putFloat("schedIntendedC", (float) exactTarget)
            .putInt("schedIntendedHM", fh * 60 + fm)
            .apply();
          return "Schedule saved";
        } catch (Exception e) {
          if (holdChanged && prevHold >= 0 && !useBle()) {
            try { k.setHold(prevHold); } catch (Exception ignore) {}
          }
          k.schedOn = prevOn; k.schedHour = prevH; k.schedMin = prevM; k.schedF = prevF; k.schedC = prevC; k.hold = prevHold;
          throw e;
        } finally {
          ui.post(new Runnable() { public void run() { schedPending = false; render(); } });
        }
      }});
    }});
    paintMode.run();
    paintKind.run();
    showSheet(d);
  }

  void confirmCancelSchedule() {
    LinearLayout box = new LinearLayout(this); box.setOrientation(1);
    final Dialog d = bottomSheet(box);
    TextView title = text(box, "Cancel schedule?", 18, FG);
    title.setTypeface(App.FONT_BOLD);
    String desc = String.format("%s \u00b7 %s (%s)", fmtTime(k.schedHour, k.schedMin), fmt(displaySchedC()), k.schedOn == 2 ? "Daily" : "Once");
    TextView sub = text(box, desc, 14, DIM);
    sub.setPadding(0, dp(6), 0, dp(18));
    LinearLayout actions = row(box);
    Button yes = button(actions, "Cancel it", RED, new Runnable() { public void run() {
      d.dismiss();
      final int prevOn = k.schedOn, prevH = k.schedHour, prevM = k.schedMin, prevF = k.schedF;
      k.schedOn = 0;
      schedPending = true;
      render();
      send(new Job() { public String run() throws Exception {
        try {
          if (useBle()) {
            KettleBle b = Watch.activeBle;
            if (b == null || !b.isConnected()) throw new Exception("Wait for BLE connection first");
            if (!b.supportsLegacyCli()) throw new Exception("Scheduling over BLE not supported on this firmware");
            if (!b.cancelSchedule()) throw new Exception("Couldn't cancel schedule over BLE");
            getSharedPreferences("settings", 0).edit()
              .remove("schedIntendedC")
              .remove("schedIntendedHM")
              .apply();
            return "Schedule cancelled via BLE";
          }
          k.cancelSchedule();
          getSharedPreferences("settings", 0).edit()
            .remove("schedIntendedC")
            .remove("schedIntendedHM")
            .apply();
          return "Schedule cancelled";
        } catch (Exception e) {
          k.schedOn = prevOn; k.schedHour = prevH; k.schedMin = prevM; k.schedF = prevF;
          throw e;
        } finally {
          ui.post(new Runnable() { public void run() { schedPending = false; render(); } });
        }
      }});
    }});
    yes.setTextColor(FG);
    button(actions, "Keep", KEY, new Runnable() { public void run() { d.dismiss(); }});
    showSheet(d);
  }

  void watch() {
    try { startService(new Intent(this, Watch.class)); } catch (IllegalStateException e) {}
  }

  Runnable units(final boolean c) { return new Runnable() { public void run() {
    send(new Job() { public String run() throws Exception { k.setUnits(c); return "Units changed"; } });
  }}; }

  boolean ensureBlePerm(boolean forOnly) {
    String[] perms = android.os.Build.VERSION.SDK_INT >= 31
      ? new String[]{"android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT"}
      : new String[]{"android.permission.ACCESS_FINE_LOCATION"};
    for (String pm : perms) {
      if (checkSelfPermission(pm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        bleReqForOnly = forOnly;
        requestPermissions(perms, REQ_BLE);
        return false;
      }
    }
    return true;
  }

  void connect() {
    if (bleOnly) {
      if (!ensureBlePerm(true)) return;
      Watch.connected = true;
      Watch.error = null;
      k.holdStart = 0; k.holdTrackable = false;
      setNote("Scanning BLE for kettle\u2026");
      Watch.touch(this);
      watch();
      render();
      return;
    }
    final String h = ip.getText().toString().trim();
    if (!h.matches("[A-Za-z0-9.\\-]+")) { setNote("Enter the kettle's IP address, like 192.168.1.50"); return; }
    getPreferences(0).edit().putString("ip", h).apply();
    setNote("Connecting…");
    Watch.touch(this);
    exec(new Job() { public String run() throws Exception {
      if (k.monitoring && !h.equals(k.host)) return "Stop heating before changing kettles";
      Watch.connected = false; k.host = h; k.connect(); Watch.connected = true; Watch.error = null;
      ui.post(new Runnable() { public void run() { watch(); } });
      return "Connected";
    }});
  }

  void findKettle() {
    if (scanning) return;
    scanning = true;
    if (findBtn != null) { findBtn.setEnabled(false); findBtn.setText("Searching…"); }
    setNote("Scanning for kettle…");
    render();
    Finder.scan(new Finder.Callback() {
      public void done(final ArrayList<Finder.Found> found, final String error) {
        ui.post(new Runnable() { public void run() {
          scanning = false;
          if (findBtn != null) { findBtn.setEnabled(true); findBtn.setText("Find kettle"); }
          render();
          if (error != null) { setNote(error); return; }
          if (found.isEmpty()) {
            setNote("No kettle found");
            return;
          }
          if (found.size() == 1) {
            Finder.Found f = found.get(0);
            ip.setText(f.ip);
            getPreferences(0).edit().putString("ip", f.ip).apply();
            setNote("Found " + f.ip + " · Connecting…");
            connect();
            return;
          }
          // Multiple kettles found: let the user choose
          LinearLayout box = new LinearLayout(MainActivity.this);
          box.setOrientation(1);
          final Dialog d = bottomSheet(box);
          TextView t = text(box, "Found " + found.size() + " kettles", 18, FG);
          t.setTypeface(App.FONT_BOLD);
          t.setGravity(Gravity.LEFT);
          t.setPadding(0, 0, 0, dp(10));
          for (int i = 0; i < found.size(); i++) {
            final Finder.Found f = found.get(i);
            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(0); card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(14), dp(14), dp(14));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(BG); bg.setCornerRadius(dp(14)); bg.setStroke(dp(1), LINE);
            card.setClickable(true); card.setBackground(rippleRounded(bg, 14));
            TextView label = new TextView(MainActivity.this);
            label.setText(f.ip); label.setTextSize(15); label.setTextColor(FG); label.setTypeface(App.FONT_BOLD);
            card.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            TextView kind = new TextView(MainActivity.this);
            kind.setText(f.kind); kind.setTextSize(12); kind.setTextColor(DIM);
            card.addView(kind, -2, -2);
            card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
              d.dismiss();
              ip.setText(f.ip);
              getPreferences(0).edit().putString("ip", f.ip).apply();
              connect();
            }});
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
            clp.setMargins(0, 0, 0, dp(8));
            box.addView(card, clp);
          }
          showSheet(d);
        }});
      }
    });
  }

  boolean safe;

  void crashScreen(final String report, final Bundle state) {
    ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG); sv.setFitsSystemWindows(true);
    LinearLayout l = new LinearLayout(this); l.setOrientation(1); l.setPadding(32, 32, 32, 32); sv.addView(l);
    Button go = new Button(this); go.setText("Continue without connecting"); l.addView(go);
    go.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      getSharedPreferences("crash", 0).edit().clear().commit();
      getIntent().putExtra("safe", true); recreate();
    }});
    TextView t = new TextView(this); t.setTextColor(FG); t.setTextSize(12); t.setTextIsSelectable(true);
    t.setText("The app closed because of this error. Take a screenshot.\n\n" + report); l.addView(t);
    setContentView(sv);
  }

  void buildNavBar(LinearLayout shell) {
    View divider = new View(this);
    divider.setBackgroundColor(NAV_LINE);
    shell.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));

    navBar = new LinearLayout(this);
    navBar.setOrientation(0);
    navBar.setBackgroundColor(CARD);
    navBar.setPadding(dp(8), dp(8), dp(8), dp(10));
    String[] labels = {"Prepare", "Presets", "History"};
    String[] icons = {"nav_prepare", "nav_presets", "nav_history"};
    for (int i = 0; i < 3; i++) {
      final int idx = i;
      LinearLayout item = new LinearLayout(this);
      item.setOrientation(1);
      item.setGravity(Gravity.CENTER);
      item.setPadding(0, dp(4), 0, dp(2));
      ImageView ic = new ImageView(this);
      ic.setImageResource(getResources().getIdentifier(icons[i], "drawable", getPackageName()));
      item.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));
      TextView lb = new TextView(this);
      lb.setText(labels[i]); lb.setTextSize(11); lb.setGravity(Gravity.CENTER);
      lb.setPadding(0, dp(3), 0, 0);
      item.addView(lb, -2, -2);
      item.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 12));
      item.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { switchTab(idx); } });
      navIcons[i] = ic;
      navLabels[i] = lb;
      navBar.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
    }
    shell.addView(navBar, new LinearLayout.LayoutParams(-1, -2));
  }

  float textScalePref() {
    float v = getSharedPreferences("settings", 0).getFloat("textScale", 1.0f);
    return Math.max(0.8f, Math.min(1.2f, v));
  }

  void setTextScale(float v) {
    v = Math.max(0.8f, Math.min(1.2f, Math.round(v * 20f) / 20f));
    getSharedPreferences("settings", 0).edit().putFloat("textScale", v).apply();
    textScale = v;
    fastRecreate();
  }

  @Override protected void attachBaseContext(android.content.Context base) {
    float mult = base.getSharedPreferences("settings", 0).getFloat("textScale", 1.0f);
    mult = Math.max(0.8f, Math.min(1.2f, mult));
    textScale = mult;
    if (Math.abs(mult - 1.0f) > 0.001f) {
      Configuration cfg = new Configuration(base.getResources().getConfiguration());
      cfg.fontScale = cfg.fontScale * mult;
      super.attachBaseContext(base.createConfigurationContext(cfg));
    } else {
      super.attachBaseContext(base);
    }
  }

  @Override protected void onCreate(Bundle s) {
    super.onCreate(s);
    pickReadyPun();
    monoTemp = getSharedPreferences("settings", 0).getBoolean("monoTemp", false);
    SharedPreferences _sp = getSharedPreferences("settings", 0);
    Dial.customBody = _sp.getInt("customKettleBody", 0xFF4E5D47);
    Dial.customHandle = _sp.getInt("customKettleHandle", 0xFFB89B62);
    if (kettleColorUnlocked()) {
      int _ci = _sp.getInt("kettleColorIdx", 0);
      if (_ci == Dial.CUSTOM_IDX && customKettleUnlocked()) kettleColorIdx = Dial.CUSTOM_IDX;
      else kettleColorIdx = Math.max(0, Math.min(Dial.KETTLE_COLOR_NAMES.length - 1, _ci));
    } else {
      kettleColorIdx = 0;
    }
    bleFallback = getSharedPreferences("settings", 0).getBoolean("bleFallback", false);
    bleOnly = getSharedPreferences("settings", 0).getBoolean("bleOnly", false);
    applyTheme();
    try {
      int icId = getResources().getIdentifier("ic", "mipmap", getPackageName());
      if (icId != 0) {
        android.graphics.drawable.Drawable idr = getResources().getDrawable(icId, null);
        int sz = 192;
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
        idr.setBounds(0, 0, sz, sz);
        idr.draw(cv);
        setTaskDescription(new android.app.ActivityManager.TaskDescription("Stagg EKG Remote", bmp, BG));
      }
    } catch (Exception ignored) {}
    // Crash reports are saved silently and surfaced inside Settings only if present.
    safe = getIntent().getBooleanExtra("safe", false);
    getIntent().removeExtra("safe");
    if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);

    LinearLayout shell = new LinearLayout(this);
    shell.setOrientation(1);
    shell.setBackgroundColor(BG);
    shell.setFitsSystemWindows(true);

    ScrollView sv = new ScrollView(this);
    sv.setFillViewport(true);
    LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(18), dp(14), dp(18), dp(6));
    sv.addView(root);
    FrameLayout body = new FrameLayout(this);
    body.addView(sv, new FrameLayout.LayoutParams(-1, -1));
    shell.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

    // Tab 0: Prepare (main screen)
    LinearLayout p = new LinearLayout(this); p.setOrientation(1);
    root.addView(p, new LinearLayout.LayoutParams(-1, 0, 1));
    tabPrepare = p;

    LinearLayout top = row(p);
    LinearLayout titles = new LinearLayout(this); titles.setOrientation(1);
    top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
    TextView prepTitle = text(titles, "Stagg EKG Remote", 22, FG);
    prepTitle.setGravity(Gravity.LEFT); prepTitle.setTypeface(App.FONT_BOLD);
    prepTitle.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      long now = android.os.SystemClock.uptimeMillis();
      if (now - lastEggTap > 3000) eggTaps = 0;
      lastEggTap = now;
      eggTaps++;
      if (eggTaps == 20) {
        eggTaps = 0;
        boolean wasUnlocked = eggUnlocked();
        getSharedPreferences("settings", 0).edit().putBoolean("eggUnlocked", true).putBoolean("funReady", true).apply();
        pickReadyPun();
        setNote(wasUnlocked ? "Fresh brew pun!" : "Easter egg unlocked: punny ready text!");
        render();
      } else if (eggUnlocked() && eggTaps == 5) {
        pickReadyPun();
        render();
      }
    }});
    status = text(titles, "Not connected", 14, DIM); status.setGravity(Gravity.LEFT);
    statusNote = new TextView(this);
    statusNote.setTextSize(12); statusNote.setTextColor(WOOD); statusNote.setGravity(Gravity.LEFT);
    statusNote.setSingleLine(true); statusNote.setEllipsize(android.text.TextUtils.TruncateAt.END);
    statusNote.setAlpha(0f); statusNote.setVisibility(View.INVISIBLE);
    titles.addView(statusNote, new LinearLayout.LayoutParams(-1, -2));
    ImageView gear = new ImageView(this);
    gear.setImageResource(getResources().getIdentifier("gear", "drawable", getPackageName()));
    gear.setColorFilter(FG); gear.setPadding(dp(12), dp(12), 0, dp(12)); gear.setContentDescription("Settings");
    gear.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showSettings(true); } });
    top.addView(gear);

    dial = new Dial(this);
    int usableH = usableHeightPx();
    // Actual non-dial content (header, -/+, favs, sched, Heat, nav bar, paddings) is ~555-565dp
    dial.maxSizePx = Math.max(dp(200), usableH - dp(565));
    LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-2, -2);
    dl.gravity = Gravity.CENTER_HORIZONTAL;
    dl.setMargins(dp(20), dp(4), dp(20), 0);
    p.addView(dial, dl);
    dial.listener = new Dial.Listener() {
      public void drag(double c) {
        if (!Watch.connected) return;
        ui.removeCallbacks(commit); pending = k.snap(c); edits++; showGoal();
      }
      public void release(double c) { choose(c); }
      public void tap() { panel(); }
      public void tapSmall() {
        if (!Watch.connected && !scanning) {
          String saved = ip != null ? ip.getText().toString().trim() : "";
          if (saved.length() > 0) connect();
          else findKettle();
        }
      }
    };

    LinearLayout r = row(p); r.setGravity(Gravity.CENTER);
    Button mBtn = button(r, "\u2212", CARD, step(-1)); round(mBtn, 54);
    GradientDrawable _mbg = unwrapBg(mBtn); if (_mbg != null) _mbg.setStroke(dp(1), LINE);
    Button pBtn = button(r, "+", CARD, step(1)); round(pBtn, 54);
    GradientDrawable _pbg = unwrapBg(pBtn); if (_pbg != null) _pbg.setStroke(dp(1), LINE);

    p.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 0.9f));

    // Favourites header + strictly 4 favourite presets row
    LinearLayout favHeader = row(p);
    favHeader.setPadding(dp(2), dp(12), dp(2), dp(4));
    TextView favLbl = new TextView(this);
    favLbl.setText("Favourites"); favLbl.setTextSize(15); favLbl.setTextColor(FG); favLbl.setTypeface(App.FONT_BOLD);
    favHeader.addView(favLbl, new LinearLayout.LayoutParams(0, -2, 1));
    TextView manage = new TextView(this);
    manage.setText("All presets \u203a"); manage.setTextSize(13); manage.setTextColor(WOOD);
    manage.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { switchTab(1); } });
    favHeader.addView(manage, -2, -2);

    favRow = new LinearLayout(this);
    favRow.setOrientation(1);
    p.addView(favRow, -1, -2);

    p.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 0.6f));

    // Schedule card
    schedCard = new LinearLayout(this);
    schedCard.setOrientation(0);
    schedCard.setGravity(Gravity.CENTER_VERTICAL);
    schedCard.setPadding(dp(14), dp(12), dp(14), dp(12));
    GradientDrawable scBg = new GradientDrawable();
    scBg.setColor(CARD);
    scBg.setStroke(dp(1), LINE);
    scBg.setCornerRadius(dp(16));
    schedCard.setClickable(true); schedCard.setBackground(rippleRounded(scBg, 16));
    LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(-1, -2);
    scLp.setMargins(0, dp(10), 0, dp(4));
    schedCard.setVisibility(View.GONE);

    schedIcon = new ClockIcon(this);
    schedIcon.setColor(DIM);
    LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(24), dp(24));
    icLp.setMargins(0, 0, dp(12), 0);
    schedCard.addView(schedIcon, icLp);

    LinearLayout scText = new LinearLayout(this);
    scText.setOrientation(1);
    schedTitle = new TextView(this);
    schedTitle.setTextSize(14); schedTitle.setTextColor(FG); schedTitle.setTypeface(App.FONT_BOLD);
    schedTitle.setIncludeFontPadding(false);
    schedSub = new TextView(this);
    schedSub.setTextSize(12); schedSub.setTextColor(DIM); schedSub.setTypeface(App.FONT_REG);
    schedSub.setIncludeFontPadding(false);
    LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
    subLp.setMargins(0, dp(3), 0, 0);
    scText.addView(schedTitle, -1, -2);
    scText.addView(schedSub, subLp);
    schedCard.addView(scText, new LinearLayout.LayoutParams(0, -2, 1));

    schedCancel = new TextView(this);
    schedCancel.setText("Cancel"); schedCancel.setTextSize(12.5f); schedCancel.setTextColor(CANC_FG);
    schedCancel.setIncludeFontPadding(false);
    schedCancel.setTypeface(App.FONT_BOLD);
    schedCancel.setPadding(dp(12), dp(7), dp(12), dp(7));
    GradientDrawable cbBg = new GradientDrawable(); cbBg.setColor(CANC_BG); cbBg.setCornerRadius(dp(14));
    schedCancel.setClickable(true); schedCancel.setBackground(rippleRounded(cbBg, 14));
    schedCancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (Watch.connected && k.schedOn > 0) confirmCancelSchedule();
    }});
    schedCard.addView(schedCancel, -2, -2);

    schedCard.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (!Watch.connected || !canSchedule()) return;
      if (k.schedOn > 0) schedule(displaySchedC());
      else schedule(!Double.isNaN(k.target) ? k.target : 93.0);
    }});
    p.addView(schedCard, scLp);

    p.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 0.6f));
    r = row(p);
    r.setPadding(0, dp(2), 0, dp(2));
    heat = new LinearLayout(this);
    heat.setOrientation(0); heat.setGravity(Gravity.CENTER);
    GradientDrawable hBg = new GradientDrawable();
    hBg.setColor(WOOD); hBg.setCornerRadius(dp(16));
    heat.setClickable(true); heat.setBackground(rippleRounded(hBg, 16));
    heatIcon = new ImageView(this);
    heatIcon.setImageResource(getResources().getIdentifier("flame", "drawable", getPackageName()));
    heatIcon.setColorFilter(BTN_FG);
    LinearLayout.LayoutParams hiLp = new LinearLayout.LayoutParams(dp(19), dp(19));
    hiLp.setMargins(0, 0, dp(8), 0);
    hiLp.gravity = Gravity.CENTER_VERTICAL;
    heat.addView(heatIcon, hiLp);
    heatLabel = new TextView(this);
    heatLabel.setText("Heat"); heatLabel.setTextSize(16); heatLabel.setTextColor(BG);
    heatLabel.setTypeface(App.FONT_BOLD);
    heatLabel.setIncludeFontPadding(false);
    heatLabel.setGravity(Gravity.CENTER_VERTICAL);
    heatLabel.setTranslationY(-getResources().getDisplayMetrics().density * 0.5f);
    LinearLayout.LayoutParams hlLp = new LinearLayout.LayoutParams(-2, -2);
    hlLp.gravity = Gravity.CENTER_VERTICAL;
    heat.addView(heatLabel, hlLp);
    heat.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (busy != null) return;
      if (Watch.connected && k.active()) {
        busy = "Stopping\u2026";
        send(new Job() { public String run() throws Exception {
          try {
            if (useBle()) {
              KettleBle b = Watch.activeBle;
              if (b == null || !b.isConnected()) return "BLE not connected";
              return b.sendPower(false) ? "Stopped" : "BLE stop not available on this firmware";
            }
            k.stop(); return "Stopped";
          } finally { idle(); }
        } });
      } else heatNow();
      render();
    }});
    LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-1, dp(56));
    hLp.setMargins(0, dp(2), 0, dp(2));
    r.addView(heat, hLp);
    p.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 0.5f));

    // Tab 1: Presets
    LinearLayout pr = page(root);
    tabPresets = pr;
    LinearLayout prTop = row(pr);
    prTop.setPadding(0, 0, 0, dp(4));
    TextView prTitle = new TextView(this);
    prTitle.setText("Presets"); prTitle.setTextSize(22); prTitle.setTextColor(FG); prTitle.setTypeface(App.FONT_BOLD);
    prTop.addView(prTitle, new LinearLayout.LayoutParams(0, -2, 1));
    TextView addPreset = pillChip("+ Add", true);
    addPreset.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { panel(); } });
    prTop.addView(addPreset, -2, -2);
    TextView prSub = text(pr, "Star up to 4 favourites for the Prepare screen", 13, DIM);
    prSub.setGravity(Gravity.LEFT);
    prSub.setPadding(0, 0, 0, dp(10));
    presetList = page(pr);

    // Tab 2: History
    LinearLayout hi = page(root);
    tabHistory = hi;
    LinearLayout hiTop = row(hi);
    hiTop.setPadding(0, 0, 0, dp(8));
    TextView hiTitle = new TextView(this);
    hiTitle.setText("History"); hiTitle.setTextSize(22); hiTitle.setTextColor(FG); hiTitle.setTypeface(App.FONT_BOLD);
    hiTop.addView(hiTitle, new LinearLayout.LayoutParams(0, -2, 1));
    histClear = pillChip("Clear", false);
    histClear.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      History.clear(MainActivity.this);
      showHistory();
    }});
    hiTop.addView(histClear, -2, -2);
    historyList = page(hi);

    // Settings screen
    LinearLayout q = page(root);
    settings = q;

    LinearLayout stTop = new LinearLayout(this);
    stTop.setOrientation(0); stTop.setGravity(Gravity.CENTER_VERTICAL);
    stTop.setPadding(0, 0, 0, dp(4));
    ImageView backBtn = new ImageView(this);
    backBtn.setImageResource(getResources().getIdentifier("chevron_left", "drawable", getPackageName()));
    backBtn.setColorFilter(FG);
    backBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
    backBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
    backBtn.setContentDescription("Back");
    GradientDrawable bkBg = new GradientDrawable(); bkBg.setColor(KEY); bkBg.setShape(GradientDrawable.OVAL);
    backBtn.setClickable(true); backBtn.setBackground(rippleRounded(bkBg, 19));
    backBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showSettings(false); } });
    LinearLayout.LayoutParams bkLp = new LinearLayout.LayoutParams(dp(38), dp(38)); bkLp.setMargins(0, 0, dp(12), 0);
    stTop.addView(backBtn, bkLp);
    TextView stTitle = new TextView(this);
    stTitle.setText("Settings"); stTitle.setTextSize(22); stTitle.setTextColor(FG); stTitle.setTypeface(App.FONT_BOLD);
    stTop.addView(stTitle, new LinearLayout.LayoutParams(0, -2, 1));
    verLbl = new TextView(this);
    verLbl.setText("v0.4.22"); verLbl.setTextSize(12); verLbl.setTextColor(DIM);
    verLbl.setPadding(dp(8), dp(6), dp(2), dp(6));
    verLbl.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      long now = android.os.SystemClock.uptimeMillis();
      if (now - lastColorEggTap > 3000) colorEggTaps = 0;
      lastColorEggTap = now;
      colorEggTaps++;
      if (colorEggTaps == 20) {
        colorEggTaps = 0;
        boolean wasUnlocked = kettleColorUnlocked();
        getSharedPreferences("settings", 0).edit().putBoolean("kettleColorUnlocked", true).apply();
        setNote(wasUnlocked ? "Kettle colour already unlocked!" : "Easter egg unlocked: kettle colour!");
        render();
        if (wasUnlocked) showKettleColorPicker();
      }
    }});
    stTop.addView(verLbl, -2, -2);
    q.addView(stTop, new LinearLayout.LayoutParams(-1, -2));

    // Connection card
    LinearLayout cCard = settingsCard(q, "Connection");
    cCard.setPadding(dp(16), dp(14), dp(16), dp(16));
    LinearLayout cStatusRow = new LinearLayout(this);
    cStatusRow.setOrientation(0); cStatusRow.setGravity(Gravity.CENTER_VERTICAL);
    connDot = new View(this);
    LinearLayout.LayoutParams cdLp = new LinearLayout.LayoutParams(dp(8), dp(8)); cdLp.setMargins(0, 0, dp(8), 0);
    cStatusRow.addView(connDot, cdLp);
    conn = new TextView(this);
    conn.setText("Not connected"); conn.setTextSize(15); conn.setTextColor(FG); conn.setTypeface(App.FONT_BOLD);
    cStatusRow.addView(conn, new LinearLayout.LayoutParams(0, -2, 1));
    cCard.addView(cStatusRow, new LinearLayout.LayoutParams(-1, -2));

    ip = new EditText(this);
    styleAccentEditText(ip);
    ip.setHint("Kettle IP address"); ip.setTextColor(FG); ip.setHintTextColor(DIM); ip.setSingleLine();
    ip.setTextSize(15);
    ip.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    ip.setText(getPreferences(0).getString("ip", ""));
    ip.setPadding(dp(12), dp(10), dp(12), dp(10));
    GradientDrawable ipBg = new GradientDrawable(); ipBg.setColor(KEY); ipBg.setCornerRadius(dp(12));
    ip.setBackground(ipBg);
    LinearLayout.LayoutParams ipLp = new LinearLayout.LayoutParams(-1, -2); ipLp.setMargins(0, dp(12), 0, dp(10));
    cCard.addView(ip, ipLp);

    link = new Button(this);
    link.setText("Connect"); link.setTextSize(15); link.setAllCaps(false); link.setTextColor(BG);
    GradientDrawable lkInit = new GradientDrawable(); lkInit.setColor(WOOD); lkInit.setCornerRadius(dp(14));
    link.setBackground(rippleRounded(lkInit, 14));
    link.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (Watch.connected) { ui.removeCallbacks(commit); pending = Double.NaN; startService(new Intent(MainActivity.this, Watch.class).setAction("off")); }
      else connect();
    }});
    LinearLayout cBtns = new LinearLayout(this);
    cBtns.setOrientation(0);
    LinearLayout.LayoutParams lkLp = new LinearLayout.LayoutParams(0, dp(46), 1);
    lkLp.setMargins(0, 0, dp(6), 0);
    cBtns.addView(link, lkLp);
    findBtn = new Button(this);
    findBtn.setText("Find kettle"); findBtn.setTextSize(15); findBtn.setAllCaps(false); findBtn.setTextColor(FG);
    findBtn.setStateListAnimator(null);
    GradientDrawable fbInit = new GradientDrawable();
    fbInit.setColor(KEY); fbInit.setCornerRadius(dp(14)); fbInit.setStroke(dp(1), LINE);
    findBtn.setBackground(rippleRounded(fbInit, 14));
    findBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { findKettle(); }});
    LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(0, dp(46), 1);
    fbLp.setMargins(dp(6), 0, 0, 0);
    cBtns.addView(findBtn, fbLp);
    cCard.addView(cBtns, new LinearLayout.LayoutParams(-1, -2));


    // Appearance card
    LinearLayout aCard = settingsCard(q, "Appearance");
    aCard.setPadding(dp(16), dp(14), dp(16), dp(14));
    LinearLayout aHead = new LinearLayout(this);
    aHead.setOrientation(0); aHead.setGravity(Gravity.CENTER_VERTICAL);
    TextView aLbl = new TextView(this);
    aLbl.setText("Theme"); aLbl.setTextSize(15); aLbl.setTextColor(FG);
    aHead.addView(aLbl, new LinearLayout.LayoutParams(0, -2, 1));
    themeHint = new TextView(this);
    themeHint.setTextSize(12); themeHint.setTextColor(DIM);
    aHead.addView(themeHint, -2, -2);
    LinearLayout.LayoutParams ahLp = new LinearLayout.LayoutParams(-1, -2); ahLp.setMargins(0, 0, 0, dp(10));
    aCard.addView(aHead, ahLp);
    aCard.addView(segTrack(themeBtns,
      new String[]{"Auto", "Light", "Dark"},
      new Runnable[]{
        new Runnable() { public void run() { setThemeMode("auto"); } },
        new Runnable() { public void run() { setThemeMode("light"); } },
        new Runnable() { public void run() { setThemeMode("dark"); } }
      }), new LinearLayout.LayoutParams(-1, -2));

    View aDiv = new View(this); aDiv.setBackgroundColor(LINE);
    LinearLayout.LayoutParams adLp = new LinearLayout.LayoutParams(-1, dp(1));
    adLp.setMargins(0, dp(14), 0, dp(12));
    aCard.addView(aDiv, adLp);

    amoledRow = new LinearLayout(this);
    amoledRow.setOrientation(0); amoledRow.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout amCol = new LinearLayout(this); amCol.setOrientation(1);
    TextView amLbl = new TextView(this);
    amLbl.setText("AMOLED black"); amLbl.setTextSize(15); amLbl.setTextColor(FG);
    amCol.addView(amLbl, -2, -2);
    TextView amSub = new TextView(this);
    amSub.setText("True black instead of dark coffee"); amSub.setTextSize(12); amSub.setTextColor(DIM);
    amCol.addView(amSub, -2, -2);
    amoledRow.addView(amCol, new LinearLayout.LayoutParams(0, -2, 1));

    amoledTrack = new FrameLayout(this);
    amoledTrack.setPadding(dp(3), dp(3), dp(3), dp(3));
    amoledThumb = new View(this);
    amoledTrack.addView(amoledThumb, new FrameLayout.LayoutParams(dp(26), dp(22), Gravity.LEFT | Gravity.CENTER_VERTICAL));
    amoledRow.addView(amoledTrack, new LinearLayout.LayoutParams(dp(54), dp(28)));
    amoledRow.setClickable(true); amoledRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    amoledRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      setAmoled(!amoledOn());
    }});
    aCard.addView(amoledRow, new LinearLayout.LayoutParams(-1, -2));

    View tDiv = new View(this); tDiv.setBackgroundColor(LINE);
    LinearLayout.LayoutParams tdLp = new LinearLayout.LayoutParams(-1, dp(1));
    tdLp.setMargins(0, dp(12), 0, dp(12));
    aCard.addView(tDiv, tdLp);

    LinearLayout tsHead = new LinearLayout(this);
    tsHead.setOrientation(0); tsHead.setGravity(Gravity.CENTER_VERTICAL);
    TextView tsLbl = new TextView(this);
    tsLbl.setText("Text size"); tsLbl.setTextSize(15); tsLbl.setTextColor(FG);
    tsHead.addView(tsLbl, new LinearLayout.LayoutParams(0, -2, 1));
    final TextView tsVal = new TextView(this);
    final float curScale = textScalePref();
    tsVal.setText(Math.round(curScale * 100) + "%");
    tsVal.setTextSize(13); tsVal.setTextColor(WOOD); tsVal.setTypeface(App.FONT_BOLD);
    tsVal.setPadding(dp(8), dp(2), dp(2), dp(2));
    tsVal.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (Math.abs(textScalePref() - 1.0f) > 0.001f) setTextScale(1.0f);
    }});
    tsHead.addView(tsVal, -2, -2);
    aCard.addView(tsHead, new LinearLayout.LayoutParams(-1, -2));

    TextView tsSub = new TextView(this);
    tsSub.setText("Tap % to reset to 100%"); tsSub.setTextSize(11.5f); tsSub.setTextColor(DIM);
    LinearLayout.LayoutParams tssLp = new LinearLayout.LayoutParams(-1, -2);
    tssLp.setMargins(0, dp(1), 0, dp(6));
    aCard.addView(tsSub, tssLp);

    SeekBar tsBar = new SeekBar(this);
    tsBar.setMax(8); // 80% .. 120% in 5% steps
    tsBar.setProgress(Math.max(0, Math.min(8, Math.round((curScale - 0.8f) / 0.05f))));
    tsBar.setProgressTintList(android.content.res.ColorStateList.valueOf(WOOD));
    tsBar.setThumbTintList(android.content.res.ColorStateList.valueOf(WOOD));
    tsBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(KEY));
    tsBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar sb, int prog, boolean fromUser) {
        tsVal.setText((80 + prog * 5) + "%");
      }
      public void onStartTrackingTouch(SeekBar sb) {}
      public void onStopTrackingTouch(SeekBar sb) {
        float nv = 0.8f + sb.getProgress() * 0.05f;
        if (Math.abs(nv - textScalePref()) > 0.001f) setTextScale(nv);
      }
    });
    aCard.addView(tsBar, new LinearLayout.LayoutParams(-1, -2));

    View mDiv = new View(this); mDiv.setBackgroundColor(LINE);
    LinearLayout.LayoutParams mdLp = new LinearLayout.LayoutParams(-1, dp(1));
    mdLp.setMargins(0, dp(12), 0, dp(12));
    aCard.addView(mDiv, mdLp);

    LinearLayout monoRow = new LinearLayout(this);
    monoRow.setOrientation(0); monoRow.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout mCol = new LinearLayout(this); mCol.setOrientation(1);
    TextView mLbl = new TextView(this);
    mLbl.setText("Monochrome temperature bar"); mLbl.setTextSize(15); mLbl.setTextColor(FG);
    mCol.addView(mLbl, -2, -2);
    TextView mSub = new TextView(this);
    mSub.setText("Use accent colour instead of gradient"); mSub.setTextSize(12); mSub.setTextColor(DIM);
    mCol.addView(mSub, -2, -2);
    monoRow.addView(mCol, new LinearLayout.LayoutParams(0, -2, 1));

    monoTrack = new FrameLayout(this);
    monoTrack.setPadding(dp(3), dp(3), dp(3), dp(3));
    monoThumb = new View(this);
    monoTrack.addView(monoThumb, new FrameLayout.LayoutParams(dp(26), dp(22), Gravity.LEFT | Gravity.CENTER_VERTICAL));
    monoRow.addView(monoTrack, new LinearLayout.LayoutParams(dp(54), dp(28)));
    monoRow.setClickable(true); monoRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    monoRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      monoTemp = !monoTemp;
      getSharedPreferences("settings", 0).edit().putBoolean("monoTemp", monoTemp).apply();
      styleSwitch(monoTrack, monoThumb, monoTemp);
      if (dial != null) dial.invalidate();
    }});
    aCard.addView(monoRow, new LinearLayout.LayoutParams(-1, -2));

    kettleColorDiv = new View(this); kettleColorDiv.setBackgroundColor(LINE);
    LinearLayout.LayoutParams kcdLp = new LinearLayout.LayoutParams(-1, dp(1));
    kcdLp.setMargins(0, dp(12), 0, dp(12));
    aCard.addView(kettleColorDiv, kcdLp);

    kettleColorRow = new LinearLayout(this);
    kettleColorRow.setOrientation(0); kettleColorRow.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout kcCol = new LinearLayout(this); kcCol.setOrientation(1);
    TextView kcLbl = new TextView(this);
    kcLbl.setText("Kettle colour"); kcLbl.setTextSize(15); kcLbl.setTextColor(FG);
    kcCol.addView(kcLbl, -2, -2);
    TextView kcSub = new TextView(this);
    kcSub.setText("Pick a Fellow Stagg EKG finish"); kcSub.setTextSize(12); kcSub.setTextColor(DIM);
    kcCol.addView(kcSub, -2, -2);
    kettleColorRow.addView(kcCol, new LinearLayout.LayoutParams(0, -2, 1));
    kettleColorVal = new TextView(this);
    kettleColorVal.setText(Dial.KETTLE_COLOR_NAMES[Math.max(0, Math.min(Dial.KETTLE_COLOR_NAMES.length - 1, kettleColorIdx))]);
    kettleColorVal.setTextSize(13); kettleColorVal.setTextColor(WOOD); kettleColorVal.setTypeface(App.FONT_BOLD);
    kettleColorVal.setGravity(Gravity.RIGHT);
    LinearLayout.LayoutParams kcvLp = new LinearLayout.LayoutParams(-2, -2);
    kcvLp.setMargins(dp(8), 0, 0, 0);
    kettleColorRow.addView(kettleColorVal, kcvLp);
    kettleColorRow.setClickable(true);
    kettleColorRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    kettleColorRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      showKettleColorPicker();
    }});
    aCard.addView(kettleColorRow, new LinearLayout.LayoutParams(-1, -2));

    // Preferences grouped card
    LinearLayout pCard = settingsCard(q, "Preferences");
    pCard.setPadding(dp(16), dp(4), dp(16), dp(4));

    LinearLayout uRow = new LinearLayout(this);
    uRow.setOrientation(0); uRow.setGravity(Gravity.CENTER_VERTICAL);
    uRow.setPadding(0, dp(12), 0, dp(12));
    TextView uLbl = new TextView(this);
    uLbl.setText("Temperature units"); uLbl.setTextSize(15); uLbl.setTextColor(FG);
    uRow.addView(uLbl, new LinearLayout.LayoutParams(0, -2, 1));
    uRow.addView(segTrack(unitBtns, new String[]{"\u00b0C", "\u00b0F"}, new Runnable[]{units(true), units(false)}),
      new LinearLayout.LayoutParams(dp(120), -2));
    pCard.addView(uRow, new LinearLayout.LayoutParams(-1, -2));

    View pDiv1 = new View(this); pDiv1.setBackgroundColor(LINE);
    pCard.addView(pDiv1, new LinearLayout.LayoutParams(-1, dp(1)));

    LinearLayout fRow = new LinearLayout(this);
    fRow.setOrientation(0); fRow.setGravity(Gravity.CENTER_VERTICAL);
    fRow.setPadding(0, dp(12), 0, dp(12));
    TextView fLbl = new TextView(this);
    fLbl.setText("Time format"); fLbl.setTextSize(15); fLbl.setTextColor(FG);
    fRow.addView(fLbl, new LinearLayout.LayoutParams(0, -2, 1));
    fRow.addView(segTrack(fmtBtns, new String[]{"12h", "24h"}, new Runnable[]{timeFmt(false), timeFmt(true)}),
      new LinearLayout.LayoutParams(dp(120), -2));
    pCard.addView(fRow, new LinearLayout.LayoutParams(-1, -2));

    View pDiv2 = new View(this); pDiv2.setBackgroundColor(LINE);
    pCard.addView(pDiv2, new LinearLayout.LayoutParams(-1, dp(1)));

    LinearLayout hRow = new LinearLayout(this);
    hRow.setOrientation(0); hRow.setGravity(Gravity.CENTER_VERTICAL);
    hRow.setPadding(0, dp(12), 0, dp(12));
    LinearLayout hCol = new LinearLayout(this); hCol.setOrientation(1);
    TextView hLbl = new TextView(this);
    hLbl.setText("Hold duration"); hLbl.setTextSize(15); hLbl.setTextColor(FG);
    hCol.addView(hLbl, -2, -2);
    TextView hSub = new TextView(this);
    hSub.setText("Default when preset has no hold"); hSub.setTextSize(12); hSub.setTextColor(DIM);
    hCol.addView(hSub, -2, -2);
    hRow.addView(hCol, new LinearLayout.LayoutParams(0, -2, 1));
    holdVal = new TextView(this);
    holdVal.setText("Off"); holdVal.setTextSize(13); holdVal.setTextColor(FG); holdVal.setTypeface(App.FONT_BOLD);
    holdVal.setPadding(dp(14), dp(7), dp(14), dp(7));
    GradientDrawable hvBg = new GradientDrawable(); hvBg.setColor(KEY); hvBg.setCornerRadius(dp(12));
    holdVal.setBackground(rippleRounded(hvBg, 12));
    hRow.addView(holdVal, -2, -2);
    hRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (holdBusy) return;
      int curDef = getDefaultHold();
      final int cur = curDef < 0 ? 0 : curDef;
      final int next = cur >= 60 ? 0 : (cur / 15 + 1) * 15;
      setDefaultHold(next);
      if (!Watch.connected) { render(); return; }
      holdBusy = true; holdPending = next;
      render();
      send(new Job() { public String run() throws Exception {
        try {
          if (useBle()) {
            KettleBle b = Watch.activeBle;
            if (b == null || !b.isConnected()) return null;
            if (!b.setHold(next)) return "Hold time not supported over BLE on this firmware";
            k.hold = next;
            return null;
          }
          k.setHold(next); return null;
        }
        finally { ui.post(new Runnable() { public void run() { holdBusy = false; holdPending = -1; render(); } }); }
      }});
    }});
    pCard.addView(hRow, new LinearLayout.LayoutParams(-1, -2));

    View pDiv3 = new View(this); pDiv3.setBackgroundColor(LINE);
    pCard.addView(pDiv3, new LinearLayout.LayoutParams(-1, dp(1)));

    LinearLayout nRow = new LinearLayout(this);
    nRow.setOrientation(0); nRow.setGravity(Gravity.CENTER_VERTICAL);
    nRow.setPadding(0, dp(12), 0, dp(12));
    LinearLayout nCol = new LinearLayout(this); nCol.setOrientation(1);
    TextView nLbl = new TextView(this);
    nLbl.setText("Ready alert"); nLbl.setTextSize(15); nLbl.setTextColor(FG);
    nCol.addView(nLbl, -2, -2);
    TextView nSub = new TextView(this);
    nSub.setText("Notify when water reaches target temp"); nSub.setTextSize(12); nSub.setTextColor(DIM);
    nCol.addView(nSub, -2, -2);
    nRow.addView(nCol, new LinearLayout.LayoutParams(0, -2, 1));
    readyTrack = new FrameLayout(this);
    readyTrack.setPadding(dp(3), dp(3), dp(3), dp(3));
    readyThumb = new View(this);
    readyTrack.addView(readyThumb, new FrameLayout.LayoutParams(dp(26), dp(22), Gravity.LEFT | Gravity.CENTER_VERTICAL));
    nRow.addView(readyTrack, new LinearLayout.LayoutParams(dp(54), dp(28)));
    nRow.setClickable(true); nRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    nRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      setNotifyReady(!notifyReadyOn());
    }});
    pCard.addView(nRow, new LinearLayout.LayoutParams(-1, -2));

    View pDivN = new View(this); pDivN.setBackgroundColor(LINE);
    pCard.addView(pDivN, new LinearLayout.LayoutParams(-1, dp(1)));

    LinearLayout snRow = new LinearLayout(this);
    snRow.setOrientation(0); snRow.setGravity(Gravity.CENTER_VERTICAL);
    snRow.setPadding(0, dp(12), 0, dp(12));
    LinearLayout snCol = new LinearLayout(this); snCol.setOrientation(1);
    TextView snLbl = new TextView(this);
    snLbl.setText("Persistent notification"); snLbl.setTextSize(15); snLbl.setTextColor(FG);
    snCol.addView(snLbl, -2, -2);
    TextView snSub = new TextView(this);
    snSub.setText("Helps keep connection alive in background"); snSub.setTextSize(12); snSub.setTextColor(DIM);
    snCol.addView(snSub, -2, -2);
    snRow.addView(snCol, new LinearLayout.LayoutParams(0, -2, 1));
    notifTrack = new FrameLayout(this);
    notifTrack.setPadding(dp(3), dp(3), dp(3), dp(3));
    notifThumb = new View(this);
    notifTrack.addView(notifThumb, new FrameLayout.LayoutParams(dp(26), dp(22), Gravity.LEFT | Gravity.CENTER_VERTICAL));
    snRow.addView(notifTrack, new LinearLayout.LayoutParams(dp(54), dp(28)));
    snRow.setClickable(true); snRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    snRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      setStatusNotif(!statusNotifOn());
    }});
    pCard.addView(snRow, new LinearLayout.LayoutParams(-1, -2));

    View pDiv4 = new View(this); pDiv4.setBackgroundColor(LINE);
    pCard.addView(pDiv4, new LinearLayout.LayoutParams(-1, dp(1)));

    LinearLayout iRow = new LinearLayout(this);
    iRow.setOrientation(0); iRow.setGravity(Gravity.CENTER_VERTICAL);
    iRow.setPadding(0, dp(12), 0, dp(12));
    LinearLayout iCol = new LinearLayout(this); iCol.setOrientation(1);
    TextView iLbl = new TextView(this);
    iLbl.setText("15-min idle timeout"); iLbl.setTextSize(15); iLbl.setTextColor(FG);
    iCol.addView(iLbl, -2, -2);
    TextView iSub = new TextView(this);
    iSub.setText("Disconnect after 15 minutes of inactivity"); iSub.setTextSize(12); iSub.setTextColor(DIM);
    iCol.addView(iSub, -2, -2);
    iRow.addView(iCol, new LinearLayout.LayoutParams(0, -2, 1));
    idleTrack = new FrameLayout(this);
    idleTrack.setPadding(dp(3), dp(3), dp(3), dp(3));
    idleThumb = new View(this);
    idleTrack.addView(idleThumb, new FrameLayout.LayoutParams(dp(26), dp(22), Gravity.LEFT | Gravity.CENTER_VERTICAL));
    iRow.addView(idleTrack, new LinearLayout.LayoutParams(dp(54), dp(28)));
    iRow.setClickable(true); iRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    iRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      setIdleTimeout(!idleTimeoutOn());
    }});
    pCard.addView(iRow, new LinearLayout.LayoutParams(-1, -2));

    punDiv = new View(this); punDiv.setBackgroundColor(LINE);
    pCard.addView(punDiv, new LinearLayout.LayoutParams(-1, dp(1)));

    punRow = new LinearLayout(this);
    punRow.setOrientation(0); punRow.setGravity(Gravity.CENTER_VERTICAL);
    punRow.setPadding(0, dp(12), 0, dp(12));
    LinearLayout punCol = new LinearLayout(this); punCol.setOrientation(1);
    TextView punLbl = new TextView(this);
    punLbl.setText("Punny ready text"); punLbl.setTextSize(15); punLbl.setTextColor(FG);
    punCol.addView(punLbl, -2, -2);
    TextView punSub = new TextView(this);
    punSub.setText("Show a random coffee pun when ready"); punSub.setTextSize(12); punSub.setTextColor(DIM);
    punCol.addView(punSub, -2, -2);
    punRow.addView(punCol, new LinearLayout.LayoutParams(0, -2, 1));
    punTrack = new FrameLayout(this);
    punTrack.setPadding(dp(3), dp(3), dp(3), dp(3));
    punThumb = new View(this);
    punTrack.addView(punThumb, new FrameLayout.LayoutParams(dp(26), dp(22), Gravity.LEFT | Gravity.CENTER_VERTICAL));
    punRow.addView(punTrack, new LinearLayout.LayoutParams(dp(54), dp(28)));
    punRow.setClickable(true); punRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    punRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      setFunReady(!funReadyOn());
    }});
    pCard.addView(punRow, new LinearLayout.LayoutParams(-1, -2));

    // Experimental card at the bottom of Settings
    LinearLayout expCard = settingsCard(q, "Experimental");
    expCard.setPadding(dp(16), dp(14), dp(16), dp(14));
    LinearLayout bleRow = new LinearLayout(this);
    bleRow.setOrientation(0); bleRow.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout bCol = new LinearLayout(this); bCol.setOrientation(1);
    TextView bLbl = new TextView(this);
    bLbl.setText("BLE fallback"); bLbl.setTextSize(15); bLbl.setTextColor(FG);
    bCol.addView(bLbl, -2, -2);
    TextView bSub = new TextView(this);
    bSub.setText("Use Bluetooth if Wi-Fi drops (1.2.26+)"); bSub.setTextSize(12); bSub.setTextColor(DIM);
    bCol.addView(bSub, -2, -2);
    bleRow.addView(bCol, new LinearLayout.LayoutParams(0, -2, 1));

    bleTrack = new FrameLayout(this);
    bleTrack.setPadding(dp(3), dp(3), dp(3), dp(3));
    bleThumb = new View(this);
    bleTrack.addView(bleThumb, new FrameLayout.LayoutParams(dp(26), dp(22), Gravity.LEFT | Gravity.CENTER_VERTICAL));
    bleRow.addView(bleTrack, new LinearLayout.LayoutParams(dp(54), dp(28)));
    bleRow.setClickable(true); bleRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    bleRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (!bleFallback && !ensureBlePerm(false)) return;
      bleFallback = !bleFallback;
      getSharedPreferences("settings", 0).edit().putBoolean("bleFallback", bleFallback).apply();
      styleSwitch(bleTrack, bleThumb, bleFallback);
      setNote(bleFallback ? "BLE fallback enabled" : "BLE fallback disabled");
    }});
    expCard.addView(bleRow, new LinearLayout.LayoutParams(-1, -2));

    View boDiv = new View(this); boDiv.setBackgroundColor(LINE);
    LinearLayout.LayoutParams bodLp = new LinearLayout.LayoutParams(-1, dp(1));
    bodLp.setMargins(0, dp(12), 0, dp(12));
    expCard.addView(boDiv, bodLp);

    LinearLayout bleOnlyRow = new LinearLayout(this);
    bleOnlyRow.setOrientation(0); bleOnlyRow.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout boCol = new LinearLayout(this); boCol.setOrientation(1);
    TextView boLbl = new TextView(this);
    boLbl.setText("BLE only mode"); boLbl.setTextSize(15); boLbl.setTextColor(FG);
    boCol.addView(boLbl, -2, -2);
    TextView boSub = new TextView(this);
    boSub.setText("Skip Wi-Fi and connect via Bluetooth"); boSub.setTextSize(12); boSub.setTextColor(DIM);
    boCol.addView(boSub, -2, -2);
    bleOnlyRow.addView(boCol, new LinearLayout.LayoutParams(0, -2, 1));

    bleOnlyTrack = new FrameLayout(this);
    bleOnlyTrack.setPadding(dp(3), dp(3), dp(3), dp(3));
    bleOnlyThumb = new View(this);
    bleOnlyTrack.addView(bleOnlyThumb, new FrameLayout.LayoutParams(dp(26), dp(22), Gravity.LEFT | Gravity.CENTER_VERTICAL));
    bleOnlyRow.addView(bleOnlyTrack, new LinearLayout.LayoutParams(dp(54), dp(28)));
    bleOnlyRow.setClickable(true); bleOnlyRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    bleOnlyRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      if (!bleOnly && !ensureBlePerm(true)) return;
      bleOnly = !bleOnly;
      getSharedPreferences("settings", 0).edit().putBoolean("bleOnly", bleOnly).apply();
      styleSwitch(bleOnlyTrack, bleOnlyThumb, bleOnly);
      setNote(bleOnly ? "BLE only mode enabled \u00b7 tap Connect to scan" : "BLE only mode disabled");
    }});
    expCard.addView(bleOnlyRow, new LinearLayout.LayoutParams(-1, -2));

    crashLogDiv = new View(this); crashLogDiv.setBackgroundColor(LINE);
    LinearLayout.LayoutParams cldLp = new LinearLayout.LayoutParams(-1, dp(1));
    cldLp.setMargins(0, dp(12), 0, dp(12));
    expCard.addView(crashLogDiv, cldLp);

    crashLogRow = new LinearLayout(this);
    crashLogRow.setOrientation(0); crashLogRow.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout clCol = new LinearLayout(this); clCol.setOrientation(1);
    TextView clLbl = new TextView(this);
    clLbl.setText("Last crash log"); clLbl.setTextSize(15); clLbl.setTextColor(FG);
    clCol.addView(clLbl, -2, -2);
    TextView clSub = new TextView(this);
    clSub.setText("Tap to view, copy, or clear"); clSub.setTextSize(12); clSub.setTextColor(DIM);
    clCol.addView(clSub, -2, -2);
    crashLogRow.addView(clCol, new LinearLayout.LayoutParams(0, -2, 1));
    TextView clAct = new TextView(this);
    clAct.setText("View"); clAct.setTextSize(13); clAct.setTextColor(WOOD); clAct.setTypeface(App.FONT_BOLD);
    crashLogRow.addView(clAct, -2, -2);
    crashLogRow.setClickable(true);
    crashLogRow.setBackground(rippleRounded(new android.graphics.drawable.ColorDrawable(0x00000000), 10));
    crashLogRow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showCrashLogSheet(); }});
    expCard.addView(crashLogRow, new LinearLayout.LayoutParams(-1, -2));




    note = new TextView(this);
    note.setTextSize(13); note.setTextColor(FG); note.setGravity(Gravity.CENTER);
    note.setPadding(dp(16), dp(10), dp(16), dp(10));
    GradientDrawable noteBg = new GradientDrawable();
    noteBg.setColor(CARD); noteBg.setCornerRadius(dp(18)); noteBg.setStroke(dp(1), LINE);
    note.setBackground(noteBg);
    note.setElevation(dp(6));
    note.setAlpha(0f);
    note.setVisibility(View.GONE);
    FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    nlp.setMargins(dp(20), 0, dp(20), dp(56));
    body.addView(note, nlp);

    buildNavBar(shell);
    setContentView(shell);
    showPresets();
    boolean reopen = getPreferences(0).getBoolean("reopenSettings", false);
    if (reopen) { getPreferences(0).edit().remove("reopenSettings").apply(); getWindow().setWindowAnimations(0); overridePendingTransition(0, 0); }
    if (ip.length() == 0 || reopen) showSettings(true);
    else { switchTab(0); if (!safe) connect(); }
    render();
    ui.post(poll);
  }

  @Override protected void onResume() {
    super.onResume();
    Watch.onBleUpdate = new Runnable() { public void run() { ui.post(new Runnable() { public void run() { if (visible) render(); } }); } };
    visible = true;
    syncWifiBanner();
    try {
      android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
      if (uiWifiCb == null) {
        uiWifiCb = new android.net.ConnectivityManager.NetworkCallback() {
          @Override public void onAvailable(android.net.Network n) { ui.post(new Runnable() { public void run() { syncWifiBanner(); } }); }
          @Override public void onLost(android.net.Network n) { ui.post(new Runnable() { public void run() { syncWifiBanner(); } }); }
        };
      }
      cm.registerNetworkCallback(new android.net.NetworkRequest.Builder().addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI).build(), uiWifiCb);
    } catch (Exception ignored) {}
    if (Watch.connected) { watch(); if (k.legacy) exec(new Job() { public String run() throws Exception { k.readHold(); return null; } }); } }
  @Override protected void onPause() {
    super.onPause();
    Watch.onBleUpdate = null;
    visible = false;
    if (uiWifiCb != null) {
      try { ((android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(uiWifiCb); } catch (Exception ignored) {}
    }
  }
  @Override protected void onDestroy() { super.onDestroy(); ui.removeCallbacks(poll); }
  @Override public void onBackPressed() {
    if (settings != null && settings.getVisibility() == View.VISIBLE) showSettings(false);
    else if (activeTab != 0) switchTab(0);
    else moveTaskToBack(true);
  }

  @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    if (requestCode == REQ_BLE) {
      boolean ok = grantResults != null && grantResults.length > 0;
      if (grantResults != null) for (int r : grantResults) if (r != android.content.pm.PackageManager.PERMISSION_GRANTED) ok = false;
      if (bleReqForOnly) {
        bleOnly = ok;
        getSharedPreferences("settings", 0).edit().putBoolean("bleOnly", bleOnly).apply();
        if (bleOnlyTrack != null) styleSwitch(bleOnlyTrack, bleOnlyThumb, bleOnly);
        setNote(ok ? "BLE only mode enabled \u00b7 tap Connect to scan" : "Bluetooth permission denied");
      } else {
        bleFallback = ok;
        getSharedPreferences("settings", 0).edit().putBoolean("bleFallback", bleFallback).apply();
        if (bleTrack != null) styleSwitch(bleTrack, bleThumb, bleFallback);
        setNote(ok ? "BLE fallback enabled" : "Bluetooth permission denied");
      }
    }
  }
}
