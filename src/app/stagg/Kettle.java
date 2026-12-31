package app.stagg;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Kettle protocol and heating watchdog. Call from one thread only. */
public class Kettle {
  static final String SET = "/api?i=0,p=0,d=0,t=3,s=1";
  public String host;
  public double temp = Double.NaN, target;
  public int schedOn, schedHour, schedMin, schedF, schedRaw, schedRepeat;
  public double schedC = Double.NaN;
  public String schedUnit = "";
  public String state = "", firmware = "";
  public boolean celsius = true, monitoring, empty, lost, legacy;
  boolean seen, released;
  public boolean menu;
  public boolean holdEnded, holdTrackable;
  public long holdStart;
  public int hold = -1;
  public int clockMode = -1;
  public static volatile boolean startupHeat = true;

  public long holdEndMs() {
    if (hold <= 0 || holdStart <= 0 || !state.equalsIgnoreCase("S_Hold")) return 0;
    return holdStart + hold * 60000L;
  }

  public long holdRemainingMs() {
    long end = holdEndMs();
    if (end <= 0) return -1;
    return Math.max(0L, end - System.currentTimeMillis());
  }

  public static String formatHoldLeft(long remMs) {
    long sec = Math.max(0L, (remMs + 999L) / 1000L);
    long m = sec / 60L, s = sec % 60L;
    return m + ":" + (s < 10 ? "0" : "") + s;
  }
  double maxC = 100, boilC = 100;
  long last, began, lastOk, uptime, startUp;
  public interface RunListener { void finished(double startC, double targetC, int seconds, String outcome, ArrayList<float[]> curve); }
  public RunListener runListener;
  boolean runLogged, externalRun;
  long runStartTime, lastSampleSec;
  double startTemp, runStartTemp, runTarget;
  final ArrayList<float[]> runCurve = new ArrayList<float[]>();
  final List<double[]> hist = new ArrayList<double[]>();

  void finishRun(long now, String outcome) {
    if (runLogged || runStartTime == 0) return;
    runLogged = true;
    int elapsed = (int) Math.max(1, Math.round((now - runStartTime) / 1000.0));
    if (!Double.isNaN(temp) && (runCurve.isEmpty() || elapsed - runCurve.get(runCurve.size() - 1)[0] >= 1)) {
      runCurve.add(new float[]{elapsed, (float) temp});
    }
    boolean normal = "Completed".equals(outcome) || "Stopped".equals(outcome) || "Lifted".equals(outcome) || "Cancelled".equals(outcome);
    if (normal) {
      double endTemp = !Double.isNaN(temp) ? temp : (!runCurve.isEmpty() ? runCurve.get(runCurve.size() - 1)[1] : runStartTemp);
      if (elapsed < 20 || (endTemp - runStartTemp) < 3.0) return;
    }
    if (runListener != null) {
      runListener.finished(runStartTemp, runTarget > 0 ? runTarget : target, elapsed, outcome, new ArrayList<float[]>(runCurve));
    }
  }

  byte[] http(String path, byte[] body) throws IOException {
    return http(path, body, 1000);
  }

  byte[] httpFast(String path, byte[] body) throws IOException {
    return http(path, body, 250);
  }

  byte[] http(String path, byte[] body, int minGapMs) throws IOException {
    long wait = last + minGapMs - System.currentTimeMillis();
    if (wait > 0) try { Thread.sleep(wait); } catch (InterruptedException e) {}
    HttpURLConnection c = (HttpURLConnection) new URL("http://" + host + path).openConnection();
    try {
      c.setConnectTimeout(5000); c.setReadTimeout(5000);
      c.setRequestProperty("Connection", "close");
      if (body != null) {
        c.setDoOutput(true); c.setFixedLengthStreamingMode(body.length);
        c.getOutputStream().write(body);
      }
      if (c.getResponseCode() != 200) throw new IOException("Kettle answered " + c.getResponseCode());
      InputStream in = c.getInputStream();
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      byte[] b = new byte[512];
      for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
      return o.toByteArray();
    } finally { c.disconnect(); last = System.currentTimeMillis(); }
  }

  static String find(String s, String key) throws IOException {
    Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"?([^\",}\\s]+)").matcher(s);
    if (!m.find()) throw new IOException("Unexpected reply from kettle");
    return m.group(1);
  }

  String cli(String cmd) throws IOException {
    return new String(http("/cli?cmd=" + cmd.replace(' ', '+'), null), "UTF-8");
  }

  String cliFast(String cmd) throws IOException {
    return new String(httpFast("/cli?cmd=" + cmd.replace(' ', '+'), null), "UTF-8");
  }

  static String val(String s, String pattern) throws IOException {
    Matcher m = Pattern.compile(pattern).matcher(s);
    if (!m.find()) throw new IOException("Unexpected reply from kettle");
    return m.group(1);
  }

  static double num(String s) {
    try { double d = Double.parseDouble(s); return d >= -20 && d <= 130 ? d : Double.NaN; }
    catch (NumberFormatException e) { return Double.NaN; }
  }

  /** Older firmware (1.2.5CL): one "state" command returns everything as text. */
  void readText() throws IOException {
    String s = cli("state");
    int at = s.lastIndexOf("cmd len 5:");
    if (at < 0) throw new IOException("No status from kettle");
    int from = s.lastIndexOf("I (", at);
    s = s.substring(Math.max(0, from));
    String mode = val(s, "\\bmode=(\\w+)");
    double t = num(val(s, "\\btempr=(\\S+)")), goal = num(val(s, "\\btemprT=(\\S+)")), boil = num(val(s, "\\btemprB=(\\S+)"));
    celsius = val(s, "\\bunits=(\\d)").equals("1");
    menu = s.contains("+menu"); state = mode; temp = t; target = goal;
    if (!Double.isNaN(boil)) { boilC = boil; maxC = boil; }
    uptime = Long.parseLong(val(s, "I \\((\\d+)\\)"));
  }

  public void readStatus() throws IOException {
    if (legacy) {
      readText();
      lastOk = System.currentTimeMillis(); lost = false;
      if (Double.isNaN(temp)) empty = false;
      return;
    }
    String s = new String(http("/temp", null), "UTF-8");
    String t = find(s, "temp");
    temp = t.toLowerCase().contains("nan") || t.equals("null") ? Double.NaN : Double.parseDouble(t);
    target = Double.parseDouble(find(s, "temp_set"));
    state = find(s, "state");
    try { uptime = (long) Double.parseDouble(find(s, "timestamp")); } catch (IOException e) { uptime = 0; }
    lastOk = System.currentTimeMillis(); lost = false;
    if (Double.isNaN(temp)) empty = false;
  }

  /** Older firmware: hold minutes come from the settings printout. -1 if it can't be read. */
  void readHold() throws IOException {
    String s = cli("prtsettings");
    Matcher m = Pattern.compile("\\bhold\\b\\s*=?\\s*(\\d+)").matcher(s.substring(Math.max(0, s.lastIndexOf("cmd len"))));
    hold = m.find() ? Integer.parseInt(m.group(1)) : -1;
    Matcher cm = Pattern.compile("\\bclockmode\\b\\s*=?\\s*(\\d+)").matcher(s.substring(Math.max(0, s.lastIndexOf("cmd len"))));
    if (cm.find()) { int cv = Integer.parseInt(cm.group(1)); if (cv >= 0 && cv <= 2) clockMode = cv; }
    if (firmware.length() == 0) {
      Matcher vm = Pattern.compile("\\b(?:fw|ver|version)\\b\\s*[:=]?\\s*([0-9]+\\.[0-9]+\\.[0-9]+[A-Za-z0-9_-]*)", Pattern.CASE_INSENSITIVE).matcher(s);
      if (vm.find()) firmware = vm.group(1);
    }
    if (firmware.length() == 0) {
      try {
        String fwRaw = cliFast("fwinfo");
        Matcher fm = Pattern.compile("([0-9]+\\.[0-9]+\\.[0-9]+[A-Za-z0-9_-]*)").matcher(fwRaw);
        if (fm.find()) firmware = fm.group(1);
      } catch (IOException ignored) {}
    }
    if (firmware.length() == 0) {
      try {
        String pg = new String(httpFast("/", null), "UTF-8").replaceAll("<[^>]+>", " ");
        Matcher pm = Pattern.compile("(?:version|fw)\\s*[:=]?\\s*([0-9]+\\.[0-9]+\\.[0-9]+[A-Za-z0-9_-]*)", Pattern.CASE_INSENSITIVE).matcher(pg);
        if (pm.find()) firmware = pm.group(1);
      } catch (IOException ignored) {}
    }
    s = s.substring(Math.max(0, s.lastIndexOf("cmd len")));
    schedOn = setting(s, "schedon"); schedRepeat = setting(s, "Repeat_sched");
    Matcher st = Pattern.compile("\\bschtempr=(\\d+)\\s*(2C|F|C)?(?:\\s*\\(([0-9.]+)\\s*C\\s+([0-9.]+)\\s*F\\))?").matcher(s);
    if (st.find()) {
      schedRaw = Integer.parseInt(st.group(1));
      schedUnit = st.group(2) != null ? st.group(2) : "";
      if (st.group(3) != null) {
        schedC = Double.parseDouble(st.group(3));
        if ("2C".equals(schedUnit)) schedC = Math.round(schedC * 2) / 2.0; // exact 0.5C value from kettle
        schedF = st.group(4) != null ? (int) Math.round(Double.parseDouble(st.group(4))) : (int) Math.round(schedC * 1.8 + 32);
      } else if ("2C".equals(schedUnit)) {
        schedC = Math.floor(schedRaw / 2.0);
        schedF = (int) Math.round(schedC * 1.8 + 32);
      } else if ("C".equals(schedUnit)) {
        schedC = schedRaw;
        schedF = (int) Math.round(schedC * 1.8 + 32);
      } else {
        schedF = schedRaw;
        schedC = (schedRaw - 32) / 1.8;
      }
    } else {
      schedRaw = -1; schedF = -1; schedC = Double.NaN; schedUnit = "";
    }
    Matcher t = Pattern.compile("\\bschtime=(\\d+)(?::(\\d+))?").matcher(s);
    if (t.find()) {
      int a = Integer.parseInt(t.group(1));
      schedHour = t.group(2) == null ? a >> 8 : a; schedMin = t.group(2) == null ? a & 255 : Integer.parseInt(t.group(2));
    }
  }

  public void readSettings() throws IOException {
    if (legacy) return;
    byte[] r = http(SET, null);
    if (r.length != 17) throw new IOException("Unexpected settings reply");
    celsius = (r[1] & 0x02) != 0;
    int a = (r[2] & 255) | (r[3] & 255) << 8;
    double metres = (a & 0x8000) != 0 ? a & 0x7fff : a * 0.3048;
    boilC = 100 - 0.0036 * metres;
    maxC = Math.floor(boilC * 2) / 2;
    hold = r[13] & 255;
    if (((r[0] & 255) & 0x20) != 0) {
      int cv = r[12] & 255;
      if (cv >= 0 && cv <= 2) clockMode = cv;
    }
  }

  public void connect() throws IOException {
    holdStart = 0; holdTrackable = false; firmware = "";
    legacy = true;
    try { readStatus(); } catch (IOException e) { legacy = false; }
    if (legacy) { readHold(); return; }
    String page = new String(http("/", null), "UTF-8").replaceAll("<[^>]+>", " ");
    Matcher m = Pattern.compile("Current version:\\s*(\\d+)\\.(\\d+)\\.(\\d+)").matcher(page);
    if (!m.find()) throw new IOException("This doesn't look like a Stagg EKG Pro");
    firmware = m.group(1) + "." + m.group(2) + "." + m.group(3);
    int v = Integer.parseInt(m.group(1)) * 1000000 + Integer.parseInt(m.group(2)) * 1000 + Integer.parseInt(m.group(3));
    if (v < 1002026) throw new IOException("Update the kettle firmware to 1.2.26 or newer");
    readSettings(); readStatus();
  }

  void write(byte[] rec) throws IOException {
    if (!new String(httpFast(SET, rec), "UTF-8").trim().equals("OK")) throw new IOException("Kettle refused the change");
    readSettings(); readStatus();
  }

  void writeFast(byte[] rec) throws IOException {
    if (!new String(httpFast(SET, rec), "UTF-8").trim().equals("OK")) throw new IOException("Kettle refused the change");
  }

  public void setTarget(double c) throws IOException {
    if (legacy) {
      if (celsius) {
        int half = (int) Math.round(Math.max(40, Math.min(maxC, c)) * 2);
        cliFast("setsettingd settempr " + (32768 + half));
        target = half / 2.0;
        return;
      }
      int f = (int) Math.round(Math.max(40, Math.min(100, c)) * 1.8 + 32);
      cliFast("setsettingd settempr " + f);
      target = Math.min(maxC, (f - 32) / 1.8);
      return;
    }
    int h = (int) Math.round(Math.max(40, Math.min(maxC, c)) * 2) | 0x8000;
    byte[] r = new byte[17];
    r[0] = 0x02; r[4] = (byte) h; r[5] = (byte) (h >> 8);
    writeFast(r);
    target = (h & 0x7fff) / 2.0;
  }

  /** The value the kettle will really take for c. */
  public double snap(double c) {
    c = Math.max(40, Math.min(maxC, c));
    if (celsius) return Math.round(c * 2) / 2.0;
    return Math.min(maxC, (Math.round(c * 1.8 + 32) - 32) / 1.8);
  }

  /** One step up (by = 1) or down (-1): half a degree C, or one degree F. */
  public double next(double from, int by) {
    if (!celsius) return snap((Math.round(from * 1.8 + 32) + by - 32) / 1.8);
    return snap(Math.round(from * 2) / 2.0 + by * 0.5);
  }

  static int setting(String s, String name) {
    Matcher m = Pattern.compile("\\b" + name + "=(\\d+)").matcher(s);
    return m.find() ? Integer.parseInt(m.group(1)) : -1;
  }

  /** Saves a schedule on the kettle, which then runs it by itself. */
  public void setSchedule(int h, int m, double c, boolean daily) throws IOException {
    double exactC = Math.round(Math.max(40, Math.min(maxC, c)) * 2) / 2.0;
    int val = celsius ? (32768 + (int) Math.round(exactC * 2)) : (int) Math.round(exactC * 1.8 + 32);
    cli("setsetting Repeat_sched 0");
    cli("setsetting schedon 0"); // stays off until everything else is in place
    Calendar now = Calendar.getInstance();
    cli("setclock " + now.get(Calendar.HOUR_OF_DAY) + " " + now.get(Calendar.MINUTE) + " " + now.get(Calendar.SECOND));
    cli("setsetting schtime " + (h * 256 + m));
    cli("setsetting schtempr " + val);
    cli("setsetting Repeat_sched " + (daily ? 1 : 0));
    cli("setsetting schedon " + (daily ? 2 : 1));
    cli("refresh 2");
    readHold();
    boolean tempOk = !Double.isNaN(schedC) && Math.abs(schedC - c) <= 0.6;
    boolean repOk = schedRepeat < 0 || schedRepeat == (daily ? 1 : 0);
    if (schedOn != (daily ? 2 : 1) || schedHour != h || schedMin != m || !tempOk || !repOk) {
      cli("setsetting Repeat_sched 0");
      cli("setsetting schedon 0");
      cli("refresh 2");
      readHold();
      throw new IOException("Kettle didn't confirm the schedule, so it was turned off");
    }
  }

  public void cancelSchedule() throws IOException {
    cli("setsetting Repeat_sched 0");
    cli("setsetting schedon 0");
    cli("refresh 2");
    readHold();
    if (schedOn != 0 || schedRepeat > 0) throw new IOException("Couldn't confirm. Check the schedule on the kettle");
  }

  /** Changes the unit on the kettle's display too. */
  public void setUnits(boolean c) throws IOException {
    if (!legacy) throw new IOException("Change units on the kettle for this firmware");
    cli("setsetting units " + (c ? 1 : 0));
    readStatus();
    if (celsius != c) throw new IOException("Kettle didn't confirm the unit change");
  }

  public void setClockMode(int mode) throws IOException {
    if (mode < 0 || mode > 2) return;
    if (legacy) {
      int prev = clockMode;
      if (mode != 0 && prev >= 0 && prev != mode) {
        cliFast("setsetting clockmode 0");
        try { Thread.sleep(200); } catch (InterruptedException ignored) {}
      }
      cliFast("setsetting clockmode " + mode);
      try { Thread.sleep(150); } catch (InterruptedException ignored) {}
      cliFast("refresh 2");
      clockMode = mode;
      return;
    }
    byte[] r = new byte[17];
    r[0] = 0x20; r[12] = (byte) mode;
    writeFast(r);
    clockMode = mode;
  }

  /** Forces the kettle to rebuild its standby screen (clears stuck schedule/Daily icons). */
  public void refreshDisplay() throws IOException {
    if (!legacy) { cliFast("refresh 2"); return; }
    int orig = (clockMode == 1 || clockMode == 2) ? clockMode : 1;
    cliFast("setsetting clockmode 0");
    try { Thread.sleep(2000); } catch (InterruptedException ignored) {}
    cliFast("setsetting clockmode " + orig);
    try { Thread.sleep(150); } catch (InterruptedException ignored) {}
    cliFast("refresh 2");
    clockMode = orig;
  }

  public void setHold(int minutes) throws IOException {
    if (legacy) {
      cliFast("setsetting hold " + minutes);
      cliFast("refresh 2");
      readHold();
      if (hold != minutes) throw new IOException("Kettle didn't confirm the hold time. Check it on the kettle");
      return;
    }
    byte[] r = new byte[17];
    r[0] = 0x40; r[13] = (byte) minutes;
    write(r);
  }

  public boolean heating() { return state.equalsIgnoreCase("S_Heat") || state.equalsIgnoreCase("S_StartupToTempr") || state.equalsIgnoreCase("S_PreBoil"); }
  public boolean cooling() { return heating() && !Double.isNaN(temp) && !Double.isNaN(target) && temp > target + 0.5; }
  public boolean active() { return heating() || state.equalsIgnoreCase("S_Hold"); }
  boolean ready() { return active() || state.equalsIgnoreCase("S_Off") || state.equalsIgnoreCase("S_HeatOff") || state.equalsIgnoreCase("S_Standby"); }

  public void heat() throws IOException {
    readStatus(); readSettings();
    if (Double.isNaN(temp)) throw new IOException("Put the kettle on its base first");
    if (!ready()) throw new IOException("Kettle can't heat right now (" + state + ")");
    if (empty) throw new IOException("It ran dry. Lift it, refill it and put it back");
    began = System.currentTimeMillis(); runStartTime = began; lastSampleSec = 0; startTemp = temp; runStartTemp = temp; runTarget = target; runLogged = false; runCurve.clear();
    runCurve.add(new float[]{0f, (float) temp}); startUp = uptime; hist.clear();
    // a leftover heat or finished-hold state is cleared first so Heat starts afresh
    if (heating() || state.equalsIgnoreCase("S_HeatOff")) httpFast("/cli?cmd=ss+S_Off", null);
    released = false; seen = false; holdStart = 0; holdTrackable = true; holdEnded = false; externalRun = false; monitoring = true; // watch even if the reply to the command is lost
    httpFast("/cli?cmd=ss+S_StartupToTempr", null);
  }

  public void stop() throws IOException {
    httpFast("/cli?cmd=ss+S_Off", null);
    readStatus();
    if (active()) { httpFast("/cli?cmd=ss+S_Off", null); readStatus(); }
    if (active()) throw new IOException("Stop not confirmed. Check the kettle");
    if (monitoring && !runLogged) finishRun(System.currentTimeMillis(), "Stopped");
    monitoring = false; released = false;
  }

  /** After a lift, only notice whether the hold ran out. */
  void watchHold(long now) {
    if (Double.isNaN(temp)) { holdStart = 0; holdTrackable = true; return; }
    if (state.equalsIgnoreCase("S_Hold")) {
      if (holdTrackable && holdStart == 0) holdStart = now;
      return;
    }
    if (active() || !ready()) { holdTrackable = true; holdStart = 0; return; }
    released = false;
    holdEnded = holdStart > 0 && (state.equalsIgnoreCase("S_HeatOff") || (hold > 0 && now - holdStart >= hold * 60000L - 30000));
    holdStart = 0; holdTrackable = true;
  }

  /** Reads status; while monitoring, applies the safety rules. Returns a warning or null. */
  public String tick() throws IOException {
    try { readStatus(); }
    catch (IOException e) {
      if (monitoring && System.currentTimeMillis() - lastOk > 30000) {
        lost = true;
        return "Lost contact while heating. Check the kettle now.";
      }
      throw e;
    }
    long now = System.currentTimeMillis();
    if (released) watchHold(now);
    if (!monitoring) {
      if (Double.isNaN(temp)) {
        holdStart = 0; holdTrackable = true;
      } else if (state.equalsIgnoreCase("S_Hold")) {
        if (holdTrackable && holdStart == 0) holdStart = now;
      } else {
        holdTrackable = true;
        if (!active()) holdStart = 0;
      }
      if (!externalRun && heating() && !Double.isNaN(temp)) {
        externalRun = true;
        runStartTime = now;
        lastSampleSec = 0;
        runStartTemp = temp;
        runTarget = target;
        runLogged = false;
        runCurve.clear();
        runCurve.add(new float[]{0f, (float) temp});
      } else if (externalRun) {
        if (!Double.isNaN(temp) && active()) {
          long runSec = Math.round((now - runStartTime) / 1000.0);
          if (!runLogged && runSec - lastSampleSec >= 3 && runCurve.size() < 240) {
            lastSampleSec = runSec;
            runCurve.add(new float[]{runSec, (float) temp});
          }
          if (!runLogged && (state.equalsIgnoreCase("S_Hold") || temp >= runTarget - 0.5)) {
            finishRun(now, "Completed");
          }
        } else {
          if (!runLogged) finishRun(now, Double.isNaN(temp) ? "Lifted" : "Stopped");
          externalRun = false;
        }
      }
      return null;
    }
    if (Double.isNaN(temp)) { // a person has taken over: send nothing, only observe
      finishRun(now, "Lifted");
      holdStart = 0; holdTrackable = true;
      monitoring = false; released = true;
      return "Kettle lifted. The app has let go and is only watching the temperature.";
    }
    double sec = (now - began) / 1000.0;
    if (active()) seen = true;
    if (state.equalsIgnoreCase("S_Hold")) {
      if (holdTrackable && holdStart == 0) holdStart = now;
    } else if (heating()) {
      holdTrackable = true;
    }
    if (!active() && ready() && (sec > 6 || (seen && !Double.isNaN(temp)))) {
      if (seen) finishRun(now, "Cancelled");
      monitoring = false;
      holdEnded = holdStart > 0 && (state.equalsIgnoreCase("S_HeatOff") || (hold > 0 && now - holdStart >= hold * 60000L - 30000));
      holdStart = 0; holdTrackable = true;
      return seen ? null : "The kettle didn't start heating"; }
    String why = null;
    if (state.equalsIgnoreCase("S_NoWater")) { why = "No water"; empty = true; }
    else if (!ready()) why = "Kettle fault: " + state;
    else if (uptime < startUp) why = "Kettle restarted";
    else {
      long runSec = Math.round((now - runStartTime) / 1000.0);
      if (!runLogged && runSec - lastSampleSec >= 3 && runCurve.size() < 240) {
        lastSampleSec = runSec;
        runCurve.add(new float[]{runSec, (float) temp});
      }
      hist.add(new double[]{sec, temp});
      double[] quick = null, old = null;
      for (double[] p : hist) {
        if (quick == null && sec - p[0] <= 3.5) quick = p;
        if (sec - p[0] >= 10) old = p;
      }
      if (quick != null && sec - quick[0] >= 1.8 && (temp - quick[1]) / (sec - quick[0]) > 3) { why = "Heating too fast, likely almost empty"; empty = true; }
      else if (heating() && sec > 90 && temp - startTemp < 2 && temp < target - 1) why = "Water isn't warming";
      else if (heating() && sec > 900) why = "Heating took over 15 minutes";
      else if (heating() && sec > 20 && temp >= boilC - 4 && temp < target - 0.5 && old != null && Math.abs(temp - old[1]) < 0.3) {
        if (!runLogged) finishRun(now, "Completed");
        // Water plateaued at boiling below target: let kettle firmware manage hold/shutoff
        began = now; startTemp = temp; hist.clear();
      }
      else if (active() && (state.equalsIgnoreCase("S_Hold") || temp >= target - 0.5)) {
        if (!runLogged) finishRun(now, "Completed");
        // At temperature: keep watching while the kettle holds
        began = now; startTemp = temp; hist.clear();
      }
    }
    if (why == null) return null;
    finishRun(now, why);
    stop();
    return why + ". Switched off.";
  }
}
