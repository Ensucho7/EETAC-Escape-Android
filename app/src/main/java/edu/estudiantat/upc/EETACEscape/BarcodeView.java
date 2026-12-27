package edu.estudiantat.upc.EETACEscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

/** Codi de barres del carnet, fet a partir del nom d'usuari. */
public class BarcodeView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String bits = "";

    public BarcodeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setColor(ContextCompat.getColor(context, R.color.ink));
    }

    public void setUsername(String username) {
        String base = username + "EETAC";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 34; i++) {
            int c = base.charAt(i % base.length()) & 7;
            b.append(c >> 2 & 1).append(c >> 1 & 1).append(c & 1);
        }
        bits = b.toString();
        invalidate();
    }

    @Override protected void onDraw(@NonNull Canvas canvas) {
        float total = 0;
        for (int i = 0; i < bits.length(); i++) total += width(i) + 1.2f;
        float k = getWidth() / total, x = 0;
        for (int i = 0; i < bits.length(); i++) {
            canvas.drawRect(x * k, 0, (x + width(i)) * k, getHeight(), paint);
            x += width(i) + 1.2f;
        }
    }
    private float width(int i) { return bits.charAt(i) == '1' ? 2.4f : 1.1f; }
}
