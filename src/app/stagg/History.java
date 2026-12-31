package app.stagg;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;

/** Persists heating sessions: start temp, set temp, duration, outcome, and temperature curve. */
public class History {
  static final String PREF = "history", KEY = "runs";
  static final int MAX = 40;

  static class Entry {
    final long when;
    final double startC;
    final double targetC;
    final int seconds;
    final String outcome; // Completed, Cancelled, Stopped, Lifted, or safety reason
    final ArrayList<float[]> curve; // {elapsedSec, tempC}

    Entry(long when, double startC, double targetC, int seconds, String outcome, ArrayList<float[]> curve) {
      this.when = when;
      this.startC = startC;
      this.targetC = targetC;
      this.seconds = seconds;
      this.outcome = outcome;
      this.curve = curve != null ? curve : new ArrayList<float[]>();
    }
  }

  static void add(Context c, double startC, double targetC, int seconds, String outcome, ArrayList<float[]> curve) {
    if (Double.isNaN(startC) || Double.isNaN(targetC) || seconds < 1) return;
    ArrayList<Entry> list = load(c);
    String safeOut = (outcome == null || outcome.length() == 0 ? "Completed" : outcome).replace('|', ' ').replace('\n', ' ');
    list.add(0, new Entry(System.currentTimeMillis(), startC, targetC, seconds, safeOut, curve));
    while (list.size() > MAX) list.remove(list.size() - 1);
    save(c, list);
  }

  static ArrayList<Entry> load(Context c) {
    ArrayList<Entry> out = new ArrayList<Entry>();
    SharedPreferences p = c.getSharedPreferences(PREF, 0);
    String raw = p.getString(KEY, "");
    if (raw.length() == 0) return out;
    for (String line : raw.split("\n")) {
      if (line.length() == 0) continue;
      if (line.indexOf('|') >= 0) {
        String[] f = line.split("\\|", 6);
        if (f.length < 5) continue;
        try {
          ArrayList<float[]> pts = new ArrayList<float[]>();
          if (f.length >= 6 && f[5].length() > 0) {
            for (String pair : f[5].split(";")) {
              int colon = pair.indexOf(':');
              if (colon <= 0) continue;
              pts.add(new float[]{Float.parseFloat(pair.substring(0, colon)), Float.parseFloat(pair.substring(colon + 1))});
            }
          }
          out.add(new Entry(Long.parseLong(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2]), Integer.parseInt(f[3]), f[4], pts));
        } catch (NumberFormatException ignored) {}
      } else {
        // Legacy 4-field format from early 0.25 draft
        String[] f = line.split(",");
        if (f.length != 4) continue;
        try {
          out.add(new Entry(Long.parseLong(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2]), Integer.parseInt(f[3]), "Completed", null));
        } catch (NumberFormatException ignored) {}
      }
    }
    return out;
  }

  static void remove(Context c, long when) {
    ArrayList<Entry> list = load(c);
    for (int i = 0; i < list.size(); i++) {
      if (list.get(i).when == when) { list.remove(i); break; }
    }
    save(c, list);
  }

  static void clear(Context c) {
    c.getSharedPreferences(PREF, 0).edit().remove(KEY).apply();
  }

  private static void save(Context c, ArrayList<Entry> list) {
    StringBuilder sb = new StringBuilder();
    for (Entry e : list) {
      sb.append(e.when).append('|')
        .append(String.format("%.1f", e.startC)).append('|')
        .append(String.format("%.1f", e.targetC)).append('|')
        .append(e.seconds).append('|')
        .append(e.outcome).append('|');
      int n = Math.min(e.curve.size(), 250);
      for (int i = 0; i < n; i++) {
        if (i > 0) sb.append(';');
        float[] pt = e.curve.get(i);
        sb.append(Math.round(pt[0])).append(':').append(String.format("%.1f", pt[1]));
      }
      sb.append('\n');
    }
    c.getSharedPreferences(PREF, 0).edit().putString(KEY, sb.toString()).apply();
  }

  static String fmtDuration(int sec) {
    int m = sec / 60, s = sec % 60;
    if (m == 0) return s + "s";
    return String.format("%dm %02ds", m, s);
  }
}
