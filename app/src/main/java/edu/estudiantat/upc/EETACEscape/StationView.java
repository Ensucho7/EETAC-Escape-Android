package edu.estudiantat.upc.EETACEscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;
import androidx.core.content.ContextCompat;

/** Estació de metro: una forma per assignatura (MV cercle, CESA triangle, INFO quadrat, ERM rombe, ER pentàgon, EG estrella). */
public class StationView extends View {
    public static final int LOCKED = 0, CURRENT = 1, DONE = 2;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private String code = "MV";
    private int state = LOCKED;

    public StationView(Context context) { this(context, null); }
    public StationView(Context context, AttributeSet attrs) {
        super(context, attrs);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        halo.setColor(ContextCompat.getColor(context, R.color.tint));
    }

    public void setStation(String code, int state) {
        this.code = code == null ? "" : code;
        this.state = state;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), s = Math.min(w, h);
        float cx = w / 2f, cy = h / 2f;
        Context c = getContext();
        int accent = ContextCompat.getColor(c, R.color.accent);
        int ink = ContextCompat.getColor(c, R.color.ink);
        int muted = ContextCompat.getColor(c, R.color.muted);
        int bg = ContextCompat.getColor(c, R.color.bg);
        if (state == CURRENT) canvas.drawCircle(cx, cy, s / 2f, halo);
        float r = s * (state == CURRENT ? 0.30f : 0.26f);
        stroke.setStrokeWidth(s * 0.075f);
        stroke.setColor(state == DONE ? accent : state == CURRENT ? ink : muted);
        fill.setColor(state == DONE ? accent : bg);
        buildPath(cx, cy, r);
        canvas.drawPath(path, fill);
        canvas.drawPath(path, stroke);
    }

    private void buildPath(float cx, float cy, float r) {
        path.reset();
        switch (code) {
            case "MV": path.addCircle(cx, cy, r, Path.Direction.CW); break;
            case "CESA": polygon(cx, cy + r * 0.15f, r * 1.15f, 3, -90); break;
            case "INFO": path.addRect(cx - r * 0.9f, cy - r * 0.9f, cx + r * 0.9f, cy + r * 0.9f, Path.Direction.CW); break;
            case "ERM": polygon(cx, cy, r * 1.15f, 4, -90); break;
            case "ER": polygon(cx, cy, r * 1.05f, 5, -90); break;
            case "EG": star(cx, cy, r * 1.15f); break;
            default: path.addRect(cx - r, cy - r, cx + r, cy + r, Path.Direction.CW);
        }
    }
    private void polygon(float cx, float cy, float r, int n, float startDeg) {
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(startDeg + i * 360.0 / n);
            float x = cx + (float) (r * Math.cos(a)), y = cy + (float) (r * Math.sin(a));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }
    private void star(float cx, float cy, float r) {
        for (int i = 0; i < 10; i++) {
            double a = Math.toRadians(-90 + i * 36);
            float rr = i % 2 == 0 ? r : r * 0.45f;
            float x = cx + (float) (rr * Math.cos(a)), y = cy + (float) (rr * Math.sin(a));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }
}
