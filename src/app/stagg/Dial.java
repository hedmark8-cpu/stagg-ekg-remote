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
  int lastHapticDeg = -999;
  boolean waiting, dragging;
  int mode; // 0 off, 1 heating, 2 holding
  static int dialStyle = 0;    // 0 classic, 1 ticked, 2 hairline
  static int bubbleStyle = 0;  // 0 classic, 1 microfoam, 2 vortex, 3 geyser, 4 orbit, 5 ripple
  static int wispStyle = 0;    // 0 classic, 1 plume, 2 billow, 3 ribbon, 4 prism, 5 braid
  static int glowStyle = 0;    // 0 off, 1 studio, 2 thermal, 3 aura, 4 pulse, 5 stovetop
  static int hapticMode = 0;     // 0 crisp, 3 off
  double temp = Double.NaN;
  float phase, smoothF = 0.75f;
  long lastFrameNs;
  final Path boilCavity = new Path();
  final RectF boilOval = new RectF();
  String big = "--", small = "";
  boolean smallAccent;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
  final PorterDuffXfermode punchOut = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);
  Object prismShader; // android.graphics.RuntimeShader on API 33+, null otherwise
  boolean prismShaderTried;

  static final class PrismShader {
    static final String AGSL =
      "uniform float uTime;\n" +
      "uniform float uBaseY;\n" +
      "uniform float uHeight;\n" +
      "uniform float uUnit;\n" +
      "uniform float uAlpha;\n" +
      "uniform float uIdx;\n" +
      "uniform float uDark;\n" +
      "half4 main(float2 fragCoord) {\n" +
      "  float unit = max(0.5, uUnit);\n" +
      "  float v = clamp((uBaseY - fragCoord.y) / max(1.0, uHeight), 0.0, 1.0);\n" +
      "  float env = smoothstep(0.0, 0.22, v) * (1.0 - smoothstep(0.68, 1.0, v));\n" +
      "  float wave = sin(v * 6.0 - uTime * 2.6 + fragCoord.x * (0.06 / unit) + uIdx * 2.1) * 0.14;\n" +
      "  float spec = v * 0.85 - uTime * 0.42 + fragCoord.x * (0.018 / unit) + uIdx * 0.31 + wave;\n" +
      "  float3 ph = 6.2831853 * (spec + float3(0.0, 0.33, 0.67));\n" +
      "  float3 darkSpec = 0.58 + 0.42 * cos(ph);\n" +
      "  float3 lightSpec = 0.42 + 0.38 * cos(ph);\n" +
      "  float3 col = mix(lightSpec, darkSpec, uDark);\n" +
      "  float s1 = max(0.0, sin(v * 11.0 - uTime * 5.8 + fragCoord.x * (0.14 / unit) + uIdx * 2.3));\n" +
      "  float g1 = s1 * s1 * s1 * s1 * s1 * s1;\n" +
      "  float s2 = max(0.0, sin(v * 17.0 - uTime * 8.4 - fragCoord.x * (0.11 / unit) + uIdx * 4.1));\n" +
      "  float g2 = s2 * s2 * s2 * s2 * s2 * s2 * s2 * s2;\n" +
      "  float midMask = sin(v * 3.1415926);\n" +
      "  float glint = clamp((g1 * 0.75 + g2 * 0.65) * midMask, 0.0, 1.0);\n" +
      "  float3 hiCol = mix(float3(0.98, 0.96, 1.0), float3(1.0, 0.99, 0.96), uDark);\n" +
      "  col = mix(col, hiCol, glint * mix(0.55, 0.78, uDark));\n" +
      "  float a = clamp(uAlpha * env * (0.88 + 0.32 * glint), 0.0, 1.0);\n" +
      "  return half4(col * a, a);\n" +
      "}";
    static Shader create() {
      return new android.graphics.RuntimeShader(AGSL);
    }
    static void update(Object sh, float timeSec, float baseY, float height, float unit, float alpha, float idx, float dark) {
      android.graphics.RuntimeShader rs = (android.graphics.RuntimeShader) sh;
      rs.setFloatUniform("uTime", timeSec);
      rs.setFloatUniform("uBaseY", baseY);
      rs.setFloatUniform("uHeight", height);
      rs.setFloatUniform("uUnit", unit);
      rs.setFloatUniform("uAlpha", alpha);
      rs.setFloatUniform("uIdx", idx);
      rs.setFloatUniform("uDark", dark);
    }
  }

  static int colorDist(int a, int b) {
    int dr = ((a >> 16) & 255) - ((b >> 16) & 255);
    int dg = ((a >> 8) & 255) - ((b >> 8) & 255);
    int db = (a & 255) - (b & 255);
    return (int) Math.sqrt(dr * dr + dg * dg + db * db);
  }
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
  static final int CUSTOM_IDX = 12;
  static final int DESIGNER_IDX = 13;
  static int customBody = 0xFF4E5D47;
  static int customHandle = 0xFFB89B62;
  static final String[] CUSTOM_BODY_NAMES = {
    "Obsidian", "Graphite", "Slate", "Storm",
    "Cobalt", "Fjord", "Eucalyptus", "Moss",
    "Lichen", "Espresso", "Cacao", "Oxblood",
    "Plum", "Terracotta", "Sienna", "Blush Clay",
    "Ochre", "Oat", "Warm Fog", "Chalk"
  };
  static final int[] CUSTOM_BODY_COLORS = {
    0xFF1C1E21, 0xFF4C4F54, 0xFF6E7880, 0xFF3B4C56,
    0xFF2C3F5E, 0xFF2E5355, 0xFF6B7E71, 0xFF4E5D47,
    0xFF9BA189, 0xFF3D2A24, 0xFF5E453B, 0xFF5A2A2E,
    0xFF4F4052, 0xFFA9614A, 0xFF8C503C, 0xFFC8A5A0,
    0xFFB5915B, 0xFFDDD3C2, 0xFFC4BEB6, 0xFFE8E5DF
  };
  static final String[] CUSTOM_ACCENT_NAMES = {
    "Smoked Oak", "Ash", "Cherry", "Teak", "Olivewood",
    "Brushed Brass", "Aged Copper", "Brushed Steel", "Gunmetal", "Match Body"
  };
  static final int[] CUSTOM_ACCENT_COLORS = {
    0xFF4E3B31, 0xFFC9B99F, 0xFF8C4E3A, 0xFF9B6F47, 0xFFA68C62,
    0xFFB89B62, 0xFFA66B4F, 0xFF9AA0A6, 0xFF505358, 0
  };


  static String[] locKettleNames, locBodyNames, locAccentNames, locHsvNames;
  static void loadColorNames(android.content.res.Resources r) {
    try {
      locKettleNames = r.getStringArray(R.array.kettle_color_names);
      locBodyNames = r.getStringArray(R.array.custom_body_names);
      locAccentNames = r.getStringArray(R.array.custom_accent_names);
      locHsvNames = r.getStringArray(R.array.hsv_color_names);
    } catch (Exception ignored) {}
  }
  static String kettleColorName(int i) {
    String[] arr = (locKettleNames != null && locKettleNames.length == KETTLE_COLOR_NAMES.length) ? locKettleNames : KETTLE_COLOR_NAMES;
    return arr[Math.max(0, Math.min(arr.length - 1, i))];
  }
  static String customBodyName(int i) {
    String[] arr = (locBodyNames != null && locBodyNames.length == CUSTOM_BODY_NAMES.length) ? locBodyNames : CUSTOM_BODY_NAMES;
    return arr[Math.max(0, Math.min(arr.length - 1, i))];
  }
  static String customAccentName(int i) {
    String[] arr = (locAccentNames != null && locAccentNames.length == CUSTOM_ACCENT_NAMES.length) ? locAccentNames : CUSTOM_ACCENT_NAMES;
    return arr[Math.max(0, Math.min(arr.length - 1, i))];
  }
  static String hsvName(int idx, String fallback) {
    if (locHsvNames != null && idx >= 0 && idx < locHsvNames.length) return locHsvNames[idx];
    return fallback;
  }

  static String fellowColorName(int col, boolean isAccent) {
    // 1. Check exact or close match against Fellow's curated body/accent finishes first
    int bestDist = 18;
    String bestName = null;
    if (isAccent) {
      for (int i = 0; i < CUSTOM_ACCENT_COLORS.length; i++) {
        if (CUSTOM_ACCENT_COLORS[i] == 0) continue;
        int dist = colorDist(col, CUSTOM_ACCENT_COLORS[i]);
        if (dist < bestDist) { bestDist = dist; bestName = customAccentName(i); }
      }
    }
    for (int i = 0; i < CUSTOM_BODY_COLORS.length; i++) {
      int dist = colorDist(col, CUSTOM_BODY_COLORS[i]);
      if (dist < bestDist) { bestDist = dist; bestName = customBodyName(i); }
    }
    if (bestName != null) return bestName;

    // 2. Map arbitrary hex colours via HSV into localized Fellow-style ceramic, wood, and studio names
    float[] hsv = new float[3];
    Color.colorToHSV(col, hsv);
    float h = hsv[0], s = hsv[1], v = hsv[2];

    if (s < 0.10f) {
      if (v < 0.13f) return hsvName(0, "Matte Black");
      if (v < 0.25f) return hsvName(1, "Charcoal");
      if (v < 0.39f) return hsvName(2, "Graphite");
      if (v < 0.55f) return isAccent ? hsvName(3, "Pewter") : hsvName(4, "Pebble Grey");
      if (v < 0.72f) return isAccent ? hsvName(5, "Brushed Steel") : hsvName(6, "Stone");
      if (v < 0.85f) return hsvName(7, "Fog");
      if (v < 0.94f) return hsvName(8, "Chalk");
      return hsvName(9, "Matte White");
    }
    if (s < 0.24f) {
      if (h < 55f || h >= 335f) {
        if (v < 0.30f) return hsvName(10, "Espresso");
        if (v < 0.52f) return isAccent ? hsvName(11, "Smoked Walnut") : hsvName(12, "Umber");
        if (v < 0.74f) return isAccent ? hsvName(13, "Driftwood") : hsvName(14, "Taupe");
        return v < 0.88f ? hsvName(15, "Oat") : hsvName(16, "Linen");
      }
      if (h < 165f) return v < 0.36f ? hsvName(17, "Moss") : (v < 0.68f ? hsvName(18, "Lichen") : hsvName(19, "Sage Mist"));
      if (h < 265f) return v < 0.36f ? hsvName(20, "Slate") : (v < 0.68f ? hsvName(21, "Storm") : hsvName(22, "Glacier"));
      return v < 0.40f ? hsvName(23, "Plum Ash") : (v < 0.72f ? hsvName(24, "Mauve") : hsvName(25, "Blush Fog"));
    }

    boolean dark = v < 0.36f;
    boolean light = v > 0.78f && s < 0.52f;
    boolean vivid = s >= 0.62f && v >= 0.58f;

    if (h < 14f || h >= 346f) {
      return dark ? hsvName(26, "Oxblood") : (light ? hsvName(27, "Desert Rose") : (vivid ? hsvName(28, "Crimson") : hsvName(29, "Terracotta")));
    }
    if (h < 34f) {
      if (dark) return isAccent ? hsvName(30, "Mahogany") : hsvName(31, "Malted Chocolate");
      if (light) return hsvName(32, "Apricot");
      return isAccent ? hsvName(33, "Copper") : (vivid ? hsvName(34, "Burnt Sienna") : hsvName(35, "Clay"));
    }
    if (h < 54f) {
      if (dark) return isAccent ? hsvName(36, "Walnut") : hsvName(37, "Dark Roast");
      if (light) return isAccent ? hsvName(38, "Maple") : hsvName(39, "Buttercream");
      return isAccent ? hsvName(40, "Brass") : (vivid ? hsvName(41, "Honey") : hsvName(42, "Ochre"));
    }
    if (h < 84f) {
      return dark ? hsvName(43, "Dark Olive") : (light ? hsvName(44, "Pistachio") : (vivid ? hsvName(45, "Citron") : hsvName(46, "Matcha")));
    }
    if (h < 148f) {
      return dark ? hsvName(47, "Woodland") : (light ? hsvName(48, "Mint") : (vivid ? hsvName(49, "Emerald") : hsvName(50, "Eucalyptus")));
    }
    if (h < 186f) {
      return dark ? hsvName(51, "Deep Pine") : (light ? hsvName(52, "Seafoam") : (vivid ? hsvName(53, "Lagoon") : hsvName(54, "Verdigris")));
    }
    if (h < 212f) {
      return dark ? hsvName(55, "Abyss") : (light ? hsvName(56, "Sky") : (vivid ? hsvName(57, "Cerulean") : hsvName(58, "Harbor Blue")));
    }
    if (h < 246f) {
      return dark ? hsvName(59, "Midnight") : (light ? hsvName(60, "Periwinkle") : (vivid ? hsvName(61, "Cobalt") : hsvName(62, "Stone Blue")));
    }
    if (h < 278f) {
      return dark ? hsvName(63, "Aubergine") : (light ? hsvName(64, "Lavender") : (vivid ? hsvName(65, "Indigo") : hsvName(66, "Iris")));
    }
    if (h < 312f) {
      return dark ? hsvName(67, "Fig") : (light ? hsvName(68, "Wisteria") : (vivid ? hsvName(69, "Orchid") : hsvName(70, "Mulberry")));
    }
    return dark ? hsvName(71, "Bordeaux") : (light ? hsvName(72, "Warm Pink") : (vivid ? hsvName(73, "Peony") : hsvName(74, "Berry")));
  }

  static String pairLabel(int bodyCol, int handleCol) {
    String bName = fellowColorName(bodyCol, false);
    if (handleCol == 0 || colorDist(bodyCol, handleCol) <= 10) return bName;
    String aName = fellowColorName(handleCol, true);
    return bName.equals(aName) ? bName : (bName + " + " + aName);
  }

  static String customKettleLabel() {
    return pairLabel(customBody, customHandle);
  }

  static String designerKettleLabel() {
    return pairLabel(MainActivity.designerBg, MainActivity.designerAccent);
  }

  static int lum(int c) {
    return (int) (0.299 * ((c >> 16) & 255) + 0.587 * ((c >> 8) & 255) + 0.114 * (c & 255));
  }

  static int outlineFor(int bodyCol, int bgCol) {
    int bl = lum(bodyCol);
    if (lum(bgCol) < 128) {
      if (bl < 85) {
        int r = Math.min(255, ((bodyCol >> 16) & 255) + 52);
        int g = Math.min(255, ((bodyCol >> 8) & 255) + 52);
        int b = Math.min(255, (bodyCol & 255) + 52);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
      }
      return 0;
    }
    return bl > 200 ? 0x44000000 : 0;
  }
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
    float s = getWidth(), m = s / 2;
    float stroke = dialStyle == 2 ? s * 0.017f : s * 0.036f;
    float r = m - s * 0.036f * 1.15f;
    RectF box = new RectF(m - r, m - r, m + r, m + r);
    if (dialStyle == 1) {
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1.5f, s * 0.006f)); p.setStrokeCap(Paint.Cap.ROUND);
      p.setColor(MainActivity.LINE);
      float trIn = r - stroke * 0.85f, trOut = r - stroke * 0.55f;
      for (int i = 0; i <= 30; i++) {
        double ta = Math.toRadians(135 + i * 9);
        float len = (i % 5 == 0) ? stroke * 0.45f : stroke * 0.25f;
        float x1 = m + (trOut - len) * (float) Math.cos(ta), y1 = m + (trOut - len) * (float) Math.sin(ta);
        float x2 = m + trOut * (float) Math.cos(ta), y2 = m + trOut * (float) Math.sin(ta);
        g.drawLine(x1, y1, x2, y2, p);
      }
    }
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke); p.setStrokeCap(Paint.Cap.ROUND);
    p.setColor(MainActivity.KEY); g.drawArc(box, 135, 270, false, p);
    if (!Double.isNaN(goal)) {
      float f = (float) Math.max(0, Math.min(1, (goal - 40) / 60));
      for (float a = 0; a < f * 270; a += 3) { p.setColor(colour(a / 270)); g.drawArc(box, 135 + a, Math.min(3, f * 270 - a), false, p); }
      double a = Math.toRadians(135 + f * 270);
      float x = m + r * (float) Math.cos(a), y = m + r * (float) Math.sin(a);
      if (mode > 0) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke * 1.9f);
        p.setColor((colour(f) & 0x00FFFFFF) | 0x22000000);
        g.drawArc(box, 135, f * 270, false, p);
      }
      p.setStyle(Paint.Style.FILL);
      p.setColor(MainActivity.FG); g.drawCircle(x, y, stroke * 0.98f, p);
      p.setColor(waiting ? MainActivity.DIM : colour(f)); g.drawCircle(x, y, stroke * 0.62f, p);
    }
    // kettle: its silhouette fills x 22.75..85.25, y 31.25..76.75 of a 108 canvas
    float u = s * 0.36f / 62.5f, left = m - 54 * u, top = s * 0.31f - 54 * u;
    int kl = (int) left, kt = (int) top, kr = (int) (left + 108 * u), kb = (int) (top + 108 * u);
    float tiltDeg = Double.isNaN(goal) ? 0f : (float) ((goal - 70.0) / 30.0) * 6f;
    int cIdx = MainActivity.kettleColorIdx;
    boolean isDesignerKettle = (cIdx == DESIGNER_IDX && MainActivity.isDesignerActive);
    boolean isCustom = (cIdx == CUSTOM_IDX);
    int activeBody = isDesignerKettle ? MainActivity.designerBg : (isCustom ? customBody : (cIdx > 0 && cIdx < KETTLE_BODY.length ? KETTLE_BODY[cIdx] : MainActivity.WOOD));
    int activeHandle = isDesignerKettle ? MainActivity.designerAccent : (isCustom ? (customHandle == 0 ? customBody : customHandle) : (cIdx > 0 && cIdx < KETTLE_HANDLE.length ? KETTLE_HANDLE[cIdx] : MainActivity.WOOD));
    int kLayer = mode > 0 ? g.saveLayer(0f, 0f, getWidth(), getHeight(), null) : -1;
    // Kettle Glow (0 = Off, 1 = Studio, 2 = Thermal, 3 = Aura, 4 = Pulse, 5 = Stovetop)
    if (glowStyle > 0) {
      boolean darkBg = lum(MainActivity.BG) < 128;
      float tempFrac = !Double.isNaN(temp)
        ? (float) Math.max(0.0, Math.min(1.0, (temp - 20.0) / 80.0))
        : (!Double.isNaN(goal) ? (float) Math.max(0.0, Math.min(1.0, (goal - 40.0) / 60.0)) : 0.80f);
      int themeGlow = adaptGlowColor(MainActivity.WOOD, darkBg);

      if (glowStyle == 5) { // Stovetop (glowing induction/burner pad heating the base of the kettle)
        float heat = mode > 0 ? (0.35f + 0.65f * tempFrac) : 0.45f;
        float flicker = mode > 0 ? (0.90f + 0.10f * (float) Math.sin(phase * 2.6f)) : 0.92f;
        int burnerRaw = mode > 0 ? mix(0xFFE8863A, 0xFFE8462A, tempFrac) : mix(MainActivity.WOOD, 0xFFE8783A, 0.55f);
        int burnerCol = adaptGlowColor(burnerRaw, darkBg);
        int coreRaw = mode > 0 ? mix(0xFFFFD088, 0xFFFF7A4A, tempFrac) : burnerCol;
        int coreCol = darkBg ? coreRaw : adaptGlowColor(burnerRaw, false);
        float bx = left + 54.5f * u;
        float by = top + 72.0f * u;
        float outerRx = s * (0.23f + 0.045f * heat * flicker);
        int outerA = Math.min(255, Math.round((darkBg ? 145 : 128) * heat * flicker));
        int coreA = Math.min(255, Math.round((darkBg ? 210 : 180) * heat * flicker));
        p.setStyle(Paint.Style.FILL);
        g.save();
        g.translate(bx, by);
        g.scale(1.0f, 0.36f);
        // Wide ambient stovetop underglow
        int o0 = (burnerCol & 0x00FFFFFF) | (outerA << 24);
        int o1 = (burnerCol & 0x00FFFFFF) | ((outerA * 4 / 10) << 24);
        p.setShader(new RadialGradient(0f, 0f, outerRx,
          new int[]{o0, o1, 0x00000000}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        g.drawCircle(0f, 0f, outerRx, p);
        // Hot inner burner element right beneath kettle floor
        float innerRx = s * (0.13f + 0.025f * heat);
        int c0 = (coreCol & 0x00FFFFFF) | (coreA << 24);
        int c1 = (burnerCol & 0x00FFFFFF) | ((coreA / 2) << 24);
        p.setShader(new RadialGradient(0f, 0f, innerRx,
          new int[]{c0, c1, 0x00000000}, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        g.drawCircle(0f, 0f, innerRx, p);
        p.setShader(null);
        g.restore();
      } else {
        int haloCol = themeGlow;
        float outerR = s * 0.28f;
        float innerR = s * 0.175f;
        int outerAlpha = darkBg ? 86 : 78;
        int innerAlpha = darkBg ? 132 : 118;

        if (glowStyle == 2) { // Thermal (temperature-mapped, gently harmonized with active theme)
          int thermCol = adaptGlowColor(mix(colour(tempFrac), MainActivity.WOOD, 0.18f), darkBg);
          haloCol = mode > 0 ? thermCol : themeGlow;
          float pulse = mode == 1 ? (0.84f + 0.16f * (float) Math.sin(phase * 1.8f)) : 0.94f;
          outerR = s * (0.27f + 0.045f * pulse);
          innerR = s * (0.17f + 0.025f * pulse);
          outerAlpha = Math.round((darkBg ? 102 : 90) * pulse);
          innerAlpha = Math.round((darkBg ? 150 : 132) * pulse);
        } else if (glowStyle == 3) { // Aura (dual-tone harmonic ring derived from active theme accent)
          haloCol = themeGlow;
          int secondCol = adaptGlowColor(shiftHue(MainActivity.WOOD, 38f), darkBg);
          outerR = s * 0.29f;
          innerR = s * 0.185f;
          outerAlpha = darkBg ? 92 : 84;
          innerAlpha = darkBg ? 136 : 122;
          int secA = darkBg ? 78 : 70;
          int s0 = (secondCol & 0x00FFFFFF) | (secA << 24);
          int s1 = (secondCol & 0x00FFFFFF) | ((secA / 3) << 24);
          p.setStyle(Paint.Style.FILL);
          p.setShader(new RadialGradient(m, s * 0.31f, s * 0.34f,
            new int[]{s0, s1, 0x00000000}, new float[]{0.18f, 0.62f, 1f}, Shader.TileMode.CLAMP));
          g.drawCircle(m, s * 0.31f, s * 0.34f, p);
          p.setShader(null);
        } else if (glowStyle == 4) { // Pulse (rhythmic heartbeat in active theme accent)
          haloCol = themeGlow;
          float beat = mode > 0 ? (0.50f + 0.50f * (float) Math.pow(0.5 + 0.5 * Math.sin(phase * 2.2f), 2.0)) : 0.76f;
          outerR = s * (0.23f + 0.095f * beat);
          innerR = s * (0.145f + 0.055f * beat);
          outerAlpha = Math.round((darkBg ? 104 : 92) * beat);
          innerAlpha = Math.round((darkBg ? 156 : 138) * beat);
        }
        p.setStyle(Paint.Style.FILL);
        // Stage 1: wide ambient halo
        int o0 = (haloCol & 0x00FFFFFF) | (Math.max(0, Math.min(255, outerAlpha)) << 24);
        int o1 = (haloCol & 0x00FFFFFF) | (Math.max(0, Math.min(255, outerAlpha * 4 / 10)) << 24);
        p.setShader(new RadialGradient(m, s * 0.31f, outerR,
          new int[]{o0, o1, 0x00000000}, new float[]{0f, 0.54f, 1f}, Shader.TileMode.CLAMP));
        g.drawCircle(m, s * 0.31f, outerR, p);
        // Stage 2: tighter inner bloom behind kettle silhouette
        int i0 = (haloCol & 0x00FFFFFF) | (Math.max(0, Math.min(255, innerAlpha)) << 24);
        int i1 = (haloCol & 0x00FFFFFF) | (Math.max(0, Math.min(255, innerAlpha / 3)) << 24);
        p.setShader(new RadialGradient(m, s * 0.31f, innerR,
          new int[]{i0, i1, 0x00000000}, new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        g.drawCircle(m, s * 0.31f, innerR, p);
        p.setShader(null);
      }
    }
    if ((isDesignerKettle || isCustom || (cIdx > 0 && cIdx < KETTLE_BODY.length)) && kettleBody != null && kettleAccent != null) {
      int outline;
      if (isDesignerKettle || isCustom) {
        outline = outlineFor(activeBody, MainActivity.BG);
      } else if (lum(MainActivity.BG) < 128) {
        outline = KETTLE_OUTLINE[cIdx];
      } else {
        outline = lum(activeBody) > 200 ? 0x44000000 : 0;
      }
      if (outline != 0 && kettleOutline != null) {
        kettleOutline.setBounds(kl, kt, kr, kb);
        kettleOutline.setColorFilter(outline, PorterDuff.Mode.SRC_IN); kettleOutline.draw(g);
      }
      kettleBody.setBounds(kl, kt, kr, kb);
      kettleBody.setColorFilter(activeBody, PorterDuff.Mode.SRC_IN); kettleBody.draw(g);
      kettleAccent.setBounds(kl, kt, kr, kb);
      kettleAccent.setColorFilter(activeHandle, PorterDuff.Mode.SRC_IN); kettleAccent.draw(g);
    } else {
      kettle.setBounds(kl, kt, kr, kb);
      kettle.setColorFilter(MainActivity.WOOD, PorterDuff.Mode.SRC_IN); kettle.draw(g);
    }
    if (mode > 0) boil(g, left, top, u, kLayer, activeBody);
    p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
    p.setColor(waiting ? MainActivity.DIM : MainActivity.FG);
    p.setTextSize(s * 0.145f);
    p.setTypeface(App.FONT_BOLD);
    float textY = s * 0.68f;
    g.drawText(big, m, textY, p);


    p.setTypeface(App.FONT_REG);
    p.setColor(MainActivity.DIM);
    p.setTypeface(App.FONT_BOLD); p.setLetterSpacing(0.14f); p.setTextSize(s * 0.036f); g.drawText(getContext().getString(R.string.dial_target), m, s * 0.515f, p); p.setLetterSpacing(0f); p.setTextSize(s * 0.048f);
    p.setColor(smallAccent ? MainActivity.WOOD : MainActivity.DIM);
    p.setTypeface(smallAccent ? App.FONT_BOLD : App.FONT_REG);
    g.drawText(small, m, s * 0.78f, p);
    p.setTypeface(App.FONT_REG);
    if (mode > 0 && isShown()) postInvalidateOnAnimation();
    else lastFrameNs = 0L;
  }

  @Override protected void onWindowVisibilityChanged(int visibility) {
    super.onWindowVisibilityChanged(visibility);
    if (visibility != VISIBLE) lastFrameNs = 0L;
    else if (mode > 0 && isShown()) postInvalidateOnAnimation();
  }

  @Override protected void onVisibilityChanged(View changedView, int visibility) {
    super.onVisibilityChanged(changedView, visibility);
    if (visibility != VISIBLE) lastFrameNs = 0L;
    else if (mode > 0 && isShown()) postInvalidateOnAnimation();
  }

  @Override protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    lastFrameNs = 0L;
  }

  static void haptic(Context ctx, View v, int mode) {
    if (!MainActivity.hapticsEnabled || mode == 3 || ctx == null) return;
    try {
      android.os.Vibrator vib = null;
      if (android.os.Build.VERSION.SDK_INT >= 31) {
        android.os.VibratorManager vm = (android.os.VibratorManager) ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
        if (vm != null) vib = vm.getDefaultVibrator();
      } else {
        vib = (android.os.Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
      }
      if (vib != null && vib.hasVibrator()) {
        android.os.VibrationEffect eff;
        if (mode == 0) { // Crisp Fellow detent
          eff = android.os.VibrationEffect.createOneShot(14, 150);
        } else if (mode == 1) { // Heavy mechanical detent
          eff = android.os.VibrationEffect.createOneShot(30, 245);
        } else { // Grinder double-click
          eff = android.os.VibrationEffect.createWaveform(new long[]{0, 10, 24, 9}, new int[]{0, 215, 0, 155}, -1);
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
          android.os.VibrationAttributes attrs = new android.os.VibrationAttributes.Builder()
            .setUsage(android.os.VibrationAttributes.USAGE_TOUCH).build();
          vib.vibrate(eff, attrs);
        } else {
          android.media.AudioAttributes aa = new android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
          vib.vibrate(eff, aa);
        }
        return;
      }
    } catch (Throwable ignored) {}
    if (v != null) {
      int flag = HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING | HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING;
      if (mode == 1) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, flag);
      else v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY, flag);
    }
  }

  static int mix(int a, int b, float t) {
    int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
    int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
    int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
    return 0xFF000000 | (r << 16) | (g << 8) | bl;
  }

  static int adaptGlowColor(int col, boolean darkBg) {
    float[] hsv = new float[3];
    Color.colorToHSV(col, hsv);
    if (darkBg) {
      if (hsv[2] < 0.78f) hsv[2] = 0.78f + (hsv[2] * 0.22f);
      if (hsv[1] > 0.08f && hsv[1] < 0.45f) hsv[1] = 0.45f;
    } else {
      // Deepen and enrich on light backgrounds so the glow reads cleanly instead of washing out
      if (hsv[2] > 0.70f) hsv[2] = 0.66f;
      if (hsv[1] > 0.08f && hsv[1] < 0.52f) hsv[1] = 0.52f;
    }
    return Color.HSVToColor(hsv);
  }

  static int shiftHue(int col, float deg) {
    float[] hsv = new float[3];
    Color.colorToHSV(col, hsv);
    if (hsv[1] < 0.12f) {
      // For neutral/monochrome accents, shift subtly warmer/cooler rather than staying flat grey
      hsv[0] = 210f;
      hsv[1] = 0.22f;
    } else {
      hsv[0] = (hsv[0] + deg + 360f) % 360f;
    }
    return Color.HSVToColor(hsv);
  }

  void boil(Canvas g, float left, float top, float u, int kLayer, int activeBody) {
    long nowNs = System.nanoTime();
    boolean resumed = (lastFrameNs == 0L || (nowNs - lastFrameNs) > 100_000_000L);
    float dt;
    if (resumed) {
      dt = 0f;
      lastFrameNs = nowNs;
    } else {
      long deltaNs = nowNs - lastFrameNs;
      if (deltaNs < 2_000_000L) {
        dt = 0f;
      } else {
        dt = Math.min(0.05f, deltaNs / 1_000_000_000f);
        lastFrameNs = nowNs;
      }
    }
    float targetF = Double.isNaN(temp) ? 0.75f : (float) Math.max(0.0, Math.min(1.0, (temp - 20.0) / 80.0));
    if (resumed) smoothF = targetF;
    else if (dt > 0f) smoothF += (targetF - smoothF) * Math.min(1f, dt * 3.0f);
    float f = smoothF;
    float cycle = mode == 1 ? (3600f - 2700f * f) : (4000f - 1400f * f);
    float fCount;
    float rScale;
    if (bubbleStyle == 1) { // Microfoam
      fCount = mode == 1 ? (4f + 24f * f) : (4f + 8f * f);
      rScale = mode == 1 ? (0.30f + 0.24f * f) : (0.28f + 0.14f * f);
    } else if (bubbleStyle == 2) { // Vortex
      fCount = mode == 1 ? (4f + 18f * f) : (4f + 8f * f);
      rScale = mode == 1 ? (0.44f + 0.38f * f) : (0.42f + 0.22f * f);
    } else if (bubbleStyle == 3) { // Geyser
      fCount = mode == 1 ? (4f + 20f * f) : (4f + 8f * f);
      rScale = mode == 1 ? (0.44f + 0.38f * f) : (0.40f + 0.22f * f);
    } else if (bubbleStyle == 4) { // Orbit
      fCount = mode == 1 ? (4f + 16f * f) : (4f + 8f * f);
      rScale = mode == 1 ? (0.48f + 0.34f * f) : (0.46f + 0.20f * f);
    } else if (bubbleStyle == 5) { // Ripple
      fCount = mode == 1 ? (6f + 18f * f) : (6f + 8f * f);
      rScale = mode == 1 ? (0.42f + 0.32f * f) : (0.38f + 0.20f * f);
    } else { // 0 Classic
      fCount = mode == 1 ? (1f + 13f * f) : (2f + 5f * f);
      rScale = mode == 1 ? (0.58f + 0.42f * f) : (0.54f + 0.24f * f);
    }
    int count = (int) Math.ceil(fCount);
    float wobble = mode == 1 ? (0.004f + 0.012f * f) : (0.004f + 0.006f * f);
    if (dt > 0f) phase += dt / (cycle / 1000f);
    float t = phase;
    float w = 62.5f * u, x0 = left + 22.75f * u, y0 = top + 31.25f * u;

    // Strictly clip bubbles inside kettle's inner tapered body cavity (all the way down to bottom floor)
    if (count > 0) {
      boilCavity.rewind();
      boilCavity.moveTo(left + 46.2f * u, top + 40.5f * u);
      boilCavity.lineTo(left + 64.2f * u, top + 40.5f * u);
      boilCavity.lineTo(left + 64.4f * u, top + 69.5f * u);
      boilCavity.lineTo(left + 41.8f * u, top + 69.5f * u);
      boilCavity.close();
      g.save();
      g.clipPath(boilCavity);
      int bgRef = MainActivity.BG;
      int gm = MainActivity.designerGradient;
      int effBg = gm == 2 ? mix(bgRef, MainActivity.WOOD, 0.22f)
        : (gm == 1 || gm == 3 ? mix(bgRef, MainActivity.WOOD, 0.14f)
        : (gm == 5 ? mix(bgRef, MainActivity.WOOD, 0.08f) : bgRef));
      int lumDiff = Math.min(Math.abs(lum(activeBody) - lum(bgRef)), Math.abs(lum(activeBody) - lum(effBg)));
      int cDist = Math.min(colorDist(activeBody, bgRef), colorDist(activeBody, effBg));
      boolean lowContrast = lumDiff < 38 && cDist < 62;
      p.setShader(null);
      if (lowContrast) {
        int studioCol = adaptGlowColor(MainActivity.WOOD, lum(bgRef) < 128);
        if (Math.abs(lum(activeBody) - lum(studioCol)) < 36) {
          studioCol = mix(studioCol, lum(activeBody) < 128 ? 0xFFF5F2EC : 0xFF1A1614, 0.55f);
        }
        p.setXfermode(null);
        p.setColor(studioCol);
        p.setAlpha(255);
      } else {
        p.setColor(0xFF000000);
        p.setAlpha(255);
        p.setXfermode(punchOut);
      }
      RectF ov = boilOval;
      for (int i = 0; i < count; i++) {
        float spawnScale = (i == count - 1) ? Math.max(0.01f, Math.min(1f, fCount - (count - 1))) : 1f;
        float h1 = (float) (Math.sin(i * 12.9898 + 4.1414) * 43758.5453); h1 -= (float) Math.floor(h1);
        float h2 = (float) (Math.sin(i * 78.2330 + 1.2345) * 24634.6345); h2 -= (float) Math.floor(h2);
        float h3 = (float) (Math.sin(i * 39.4250 + 7.8910) * 19532.1953); h3 -= (float) Math.floor(h3);
        float h4 = (float) (Math.sin(i * 93.7190 + 2.7183) * 31415.9265); h4 -= (float) Math.floor(h4);
        float spd = 0.88f + 0.35f * h2;
        float rise = (t * spd + i * 0.6180339f) % 1f;
        float startY = 69.3f - 5.2f * h4; // staggered nucleation from kettle floor up into lower water
        float topY = 43.8f;
        float prog = Math.min(1f, rise / 0.86f); // finish reaching surface at 0.86 before squashing & popping
        float by = top + (startY - (startY - topY) * prog) * u;
        float grow = Math.min(1f, 0.18f + 0.82f * (rise / 0.16f)); // grow from tiny nucleation speck, no hard spawn line
        float x;
        float r = u * rScale * (0.76f + 0.62f * (h3 * h3)) * grow;
        float surfStage = rise; // 0..0.86 rising to surface, 0.86..0.93 surface squash, 0.93..1.0 subtle pop
        if (bubbleStyle == 2) { // Vortex helix
          float vStartY = 69.3f - 4.4f * h4;
          by = top + (vStartY - (vStartY - topY) * prog) * u;
          float ang = prog * (7.5f + 2.5f * f) + i * 1.4f;
          float amp = (7.4f - 2.6f * prog) * u;
          x = left + 54.4f * u + amp * (float) Math.sin(ang);
        } else if (bubbleStyle == 3) { // Geyser
          float gRise = (t * 1.25f + i * 0.381966f) % 1f;
          surfStage = gRise;
          float gProg = Math.min(1f, gRise / 0.86f);
          float gStartY = 69.4f - 3.8f * h4;
          by = top + (gStartY - (gStartY - topY) * gProg) * u;
          float gGrow = Math.min(1f, 0.22f + 0.78f * (gRise / 0.14f));
          float fan = gProg * gProg;
          float side = (h1 - 0.5f) * 2f;
          x = left + (53.8f + side * (1.2f + 8.6f * fan)) * u;
          r = u * rScale * (0.65f + 0.55f * (1f - 0.30f * gProg) * (0.5f + 0.5f * h3)) * gGrow;
        } else if (bubbleStyle == 4) { // Orbit (twin convection loops reaching down near kettle floor)
          float dir = (i % 2 == 0) ? 1f : -1f;
          float ang = t * 4.8f * dir + (i / 2) * 1.25f;
          float cxLoop = left + (53.8f + dir * 4.5f) * u;
          float cyLoop = top + 56.8f * u;
          float rxLoop = (3.8f + 1.1f * h1) * u;
          float ryLoop = (10.2f + 1.4f * h2) * u;
          float sAng = (float) Math.sin(ang);
          x = cxLoop + rxLoop * (float) Math.cos(ang);
          by = cyLoop + ryLoop * sAng;
          r = u * rScale * (0.72f + 0.48f * (0.5f - 0.5f * sAng)) * spawnScale;
          float crest = Math.max(0f, -sAng - 0.72f) / 0.28f; // 0..1 near top of loop
          p.setStyle(Paint.Style.FILL);
          p.setAlpha(255);
          ov.set(x - r * (1f + 0.24f * crest), by - r * (1f - 0.22f * crest),
                 x + r * (1f + 0.24f * crest), by + r * (1f - 0.22f * crest));
          g.drawOval(ov, p);
          continue;
        } else if (bubbleStyle == 5) { // Ripple (rising wave arcs where center leads and edges finish reaching surface)
          int waves = 4;
          int waveIdx = i % waves;
          int slot = i / waves;
          int slotsPerWave = Math.max(1, (count + waves - 1) / waves);
          float frac = slotsPerWave > 1 ? (slot / (float) (slotsPerWave - 1)) : 0.5f;
          float arcLag = (1f - (float) Math.sin(frac * Math.PI)) * 0.11f;
          float wRise = (t * 0.82f + waveIdx / (float) waves - arcLag + 1f) % 1f;
          surfStage = wRise;
          float wProg = Math.min(1f, wRise / 0.86f);
          float wGrow = Math.min(1f, 0.20f + 0.80f * (wRise / 0.14f));
          float span = 16.4f - 3.6f * wProg;
          float jitter = (h4 - 0.5f) * 1.4f;
          float wStartY = 69.2f + jitter;
          x = left + (53.8f + (frac - 0.5f) * span) * u;
          by = top + (wStartY - (wStartY - topY) * wProg) * u;
          r = u * rScale * (0.70f + 0.45f * (float) Math.sin(frac * Math.PI)) * wGrow;
        } else { // 0 Classic & 1 Microfoam
          float yFrac = Math.max(0f, Math.min(1f, (69.5f - (by - top) / u) / 26.5f));
          float minX = 43.2f + 4.4f * yFrac;
          float maxX = 63.6f - 0.6f * yFrac;
          float bx = minX + (maxX - minX) * h1;
          float wFreq = 6f + 5f * h3;
          x = left + bx * u + w * wobble * (float) Math.sin(prog * wFreq + i * 2.1f);
        }

        r *= spawnScale;
        if (surfStage < 0.86f) {
          p.setStyle(Paint.Style.FILL);
          p.setAlpha(255);
          g.drawCircle(x, by, r, p);
        } else if (surfStage < 0.93f) {
          // Subtle horizontal flatten right at the water surface
          float sq = (surfStage - 0.86f) / 0.07f;
          float rx = r * (1f + 0.28f * sq);
          float ry = r * (1f - 0.30f * sq);
          p.setStyle(Paint.Style.FILL);
          p.setAlpha(255);
          ov.set(x - rx, by - ry, x + rx, by + ry);
          g.drawOval(ov, p);
        } else {
          // Subtle pop right at the water surface: thin expanding burst ring + tiny side flecks
          float pop = (surfStage - 0.93f) / 0.07f;
          float rx = r * (1.25f + 0.55f * pop);
          float ry = r * (0.65f + 0.20f * pop);
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(Math.max(0.55f * u, r * 0.22f * (1f - 0.6f * pop)));
          p.setAlpha(Math.max(0, Math.round(230f * (1f - pop))));
          ov.set(x - rx, by - ry, x + rx, by + ry);
          g.drawOval(ov, p);
          p.setStyle(Paint.Style.FILL);
          float dotR = r * 0.24f * (1f - 0.7f * pop);
          if (dotR > 0.25f) {
            g.drawCircle(x - rx * 0.95f, by - ry * 0.8f - pop * 0.8f * u, dotR, p);
            g.drawCircle(x + rx * 0.95f, by - ry * 0.6f - pop * 0.9f * u, dotR, p);
          }
        }
      }
      p.setXfermode(null);
      g.restore();
      p.setAlpha(255);
    }
    if (kLayer != -1) g.restoreToCount(kLayer);

    // Steam Wisps (0 Classic [verbatim v0.4.22], 1 Plume, 2 Billow, 3 Ribbon, 4 Prism subtle shimmer, 5 Braid)
    if (wispStyle == 0) { // Classic (exact v0.4.22 wisps)
      float classicAlpha = mode == 1 ? (25f + 165f * f) : 130f;
      float classicRise = mode == 1 ? (5f + 5f * f) : 7f;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeWidth(1.4f * u);
      p.setShader(null);
      p.setColor(MainActivity.WOOD);
      for (int i = -1; i <= 1; i += 2) {
        float drift = (t * 0.7f + i * 0.25f + 1f) % 1f;
        float x = x0 + w * (0.52f + 0.07f * i), y = y0 - (2f + classicRise * drift) * u;
        Path wisp = new Path(); wisp.moveTo(x, y);
        wisp.cubicTo(x - 3f * u, y - 3f * u, x + 3f * u, y - 5f * u, x, y - 8f * u);
        p.setAlpha((int) (classicAlpha * Math.sin(Math.PI * drift)));
        g.drawPath(wisp, p);
      }
    } else {
      float tempVis = Math.max(0f, Math.min(1f, (f - 0.08f) / 0.92f));
      if (tempVis > 0.02f) {
        float steamAlpha = mode == 1 ? (22f + 178f * tempVis) : (26f + 110f * tempVis);
        float tempRiseMult = 0.45f + 0.75f * tempVis;
        float baseX = x0 + w * 0.52f;
        float baseY = y0 - 2.2f * u;
        int wRgb = MainActivity.WOOD & 0x00FFFFFF;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setShader(null);

        if (false) {
      } else if (wispStyle == 1) { // Plume (three slender staggered vertical vapor strands drifting upward)
        float steamRise = (mode == 1 ? (4.2f + 5.8f * tempVis) : (3.2f + 4.0f * tempVis));
        for (int idx = 0; idx < 3; idx++) {
          float drift = (t * 0.68f + idx * 0.33f) % 1f;
          float side = idx - 1f;
          float x = baseX + side * (2.6f + 0.8f * drift) * u;
          float y = baseY - steamRise * drift * u;
          float wh = (idx == 1 ? 9.8f : 7.8f) * u * tempRiseMult;
          float curl = (idx == 1 ? 2.1f : 1.7f) * u * (idx % 2 == 0 ? 1f : -1f);
          p.setStrokeWidth((idx == 1 ? 1.45f : 1.15f) * u);
          Path pl = new Path(); pl.moveTo(x, y);
          pl.cubicTo(x - curl, y - wh * 0.36f, x + curl, y - wh * 0.68f, x + side * 0.6f * u, y - wh);
          int a = Math.min(255, Math.round(steamAlpha * (idx == 1 ? 0.95f : 0.72f) * (float) Math.sin(Math.PI * drift)));
          p.setShader(new LinearGradient(x, y, x, y - wh,
            new int[]{wRgb, wRgb | (a << 24), wRgb | ((a * 2 / 3) << 24), wRgb},
            new float[]{0f, 0.22f, 0.68f, 1f}, Shader.TileMode.CLAMP));
          p.setAlpha(255);
          g.drawPath(pl, p);
        }
      } else if (wispStyle == 2) { // Billow (varied, organic drifting vapor puffs with unique sizes, speeds & tilt)
        float bh = (9.5f + 7.0f * tempVis) * u;
        float scroll = t * 1.45f;
        for (int idx = 0; idx < 5; idx++) {
          float h1 = (float) (Math.sin(idx * 17.31 + 2.13) * 43758.5453); h1 -= (float) Math.floor(h1);
          float h2 = (float) (Math.sin(idx * 41.89 + 5.67) * 24634.6345); h2 -= (float) Math.floor(h2);
          float h3 = (float) (Math.sin(idx * 73.17 + 9.01) * 19532.1953); h3 -= (float) Math.floor(h3);
          float spd = 0.48f * (0.78f + 0.48f * h1);
          float drift = (t * spd + idx * 0.21f + h2 * 0.15f) % 1f;
          float cy = baseY - bh * (0.10f + (0.78f + 0.22f * h3) * drift);
          float side = (h2 - 0.5f) * 2f;
          float cx = baseX + (side * (1.8f + 3.4f * drift) + (float) Math.sin(scroll * (0.8f + 0.5f * h1) + idx * 2.3f) * (1.0f + 0.9f * h3)) * u;
          float rx = (1.6f + (2.0f + 1.8f * h1) * drift) * u * tempRiseMult;
          float ry = (0.9f + (1.0f + 1.1f * h2) * drift) * u * tempRiseMult;
          float tilt = (h3 - 0.5f) * 0.9f * ry;
          p.setStrokeWidth((1.05f + 0.55f * h2 + 0.40f * drift) * u);
          Path puff = new Path();
          puff.moveTo(cx - rx, cy + ry * 0.30f + tilt);
          puff.cubicTo(cx - rx * (0.45f + 0.25f * h1), cy - ry * (0.85f + 0.35f * h3),
                       cx + rx * (0.40f + 0.30f * h2), cy - ry * (0.80f + 0.35f * h1),
                       cx + rx, cy + ry * 0.22f - tilt);
          int a = Math.min(255, Math.round(steamAlpha * (0.48f + 0.26f * h1) * (float) Math.sin(Math.PI * drift)));
          p.setShader(new LinearGradient(cx - rx, cy, cx + rx, cy,
            new int[]{wRgb, wRgb | (a << 24), wRgb},
            new float[]{0f, 0.35f + 0.30f * h2, 1f}, Shader.TileMode.CLAMP));
          p.setAlpha(255);
          g.drawPath(puff, p);
        }
      } else if (wispStyle == 3) { // Ribbon (drifting silk-steam ribbons floating up and dissolving softly—no anchored ropes)
        float steamRise = (mode == 1 ? (4.0f + 5.8f * tempVis) : (3.2f + 4.0f * tempVis));
        for (int idx = 0; idx < 3; idx++) {
          float drift = (t * 0.64f + idx * 0.33f) % 1f;
          float dir = (idx % 2 == 0) ? 1f : -1f;
          float x = baseX + (idx - 1f) * 2.2f * u + dir * 1.4f * drift * u;
          float y = baseY - steamRise * drift * u;
          float wh = (8.8f + 2.4f * (idx == 1 ? 1f : 0f)) * u * tempRiseMult;
          float sway = (2.6f + 0.8f * tempVis) * u * dir;
          p.setStrokeWidth((idx == 1 ? 1.55f : 1.10f) * u);
          Path rib = new Path();
          rib.moveTo(x, y);
          rib.cubicTo(x + sway, y - wh * 0.32f, x - sway * 0.85f, y - wh * 0.68f, x + sway * 0.35f, y - wh);
          int a = Math.min(255, Math.round(steamAlpha * (idx == 1 ? 0.86f : 0.60f) * (float) Math.sin(Math.PI * drift)));
          p.setShader(new LinearGradient(x, y, x, y - wh,
            new int[]{wRgb, wRgb | (a << 24), wRgb | ((a * 2 / 3) << 24), wRgb},
            new float[]{0f, 0.24f, 0.68f, 1f}, Shader.TileMode.CLAMP));
          p.setAlpha(255);
          g.drawPath(rib, p);
        }
      } else if (wispStyle == 4) { // Prism (AGSL thin-film iridescent RuntimeShader on API 33+, prismatic gradient fallback)
        if (!prismShaderTried && android.os.Build.VERSION.SDK_INT >= 33) {
          prismShaderTried = true;
          try { prismShader = PrismShader.create(); } catch (Throwable ignored) { prismShader = null; }
        }
        float darkFlag = lum(MainActivity.BG) < 128 ? 1f : 0f;
        float timeSec = t * 2.0f;
        for (int idx = 0; idx < 3; idx++) {
          float drift = (t * 0.70f + idx * 0.33f) % 1f;
          float wi = idx - 1f;
          float sway = (float) Math.sin(timeSec * 1.4f + idx * 2.1f) * 0.55f * u;
          float x = baseX + w * 0.072f * wi + sway;
          float y = baseY - (3.2f + 5.2f * tempVis) * drift * u;
          float wh = (8.8f + 4.2f * tempVis) * u * tempRiseMult;
          float curl = (2.4f + 0.8f * tempVis) * u;
          Path wisp = new Path(); wisp.moveTo(x, y);
          wisp.cubicTo(x - curl, y - wh * 0.35f, x + curl, y - wh * 0.65f, x, y - wh);
          float alpha01 = Math.max(0f, Math.min(1f, (steamAlpha / 255f) * (float) Math.sin(Math.PI * drift)));
          if (prismShader != null) {
            p.setAlpha(255);
            // Soft chromatic dispersion halo behind the crisp shimmering prism strand
            PrismShader.update(prismShader, timeSec, y, wh, u, alpha01 * 0.32f, idx, darkFlag);
            p.setShader((Shader) prismShader);
            p.setStrokeWidth(2.55f * u);
            g.drawPath(wisp, p);
            // Crisp rising iridescent core with traveling crystalline shimmer glints
            PrismShader.update(prismShader, timeSec, y, wh, u, alpha01, idx, darkFlag);
            p.setStrokeWidth(1.30f * u);
            g.drawPath(wisp, p);
          } else {
            int a = Math.min(255, Math.round(alpha01 * 255f));
            float hueShift = (timeSec * 48f + idx * 115f) % 360f;
            float sat = darkFlag > 0.5f ? 0.62f : 0.72f;
            float val = darkFlag > 0.5f ? 0.98f : 0.76f;
            int c0 = Color.HSVToColor(new float[]{(hueShift) % 360f, sat, val}) & 0x00FFFFFF;
            int c1 = Color.HSVToColor(new float[]{(hueShift + 95f) % 360f, sat, val}) & 0x00FFFFFF;
            int c2 = Color.HSVToColor(new float[]{(hueShift + 190f) % 360f, sat, val}) & 0x00FFFFFF;
            int c3 = Color.HSVToColor(new float[]{(hueShift + 285f) % 360f, sat, val}) & 0x00FFFFFF;
            float glPos = 0.22f + 0.54f * ((timeSec * 0.75f + idx * 0.33f) % 1f);
            int glCol = darkFlag > 0.5f ? 0x00FFFDF8 : 0x00F6F0FF;
            p.setStrokeWidth(1.35f * u);
            p.setShader(new LinearGradient(x, y, x, y - wh,
              new int[]{c0, c1 | (a << 24), glCol | (a << 24), c2 | (a << 24), c3},
              new float[]{0f, Math.max(0.16f, glPos - 0.14f), glPos, Math.min(0.84f, glPos + 0.14f), 1f},
              Shader.TileMode.CLAMP));
            p.setAlpha(255);
            g.drawPath(wisp, p);
          }
        }
      } else { // 5 Braid (three slender woven helical strands dissolving softly at base and tip)
        float bh = (10.0f + 6.5f * tempVis) * u;
        float braidAmp = (2.6f + 1.4f * tempVis) * u;
        p.setStrokeWidth(1.25f * u);
        for (int idx = 0; idx < 3; idx++) {
          float phaseOff = idx * (float) (2.0 * Math.PI / 3.0);
          float scroll = t * 2.6f;
          Path braid = new Path();
          int segs = 16;
          for (int k = 0; k <= segs; k++) {
            float frac = k / (float) segs;
            float env = (float) Math.sin(frac * Math.PI);
            float px = baseX + braidAmp * (0.25f + 0.75f * env) * (float) Math.sin(frac * 6.8f - scroll + phaseOff);
            float py = baseY - bh * frac;
            if (k == 0) braid.moveTo(px, py); else braid.lineTo(px, py);
          }
          float waveA = 0.72f + 0.28f * (float) Math.sin(scroll + phaseOff);
          int a = Math.min(255, Math.round(steamAlpha * waveA));
          p.setShader(new LinearGradient(baseX, baseY, baseX, baseY - bh,
            new int[]{wRgb, wRgb | (a << 24), wRgb | ((a * 3 / 4) << 24), wRgb},
            new float[]{0f, 0.22f, 0.72f, 1f}, Shader.TileMode.CLAMP));
          p.setAlpha(255);
          g.drawPath(braid, p);
        }
      }
        p.setShader(null);
      }
    }
    p.setShader(null);
    p.setAlpha(255);
  }
  float downX, downY;
  @Override public boolean onTouchEvent(MotionEvent e) {
    float s = getWidth(), m = s / 2f, dx = e.getX() - m, dy = e.getY() - m;
    int act = e.getActionMasked();
    if (smallAccent) {
      // Disconnected: freeze arc dragging & temp sheet; allow pull-down-to-connect and whole-dial tap-to-connect
      if (act == MotionEvent.ACTION_DOWN) {
        dragging = false;
        downX = e.getX(); downY = e.getY();
      } else if (act == MotionEvent.ACTION_UP) {
        float moved = (float) Math.hypot(e.getX() - downX, e.getY() - downY);
        float tapSlop = 14f * getResources().getDisplayMetrics().density;
        if (moved <= tapSlop && Math.hypot(dx, dy) <= m * 1.05 && listener != null) {
          listener.tapSmall();
        }
      }
      return true;
    }
    if (act == MotionEvent.ACTION_DOWN) {
      dragging = Math.hypot(dx, dy) > m * 0.72;
      if (dragging) getParent().requestDisallowInterceptTouchEvent(true);
    }
    if (dragging) {
      double a = (Math.toDegrees(Math.atan2(dy, dx)) - 135 + 720) % 360;
      if (a > 270) a = a > 315 ? 0 : 270;
      if (act != MotionEvent.ACTION_UP && act != MotionEvent.ACTION_CANCEL) {
        last = 40 + a / 270 * 60;
        int deg = (int) Math.round(last);
        if (deg != lastHapticDeg) {
          lastHapticDeg = deg;
          haptic(getContext(), this, hapticMode);
        }
        listener.drag(last);
      } else {
        dragging = false;
        listener.release(last);
      }
    } else if (act == MotionEvent.ACTION_UP && Math.hypot(dx, dy) <= m * 0.72) {
      listener.tap();
    }
    return true;
  }
}
