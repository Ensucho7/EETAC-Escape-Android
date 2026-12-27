package edu.estudiantat.upc.EETACEscape;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import androidx.core.content.ContextCompat;

import java.util.Collections;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {
    private EditText editUsername;
    private EditText editPassword;
    private EditText editEmail;
    private TextView textStatus;
    private Button buttonSubmit;
    private ApiService api;
    private boolean registering;
    private TextView tabLogin, tabRegister;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Ui.applyLight(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT));
        setContentView(R.layout.activity_main);
        View form = findViewById(R.id.form);
        int formBottom = form.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets keyboard = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, keyboard.bottom);
            form.setPadding(form.getPaddingLeft(), form.getPaddingTop(), form.getPaddingRight(), formBottom + bars.bottom);
            return insets;
        });

        editUsername = findViewById(R.id.editUsername);
        editPassword = findViewById(R.id.editPassword);
        editEmail = findViewById(R.id.editEmail);
        textStatus = findViewById(R.id.textStatus);
        api = RetrofitClient.getApiService();

        Ui.wireSwitch(findViewById(R.id.lightSwitch));
        PlanView plan = findViewById(R.id.loginPlan);
        plan.setOnField();
        plan.setPlayer(PlanView.START, Collections.emptyList());
        buttonSubmit = findViewById(R.id.buttonSubmit);
        tabLogin = findViewById(R.id.tabLogin);
        tabRegister = findViewById(R.id.tabRegister);
        tabLogin.setOnClickListener(v -> setMode(false));
        tabRegister.setOnClickListener(v -> setMode(true));
        buttonSubmit.setOnClickListener(v -> submit());
        editPassword.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            submit();
            return true;
        });
        setMode(savedInstanceState != null && savedInstanceState.getBoolean("registering"));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("registering", registering);
    }

    private void setMode(boolean register) {
        registering = register;
        styleTab(tabLogin, !register);
        styleTab(tabRegister, register);
        ((TextView) findViewById(R.id.formTitle)).setText(register ? "Nou a l'escola" : "Hola de nou");
        ((TextView) findViewById(R.id.formLead)).setText(register
                ? "El mateix compte et servirà a l'app i al web." : "Fes servir el mateix usuari que al web.");
        buttonSubmit.setText(register ? "Crea el compte" : "Entra");
        findViewById(R.id.emailGroup).setVisibility(register ? View.VISIBLE : View.GONE);
        textStatus.setText("");
    }

    private void styleTab(TextView tab, boolean on) {
        tab.setBackgroundResource(on ? R.drawable.bg_tab_on : 0);
        tab.setTextColor(ContextCompat.getColor(this, on ? R.color.on_accent : R.color.ink));
        tab.setSelected(on);
    }

    private void submit() {
        // Sense teclat es veu el missatge que surt sota el botó
        WindowCompat.getInsetsController(getWindow(), editPassword).hide(WindowInsetsCompat.Type.ime());
        if (registering) register(); else login();
    }

    private void setBusy(boolean busy) {
        for (View v : new View[]{buttonSubmit, tabLogin, tabRegister}) v.setEnabled(!busy);
        buttonSubmit.setAlpha(busy ? .45f : 1f);
    }

    private void showStatus(String message, boolean error) {
        textStatus.setText(message);
        textStatus.setTextColor(ContextCompat.getColor(this, error ? R.color.stop : R.color.accent));
    }

    private void login() {
        String username = editUsername.getText().toString();
        String password = editPassword.getText().toString();
        if (username.equals("") || password.equals("")) {
            showStatus("Introdueix l'usuari i la contrasenya.", true);
            return;
        }
        setBusy(true);
        showStatus("Entrant…", false);
        api.login(new LoginRequest(username, password)).enqueue(new Callback<User>() {
            public void onResponse(Call<User> call, Response<User> response) {
                showResponse("Login", response);
                if (response.isSuccessful() && response.body() != null) {
                    goHome(response.body());
                }
            }

            public void onFailure(Call<User> call, Throwable t) {
                showFailure("Login", t);
            }
        });
    }

    private void register() {
        String username = editUsername.getText().toString();
        String password = editPassword.getText().toString();
        String email = editEmail.getText().toString();
        if (username.equals("") || password.equals("")) {
            showStatus("Introdueix l'usuari i la contrasenya.", true);
            return;
        }
        setBusy(true);
        showStatus("Creant el compte…", false);
        api.register(new User(username, password, email)).enqueue(new Callback<User>() {
            public void onResponse(Call<User> call, Response<User> response) {
                showResponse("Registre", response);
                if (response.isSuccessful() && response.body() != null) {
                    goHome(response.body());
                }
            }

            public void onFailure(Call<User> call, Throwable t) {
                showFailure("Registre", t);
            }
        });
    }

    private void goHome(User user) {
        SharedPreferences prefs = getSharedPreferences("session", MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("userId", user.getId());
        editor.putString("username", user.getUsername());
        editor.apply();

        Intent intent = new Intent(this, HomeActivity.class);
        intent.putExtra("userId", user.getId());
        intent.putExtra("username", user.getUsername());
        startActivity(intent);
        finish();
    }

    private void showResponse(String label, Response<?> response) {
        setBusy(false);
        int code = response.code();
        if (response.isSuccessful()) showStatus("", false);
        else if (label.equals("Login") && (code == 401 || code == 404)) showStatus("Usuari o contrasenya incorrectes.", true);
        else if (label.equals("Registre") && code == 409) showStatus("Aquest usuari ja existeix.", true);
        else showStatus(label + ": error " + code + ".", true);
    }

    private void showFailure(String label, Throwable t) {
        setBusy(false);
        showStatus("No s'ha pogut connectar amb el servidor.", true);
    }
}
