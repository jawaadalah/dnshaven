package id.dnshaven.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** Live per-second chart, premium edition: gradient bars (queries,
 *  sky blue) and blocked bars (red) over soft gridlines, last 60 s. */
public class ChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] queries = new int[0];
    private int[] blocked = new int[0];

    public ChartView(Context ctx) { super(ctx); }

    public void setData(int[] q, int[] b) {
        queries = q;
        blocked = b;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(Ui.FIELD);
        c.drawRoundRect(0, 0, w, h, 16, 16, paint);

        int n = Math.max(queries.length, 1);
        int max = 4;
        for (int v : queries) max = Math.max(max, v);
        for (int v : blocked) max = Math.max(max, v);
        float plotTop = 14, plotBottom = h - 18;
        float plotH = plotBottom - plotTop;

        // gridlines + scale labels
        paint.setStrokeWidth(1);
        paint.setTextSize(20f);
        for (int i = 1; i <= 3; i++) {
            float y = plotTop + plotH * i / 3f;
            paint.setColor(Ui.LINE);
            c.drawLine(12, y, w - 12, y, paint);
        }
        paint.setColor(Ui.MUTED);
        c.drawText(String.valueOf(max), 12, plotTop + 16, paint);
        c.drawText("-60s", 12, h - 4, paint);
        String now = "sekarang";
        c.drawText(now, w - 12 - paint.measureText(now), h - 4, paint);

        float slot = (w - 24) / (float) n;
        float bw = Math.max(2f, slot * 0.34f);
        LinearGradient gradQ = new LinearGradient(0, plotTop, 0, plotBottom,
                Ui.SKY, Ui.BLUE, Shader.TileMode.CLAMP);
        LinearGradient gradB = new LinearGradient(0, plotTop, 0, plotBottom,
                android.graphics.Color.rgb(248, 113, 113), Ui.RED, Shader.TileMode.CLAMP);
        for (int i = 0; i < queries.length; i++) {
            float x = 12 + i * slot + slot * 0.10f;
            float qh = plotH * (queries[i] / (float) max);
            if (qh > 0) {
                paint.setShader(gradQ);
                c.drawRoundRect(x, plotBottom - qh, x + bw, plotBottom, 3, 3, paint);
            }
            float bh = plotH * (blocked[i] / (float) max);
            if (bh > 0) {
                paint.setShader(gradB);
                c.drawRoundRect(x + bw + 2, plotBottom - bh, x + bw * 2 + 2, plotBottom, 3, 3, paint);
            }
        }
        paint.setShader(null);
    }
}
