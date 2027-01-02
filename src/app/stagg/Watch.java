package app.stagg;
import android.app.*;
import android.content.*;
import android.net.*;
import android.net.wifi.WifiManager;
import android.os.*;

/** Shows the kettle while connected, and runs the safety checks while heating. */
public class Watch extends Service {
  @Override protected void attachBaseContext(Context base) {
    android.content.SharedPreferences _wsp = base.getSharedPreferences("settings", 0);
    String lang = _wsp.getString("appLang", _wsp.getString("debugLang", ""));
    if (lang != null && lang.length() > 0) {
      android.content.res.Configuration cfg = new android.content.res.Configuration(base.getResources().getConfiguration());
      java.util.Locale _loc = java.util.Locale.forLanguageTag(lang); cfg.setLocale(_loc); cfg.setLayoutDirection(_loc);
      super.attachBaseContext(base.createConfigurationContext(cfg));
    } else { super.attachBaseContext(base); }
  }

  private String cachedLang;
  private Context cachedLocCtx;
  Context locCtx() {
    android.content.SharedPreferences sp = getSharedPreferences("settings", 0);
    String lang = sp.getString("appLang", sp.getString("debugLang", ""));
    if (lang == null) lang = "";
    if (cachedLocCtx != null && lang.equals(cachedLang)) return cachedLocCtx;
    cachedLang = lang;
    Context app = getApplicationContext();
    if (lang.length() > 0) {
      android.content.res.Configuration cfg = new android.content.res.Configuration(app.getResources().getConfiguration());
      java.util.Locale loc = java.util.Locale.forLanguageTag(lang);
      cfg.setLocale(loc); cfg.setLayoutDirection(loc);
      cachedLocCtx = app.createConfigurationContext(cfg);
    } else {
      cachedLocCtx = app;
    }
    return cachedLocCtx;
  }
  String ts(int id) { return locCtx().getString(id); }
  String ts(int id, Object... args) { return locCtx().getString(id, args); }

  static final Kettle k = new Kettle();
  static final Handler net;
  static volatile String alert, error;
  static volatile boolean connected, closeApp;
  static final long IDLE = 900000;
  static volatile long used;

  /** A command from the person: restart the 15-minute idle countdown. */
  static void touch(Context c) {
    used = SystemClock.elapsedRealtime();
    // an alarm, so it still fires if the phone is asleep
    PendingIntent p = PendingIntent.getService(c, 3, new Intent(c, Watch.class).setAction("idle"), PendingIntent.FLAG_IMMUTABLE);
    ((AlarmManager) c.getSystemService(ALARM_SERVICE)).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, used + IDLE, p);
  }

  static void cancelIdle(Context c) {
    PendingIntent p = PendingIntent.getService(c, 3, new Intent(c, Watch.class).setAction("idle"), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
    if (p != null) {
      ((AlarmManager) c.getSystemService(ALARM_SERVICE)).cancel(p);
      p.cancel();
    }
  }
  static { HandlerThread t = new HandlerThread("net"); t.start(); net = new Handler(t.getLooper()); }
  PowerManager.WakeLock cpu;
  WifiManager.WifiLock wifi;
  ConnectivityManager.NetworkCallback wifiCb;
  String said;
  static volatile KettleBle activeBle;
  static volatile Runnable onBleUpdate;
  KettleBle ble;
  int httpFailStreak;

  final Runnable poll = new Runnable() { public void run() {
    boolean idleOn = Watch.this.getSharedPreferences("settings", 0).getBoolean("idleTimeout", true);
    if (idleOn && connected && !k.monitoring && !k.active() && SystemClock.elapsedRealtime() - used >= IDLE) {
      connected = false;
      cancelIdle(Watch.this);
      alert = "Disconnected after 15 minutes with no activity.";
      manager().notify(3, note("ended", 3, ts(R.string.notif_disconnected), ts(R.string.notif_idle_body), false));
    }
    if (!connected && !k.monitoring) { stopForeground(true); stopSelf(); return; }
    boolean preActive = k.active();
    boolean preOnBase = !Double.isNaN(k.temp);
    String m = null;
    boolean bleOnly = Watch.this.getSharedPreferences("settings", 0).getBoolean("bleOnly", false);
    boolean bleOn = bleOnly || Watch.this.getSharedPreferences("settings", 0).getBoolean("bleFallback", false);
    if (!bleOn && ble != null) { ble.disconnect(); ble = null; activeBle = null; }
    if (bleOnly) {
      if (ble == null) {
        ble = new KettleBle(Watch.this, new KettleBle.Listener() {
          public void onStatus(double tc, double goal, String st, boolean lifted) {
            long now = System.currentTimeMillis();
            if (lifted) { k.holdStart = 0; k.holdTrackable = true; }
            else if (st.equalsIgnoreCase("S_Hold")) { if (k.holdTrackable && k.holdStart == 0) k.holdStart = now; }
            else { k.holdTrackable = true; if (!st.equalsIgnoreCase("S_Heat")) k.holdStart = 0; }
            k.temp = tc;
            k.target = goal;
            k.state = st;
            k.lastOk = now;
            k.lost = false;
            error = null;
            Runnable cb = onBleUpdate; if (cb != null) cb.run();
          }
          public void onSettings(double goal, boolean isC, int hm) {
            k.target = goal;
            k.celsius = isC;
            if (hm >= 0) k.hold = hm;
          }
          public void onSchedule(boolean enabled, int hour, int minute, double tempC) {
            if (!enabled) { k.schedOn = 0; return; }
            if (k.schedOn != 2) k.schedOn = 1;
            k.schedHour = hour;
            k.schedMin = minute;
            if (!Double.isNaN(tempC)) {
              k.schedC = tempC;
              k.schedF = (int) Math.round(tempC * 1.8 + 32);
            }
          }
          public void onClockMode(int cm) {
            k.clockMode = cm;
          }
          public void onState(String msg) {
            if (!ble.isFresh()) error = msg;
          }
        });
        activeBle = ble;
        ble.scanAndConnect();
      }
      if (ble.isFresh()) error = null;
    } else {
      try {
        m = k.tick();
        error = null;
        httpFailStreak = 0;
        if (ble != null) { ble.disconnect(); ble = null; activeBle = null; }
      } catch (Exception e) {
        httpFailStreak++;
        if (bleOn && (ble != null || httpFailStreak >= 2)) {
          if (ble == null) {
            ble = new KettleBle(Watch.this, new KettleBle.Listener() {
              public void onStatus(double tc, double goal, String st, boolean lifted) {
                k.temp = tc;
                k.target = goal;
                k.state = st;
                k.lastOk = System.currentTimeMillis();
                k.lost = false;
                error = null;
                Runnable cb = onBleUpdate; if (cb != null) cb.run();
              }
              public void onSettings(double goal, boolean isC, int hm) {
                k.target = goal;
                k.celsius = isC;
                if (hm >= 0) k.hold = hm;
              }
              public void onSchedule(boolean enabled, int hour, int minute, double tempC) {
                if (!enabled) { k.schedOn = 0; return; }
                if (k.schedOn != 2) k.schedOn = 1;
                k.schedHour = hour;
                k.schedMin = minute;
                if (!Double.isNaN(tempC)) {
                  k.schedC = tempC;
                  k.schedF = (int) Math.round(tempC * 1.8 + 32);
                }
              }
              public void onClockMode(int cm) {
                k.clockMode = cm;
              }
              public void onState(String msg) {}
            });
            activeBle = ble;
            ble.scanAndConnect();
          }
          error = ble.isFresh() ? null : e.getMessage();
        } else {
          error = e.getMessage();
        }
      }
    }
    if ((preActive && !k.active()) || (preOnBase && Double.isNaN(k.temp))) touch(Watch.this);
    if (m != null) warn(m);
    if (k.holdEnded) {
      k.holdEnded = false; connected = false;
      alert = "Disconnected because the hold ended. The kettle is off.";
      manager().notify(3, note("ended", 3, ts(R.string.notif_disconnected), ts(R.string.notif_hold_ended), false));
    }
    hold(k.monitoring);
    show();
    net.postDelayed(this, k.monitoring ? 1000 : 3000);
  }};

  /** Keep the phone awake only while heating. */
  void hold(boolean on) {
    if (on == cpu.isHeld()) return;
    if (on) { said = null; cpu.acquire(); wifi.acquire(); } else { cpu.release(); wifi.release(); }
  }

  String[] summaryParts() {
    if (error != null) {
      boolean bo = getSharedPreferences("settings", 0).getBoolean("bleOnly", false);
      return new String[]{bo ? ts(R.string.conn_ble_connecting) : ts(R.string.notif_cant_reach), bo ? ts(R.string.notif_ble_nearby) : ts(R.string.notif_check_wifi)};
    }
    if (Double.isNaN(k.temp)) return new String[]{ts(R.string.notif_off_base), ts(R.string.notif_place_base)};
    String water = ts(R.string.water_temp, MainActivity.fmt(k.temp));
    if (k.cooling()) return new String[]{ts(R.string.notif_cooling_to, MainActivity.fmt(k.target)), water};
    if (k.heating()) return new String[]{ts(R.string.notif_heating_to, MainActivity.fmt(k.target)), water};
    if (k.active()) return new String[]{ts(R.string.notif_holding, MainActivity.fmt(k.target)), water};
    return new String[]{ts(R.string.msg_connected), water};
  }

  boolean statusNotifOn() { return getSharedPreferences("settings", 0).getBoolean("statusNotif", true); }

  void show() {
    if (statusNotifOn()) {
      String[] sp = summaryParts();
      manager().notify(1, note("watch", 2, sp[0], sp[1], true));
    } else manager().cancel(1);
  }

  void warn(String m) {
    alert = m;
    if (!m.equals(said)) manager().notify(2, note("alert", 4, ts(R.string.notif_kettle_alert), m, false));
    said = m;
  }

  NotificationManager manager() { return (NotificationManager) getSystemService(NOTIFICATION_SERVICE); }

  Notification note(String channel, int importance, String title, String text, boolean ongoing) {
    Notification.Builder b = new Notification.Builder(this);
    try { // channels are newer than the build SDK
      Class<?> c = Class.forName("android.app.NotificationChannel");
      Object ch = c.getConstructor(String.class, CharSequence.class, int.class).newInstance(channel, ongoing ? "Kettle status" : channel.equals("ended") ? "Disconnections" : channel.equals("ready") ? "Water ready" : "Safety warnings", importance);
      NotificationManager.class.getMethod("createNotificationChannel", c).invoke(manager(), ch);
      Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, channel);
    } catch (Exception e) { throw new RuntimeException(e); }
    boolean corvoIcon = getSharedPreferences("settings", 0).getInt("kettleModel", 0) == 1;
    int statId = getResources().getIdentifier(corvoIcon ? "stat_corvo" : "stat", "drawable", getPackageName());
    if (statId == 0) statId = getResources().getIdentifier("stat", "drawable", getPackageName());
    b.setSmallIcon(statId)
     .setContentTitle(title)
     .setOngoing(ongoing).setAutoCancel(!ongoing).setOnlyAlertOnce(ongoing)
     .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
    if (text != null && text.length() > 0) {
      b.setContentText(text);
      if (!ongoing) b.setStyle(new Notification.BigTextStyle().bigText(text));
    }
    if (ongoing) {
      long endMs = k.holdEndMs();
      if (endMs > System.currentTimeMillis()) {
        b.setWhen(endMs).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);
      } else {
        b.setUsesChronometer(false).setShowWhen(false);
      }
    }
    if (ongoing && k.active()) b.addAction(0, ts(R.string.notif_stop), action("stop", 1));
    if (ongoing) b.addAction(0, ts(R.string.conn_disconnect), action("off", 2));
    return b.build();
  }

  PendingIntent action(String name, int code) {
    return PendingIntent.getService(this, code, new Intent(this, Watch.class).setAction(name), PendingIntent.FLAG_IMMUTABLE);
  }

  @Override public void onCreate() {
    cpu = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "stagg:watch");
    wifi = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "stagg:watch");
    cpu.setReferenceCounted(false); wifi.setReferenceCounted(false);
    k.runListener = new Kettle.RunListener() {
      public void finished(double startC, double targetC, int seconds, String outcome, java.util.ArrayList<float[]> curve) {
        History.add(Watch.this, startC, targetC, seconds, outcome, curve);
        if ("Completed".equals(outcome) && Watch.this.getSharedPreferences("settings", 0).getBoolean("notifyReady", true)) {
          manager().notify(4, note("ready", 4, ts(R.string.notif_water_ready), ts(R.string.notif_reached, MainActivity.fmt(targetC)), false));
        }
      }
    };
    try {
      ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
      wifiCb = new ConnectivityManager.NetworkCallback() {
        @Override public void onLost(Network network) {
          if (!connected && !k.monitoring) return;
          final android.content.SharedPreferences sp = Watch.this.getSharedPreferences("settings", 0);
          if (sp.getBoolean("bleOnly", false)) return;
          if (sp.getBoolean("bleFallback", false)) {
            net.postDelayed(new Runnable() { public void run() {
              if (!connected && !k.monitoring) return;
              if (sp.getBoolean("bleOnly", false)) return;
              if (ble != null && ble.isFresh()) return;
              ConnectivityManager c2 = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
              Network act = c2 != null ? c2.getActiveNetwork() : null;
              NetworkCapabilities nc = act != null ? c2.getNetworkCapabilities(act) : null;
              if (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return;
              connected = false;
              cancelIdle(Watch.this);
              if (ble != null) { ble.disconnect(); ble = null; activeBle = null; }
              alert = "Disconnected because Wi-Fi was lost.";
              manager().notify(3, note("ended", 3, ts(R.string.notif_disconnected), ts(R.string.notif_wifi_lost), false));
              stopForeground(true);
              stopSelf();
            }}, 15000);
            return;
          }
          connected = false;
          cancelIdle(Watch.this);
          alert = "Disconnected because Wi-Fi was lost.";
          manager().notify(3, note("ended", 3, ts(R.string.notif_disconnected), ts(R.string.notif_wifi_lost), false));
          net.post(new Runnable() { public void run() {
            stopForeground(true);
            stopSelf();
          }});
        }
      };
      cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), wifiCb);
    } catch (Exception ignored) {}
  }

  @Override public int onStartCommand(Intent i, int flags, int id) {
    final String a = i == null ? null : i.getAction();
    if ("lang".equals(a)) {
      cachedLocCtx = null;
      if (connected || k.monitoring) show();
      return START_NOT_STICKY;
    }
    if ("idle".equals(a)) {
      boolean idleOn = getSharedPreferences("settings", 0).getBoolean("idleTimeout", true);
      if (idleOn && connected && !k.monitoring && !k.active() && SystemClock.elapsedRealtime() - used >= IDLE) {
        connected = false;
        alert = "Disconnected after 15 minutes with no activity.";
        manager().notify(3, note("ended", 3, ts(R.string.notif_disconnected), ts(R.string.notif_idle_body), false));
        cancelIdle(this);
        stopForeground(true);
        stopSelf();
      } else if (!connected && !k.monitoring) {
        cancelIdle(this);
        stopSelf();
      }
      return START_NOT_STICKY;
    }
    if (!"notif".equals(a)) manager().cancel(3);
    if (statusNotifOn()) {
      try { startForeground(1, note("watch", 2, ts(R.string.msg_connected), ts(R.string.notif_connecting), true)); }
      catch (IllegalStateException ignored) {}
    } else { stopForeground(true); manager().cancel(1); }
    net.removeCallbacks(poll);
    if ("stop".equals(a)) touch(this);
    if (a != null && !a.equals("notif")) net.post(new Runnable() { public void run() {
      try {
        boolean bleOnlyCmd = Watch.this.getSharedPreferences("settings", 0).getBoolean("bleOnly", false);
        if (bleOnlyCmd) {
          if ((a.equals("stop") || k.monitoring) && ble != null) { manager().cancel(4); ble.sendPower(false); }
          if (a.equals("off")) {
            connected = false;
            cancelIdle(Watch.this);
            if (ble != null) { ble.disconnect(); ble = null; activeBle = null; }
          }
        } else {
          // disconnecting while heating switches off first, so nothing heats unwatched
          if (a.equals("stop") || k.monitoring) { manager().cancel(4); k.stop(); }
          if (a.equals("off")) { connected = false; cancelIdle(Watch.this); }
        }
      } catch (Exception e) { warn("Stop failed. Use the kettle's button."); }
    }});
    net.post(poll);
    return START_NOT_STICKY;
  }

  @Override public void onDestroy() {
    net.removeCallbacks(poll);
    hold(false);
    if (ble != null) { ble.disconnect(); ble = null; activeBle = null; }
    if (!connected && !k.monitoring) cancelIdle(this);
    if (wifiCb != null) {
      try { ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(wifiCb); } catch (Exception ignored) {}
      wifiCb = null;
    }
  }
  @Override public IBinder onBind(Intent i) { return null; }
}
