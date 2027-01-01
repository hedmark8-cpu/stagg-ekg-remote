package app.stagg;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.ArrayList;

/** Clean line chart showing water temperature over time for a single heating run. */
public class BoilChart extends View {
  final ArrayList<float[]> pts; // {elapsedSec, tempC}
  final double targetC;
  final boolean celsius;
  final float dp;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

  BoilChart(Context c, ArrayList<float[]> pts, double targetC, boolean celsius) {
    super(c);
    this.pts = pts != null ? pts : new ArrayList<float[]>();
    this.targetC = targetC;
    this.celsius = celsius;
    dp = getResources().getDisplayMetrics().density;
  }

  double disp(double c) { return celsius ? c : c * 1.8 + 32; }

  String fmtAxis(double c) {
    return celsius ? String.format(java.util.Locale.US, "\u2066%d\u00b0C\u2069", Math.round(c)) : String.format(java.util.Locale.US, "\u2066%d\u00b0F\u2069", Math.round(c * 1.8 + 32));
  }

  String fmtSec(float s) {
    int t = Math.max(0, Math.round(s));
    return String.format("%d:%02d", t / 60, t % 60);
  }

  @Override protected void onMeasure(int w, int h) {
    setMeasuredDimension(MeasureSpec.getSize(w), (int) (190 * dp));
  }

  @Override protected void onDraw(Canvas g) {
    float left = 40 * dp, right = getWidth() - 16 * dp, top = 18 * dp, bottom = getHeight() - 28 * dp;
    float cw = right - left, ch = bottom - top;
    if (cw <= 0 || ch <= 0) return;

    if (pts.size() < 2) {
      p.setStyle(Paint.Style.FILL);
      p.setColor(MainActivity.DIM);
      p.setTextSize(13 * dp);
      p.setTextAlign(Paint.Align.CENTER);
      g.drawText(getContext().getString(R.string.chart_no_data), getWidth() / 2f, getHeight() / 2f, p);
      return;
    }

    float maxT = pts.get(pts.size() - 1)[0];
    if (maxT < 1) maxT = 1;

    double minC = targetC, maxC = targetC;
    for (float[] pt : pts) {
      if (pt[1] < minC) minC = pt[1];
      if (pt[1] > maxC) maxC = pt[1];
    }
    minC = Math.floor((minC - 4) / 5.0) * 5.0;
    maxC = Math.ceil((maxC + 4) / 5.0) * 5.0;
    if (maxC - minC < 10) maxC = minC + 10;

    // Horizontal grid lines + Y labels
    p.setTextAlign(Paint.Align.RIGHT);
    p.setTextSize(11 * dp);
    int ticks = 3;
    for (int i = 0; i <= ticks; i++) {
      double vc = minC + (maxC - minC) * i / ticks;
      float y = bottom - (float) ((vc - minC) / (maxC - minC)) * ch;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(1 * dp);
      p.setPathEffect(null);
      p.setColor(MainActivity.KEY);
      g.drawLine(left, y, right, y, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(MainActivity.DIM);
      g.drawText(fmtAxis(vc), left - 8 * dp, y + 4 * dp, p);
    }

    // X-axis labels
    p.setStyle(Paint.Style.FILL);
    p.setColor(MainActivity.DIM);
    p.setTextAlign(Paint.Align.LEFT);
    g.drawText("0:00", left, bottom + 18 * dp, p);
    p.setTextAlign(Paint.Align.CENTER);
    g.drawText(fmtSec(maxT / 2f), left + cw / 2f, bottom + 18 * dp, p);
    p.setTextAlign(Paint.Align.RIGHT);
    g.drawText(fmtSec(maxT), right, bottom + 18 * dp, p);

    // Dashed target reference line
    float ty = bottom - (float) ((targetC - minC) / (maxC - minC)) * ch;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.2f * dp);
    p.setColor((MainActivity.DIM & 0x00ffffff) | 0xaa000000);
    p.setPathEffect(new DashPathEffect(new float[]{5 * dp, 5 * dp}, 0));
    g.drawLine(left, ty, right, ty, p);
    p.setPathEffect(null);

    // Build curve path and fill path
    Path line = new Path();
    Path fill = new Path();
    for (int i = 0; i < pts.size(); i++) {
      float px = left + (pts.get(i)[0] / maxT) * cw;
      float py = bottom - (float) ((pts.get(i)[1] - minC) / (maxC - minC)) * ch;
      if (i == 0) {
        line.moveTo(px, py);
        fill.moveTo(px, bottom);
        fill.lineTo(px, py);
      } else {
        line.lineTo(px, py);
        fill.lineTo(px, py);
      }
    }
    float lastX = left + cw;
    float lastC = pts.get(pts.size() - 1)[1];
    float lastY = bottom - (float) ((lastC - minC) / (maxC - minC)) * ch;
    fill.lineTo(lastX, bottom);
    fill.close();

    // Subtle translucent area fill
    p.setStyle(Paint.Style.FILL);
    int _w = MainActivity.WOOD & 0x00ffffff; p.setShader(new LinearGradient(0, top, 0, bottom, 0x44000000 | _w, 0x05000000 | _w, Shader.TileMode.CLAMP));
    g.drawPath(fill, p);
    p.setShader(null);

    // Main curve stroke using dial gradient colours
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2.6f * dp);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeCap(Paint.Cap.ROUND);
    float fStart = (float) Math.max(0, Math.min(1, (pts.get(0)[1] - 40.0) / 60.0));
    float fEnd = (float) Math.max(0, Math.min(1, (lastC - 40.0) / 60.0));
    p.setShader(new LinearGradient(left, 0, right, 0, Dial.colour(fStart), Dial.colour(fEnd), Shader.TileMode.CLAMP));
    g.drawPath(line, p);
    p.setShader(null);

    // End dot
    p.setStyle(Paint.Style.FILL);
    p.setColor(MainActivity.FG);
    g.drawCircle(lastX, lastY, 5 * dp, p);
    p.setColor(Dial.colour(fEnd));
    g.drawCircle(lastX, lastY, 3.2f * dp, p);
  }
}
