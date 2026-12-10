package edu.estudiantat.upc.EETACEscape;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import androidx.core.content.ContextCompat;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {
    private EditText editUsername;
    private EditText editPassword;
    private EditText editEmail;
    private ProgressBar progressBar;
    private TextView textStatus;
    private ApiService api;
    private boolean registering;
    private TextView tabLogin, tabRegister;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        editUsername = findViewById(R.id.editUsername);
        editPassword = findViewById(R.id.editPassword);
        editEmail = findViewById(R.id.editEmail);
        progressBar = findViewById(R.id.progressBar);
        textStatus = findViewById(R.id.textStatus);
        api = RetrofitClient.getApiService();

        ((TextView) findViewById(R.id.brand)).setText(Ui.wordmark(this));
        tabLogin = findViewById(R.id.tabLogin);
        tabRegister = findViewById(R.id.tabRegister);
        tabLogin.setOnClickListener(v -> setMode(false));
        tabRegister.setOnClickListener(v -> setMode(true));
        findViewById(R.id.buttonSubmit).setOnClickListener(v -> { if (registering) register(); else login(); });
    }

    private void setMode(boolean register) {
        registering = register;
        tabLogin.setBackgroundResource(register ? 0 : R.drawable.bg_tab_on);
        tabRegister.setBackgroundResource(register ? R.drawable.bg_tab_on : 0);
        tabLogin.setTextColor(ContextCompat.getColor(this, register ? R.color.muted : R.color.ink));
        tabRegister.setTextColor(ContextCompat.getColor(this, register ? R.color.ink : R.color.muted));
        ((TextView) findViewById(R.id.formTitle)).setText(register ? "Comença la carrera" : "Hola de nou");
        ((TextView) findViewById(R.id.formLead)).setText(register
                ? "Crea un usuari. Començaràs amb ECTS per a la botiga." : "Entra amb el teu usuari del joc.");
        ((TextView) findViewById(R.id.buttonSubmit)).setText(register ? "Crea el compte  →" : "Entra  →");
        findViewById(R.id.emailGroup).setVisibility(register ? View.VISIBLE : View.GONE);
        textStatus.setText("");
    }

    private void login() {
        String username = editUsername.getText().toString();
        String password = editPassword.getText().toString();
        if (username.equals("") || password.equals("")) {
            textStatus.setText("Introdueix l'usuari i la contrasenya.");
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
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
            textStatus.setText("Introdueix l'usuari i la contrasenya.");
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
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
        progressBar.setVisibility(View.INVISIBLE);
        if (response.isSuccessful()) { textStatus.setText(""); return; }
        int code = response.code();
        if (label.equals("Login") && (code == 401 || code == 404)) textStatus.setText("Usuari o contrasenya incorrectes.");
        else if (label.equals("Registre") && code == 409) textStatus.setText("Aquest usuari ja existeix.");
        else textStatus.setText(label + ": error " + code + ".");
    }

    private void showFailure(String label, Throwable t) {
        textStatus.setText("No s'ha pogut connectar amb el servidor.");
        progressBar.setVisibility(View.INVISIBLE);
    }
}
