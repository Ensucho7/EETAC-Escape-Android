package edu.estudiantat.upc.EETACEscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

/** Marca d'una aula: una forma per assignatura (MV cercle, CESA triangle, INFO quadrat, ERM rombe, ER pentàgon, EG estrella). */
public class StationView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private String code = "MV";
    private boolean missing;

    public StationView(Context context) { this(context, null); }
    public StationView(Context context, AttributeSet attrs) { super(context, attrs); }

    /** missing: només el contorn, a ratlles. */
    public void setStation(String code, boolean missing) {
        this.code = code == null ? "" : code;
        this.missing = missing;
        invalidate();
    }

    @Override protected void onDraw(@NonNull Canvas canvas) {
        float s = Math.min(getWidth(), getHeight()) / 30f;
        canvas.scale(s, s);
        path.reset();
        switch (code) {
            case "MV": path.addCircle(15, 15, 11, Path.Direction.CW); break;
            case "CESA": polygon(15, 4, 27, 25, 3, 25); break;
            case "ERM": polygon(15, 2.5f, 27.5f, 15, 15, 27.5f, 2.5f, 15); break;
            case "ER": polygon(15, 3.5f, 26.5f, 12, 22.1f, 25.5f, 7.9f, 25.5f, 3.5f, 12); break;
            case "EG": polygon(15, 3, 18.4f, 10.6f, 26.5f, 11.4f, 20.4f, 16.9f, 22.2f, 25, 15, 20.8f, 7.8f, 25, 9.6f, 16.9f, 3.5f, 11.4f, 11.6f, 10.6f); break;
            default: path.addRoundRect(5, 5, 25, 25, 1.5f, 1.5f, Path.Direction.CW);
        }
        paint.setColor(ContextCompat.getColor(getContext(), missing ? R.color.muted : R.color.accent));
        paint.setStyle(missing ? Paint.Style.STROKE : Paint.Style.FILL);
        paint.setStrokeWidth(1.5f);
        paint.setPathEffect(missing ? new DashPathEffect(new float[]{3, 2}, 0) : null);
        canvas.drawPath(path, paint);
    }

    private void polygon(float... p) {
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
    }
}
