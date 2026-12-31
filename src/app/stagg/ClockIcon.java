package app.stagg;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Minimalist vector-style clock icon whose hands show a specific hour/minute when active. */
public class ClockIcon extends View {
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  int color = MainActivity.DIM;
  int hour = 12, minute = 20; // default aesthetic angle when no schedule is active

  ClockIcon(Context c) {
    super(c);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
  }

  void setColor(int c) {
    if (color != c) { color = c; invalidate(); }
  }

  void setTime(int h, int m) {
    if (hour != h || minute != m) { hour = h; minute = m; invalidate(); }
  }

  @Override protected void onDraw(Canvas g) {
    float s = Math.min(getWidth(), getHeight());
    if (s <= 0) return;
    float cx = getWidth() / 2f, cy = getHeight() / 2f;
    float sw = s * (1.9f / 24f);
    float r = s * (9f / 24f);
    p.setColor(color);
    p.setStrokeWidth(sw);
    g.drawCircle(cx, cy, r, p);

    double hAng = Math.toRadians(((hour % 12) + minute / 60.0) * 30.0 - 90.0);
    double mAng = Math.toRadians(minute * 6.0 - 90.0);
    float hLen = s * (4.4f / 24f);
    float mLen = s * (6.2f / 24f);
    g.drawLine(cx, cy, cx + (float) Math.cos(hAng) * hLen, cy + (float) Math.sin(hAng) * hLen, p);
    g.drawLine(cx, cy, cx + (float) Math.cos(mAng) * mLen, cy + (float) Math.sin(mAng) * mLen, p);
  }
}
