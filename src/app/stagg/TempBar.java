package app.stagg;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Horizontal temperature slider matching the Dial's colour gradient (40..100 °C). */
public class TempBar extends View {
  interface Listener { void change(double c); }
  Listener listener;
  double value = 90;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final float dp;
  boolean dragging;

  TempBar(Context c) {
    super(c);
    dp = getResources().getDisplayMetrics().density;
  }

  void setValue(double c) {
    value = Math.max(40, Math.min(100, c));
    invalidate();
  }

  @Override protected void onMeasure(int w, int h) {
    int width = MeasureSpec.getSize(w);
    setMeasuredDimension(width, (int) (48 * dp));
  }

  @Override protected void onDraw(Canvas g) {
    float pad = 18 * dp;
    float trackW = getWidth() - 2 * pad;
    if (trackW <= 0) return;
    float cy = getHeight() / 2f;
    float trackH = 10 * dp;
    float frac = (float) Math.max(0, Math.min(1, (value - 40.0) / 60.0));
    float thumbX = pad + frac * trackW;

    // Inactive track
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeWidth(trackH);
    p.setColor(MainActivity.KEY);
    g.drawLine(pad, cy, pad + trackW, cy, p);

    // Active colour gradient track
    int steps = 40;
    float end = frac * trackW;
    if (end > 1) {
      p.setStrokeCap(Paint.Cap.BUTT);
      float seg = trackW / steps;
      for (int i = 0; i < steps; i++) {
        float x0 = i * seg;
        if (x0 >= end) break;
        float x1 = Math.min(end, x0 + seg + 1);
        p.setColor(Dial.colour((x0 + seg * 0.5f) / trackW));
        g.drawLine(pad + x0, cy, pad + x1, cy, p);
      }
      // Round left cap
      p.setStyle(Paint.Style.FILL);
      p.setColor(Dial.colour(0));
      g.drawCircle(pad, cy, trackH / 2f, p);
    }

    // Thumb ring + coloured center
    p.setStyle(Paint.Style.FILL);
    p.setColor(0x40000000);
    g.drawCircle(thumbX, cy + 2 * dp, (dragging ? 15 : 13) * dp, p);
    p.setColor(MainActivity.FG);
    g.drawCircle(thumbX, cy, (dragging ? 14 : 12) * dp, p);
    p.setColor(Dial.colour(frac));
    g.drawCircle(thumbX, cy, (dragging ? 9.5f : 8) * dp, p);
  }

  private void updateFromX(float x) {
    float pad = 18 * dp;
    float trackW = getWidth() - 2 * pad;
    if (trackW <= 0) return;
    float f = Math.max(0, Math.min(1, (x - pad) / trackW));
    value = 40.0 + f * 60.0;
    invalidate();
    if (listener != null) listener.change(value);
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    int action = e.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) {
      dragging = true;
      if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
      updateFromX(e.getX());
      return true;
    } else if (action == MotionEvent.ACTION_MOVE) {
      updateFromX(e.getX());
      return true;
    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
      dragging = false;
      updateFromX(e.getX());
      return true;
    }
    return super.onTouchEvent(e);
  }
}
