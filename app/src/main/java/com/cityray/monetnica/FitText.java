package com.cityray.monetnica;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.widget.TextView;

/**
 * Текст, который сам подбирает размер: занимает всю ширину, но не переносится.
 * Нужен для номера телефона на экране оплаты — он должен быть максимально крупным.
 */
public class FitText extends TextView {

    private float maxSize = 400f;
    private float minSize = 8f;

    public FitText(Context c) {
        super(c);
        setSingleLine(true);
        setIncludeFontPadding(false);
    }

    public FitText(Context c, AttributeSet a) {
        super(c, a);
        setSingleLine(true);
        setIncludeFontPadding(false);
    }

    public void setMaxTextSize(float px) {
        maxSize = px;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(widthSpec, heightSpec);
        int width = getMeasuredWidth() - getPaddingLeft() - getPaddingRight();
        if (width <= 0) return;

        CharSequence text = getText();
        if (text == null || text.length() == 0) return;

        float size = maxSize;
        getPaint().setTextSize(size);
        float w = getPaint().measureText(text.toString());
        if (w > 0) {
            size = size * width / w;
        }
        if (size > maxSize) size = maxSize;
        if (size < minSize) size = minSize;

        // Меняем размер только если он реально другой: иначе измерение зациклится.
        if (Math.abs(size - getTextSize()) > 0.5f) {
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
    }
}
