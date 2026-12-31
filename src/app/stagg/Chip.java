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
  final long start = SystemClock.uptimeMillis();
  PlayListener playListener;
  boolean downInPlay;

  Chip(Context c, String name, String temp, int bg) {
    this(c, name, temp, "", bg);
  }

  Chip(Context c, String name, String temp, String holdTag, int bg) {
    super(c);
    this.name = name; this.temp = temp; this.holdTag = holdTag == null ? "" : holdTag;
    dp = getResources().getDisplayMetrics().density;
    GradientDrawable d = new GradientDrawable();
    d.setColor(bg);
    d.setCornerRadius(16 * dp);
    d.setStroke(Math.max(1, Math.round(dp)), MainActivity.LINE);
    GradientDrawable mask = new GradientDrawable();
    mask.setColor(0xffffffff);
    mask.setCornerRadius(16 * dp);
    boolean lightBg = (0.299 * ((MainActivity.BG >> 16) & 255) + 0.587 * ((MainActivity.BG >> 8) & 255) + 0.114 * (MainActivity.BG & 255)) > 140;
    int rip = (MainActivity.WOOD & 0x00ffffff) | (lightBg ? 0x32000000 : 0x38000000);
    setBackground(new RippleDrawable(ColorStateList.valueOf(rip), d, mask));
    setClickable(true); setFocusable(true);
    setContentDescription((name.length() > 0 ? name + ", " : "") + temp + (this.holdTag.length() > 0 ? ", " + this.holdTag : ""));
    p.setColor(MainActivity.FG);
  }

  boolean inPlayZone(float x) {
    return playListener != null && x >= getWidth() - 48 * dp;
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
    boolean named = name.length() > 0;
    boolean hasPlay = playListener != null;
    float padL = 14 * dp;
    float padR = hasPlay ? 48 * dp : 12 * dp;
    float room = Math.max(10 * dp, getWidth() - padL - padR);

    // Draw title left-aligned
    p.setColor(MainActivity.FG);
    p.setTextSize((named ? 15f : 16f) * dp * MainActivity.textScale);
    p.setTypeface(named ? App.FONT_MED : App.FONT_BOLD);
    String top = named ? name : temp;
    float wide = p.measureText(top), x = padL, loop = 0;
    if (wide > room) {
      loop = wide + 32 * dp;
      long scroll = (long) (loop / (35 * dp) * 1000) + 1;
      long t = (SystemClock.uptimeMillis() - start) % (scroll + 2000);
      x = padL - loop * Math.max(0, t - 2000) / scroll;
      postInvalidateDelayed(16);
    }
    c.save();
    c.clipRect(padL, 0, getWidth() - padR, getHeight());
    float topY = getHeight() * (named ? 0.44f : (holdTag.length() > 0 ? 0.45f : 0.60f));
    c.drawText(top, x, topY, p);
    if (loop > 0) c.drawText(top, x + loop, topY, p);
    c.restore();

    // Draw subtitle left-aligned
    if (named) {
      boolean hasHold = holdTag.length() > 0;
      c.save();
      c.clipRect(padL, 0, getWidth() - padR, getHeight());
      p.setColor(MainActivity.DIM);
      p.setTypeface(App.FONT_BOLD);
      p.setTextSize(12.5f * dp * MainActivity.textScale);
      float tw = p.measureText(temp);
      c.drawText(temp, padL, getHeight() * 0.77f, p);
      if (hasHold) {
        p.setTypeface(App.FONT_REG);
        p.setTextSize(11.5f * dp * MainActivity.textScale);
        c.drawText(" \u00b7 " + holdTag, padL + tw, getHeight() * 0.77f, p);
      }
      c.restore();
    } else if (holdTag.length() > 0) {
      p.setColor(MainActivity.DIM);
      p.setTypeface(App.FONT_REG);
      p.setTextSize(11.5f * dp * MainActivity.textScale);
      c.drawText(holdTag, padL, getHeight() * 0.78f, p);
    }

    // Draw subtle circular Play button on the right
    if (hasPlay) {
      float cx = getWidth() - 24 * dp;
      float cy = getHeight() / 2f;
      float rad = 14.5f * dp;
      p.setStyle(Paint.Style.FILL);
      p.setColor(MainActivity.KEY);
      c.drawCircle(cx, cy, rad, p);
      p.setColor(MainActivity.WOOD);
      float ts = 5.2f * dp;
      tri.reset();
      tri.moveTo(cx - ts * 0.65f, cy - ts);
      tri.lineTo(cx + ts * 1.1f, cy);
      tri.lineTo(cx - ts * 0.65f, cy + ts);
      tri.close();
      c.drawPath(tri, p);
    }
  }
}
