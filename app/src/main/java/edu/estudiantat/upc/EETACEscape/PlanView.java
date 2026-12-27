package edu.estudiantat.upc.EETACEscape;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.customview.widget.ExploreByTouchHelper;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Plànol de l'escola, amb la mateixa geometria que plan.js de la web (1 unitat = 1 metre). */
public class PlanView extends View {
    /** Posició del jugador quan encara no és a cap aula. */
    public static final String START = "start";
    private static final float VX = -5.4f, VY = -2.4f, VW = 30.4f, VH = 19.8f;

    // x, y, amplada, alçada, punt on es queda el jugador (x, y); mateix ordre que Ui.STATIONS
    private static final float[][] ROOMS = {
            {0, -1.5f, 8, 7.5f, 5.5f, 3.4f}, {8, 0, 7, 6, 11.5f, 3.6f}, {15, 0, 9, 6, 19.5f, 3.8f},
            {16, 9, 8, 7.5f, 20, 11.4f}, {8, 9, 8, 6, 12, 11.4f}, {0, 9, 8, 6, 5, 11.6f}};
    private static final float[] WALLS = {
            0, -1.5f, 1.2f, -1.5f, 6.8f, -1.5f, 8, -1.5f, 8, -1.5f, 8, 6,
            8, 0, 9, 0, 14, 0, 16.2f, 0, 22.8f, 0, 24, 0, 15, 0, 15, 6,
            24, 0, 24, 1.2f, 24, 4.8f, 24, 10.6f, 24, 15, 24, 16.5f,
            24, 16.5f, 22.6f, 16.5f, 17.4f, 16.5f, 16, 16.5f, 16, 16.5f, 16, 9,
            16, 15, 14.8f, 15, 9.2f, 15, 6.8f, 15, 1.2f, 15, 0, 15, 8, 15, 8, 9,
            0, 15, 0, 13, 0, 11, 0, 4.4f, 0, 0, 0, -1.5f,
            0, 6, 4.75f, 6, 6.25f, 6, 10.75f, 6, 12.25f, 6, 18.75f, 6, 20.25f, 6, 24, 6,
            0, 9, 4.25f, 9, 5.75f, 9, 11.25f, 9, 12.75f, 9, 19.25f, 9, 20.75f, 9, 24, 9};
    private static final float[] WINDOWS = {
            1.2f, -1.5f, 6.8f, -1.5f, 9, 0, 14, 0, 16.2f, 0, 22.8f, 0, 24, 1.2f, 24, 4.8f, 24, 10.6f, 24, 15,
            22.6f, 16.5f, 17.4f, 16.5f, 14.8f, 15, 9.2f, 15, 6.8f, 15, 1.2f, 15, 0, 4.4f, 0, 0};
    private static final float[] WAY = {
            1.6f, 7.5f, 20, 7.5f, 5.5f, 7.5f, 5.5f, 3.4f, 11.5f, 7.5f, 11.5f, 3.6f, 19.5f, 7.5f, 19.5f, 3.8f,
            20, 7.5f, 20, 11.4f, 12, 7.5f, 12, 11.4f, 5, 7.5f, 5, 12, 5, 12, 0, 12};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wall = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final DashPathEffect dashes = new DashPathEffect(new float[]{.55f, .38f}, 0);
    private final RoomsHelper rooms = new RoomsHelper();
    private String at, selected;
    private Collection<String> done = Collections.emptyList();
    private Collection<String> only;
    private boolean route = true, onField;
    private Consumer<String> onPick;
    private ValueAnimator ping;
    private float pulse;

    public PlanView(Context context) { this(context, null); }
    public PlanView(Context context, AttributeSet attrs) {
        super(context, attrs);
        line.setStyle(Paint.Style.STROKE);
        wall.setStyle(Paint.Style.STROKE);
        wall.setStrokeWidth(.36f);
        wall.setStrokeCap(Paint.Cap.SQUARE);
        wall.setColor(color(R.color.wall));
        int glow = color(R.color.glow);
        if (glow != 0) wall.setShadowLayer(.9f, 0, 0, glow);
        label.setTypeface(ResourcesCompat.getFont(context, R.font.archivo_display));
        label.setLetterSpacing(-.02f);
    }

    /** Aula on és el jugador (o START) i aules superades. */
    public void setPlayer(String at, Collection<String> done) {
        this.at = at;
        this.done = done;
        refresh();
    }
    /** Mode inventari: les aules que no hi són es dibuixen buides i el recorregut només surt si està sencer. */
    public void setFragments(List<String> got) {
        only = got;
        done = got;
        route = got.size() == 5;
        refresh();
    }
    public void setSelectedRoom(String code) { selected = code; refresh(); }
    /** Per a la pantalla d'accés, on el plànol va sobre el verd. */
    public void setOnField() { onField = true; invalidate(); }
    public void setOnPick(Consumer<String> listener) {
        onPick = listener;
        ViewCompat.setAccessibilityDelegate(this, rooms);
    }
    private void refresh() {
        invalidate();
        if (onPick != null) rooms.invalidateRoot();
    }

    private int color(int id) { return ContextCompat.getColor(getContext(), id); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(w * VH / VW));
    }

    @Override protected void onDraw(@NonNull Canvas canvas) {
        float s = getWidth() / VW;
        canvas.save();
        canvas.scale(s, s);
        canvas.translate(-VX, -VY);

        fill.setColor(color(R.color.bg));
        canvas.drawRect(0, 6, 24, 9, fill);
        for (int i = 0; i < ROOMS.length; i++) {
            float[] r = ROOMS[i];
            String code = Ui.STATIONS[i];
            if (only != null && !only.contains(code)) continue;
            fill.setColor(color(code.equals(selected) ? R.color.accent : done.contains(code) ? R.color.plate_done : R.color.plate));
            canvas.drawRect(r[0], r[1], r[0] + r[2], r[1] + r[3], fill);
        }
        if (route) {
            line.setPathEffect(dashes);
            line.setStrokeWidth(.16f);
            line.setColor(color(selected != null ? R.color.ink : R.color.accent));
            canvas.drawLines(WAY, line);
            line.setColor(color(onField ? R.color.on_field : R.color.accent));
            canvas.drawLine(-.35f, 12, -4.6f, 12, line);
            line.setPathEffect(null);
            line.setStrokeWidth(.3f);
            canvas.drawLines(new float[]{-4.4f, 11.1f, -5.2f, 11.9f, -5.2f, 12.1f, -4.4f, 12.9f, -5.2f, 11.88f, -5.2f, 12.12f}, line);
        }
        line.setPathEffect(null);
        line.setStrokeWidth(.1f);
        line.setColor(color(R.color.wall));
        canvas.drawLines(WINDOWS, line);
        canvas.drawLines(WALLS, wall);
        canvas.restore();

        // Els textos es dibuixen en píxels perquè no es deformin
        label.setTextSize(1.75f * s);
        for (int i = 0; i < ROOMS.length; i++) {
            float[] r = ROOMS[i];
            String code = Ui.STATIONS[i];
            label.setColor(color(code.equals(selected) ? R.color.on_accent : onField ? R.color.story_text : R.color.ink));
            if (only != null && !only.contains(code)) label.setAlpha(71);
            float y = i < 3 ? r[1] + 2.1f : r[1] + r[3] - .9f;
            canvas.drawText(code, (r[0] + .9f - VX) * s, (y - VY) * s, label);
        }

        if (at != null) {
            float x = 1.6f, y = 7.5f;
            for (int i = 0; i < ROOMS.length; i++) if (Ui.STATIONS[i].equals(at)) { x = ROOMS[i][4]; y = ROOMS[i][5]; }
            x = (x - VX) * s;
            y = (y - VY) * s;
            fill.setColor(color(R.color.you));
            fill.setAlpha(Math.round(127 * (1 - pulse)));
            canvas.drawCircle(x, y, .62f * s * (1 + 1.6f * pulse), fill);
            fill.setAlpha(255);
            canvas.drawCircle(x, y, .62f * s, fill);
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(.16f * s);
            canvas.drawCircle(x, y, .62f * s, line);
        }
    }

    /* El punt blau batega, com a la web */
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (Ui.animationsOff(getContext())) return;
        ping = ValueAnimator.ofFloat(0, 1);
        ping.setDuration(2000);
        ping.setRepeatCount(ValueAnimator.INFINITE);
        ping.setInterpolator(new DecelerateInterpolator());
        ping.addUpdateListener(a -> {
            pulse = (float) a.getAnimatedValue();
            if (at != null) invalidate();
        });
        ping.start();
    }
    @Override protected void onDetachedFromWindow() {
        if (ping != null) ping.cancel();
        super.onDetachedFromWindow();
    }

    /* ---------- Tria d'aula ---------- */

    private int roomAt(float px, float py) {
        float s = getWidth() / VW, x = px / s + VX, y = py / s + VY;
        for (int i = 0; i < ROOMS.length; i++) {
            float[] r = ROOMS[i];
            if (x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3]) return i;
        }
        return -1;
    }
    private void pick(int room) {
        if (room >= 0 && onPick != null) onPick.accept(Ui.STATIONS[room]);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (onPick == null) return super.onTouchEvent(e);
        if (e.getAction() == MotionEvent.ACTION_DOWN) return roomAt(e.getX(), e.getY()) >= 0;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            performClick();
            pick(roomAt(e.getX(), e.getY()));
        }
        return true;
    }
    @Override public boolean performClick() { return super.performClick(); }
    @Override protected boolean dispatchHoverEvent(MotionEvent e) {
        return onPick != null && rooms.dispatchHoverEvent(e) || super.dispatchHoverEvent(e);
    }

    /** Fa que el TalkBack trobi cada aula com un botó. */
    private class RoomsHelper extends ExploreByTouchHelper {
        RoomsHelper() { super(PlanView.this); }
        @Override protected int getVirtualViewAt(float x, float y) {
            int room = roomAt(x, y);
            return room < 0 ? HOST_ID : room;
        }
        @Override protected void getVisibleVirtualViews(List<Integer> ids) {
            for (int i = 0; i < ROOMS.length; i++) ids.add(i);
        }
        @Override protected void onPopulateNodeForVirtualView(int id, @NonNull AccessibilityNodeInfoCompat node) {
            String code = Ui.STATIONS[id];
            float[] r = ROOMS[id];
            float s = getWidth() / VW;
            node.setContentDescription(Ui.levelName(code) + (code.equals(at) ? ", hi ets ara" : done.contains(code) ? ", superada" : ""));
            node.setClassName("android.widget.Button");
            node.setSelected(code.equals(selected));
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK);
            node.setBoundsInParent(new Rect(Math.round((r[0] - VX) * s), Math.round((r[1] - VY) * s),
                    Math.round((r[0] + r[2] - VX) * s), Math.round((r[1] + r[3] - VY) * s)));
        }
        @Override protected boolean onPerformActionForVirtualView(int id, int action, Bundle args) {
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false;
            pick(id);
            return true;
        }
    }
}
