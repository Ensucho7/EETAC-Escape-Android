package edu.estudiantat.upc.EETACEscape;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

/** Pagament simulat en tres passos: no hi ha passarel·la ni es demana cap dada bancària. */
class CheckoutDialog extends AppCompatDialog {
    private static final String[] STEPS = {"Trucant al banc inventat", "Autoritzant la targeta de prova", "Afegint els ECTS al teu compte"};
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final EctsPack pack;
    private final TextView[] steps = new TextView[STEPS.length];
    private Runnable onPay, onShop;
    private ObjectAnimator blink;

    CheckoutDialog(Context context, EctsPack pack) {
        super(context, R.style.CheckoutDialog);
        this.pack = pack;
    }
    void setOnPay(Runnable action) { onPay = action; }
    void setOnShop(Runnable action) { onShop = action; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.dialog_checkout);
        Window window = getWindow();
        if (window != null) {
            int screen = getContext().getResources().getDisplayMetrics().widthPixels;
            window.setLayout(Math.min(Ui.dp(getContext(), 460), screen - Ui.dp(getContext(), 32)), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.getDecorView().setClipToOutline(true);
        }
        text(R.id.packName, "Paquet " + pack.getNom());
        text(R.id.packEcts, Ui.number(pack.getEcts() + pack.getBonus()) + " ECTS");
        text(R.id.pay, "Paga " + Ui.euros(pack.getPreuCentims()) + " de mentida");
        findViewById(R.id.close).setOnClickListener(v -> dismiss());
        findViewById(R.id.done).setOnClickListener(v -> dismiss());
        findViewById(R.id.pay).setOnClickListener(v -> pay());
        findViewById(R.id.toShop).setOnClickListener(v -> { dismiss(); onShop.run(); });

        LinearLayout box = findViewById(R.id.stepProcessing);
        for (int i = 0; i < STEPS.length; i++) {
            LinearLayout row = new LinearLayout(getContext());
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));
            View mark = new View(getContext());
            mark.setBackgroundResource(R.drawable.step_off);
            row.addView(mark, new LinearLayout.LayoutParams(dp(18), dp(18)));
            steps[i] = line(STEPS[i], R.style.Body_Muted);
            steps[i].setPadding(dp(16), 0, 0, 0);
            row.addView(steps[i]);
            box.addView(row);
        }
    }

    private void pay() {
        setCancelable(false);
        findViewById(R.id.close).setVisibility(View.INVISIBLE);
        show(R.id.stepProcessing);
        step(0);
        handler.postDelayed(() -> step(1), 800);
        handler.postDelayed(() -> { step(2); onPay.run(); }, 1700);
    }

    /** Marca el pas actual i dona per fets els anteriors. */
    private void step(int now) {
        if (blink != null) blink.cancel();
        for (int i = 0; i < steps.length; i++) {
            View mark = ((ViewGroup) steps[i].getParent()).getChildAt(0);
            mark.setAlpha(1f);
            mark.setBackgroundResource(i < now ? R.drawable.step_ok : i == now ? R.drawable.step_on : R.drawable.step_off);
            steps[i].setTextColor(ContextCompat.getColor(getContext(), i <= now ? R.color.ink : R.color.muted));
            steps[i].setTypeface(ResourcesCompat.getFont(getContext(), i == now ? R.font.b612_bold : R.font.b612_regular));
            if (i == now && !Ui.animationsOff(getContext())) {
                blink = ObjectAnimator.ofFloat(mark, "alpha", 1f, .3f);
                blink.setDuration(250);
                blink.setRepeatMode(ValueAnimator.REVERSE);
                blink.setRepeatCount(ValueAnimator.INFINITE);
                blink.start();
            }
        }
    }

    void paid(EctsReceipt receipt) {
        handler.postDelayed(() -> {
            step(STEPS.length);
            text(R.id.plus, "+" + Ui.number(receipt.getEctsAfegits()));
            LinearLayout box = findViewById(R.id.receipt);
            row(box, "Rebut", receipt.getRebut());
            row(box, "Import simulat", Ui.euros(receipt.getPaquet().getPreuCentims()));
            row(box, "Saldo nou", Ui.number(receipt.getUser().getEcts()) + " ECTS");
            show(R.id.stepDone);
            findViewById(R.id.close).setVisibility(View.VISIBLE);
            setCancelable(true);
        }, 600);
    }
    void failed() { dismiss(); }

    @Override protected void onStop() {
        handler.removeCallbacksAndMessages(null);
        if (blink != null) blink.cancel();
        super.onStop();
    }

    private void show(int step) {
        for (int id : new int[]{R.id.stepPay, R.id.stepProcessing, R.id.stepDone})
            findViewById(id).setVisibility(id == step ? View.VISIBLE : View.GONE);
    }
    private void row(LinearLayout box, String key, String value) {
        LinearLayout r = new LinearLayout(getContext());
        r.setPadding(0, dp(9), 0, dp(9));
        r.addView(line(key, R.style.Body_Muted), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.addView(line(value, R.style.Body_Strong));
        box.addView(r);
        View rule = new View(getContext());
        rule.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.line));
        box.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }
    private TextView line(String value, int style) {
        androidx.appcompat.widget.AppCompatTextView t = new androidx.appcompat.widget.AppCompatTextView(getContext());
        androidx.core.widget.TextViewCompat.setTextAppearance(t, style);
        t.setText(value);
        return t;
    }
    private void text(int id, String value) { ((TextView) findViewById(id)).setText(value); }
    private int dp(float v) { return Ui.dp(getContext(), v); }
}
