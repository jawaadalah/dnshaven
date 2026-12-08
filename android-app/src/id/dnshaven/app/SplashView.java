package id.dnshaven.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Loading splash: a rotating 3D point-sphere "brain" (fibonacci
 *  sphere projected with real 3D rotation) with root branches growing
 *  beneath it — the DNSHaven "akar otak" (brain-root) loader.
 *  Pure Canvas, zero dependencies. */
public class SplashView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<double[]> points = new ArrayList<>();
    private final List<int[]> links = new ArrayList<>();
    private final Handler handler = new Handler();
    private float angle = 0f;
    private long start = System.currentTimeMillis();
    private boolean running = true;
    private String label = "";

    public SplashView(Context ctx) {
        super(ctx);
        setBackgroundColor(Ui.NAVY);
        // fibonacci sphere
        int n = 170;
        double golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < n; i++) {
            double y = 1 - (i / (double) (n - 1)) * 2;
            double r = Math.sqrt(Math.max(0, 1 - y * y));
            double theta = golden * i;
            points.add(new double[]{Math.cos(theta) * r, y, Math.sin(theta) * r});
        }
        Random rnd = new Random(42);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < 2; j++) {
                int k = rnd.nextInt(n);
                if (k != i) links.add(new int[]{i, k});
            }
        }
        handler.post(frame);
    }

    public void setLabel(String s) { label = s; }

    private final Runnable frame = new Runnable() {
        @Override public void run() {
            if (!running) return;
            angle += 0.02f;
            invalidate();
            handler.postDelayed(this, 33);
        }
    };

    public void stop() {
        running = false;
        handler.removeCallbacks(frame);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h * 0.40f;
        float radius = Math.min(w, h) * 0.30f;
        float elapsed = (System.currentTimeMillis() - start) / 1000f;
        float pulse = 1f + 0.03f * (float) Math.sin(elapsed * 2.2);

        // project the rotating sphere
        float[][] proj = new float[points.size()][3];
        double cosA = Math.cos(angle), sinA = Math.sin(angle);
        double cosB = Math.cos(angle * 0.6), sinB = Math.sin(angle * 0.6);
        for (int i = 0; i < points.size(); i++) {
            double[] p = points.get(i);
            double x = p[0] * cosA - p[2] * sinA;
            double z = p[0] * sinA + p[2] * cosA;
            double y = p[1] * cosB - z * sinB;
            double z2 = p[1] * sinB + z * cosB;
            proj[i][0] = (float) (cx + x * radius * pulse);
            proj[i][1] = (float) (cy + y * radius * pulse);
            proj[i][2] = (float) z2;
        }
        // links (faint web inside the brain)
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        for (int[] l : links) {
            float[] a = proj[l[0]], b = proj[l[1]];
            double d = Math.hypot(a[0] - b[0], a[1] - b[1]);
            if (d > radius * 0.85) continue;
            int alpha = (int) (38 + 30 * ((a[2] + 1) / 2));
            paint.setColor(Color.argb(alpha, 96, 180, 255));
            c.drawLine(a[0], a[1], b[0], b[1], paint);
        }
        // points
        paint.setStyle(Paint.Style.FILL);
        for (float[] a : proj) {
            float t = (a[2] + 1) / 2f;
            paint.setColor(Color.argb(120 + (int) (135 * t), 140, 205, 255));
            c.drawCircle(a[0], a[1], 1.6f + 2.2f * t, paint);
        }
        // roots: branches growing downward from the sphere's base
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        float baseY = cy + radius * 0.92f;
        float grow = Math.min(1f, elapsed / 1.6f);
        Random rnd = new Random(7);
        for (int i = 0; i < 9; i++) {
            float spread = (i - 4) * radius * 0.13f;
            float len = radius * (0.35f + 0.3f * rnd.nextFloat()) * grow;
            float x2 = cx + spread * 1.7f;
            float y2 = baseY + len;
            paint.setColor(Color.argb(200, 96, 180, 255));
            paint.setStrokeWidth(3.2f - Math.abs(i - 4) * 0.3f);
            c.drawLine(cx + spread * 0.25f, baseY, (cx + x2) / 2 + spread * 0.2f, baseY + len * 0.55f, paint);
            c.drawLine((cx + x2) / 2 + spread * 0.2f, baseY + len * 0.55f, x2, y2, paint);
            if (grow > 0.6f) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb(230, 120, 220, 160));
                c.drawCircle(x2, y2, 3.4f, paint);
                paint.setStyle(Paint.Style.STROKE);
            }
        }
        // title + label + progress shimmer
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(radius * 0.24f);
        paint.setFakeBoldText(true);
        c.drawText("DNSHaven", cx, h * 0.78f, paint);
        paint.setFakeBoldText(false);
        paint.setColor(Color.argb(190, 190, 214, 240));
        paint.setTextSize(radius * 0.105f);
        c.drawText(label, cx, h * 0.78f + radius * 0.22f, paint);
        float bw = w * 0.52f;
        float bx = (w - bw) / 2f, by = h * 0.86f;
        paint.setColor(Color.argb(60, 255, 255, 255));
        c.drawRoundRect(bx, by, bx + bw, by + 7, 4, 4, paint);
        float prog = Math.min(1f, elapsed / 1.8f);
        paint.setColor(Color.argb(235, 96, 180, 255));
        c.drawRoundRect(bx, by, bx + bw * prog, by + 7, 4, 4, paint);
    }
}
