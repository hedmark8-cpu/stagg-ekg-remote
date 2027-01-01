package app.stagg;
import android.app.Application;
import android.os.Build;
import android.util.Log;

/** Saves the details of any crash so the next launch can show them. */
public class App extends Application {
  static android.graphics.Typeface FONT_REG = android.graphics.Typeface.DEFAULT;
  static android.graphics.Typeface FONT_MED = android.graphics.Typeface.DEFAULT;
  static android.graphics.Typeface FONT_BOLD = android.graphics.Typeface.DEFAULT_BOLD;
  @Override public void onCreate() {
    super.onCreate();
    try {
      int rId = getResources().getIdentifier("inter_regular", "font", getPackageName());
      int mId = getResources().getIdentifier("inter_medium", "font", getPackageName());
      int bId = getResources().getIdentifier("inter_bold", "font", getPackageName());
      if (rId != 0) FONT_REG = getResources().getFont(rId);
      if (mId != 0) FONT_MED = getResources().getFont(mId);
      if (bId != 0) FONT_BOLD = getResources().getFont(bId);
    } catch (Exception ignored) {}
    final Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
      public void uncaughtException(Thread t, Throwable e) {
        String report = "Version 0.4.22, Android " + Build.VERSION.RELEASE + ", " + Build.MODEL + ", thread " + t.getName() + "\n\n" + Log.getStackTraceString(e);
        getSharedPreferences("crash", 0).edit().putString("report", report).commit();
        system.uncaughtException(t, e);
      }
    });
  }
}
