package id.dnshaven.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Donut ring: share of blocked queries, with the percentage and a
 *  small label drawn in the centre. Premium stats-card centrepiece. */
public class RingView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float pct = 0f;
    private String centerText = "0%";
    private String subText = "";

    public RingView(Context ctx) { super(ctx); }

    public void setData(long blocked, long total) {
        pct = total > 0 ? (blocked * 100f / total) : 0f;
        centerText = total > 0 ? String.format(java.util.Locale.US, "%.0f%%", pct) : "—";
        invalidate();
    }

    public void setSubText(String s) { subText = s; }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float size = Math.min(getWidth(), getHeight());
        float stroke = size * 0.11f;
        float pad = stroke / 2 + 4;
        RectF oval = new RectF(pad, pad, size - pad, size - pad);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(Ui.LINE);
        c.drawArc(oval, 0, 360, false, paint);
        if (pct > 0) {
            paint.setColor(Ui.RED);
            c.drawArc(oval, -90, 360f * Math.min(pct, 100f) / 100f, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeWidth(1);
        paint.setColor(Ui.INK);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(size * 0.26f);
        c.drawText(centerText, size / 2, size / 2 + size * 0.02f, paint);
        paint.setFakeBoldText(false);
        paint.setColor(Ui.MUTED);
        paint.setTextSize(size * 0.105f);
        c.drawText(subText, size / 2, size / 2 + size * 0.20f, paint);
    }
}
