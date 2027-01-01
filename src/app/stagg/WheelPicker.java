package app.stagg;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.OverScroller;

/** Minimal vertical scroll wheel picker matching the dark warm theme. */
public class WheelPicker extends View {
  interface Listener { void selected(int index); }
  String[] items;
  Listener listener;
  int index;
  boolean wrap = true;
  float offset; // in item units (0 = items[0] centered)
  final float dp;
  final float rowH;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final OverScroller scroller;
  VelocityTracker vt;
  float lastY, downY;
  boolean dragged;
  int maxFling;

  WheelPicker(Context c, String[] items, int initial, boolean wrap) {
    super(c);
    this.items = items;
    this.wrap = wrap;
    this.index = Math.max(0, Math.min(items.length - 1, initial));
    this.offset = this.index;
    dp = getResources().getDisplayMetrics().density;
    rowH = 44 * dp;
    scroller = new OverScroller(c);
    maxFling = ViewConfiguration.get(c).getScaledMaximumFlingVelocity();
    p.setTextAlign(Paint.Align.CENTER);
  }

  void setIndex(int i) {
    index = norm(i);
    offset = index;
    scroller.forceFinished(true);
    invalidate();
  }

  int norm(int i) {
    int n = items.length;
    if (n == 0) return 0;
    if (wrap) return ((i % n) + n) % n;
    return Math.max(0, Math.min(n - 1, i));
  }

  @Override protected void onMeasure(int w, int h) {
    int width = MeasureSpec.getSize(w);
    setMeasuredDimension(width, (int) (rowH * 5));
  }

  @Override protected void onDraw(Canvas g) {
    float cx = getWidth() / 2f;
    float cy = getHeight() / 2f;
    float halfRow = rowH / 2f;

    // Subtle selection highlight band
    p.setStyle(Paint.Style.FILL);
    p.setColor(MainActivity.KEY);
    float pad = 6 * dp;
    g.drawRoundRect(new RectF(pad, cy - halfRow, getWidth() - pad, cy + halfRow), 12 * dp, 12 * dp, p);

    int center = Math.round(offset);
    for (int d = -3; d <= 3; d++) {
      int raw = center + d;
      if (!wrap && (raw < 0 || raw >= items.length)) continue;
      int idx = norm(raw);
      float dist = raw - offset;
      float y = cy + dist * rowH;
      float abs = Math.abs(dist);
      if (abs > 2.8f) continue;

      float alpha = Math.max(0.18f, 1f - abs * 0.42f);
      float sizeSp = abs < 0.5f ? 26f : abs < 1.5f ? 20f : 16f;
      p.setTextSize(sizeSp * dp);
      p.setTypeface(abs < 0.5f ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
      p.setColor(abs < 0.5f ? MainActivity.FG : MainActivity.DIM);
      p.setAlpha((int) (255 * alpha));

      Paint.FontMetrics fm = p.getFontMetrics();
      float baseline = y - (fm.ascent + fm.descent) / 2f;
      g.drawText(items[idx], cx, baseline, p);
    }
    p.setAlpha(255);
  }

  private void clampOffset() {
    if (!wrap) {
      offset = Math.max(0, Math.min(items.length - 1, offset));
    }
  }

  private void notifyIfChanged() {
    int ni = norm(Math.round(offset));
    if (ni != index) {
      index = ni;
      Dial.haptic(getContext(), this, Dial.hapticMode);
      if (listener != null) listener.selected(index);
    }
  }

  private void snapToNearest() {
    float target = wrap ? Math.round(offset) : Math.max(0, Math.min(items.length - 1, Math.round(offset)));
    int startY = Math.round(offset * rowH);
    int dy = Math.round(target * rowH) - startY;
    scroller.startScroll(0, startY, 0, dy, 180);
    postInvalidateOnAnimation();
  }

  @Override public void computeScroll() {
    if (scroller.computeScrollOffset()) {
      offset = scroller.getCurrY() / rowH;
      clampOffset();
      notifyIfChanged();
      postInvalidateOnAnimation();
    } else if (Math.abs(offset - Math.round(offset)) > 0.01f && vt == null) {
      offset = Math.round(offset);
      if (wrap) offset = norm(Math.round(offset));
      notifyIfChanged();
      invalidate();
    }
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    int action = e.getActionMasked();
    if (vt == null) vt = VelocityTracker.obtain();
    vt.addMovement(e);

    if (action == MotionEvent.ACTION_DOWN) {
      if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
      scroller.forceFinished(true);
      lastY = e.getY();
      downY = e.getY();
      dragged = false;
      return true;
    } else if (action == MotionEvent.ACTION_MOVE) {
      float dy = lastY - e.getY();
      lastY = e.getY();
      if (Math.abs(e.getY() - downY) > 6 * dp) dragged = true;
      offset += dy / rowH;
      clampOffset();
      notifyIfChanged();
      invalidate();
      return true;
    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
      if (!dragged && action == MotionEvent.ACTION_UP) {
        // Tap above or below center steps by 1 row
        float delta = e.getY() - getHeight() / 2f;
        if (Math.abs(delta) > rowH * 0.45f) {
          offset += delta > 0 ? 1 : -1;
          clampOffset();
          notifyIfChanged();
        }
        snapToNearest();
      } else {
        vt.computeCurrentVelocity(1000, maxFling);
        float vy = -vt.getYVelocity();
        if (Math.abs(vy) > 150 * dp) {
          int curY = Math.round(offset * rowH);
          int minY = wrap ? Integer.MIN_VALUE / 2 : 0;
          int maxY = wrap ? Integer.MAX_VALUE / 2 : Math.round((items.length - 1) * rowH);
          scroller.fling(0, curY, 0, Math.round(vy * 0.65f), 0, 0, minY, maxY);
          int finalY = scroller.getFinalY();
          int snapped = Math.round(finalY / rowH) * Math.round(rowH);
          int dur = Math.min(420, Math.max(180, Math.abs(snapped - curY) / 2));
          scroller.abortAnimation();
          scroller.startScroll(0, curY, 0, snapped - curY, dur);
          postInvalidateOnAnimation();
        } else {
          snapToNearest();
        }
      }
      vt.recycle();
      vt = null;
      return true;
    }
    return super.onTouchEvent(e);
  }
}
