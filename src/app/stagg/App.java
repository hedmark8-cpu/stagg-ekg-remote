package app.stagg;
import android.app.Application;
import android.os.Build;
import android.util.Log;

/** Saves the details of any crash so the next launch can show them. */
public class App extends Application {
  static android.graphics.Typeface FONT_REG = android.graphics.Typeface.DEFAULT;
  static android.graphics.Typeface FONT_MED = android.graphics.Typeface.DEFAULT;
  static android.graphics.Typeface FONT_BOLD = android.graphics.Typeface.DEFAULT_BOLD;
  static android.graphics.Typeface INTER_REG = android.graphics.Typeface.DEFAULT;
  static android.graphics.Typeface INTER_MED = android.graphics.Typeface.DEFAULT;
  static android.graphics.Typeface INTER_BOLD = android.graphics.Typeface.DEFAULT_BOLD;
  static void setFontStyle(int style) {
    if (style == 1) {
      FONT_REG = android.graphics.Typeface.SERIF;
      FONT_MED = android.graphics.Typeface.SERIF;
      FONT_BOLD = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD);
    } else if (style == 2) {
      FONT_REG = android.graphics.Typeface.MONOSPACE;
      FONT_MED = android.graphics.Typeface.MONOSPACE;
      FONT_BOLD = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
    } else {
      FONT_REG = INTER_REG; FONT_MED = INTER_MED; FONT_BOLD = INTER_BOLD;
    }
  }
  static String VERSION = "0.4.55";
  @Override public void onCreate() {
    super.onCreate();
    try {
      String vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
      if (vn != null && vn.length() > 0) VERSION = vn;
    } catch (Exception ignored) {}
    try {
      int rId = getResources().getIdentifier("inter_regular", "font", getPackageName());
      int mId = getResources().getIdentifier("inter_medium", "font", getPackageName());
      int bId = getResources().getIdentifier("inter_bold", "font", getPackageName());
      if (rId != 0) FONT_REG = getResources().getFont(rId);
      if (mId != 0) FONT_MED = getResources().getFont(mId);
      if (bId != 0) FONT_BOLD = getResources().getFont(bId);
      INTER_REG = FONT_REG; INTER_MED = FONT_MED; INTER_BOLD = FONT_BOLD;
    } catch (Exception ignored) {}
    final Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
      public void uncaughtException(Thread t, Throwable e) {
        String report = "Version " + VERSION + ", Android " + Build.VERSION.RELEASE + ", " + Build.MODEL + ", thread " + t.getName() + "\n\n" + Log.getStackTraceString(e);
        getSharedPreferences("crash", 0).edit().putString("report", report).commit();
        system.uncaughtException(t, e);
      }
    });
  }
}
