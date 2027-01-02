package app.stagg;
import android.content.Context;
import android.graphics.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Left-aligned preset chip with a circular Play button on the right for instant heating. */
public class Chip extends View {
  interface PlayListener { void onPlay(); }
  final String name, temp, holdTag;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final Path tri = new Path();
  final float dp;
  static final long SYNC_START_NS = System.nanoTime();
  PlayListener playListener;
  boolean downInPlay;

  Chip(Context c, String name, String temp, int bg) {
    this(c, name, temp, "", bg);
  }

  Chip(Context c, String name, String temp, String holdTag, int bg) {
    super(c);
    this.name = name; this.temp = temp; this.holdTag = holdTag == null ? "" : holdTag;
    dp = getResources().getDisplayMetrics().density;
    int radPx = Math.round(16 * dp * MainActivity.uiScale);
    GradientDrawable d = new GradientDrawable();
    d.setColor(bg);
    d.setCornerRadius(radPx);
    d.setStroke(Math.max(1, Math.round(dp)), MainActivity.LINE);
    GradientDrawable mask = new GradientDrawable();
    mask.setColor(0xffffffff);
    mask.setCornerRadius(radPx);
    boolean lightBg = (0.299 * ((MainActivity.BG >> 16) & 255) + 0.587 * ((MainActivity.BG >> 8) & 255) + 0.114 * (MainActivity.BG & 255)) > 140;
    int rip = (MainActivity.WOOD & 0x00ffffff) | (lightBg ? 0x32000000 : 0x38000000);
    setBackground(new RippleDrawable(ColorStateList.valueOf(rip), d, mask));
    setClickable(true); setFocusable(true);
    setContentDescription((name.length() > 0 ? name + ", " : "") + temp + (this.holdTag.length() > 0 ? ", " + this.holdTag : ""));
    p.setColor(MainActivity.FG);
  }

  boolean isRtl() { return getLayoutDirection() == LAYOUT_DIRECTION_RTL; }
  boolean inPlayZone(float x) {
    if (playListener == null) return false;
    float pz = 48f * dp * MainActivity.uiScale;
    return isRtl() ? (x <= pz) : (x >= getWidth() - pz);
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    int action = e.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) {
      downInPlay = inPlayZone(e.getX());
      if (downInPlay) {
        setPressed(true);
        return true; // Consume press so long-click / edit dialog cannot fire on the play button
      }
    } else if (downInPlay) {
      if (action == MotionEvent.ACTION_MOVE) {
        setPressed(inPlayZone(e.getX()));
        return true;
      } else if (action == MotionEvent.ACTION_UP) {
        boolean fire = inPlayZone(e.getX());
        downInPlay = false;
        setPressed(false);
        if (fire && playListener != null) {
          playSoundEffect(android.view.SoundEffectConstants.CLICK);
          Dial.haptic(getContext(), this, Dial.hapticMode);
          playListener.onPlay();
        }
        return true;
      } else if (action == MotionEvent.ACTION_CANCEL) {
        downInPlay = false;
        setPressed(false);
        return true;
      }
    }
    return super.onTouchEvent(e);
  }

  @Override protected void onDraw(Canvas c) {
    boolean rtl = isRtl();
    boolean named = name.length() > 0;
    boolean hasPlay = playListener != null;
    float sc = MainActivity.uiScale;
    float padStart = 14f * dp * sc;
    float padEnd = (hasPlay ? 48f : 12f) * dp * sc;
    float clipL = rtl ? padEnd : padStart;
    float clipR = rtl ? (getWidth() - padStart) : (getWidth() - padEnd);
    float room = Math.max(10f * dp * sc, clipR - clipL);

    p.setColor(MainActivity.FG);
    p.setTextSize((named ? 15f : 16f) * dp * MainActivity.textScale * sc);
    p.setTypeface(named ? App.FONT_MED : App.FONT_BOLD);
    p.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
    String top = named ? name : temp;
    float wide = p.measureText(top);
    float anchorX = rtl ? clipR : clipL;
    float x = anchorX, loop = 0;
    if (wide > room) {
      loop = wide + 32 * dp;
      double scroll = (loop / (35.0 * dp) * 1000.0) + 1.0;
      double t = ((System.nanoTime() - SYNC_START_NS) / 1_000_000.0) % (scroll + 2000.0);
      float off = (float) (loop * Math.max(0.0, t - 2000.0) / scroll);
      x = rtl ? (anchorX + off) : (anchorX - off);
      if (isShown()) postInvalidateOnAnimation();
    }
    c.save();
    c.clipRect(clipL, 0, clipR, getHeight());
    float topY = getHeight() * (named ? 0.44f : (holdTag.length() > 0 ? 0.45f : 0.60f));
    c.drawText(top, x, topY, p);
    if (loop > 0) c.drawText(top, rtl ? (x - loop) : (x + loop), topY, p);
    c.restore();

    if (named) {
      boolean hasHold = holdTag.length() > 0;
      c.save();
      c.clipRect(clipL, 0, clipR, getHeight());
      p.setColor(MainActivity.DIM);
      p.setTypeface(App.FONT_BOLD);
      p.setTextSize(12.5f * dp * MainActivity.textScale * sc);
      if (rtl) {
        String sub = hasHold ? (holdTag + " \u00b7 \u2066" + temp + "\u2069") : ("\u2066" + temp + "\u2069");
        c.drawText(sub, clipR, getHeight() * 0.77f, p);
      } else {
        float tw = p.measureText(temp);
        c.drawText(temp, clipL, getHeight() * 0.77f, p);
        if (hasHold) {
          p.setTypeface(App.FONT_REG);
          p.setTextSize(11.5f * dp * MainActivity.textScale * sc);
          c.drawText(" \u00b7 " + holdTag, clipL + tw, getHeight() * 0.77f, p);
        }
      }
      c.restore();
    } else if (holdTag.length() > 0) {
      c.save();
      c.clipRect(clipL, 0, clipR, getHeight());
      p.setColor(MainActivity.DIM);
      p.setTypeface(App.FONT_REG);
      p.setTextSize(11.5f * dp * MainActivity.textScale * sc);
      c.drawText(holdTag, anchorX, getHeight() * 0.78f, p);
      c.restore();
    }
    p.setTextAlign(Paint.Align.LEFT);

    if (hasPlay) {
      float cx = rtl ? (24f * dp * sc) : (getWidth() - 24f * dp * sc);
      float cy = getHeight() / 2f;
      float rad = 14.5f * dp * sc;
      p.setStyle(Paint.Style.FILL);
      p.setColor(MainActivity.KEY);
      c.drawCircle(cx, cy, rad, p);
      p.setColor(MainActivity.WOOD);
      float ts = 5.2f * dp * sc;
      tri.reset();
      tri.moveTo(cx - ts * 0.65f, cy - ts);
      tri.lineTo(cx + ts * 1.1f, cy);
      tri.lineTo(cx - ts * 0.65f, cy + ts);
      tri.close();
      c.drawPath(tri, p);
    }
  }
}
