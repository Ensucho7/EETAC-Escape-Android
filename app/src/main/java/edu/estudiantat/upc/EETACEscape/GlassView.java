package edu.estudiantat.upc.EETACEscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.NonNull;

/** Reflex en diagonal del vidre de la màquina. No rep tocs. */
public class GlassView extends View {
    private static final int CLEAR = 0x00FFFFFF;
    private final Paint paint = new Paint();

    public GlassView(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        double a = Math.toRadians(112);
        float dx = (float) Math.sin(a), dy = (float) -Math.cos(a);
        float half = (w * dx + h * dy) / 2;
        paint.setShader(new LinearGradient(w / 2f - dx * half, h / 2f - dy * half, w / 2f + dx * half, h / 2f + dy * half,
                new int[]{CLEAR, CLEAR, 0x8CFFFFFF, 0x33FFFFFF, CLEAR, CLEAR, 0x59FFFFFF, CLEAR, CLEAR},
                new float[]{0, .32f, .322f, .41f, .412f, .46f, .462f, .5f, 1}, Shader.TileMode.CLAMP));
    }
    @Override protected void onDraw(@NonNull Canvas canvas) { canvas.drawRect(0, 0, getWidth(), getHeight(), paint); }
}
