package com.cityray.monetnica;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Простой столбчатый график без библиотек: подписи снизу, значения сверху. */
class BarChart extends View {

    private String[] labels = new String[0];
    private double[] values = new double[0];
    private int barColor = Color.parseColor("#FF0E7C4A");
    private int textColor = Color.parseColor("#FF6B6B6B");
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

    BarChart(Context c) {
        super(c);
    }

    void setData(String[] labels, double[] values, int barColor, int textColor) {
        this.labels = labels;
        this.values = values;
        this.barColor = barColor;
        this.textColor = textColor;
        invalidate();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (values.length == 0) return;

        float w = getWidth();
        float h = getHeight();
        float labelH = dp(18);
        float valueH = dp(16);
        float top = valueH + dp(4);
        float bottom = h - labelH;

        double max = 0;
        double min = 0;
        for (double v : values) {
            if (v > max) max = v;
            if (v < min) min = v;
        }
        if (max == 0 && min == 0) max = 1;
        double span = max - min;
        if (span == 0) span = 1;

        float slot = w / values.length;
        float barW = Math.max(dp(6), slot * 0.6f);

        line.setColor(textColor);
        line.setAlpha(60);
        line.setStrokeWidth(dp(1));
        float zeroY = bottom - (float) ((0 - min) / span) * (bottom - top);
        canvas.drawLine(0, zeroY, w, zeroY, line);

        text.setColor(textColor);
        text.setTextSize(dp(11));
        text.setTextAlign(Paint.Align.CENTER);

        bar.setColor(barColor);

        for (int i = 0; i < values.length; i++) {
            float cx = slot * i + slot / 2f;
            float valueY = bottom - (float) ((values[i] - min) / span) * (bottom - top);
            float l = cx - barW / 2f;
            float r = cx + barW / 2f;
            float t = Math.min(valueY, zeroY);
            float b = Math.max(valueY, zeroY);
            if (b - t < dp(2)) b = t + dp(2);
            canvas.drawRoundRect(new RectF(l, t, r, b), dp(3), dp(3), bar);

            String v = Fmt.num(values[i]);
            canvas.drawText(v, cx, Math.min(t, zeroY) - dp(4), text);

            if (i < labels.length) {
                text.setColor(textColor);
                canvas.drawText(labels[i], cx, h - dp(4), text);
            }
        }
    }
}
