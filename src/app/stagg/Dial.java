package app.stagg;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.*;

/** Draggable target dial with the kettle silhouette, which boils gently while heating. */
public class Dial extends View {
  interface Listener { void drag(double c); void release(double c); void tap(); void tapSmall(); }
  Listener listener;
  double goal = Double.NaN;
  boolean waiting, dragging;
  int mode; // 0 off, 1 heating, 2 holding
  double temp = Double.NaN;
  float phase, smoothF = 0.75f;
  long lastFrameMs;
  String big = "--", small = "Not connected";
  boolean smallAccent;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final Drawable kettle, kettleBody, kettleAccent, kettleOutline, edit;
  static final String[] KETTLE_COLOR_NAMES = {
    "Default (Theme)",
    "Sesame + Maple",
    "Malted Chocolate + Maple",
    "Pebble Grey + Walnut",
    "Woodland + Walnut",
    "Desert Rose + Maple",
    "Matte Black",
    "Matte Black + Walnut",
    "Matte White",
    "Stone Blue + Walnut",
    "Matte White + Maple",
    "Smoke Green + Maple"
  };
  static final int[] KETTLE_BODY = {
    0,
    0xFFE5DFD3,
    0xFFA69888,
    0xFFD4D2CC,
    0xFF414D40,
    0xFFB88C91,
    0xFF252628,
    0xFF252628,
    0xFFF0EEE9,
    0xFF354150,
    0xFFF0EEE9,
    0xFF97ACA4
  };
  static final int[] KETTLE_HANDLE = {
    0,
    0xFFD8A878,
    0xFFD8A878,
    0xFF6D4837,
    0xFF6D4837,
    0xFFD8A878,
    0xFF252628,
    0xFF6D4837,
    0xFFF0EEE9,
    0xFF6D4837,
    0xFFD8A878,
    0xFFD8A878
  };
  static final int[] KETTLE_OUTLINE = {
    0,
    0,
    0,
    0,
    0xFF6B786A,
    0,
    0xFF65615C,
    0xFF65615C,
    0,
    0xFF65748A,
    0,
    0
  };
  double last;

  Dial(Context c) {
    super(c);
    kettle = c.getResources().getDrawable(c.getResources().getIdentifier("kettle", "drawable", c.getPackageName()), null);
    int kbId = c.getResources().getIdentifier("kettle_body", "drawable", c.getPackageName());
    int kaId = c.getResources().getIdentifier("kettle_accent", "drawable", c.getPackageName());
    int koId = c.getResources().getIdentifier("kettle_outline", "drawable", c.getPackageName());
    kettleBody = kbId != 0 ? c.getResources().getDrawable(kbId, null) : null;
    kettleAccent = kaId != 0 ? c.getResources().getDrawable(kaId, null) : null;
    kettleOutline = koId != 0 ? c.getResources().getDrawable(koId, null) : null;
    edit = c.getResources().getDrawable(c.getResources().getIdentifier("edit", "drawable", c.getPackageName()), null);
  }

  int maxSizePx;
  @Override protected void onMeasure(int w, int h) {
    int s = MeasureSpec.getSize(w);
    if (maxSizePx > 0 && s > maxSizePx) s = maxSizePx;
    setMeasuredDimension(s, (int) Math.round(s * 0.89f));
  }

  static int colour(float f) {
    if (MainActivity.monoTemp) return MainActivity.WOOD;
    int[] c = {0xff4a90d9, 0xffe8c547, 0xffe8863a, 0xffd9443a};
    float x = Math.max(0, Math.min(0.999f, f)) * 3; int i = (int) x; float t = x - i;
    int out = 0xff000000;
    for (int s = 0; s <= 16; s += 8) out |= (int) (((c[i] >> s) & 255) * (1 - t) + ((c[i + 1] >> s) & 255) * t) << s;
    return out;
  }

  @Override protected void onDraw(Canvas g) {
    float s = getWidth(), m = s / 2, stroke = s * 0.036f, r = m - stroke * 1.15f;
    RectF box = new RectF(m - r, m - r, m + r, m + r);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke); p.setStrokeCap(Paint.Cap.ROUND);
    p.setColor(MainActivity.KEY); g.drawArc(box, 135, 270, false, p);
    if (!Double.isNaN(goal)) {
      float f = (float) Math.max(0, Math.min(1, (goal - 40) / 60));
      for (float a = 0; a < f * 270; a += 3) { p.setColor(colour(a / 270)); g.drawArc(box, 135 + a, Math.min(3, f * 270 - a), false, p); }
      double a = Math.toRadians(135 + f * 270);
      float x = m + r * (float) Math.cos(a), y = m + r * (float) Math.sin(a);
      p.setStyle(Paint.Style.FILL);
      p.setColor(MainActivity.FG); g.drawCircle(x, y, stroke * 0.95f, p);
      p.setColor(waiting ? MainActivity.DIM : colour(f)); g.drawCircle(x, y, stroke * 0.6f, p);
    }
    // kettle: its silhouette fills x 22.75..85.25, y 31.25..76.75 of a 108 canvas
    float u = s * 0.36f / 62.5f, left = m - 54 * u, top = s * 0.31f - 54 * u;
    int kl = (int) left, kt = (int) top, kr = (int) (left + 108 * u), kb = (int) (top + 108 * u);
    int cIdx = MainActivity.kettleColorIdx;
    if (cIdx > 0 && cIdx < KETTLE_BODY.length && kettleBody != null && kettleAccent != null) {
      int bgLum = (int) (0.299 * ((MainActivity.BG >> 16) & 255) + 0.587 * ((MainActivity.BG >> 8) & 255) + 0.114 * (MainActivity.BG & 255));
      int outline = 0;
      if (bgLum < 128) {
        outline = KETTLE_OUTLINE[cIdx];
      } else {
        int bCol = KETTLE_BODY[cIdx];
        int bLum = (int) (0.299 * ((bCol >> 16) & 255) + 0.587 * ((bCol >> 8) & 255) + 0.114 * (bCol & 255));
        if (bLum > 200) outline = 0x44000000;
      }
      if (outline != 0 && kettleOutline != null) {
        kettleOutline.setBounds(kl, kt, kr, kb);
        kettleOutline.setColorFilter(outline, PorterDuff.Mode.SRC_IN); kettleOutline.draw(g);
      }
      kettleBody.setBounds(kl, kt, kr, kb);
      kettleBody.setColorFilter(KETTLE_BODY[cIdx], PorterDuff.Mode.SRC_IN); kettleBody.draw(g);
      kettleAccent.setBounds(kl, kt, kr, kb);
      kettleAccent.setColorFilter(KETTLE_HANDLE[cIdx], PorterDuff.Mode.SRC_IN); kettleAccent.draw(g);
    } else {
      kettle.setBounds(kl, kt, kr, kb);
      kettle.setColorFilter(MainActivity.WOOD, PorterDuff.Mode.SRC_IN); kettle.draw(g);
    }
    if (mode > 0) boil(g, left, top, u);
    p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
    p.setColor(waiting ? MainActivity.DIM : MainActivity.FG);
    p.setTextSize(s * 0.145f);
    p.setTypeface(App.FONT_BOLD);
    float textY = s * 0.68f;
    g.drawText(big, m, textY, p);

    // Small pencil icon beside the target temperature to signal it's editable
    if (edit != null) {
      float bw = p.measureText(big);
      int iconSize = (int) (s * 0.068f);
      int ix = (int) (m + bw / 2f + s * 0.025f);
      int iy = (int) (textY - s * 0.095f);
      edit.setBounds(ix, iy, ix + iconSize, iy + iconSize);
      edit.setColorFilter(MainActivity.DIM, PorterDuff.Mode.SRC_IN); edit.draw(g);
    }

    p.setTypeface(App.FONT_REG);
    p.setColor(MainActivity.DIM);
    p.setTextSize(s * 0.05f); g.drawText("Target", m, s * 0.52f, p);
    p.setColor(smallAccent ? MainActivity.WOOD : MainActivity.DIM);
    p.setTypeface(smallAccent ? App.FONT_BOLD : App.FONT_REG);
    g.drawText(small, m, s * 0.78f, p);
    p.setTypeface(App.FONT_REG);
    if (mode > 0) postInvalidateOnAnimation();
    else lastFrameMs = 0L;
  }

  void boil(Canvas g, float left, float top, float u) {
    long now = SystemClock.uptimeMillis();
    float dt = lastFrameMs == 0L ? 0.016f : Math.min(0.1f, Math.max(0f, (now - lastFrameMs) / 1000f));
    lastFrameMs = now;
    float targetF = Double.isNaN(temp) ? 0.75f : (float) Math.max(0.0, Math.min(1.0, (temp - 20.0) / 80.0));
    smoothF += (targetF - smoothF) * Math.min(1f, dt * 2.5f);
    float f = smoothF;
    float cycle = mode == 1 ? (3200f - 2300f * f) : 3500f;
    int count = mode == 1 ? Math.round(2f + 11f * f) : 5;
    float rScale = mode == 1 ? (0.85f + 0.30f * f) : 0.75f;
    float wobble = mode == 1 ? (0.006f + 0.014f * f) : 0.010f;
    float steamAlpha = mode == 1 ? (25f + 165f * f) : 130f;
    float steamRise = mode == 1 ? (5f + 5f * f) : 7f;
    phase += dt / (cycle / 1000f);
    float t = phase;
    float w = 62.5f * u, h = 45.5f * u, x0 = left + 22.75f * u, y0 = top + 31.25f * u;
    p.setStyle(Paint.Style.FILL); p.setColor(MainActivity.BG);
    for (int i = 0; i < count; i++) {
      float h1 = (float) (Math.sin(i * 12.9898 + 4.1414) * 43758.5453); h1 -= (float) Math.floor(h1);
      float h2 = (float) (Math.sin(i * 78.2330 + 1.2345) * 24634.6345); h2 -= (float) Math.floor(h2);
      float h3 = (float) (Math.sin(i * 39.4250 + 7.8910) * 19532.1953); h3 -= (float) Math.floor(h3);
      float spd = 0.78f + 0.44f * h2;
      float rise = (t * spd + i * 0.6180339f) % 1f;
      float bx = 0.36f + 0.32f * h1;
      float wFreq = 6f + 5f * h3;
      float x = x0 + w * (bx + wobble * (float) Math.sin(rise * wFreq + i * 2.1f));
      float r = u * rScale * (0.78f + 0.67f * (h3 * h3));
      g.drawCircle(x, y0 + h * (0.78f - 0.56f * rise), r, p);
    }
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f * u); p.setColor(MainActivity.WOOD);
    for (int i = -1; i <= 1; i += 2) {
      float drift = (t * 0.7f + i * 0.25f + 1) % 1;
      float x = x0 + w * (0.52f + 0.07f * i), y = y0 - (2 + steamRise * drift) * u;
      Path wisp = new Path(); wisp.moveTo(x, y);
      wisp.cubicTo(x - 3 * u, y - 3 * u, x + 3 * u, y - 5 * u, x, y - 8 * u);
      p.setAlpha((int) (steamAlpha * Math.sin(Math.PI * drift)));
      g.drawPath(wisp, p);
    }
    p.setAlpha(255);
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    float m = getWidth() / 2f, dx = e.getX() - m, dy = e.getY() - m;
    if (e.getAction() == MotionEvent.ACTION_DOWN) {
      dragging = Math.hypot(dx, dy) > m * 0.72;
      if (dragging) getParent().requestDisallowInterceptTouchEvent(true);
    }
    if (dragging) {
      double a = (Math.toDegrees(Math.atan2(dy, dx)) - 135 + 720) % 360;
      if (a > 270) a = a > 315 ? 0 : 270; // the gap at the bottom
      if (e.getAction() != MotionEvent.ACTION_UP && e.getAction() != MotionEvent.ACTION_CANCEL) { last = 40 + a / 270 * 60; listener.drag(last); }
      else { dragging = false; listener.release(last); }
    } else if (e.getAction() == MotionEvent.ACTION_UP && Math.hypot(dx, dy) <= m * 0.72) {
      if (smallAccent && e.getY() >= getHeight() * 0.70f && e.getY() <= getHeight() * 0.88f) listener.tapSmall();
      else listener.tap();
    }
    return true;
  }
}
