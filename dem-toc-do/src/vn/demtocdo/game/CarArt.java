package vn.demtocdo.game;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Vẽ sẵn hình xe chất lượng cao (nhìn từ phía sau) vào Bitmap để vẽ nhanh khi đua. */
final class CarArt {
    final Bitmap bmp;
    final float cw0, ch0, ax, ay; // bề rộng gốc, chiều cao gốc, điểm neo (giữa đáy bánh xe)

    private CarArt(Bitmap b, float cw0, float ch0, float ax, float ay) {
        this.bmp = b; this.cw0 = cw0; this.ch0 = ch0; this.ax = ax; this.ay = ay;
    }

    static int mix(int a, int b, float t) {
        return Color.argb(255, (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    static int alpha(int c, float a) { return (c & 0x00ffffff) | ((int) (a * 255) << 24); }

    static CarArt make(int col, int type, int model, float cw, String plate) {
        float ch = cw * (type == 2 ? 1.05f : type == 1 ? 0.68f : 0.55f);
        int bw = (int) Math.ceil(cw * 1.12f);
        float above = ch * 1.1f, below = cw * 0.01f + 2;
        int bh = (int) Math.ceil(above + below);
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float cx = bw / 2f, by = above;
        if (type == 2) drawTruck(c, cx, by, cw, ch, col, plate);
        else draw(c, cx, by, cw, ch, model == 4 ? Color.rgb(236, 238, 244) : col, type, model, plate);
        return new CarArt(b, cw, ch, cx, by);
    }

    private static void rr(Canvas c, Paint p, float x, float y, float w, float h, float r) {
        c.drawRoundRect(new RectF(x, y, x + w, y + h), r, r, p);
    }

    private static void draw(Canvas c, float cx, float by, float cw, float ch, int col, int type, int model, String plate) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int light = mix(col, Color.WHITE, 0.45f), dark = mix(col, Color.BLACK, 0.45f), dd = mix(col, Color.BLACK, 0.7f);
        Path path = new Path();
        // lốp có gai
        for (int s = -1; s <= 1; s += 2) {
            float x0 = cx + s * cw * 0.39f;
            p.setColor(Color.rgb(17, 17, 17));
            rr(c, p, x0 - cw * 0.1f, by - ch * 0.36f, cw * 0.2f, ch * 0.36f, cw * 0.04f);
            p.setColor(Color.rgb(42, 42, 46));
            for (int t = 0; t < 4; t++) c.drawRect(x0 - cw * 0.09f, by - ch * 0.33f + t * ch * 0.08f, x0 + cw * 0.09f, by - ch * 0.33f + t * ch * 0.08f + ch * 0.025f, p);
        }
        float hip = cw * 0.52f, top = by - ch * 0.66f;
        // thân xe
        path.moveTo(cx - cw * 0.47f, by - ch * 0.14f);
        path.lineTo(cx - hip, by - ch * 0.40f);
        path.quadTo(cx - hip * 1.01f, top, cx - cw * 0.40f, top - ch * 0.03f);
        path.lineTo(cx + cw * 0.40f, top - ch * 0.03f);
        path.quadTo(cx + hip * 1.01f, top, cx + hip, by - ch * 0.40f);
        path.lineTo(cx + cw * 0.47f, by - ch * 0.14f);
        path.close();
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(0, top, 0, by - ch * 0.14f, new int[]{light, col, dark}, new float[]{0, 0.35f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(cx - hip, 0, cx + hip, 0,
                new int[]{0x73000000, 0, 0, 0x73000000}, new float[]{0, 0.2f, 0.8f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        // dải phản chiếu đường chân trời
        p.setShader(null);
        p.setColor(0x22ffffff);
        c.save();
        c.clipPath(path);
        c.drawRect(cx - hip, by - ch * 0.47f, cx + hip, by - ch * 0.44f, p);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, cw * 0.008f));
        p.setColor(0x99000000);
        c.drawPath(path, p);
        // gân vai
        p.setColor(0x59ffffff);
        path.reset();
        path.moveTo(cx - cw * 0.44f, top + ch * 0.1f);
        path.quadTo(cx, top + ch * 0.05f, cx + cw * 0.44f, top + ch * 0.1f);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        if (model == 4) {
            p.setColor(Color.rgb(20, 60, 170));
            c.save();
            Path bodyClip = new Path();
            bodyClip.addRect(cx - hip, top + ch * 0.17f, cx + hip, top + ch * 0.27f, Path.Direction.CW);
            c.drawPath(bodyClip, p);
            c.restore();
            Paint t0 = new Paint(Paint.ANTI_ALIAS_FLAG);
            t0.setColor(Color.WHITE);
            t0.setTypeface(Typeface.DEFAULT_BOLD);
            t0.setTextAlign(Paint.Align.CENTER);
            t0.setTextSize(ch * 0.085f);
            c.drawText("CẢNH SÁT", cx, top + ch * 0.25f, t0);
        }
        // cabin
        float roofTop = by - ch * 0.99f, cabW = type == 1 ? 0.4f : 0.36f, roofW = type == 1 ? 0.35f : 0.24f;
        path.reset();
        path.moveTo(cx - cw * cabW, top);
        path.quadTo(cx - cw * (roofW + 0.04f), roofTop + ch * 0.02f, cx - cw * roofW, roofTop);
        path.lineTo(cx + cw * roofW, roofTop);
        path.quadTo(cx + cw * (roofW + 0.04f), roofTop + ch * 0.02f, cx + cw * cabW, top);
        path.close();
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(0, roofTop, 0, top, mix(col, Color.WHITE, 0.2f), dark, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        // kính sau
        float gi = cw * 0.035f;
        path.reset();
        path.moveTo(cx - cw * cabW + gi, top - ch * 0.03f);
        path.quadTo(cx - cw * (roofW + 0.03f) + gi * 0.6f, roofTop + ch * 0.07f, cx - cw * roofW + gi * 0.6f, roofTop + ch * 0.06f);
        path.lineTo(cx + cw * roofW - gi * 0.6f, roofTop + ch * 0.06f);
        path.quadTo(cx + cw * (roofW + 0.03f) - gi * 0.6f, roofTop + ch * 0.07f, cx + cw * cabW - gi, top - ch * 0.03f);
        path.close();
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(0, roofTop, 0, top, new int[]{Color.rgb(90, 112, 144), Color.rgb(28, 39, 56), Color.rgb(11, 15, 22)},
                new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
        c.save();
        c.clipPath(path);
        Path r = new Path();
        p.setColor(0x38ffffff);
        r.moveTo(cx - cw * 0.18f, roofTop); r.lineTo(cx - cw * 0.06f, roofTop); r.lineTo(cx - cw * 0.2f, top); r.lineTo(cx - cw * 0.32f, top); r.close();
        c.drawPath(r, p);
        r.reset();
        p.setColor(0x1affffff);
        r.moveTo(cx - cw * 0.02f, roofTop); r.lineTo(cx + cw * 0.02f, roofTop); r.lineTo(cx - cw * 0.1f, top); r.lineTo(cx - cw * 0.14f, top); r.close();
        c.drawPath(r, p);
        c.restore();
        // đèn phanh thứ ba
        p.setColor(Color.rgb(128, 16, 24));
        c.drawRect(cx - cw * 0.07f, roofTop + ch * 0.015f, cx + cw * 0.07f, roofTop + ch * 0.045f, p);
        // đèn hậu
        float ly = by - ch * 0.5f;
        tailPath(path, cx, ly, cw, ch, -1);
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(0, ly - ch * 0.08f, 0, ly + ch * 0.06f, new int[]{Color.rgb(255, 74, 85), Color.rgb(192, 16, 28), Color.rgb(90, 0, 8)},
                new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        tailPath(path, cx, ly, cw, ch, 1);
        c.drawPath(path, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(cw * 0.008f);
        p.setColor(0xe6ffdcdc);
        for (int s = -1; s <= 1; s += 2) {
            float x1 = cx + s * cw * 0.47f, x2 = cx + s * cw * 0.22f;
            c.drawLine(x1 - s * cw * 0.02f, ly - ch * 0.02f, x2 + s * cw * 0.01f, ly - ch * 0.01f, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(154, 12, 22));
        c.drawRect(cx - cw * 0.22f, ly - ch * 0.025f, cx + cw * 0.22f, ly + ch * 0.005f, p);
        // viền cốp + logo
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(cw * 0.006f);
        p.setColor(0x59000000);
        c.drawLine(cx - cw * 0.3f, top + ch * 0.02f, cx - cw * 0.3f, ly - ch * 0.08f, p);
        c.drawLine(cx + cw * 0.3f, top + ch * 0.02f, cx + cw * 0.3f, ly - ch * 0.08f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(221, 221, 221));
        c.drawOval(new RectF(cx - cw * 0.03f, ly - ch * 0.12f - cw * 0.018f, cx + cw * 0.03f, ly - ch * 0.12f + cw * 0.018f), p);
        // cản sau
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(0, by - ch * 0.3f, 0, by - ch * 0.08f, Color.rgb(43, 43, 49), Color.rgb(14, 14, 17), Shader.TileMode.CLAMP));
        rr(c, p, cx - cw * 0.48f, by - ch * 0.3f, cw * 0.96f, ch * 0.2f, cw * 0.04f);
        p.setShader(null);
        // biển số
        p.setColor(Color.rgb(242, 242, 242));
        c.drawRect(cx - cw * 0.11f, by - ch * 0.38f, cx + cw * 0.11f, by - ch * 0.28f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1);
        p.setColor(Color.rgb(150, 150, 150));
        c.drawRect(cx - cw * 0.11f, by - ch * 0.38f, cx + cw * 0.11f, by - ch * 0.28f, p);
        p.setStyle(Paint.Style.FILL);
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(Color.rgb(17, 17, 17));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(ch * 0.07f);
        float tw = t.measureText(plate);
        if (tw > cw * 0.2f) t.setTextSize(ch * 0.07f * cw * 0.2f / tw);
        c.drawText(plate, cx, by - ch * 0.305f, t);
        // khuếch tán + ống xả crôm
        p.setColor(Color.rgb(58, 58, 66));
        for (int f = -2; f <= 2; f++) c.drawRect(cx + f * cw * 0.05f - cw * 0.006f, by - ch * 0.2f, cx + f * cw * 0.05f + cw * 0.006f, by - ch * 0.1f, p);
        for (int s = -1; s <= 1; s += 2) {
            float ex = cx + s * cw * 0.32f, ey = by - ch * 0.17f;
            p.setColor(Color.BLACK);
        p.setShader(new RadialGradient(ex, ey, cw * 0.045f, new int[]{Color.BLACK, Color.rgb(17, 17, 17), Color.rgb(221, 221, 221), Color.rgb(102, 102, 102)},
                    new float[]{0, 0.55f, 0.6f, 1}, Shader.TileMode.CLAMP));
            c.drawOval(new RectF(ex - cw * 0.05f, ey - cw * 0.035f, ex + cw * 0.05f, ey + cw * 0.035f), p);
        }
        p.setShader(null);
        // cánh gió
        if (model == 4) {
            float lt = roofTop - ch * 0.075f;
            p.setColor(Color.rgb(40, 40, 46));
            c.drawRect(cx - cw * 0.04f, lt + ch * 0.04f, cx + cw * 0.04f, roofTop, p);
            p.setColor(Color.rgb(120, 10, 16));
            rr(c, p, cx - cw * 0.2f, lt, cw * 0.19f, ch * 0.055f, cw * 0.015f);
            p.setColor(Color.rgb(10, 30, 130));
            rr(c, p, cx + cw * 0.01f, lt, cw * 0.19f, ch * 0.055f, cw * 0.015f);
        } else if (model >= 2) {
            float sy = top - ch * 0.16f;
            p.setColor(dd);
            c.drawRect(cx - cw * 0.31f, sy, cx - cw * 0.28f, sy + ch * 0.16f, p);
            c.drawRect(cx + cw * 0.28f, sy, cx + cw * 0.31f, sy + ch * 0.16f, p);
            p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(0, sy - ch * 0.07f, 0, sy, light, dd, Shader.TileMode.CLAMP));
            rr(c, p, cx - cw * 0.47f, sy - ch * 0.07f, cw * 0.94f, ch * 0.07f, cw * 0.02f);
            p.setShader(null);
            p.setColor(dd);
            c.drawRect(cx - cw * 0.48f, sy - ch * 0.1f, cx - cw * 0.45f, sy + ch * 0.01f, p);
            c.drawRect(cx + cw * 0.45f, sy - ch * 0.1f, cx + cw * 0.48f, sy + ch * 0.01f, p);
        } else {
            p.setColor(dd);
            rr(c, p, cx - cw * 0.38f, top - ch * 0.04f, cw * 0.76f, ch * 0.035f, cw * 0.01f);
        }
        if (model == 1 || model == 3) {
            p.setColor(model == 3 ? 0xe6aa46ff : 0xd9ffffff);
            float sTop = top - ch * 0.02f, sEnd = ly - ch * 0.08f;
            c.drawRect(cx - cw * 0.075f, sTop, cx - cw * 0.035f, top + ch * 0.08f, p);
            c.drawRect(cx + cw * 0.035f, sTop, cx + cw * 0.075f, top + ch * 0.08f, p);
            c.drawRect(cx - cw * 0.075f, top + ch * 0.1f, cx - cw * 0.035f, sEnd, p);
            c.drawRect(cx + cw * 0.035f, top + ch * 0.1f, cx + cw * 0.075f, sEnd, p);
        }
        // gương
        p.setColor(dark);
        for (int s = -1; s <= 1; s += 2) rr(c, p, cx + s * cw * 0.43f - cw * 0.045f, top - ch * 0.13f, cw * 0.09f, ch * 0.08f, cw * 0.02f);
    }

    private static void drawTruck(Canvas c, float cx, float by, float cw, float ch, int col, String plate) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // bánh đôi
        p.setColor(Color.rgb(17, 17, 17));
        for (int s = -1; s <= 1; s += 2) {
            rr(c, p, cx + s * cw * 0.36f - cw * 0.12f, by - cw * 0.2f, cw * 0.24f, cw * 0.2f, cw * 0.03f);
        }
        p.setColor(Color.rgb(45, 45, 50));
        for (int s = -1; s <= 1; s += 2) c.drawRect(cx + s * cw * 0.36f - cw * 0.005f, by - cw * 0.19f, cx + s * cw * 0.36f + cw * 0.005f, by - cw * 0.01f, p);
        // khung gầm
        p.setColor(Color.rgb(30, 30, 34));
        c.drawRect(cx - cw * 0.3f, by - cw * 0.24f, cx + cw * 0.3f, by - cw * 0.1f, p);
        // chắn bùn
        p.setColor(Color.rgb(12, 12, 14));
        for (int s = -1; s <= 1; s += 2) c.drawRect(cx + s * cw * 0.36f - cw * 0.1f, by - cw * 0.14f, cx + s * cw * 0.36f + cw * 0.1f, by - cw * 0.02f, p);
        // thùng hàng
        float bt = by - ch, bb = by - cw * 0.24f, bl = cx - cw * 0.5f, br = cx + cw * 0.5f;
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(0, bt, 0, bb, new int[]{Color.rgb(250, 250, 252), Color.rgb(222, 224, 230), Color.rgb(170, 172, 180)},
                new float[]{0, 0.4f, 1}, Shader.TileMode.CLAMP));
        rr(c, p, bl, bt, cw, bb - bt, cw * 0.02f);
        p.setShader(new LinearGradient(bl, 0, br, 0, new int[]{0x55000000, 0, 0, 0x55000000}, new float[]{0, 0.12f, 0.88f, 1}, Shader.TileMode.CLAMP));
        rr(c, p, bl, bt, cw, bb - bt, cw * 0.02f);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, cw * 0.012f));
        p.setColor(Color.rgb(120, 122, 130));
        c.drawRect(bl + cw * 0.02f, bt + cw * 0.02f, br - cw * 0.02f, bb - cw * 0.02f, p);
        c.drawLine(cx, bt + cw * 0.02f, cx, bb - cw * 0.02f, p);
        p.setStyle(Paint.Style.FILL);
        // dải màu công ty + chữ
        float sy = bt + (bb - bt) * 0.36f, sh = (bb - bt) * 0.16f;
        p.setColor(col);
        c.drawRect(bl + cw * 0.025f, sy, br - cw * 0.025f, sy + sh, p);
        p.setColor(mix(col, Color.BLACK, 0.35f));
        c.drawRect(bl + cw * 0.025f, sy + sh, br - cw * 0.025f, sy + sh * 1.15f, p);
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(sh * 0.62f);
        c.drawText("ĐTĐ LOGISTICS", cx, sy + sh * 0.74f, t);
        // tay nắm cửa crôm
        p.setColor(Color.rgb(200, 200, 210));
        for (int k = -2; k <= 2; k++) {
            if (k == 0) continue;
            float hx = cx + k * cw * 0.11f;
            c.drawRect(hx - cw * 0.008f, bt + (bb - bt) * 0.58f, hx + cw * 0.008f, bb - cw * 0.04f, p);
        }
        // bản lề
        p.setColor(Color.rgb(90, 92, 100));
        for (int s = -1; s <= 1; s += 2)
            for (int k = 0; k < 3; k++) c.drawRect(cx + s * cw * 0.47f - cw * 0.015f, bt + (bb - bt) * (0.15f + k * 0.33f), cx + s * cw * 0.47f + cw * 0.015f, bt + (bb - bt) * (0.15f + k * 0.33f) + cw * 0.04f, p);
        // đèn hông trên
        p.setColor(Color.rgb(255, 170, 30));
        for (int k = -2; k <= 2; k++) c.drawCircle(cx + k * cw * 0.1f, bt + cw * 0.012f, cw * 0.012f, p);
        // cản sau sọc vàng đen
        float yb = by - cw * 0.28f;
        p.setColor(Color.rgb(25, 25, 28));
        c.drawRect(cx - cw * 0.48f, yb, cx + cw * 0.48f, yb + cw * 0.06f, p);
        p.setColor(Color.rgb(255, 200, 0));
        for (float x = cx - cw * 0.46f; x < cx + cw * 0.44f; x += cw * 0.08f) {
            Path d = new Path();
            d.moveTo(x, yb + cw * 0.06f); d.lineTo(x + cw * 0.03f, yb); d.lineTo(x + cw * 0.06f, yb); d.lineTo(x + cw * 0.03f, yb + cw * 0.06f); d.close();
            c.drawPath(d, p);
        }
        // đèn hậu
        for (int s = -1; s <= 1; s += 2) {
            float lx = cx + s * cw * 0.42f;
            p.setColor(Color.rgb(25, 25, 28));
            c.drawRect(lx - cw * 0.06f, yb - cw * 0.13f, lx + cw * 0.06f, yb - cw * 0.005f, p);
            p.setColor(Color.rgb(200, 20, 30));
            c.drawRect(lx - cw * 0.05f, yb - cw * 0.12f, lx + cw * 0.05f, yb - cw * 0.07f, p);
            p.setColor(Color.rgb(255, 150, 0));
            c.drawRect(lx - cw * 0.05f, yb - cw * 0.065f, lx + cw * 0.05f, yb - cw * 0.015f, p);
        }
        // biển số
        p.setColor(Color.rgb(242, 242, 242));
        c.drawRect(cx - cw * 0.1f, yb - cw * 0.1f, cx + cw * 0.1f, yb - cw * 0.02f, p);
        t.setColor(Color.rgb(17, 17, 17));
        t.setTextSize(cw * 0.045f);
        c.drawText(plate, cx, yb - cw * 0.04f, t);
    }

    static void tailPath(Path path, float cx, float ly, float cw, float ch, int s) {
        float x1 = cx + s * cw * 0.47f, x2 = cx + s * cw * 0.22f;
        path.reset();
        path.moveTo(x1, ly - ch * 0.08f);
        path.lineTo(x2, ly - ch * 0.05f);
        path.lineTo(x2, ly + ch * 0.03f);
        path.lineTo(x1, ly + ch * 0.06f);
        path.close();
    }
}
