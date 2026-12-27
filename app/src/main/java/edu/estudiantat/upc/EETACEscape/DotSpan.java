package edu.estudiantat.upc.EETACEscape;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.style.ReplacementSpan;
import androidx.annotation.NonNull;

/** El punt blau de «Ets a…»: el mateix que marca el jugador al plànol. */
class DotSpan extends ReplacementSpan {
    private final int color;

    DotSpan(int color) { this.color = color; }

    @Override public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
        return Math.round(paint.getTextSize() * .5f);
    }
    @Override public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
        float r = paint.getTextSize() * .25f;
        int old = paint.getColor();
        paint.setColor(color);
        canvas.drawCircle(x + r, y - paint.getTextSize() * .33f, r, paint);
        paint.setColor(old);
    }
}
