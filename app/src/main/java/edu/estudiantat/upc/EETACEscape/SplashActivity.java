package edu.estudiantat.upc.EETACEscape;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SplashActivity extends AppCompatActivity {
    private static final long MIN_TIME = 1200;
    private long startTime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Ui.applyLight(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_splash);
        startTime = System.currentTimeMillis();

        SharedPreferences prefs = getSharedPreferences("session", MODE_PRIVATE);
        String userId = prefs.getString("userId", "");
        if (userId.equals("")) {
            goTo(MainActivity.class);
            return;
        }

        RetrofitClient.getApiService().getUser(userId).enqueue(new Callback<User>() {
            public void onResponse(Call<User> call, Response<User> response) {
                if (response.isSuccessful() && response.body() != null) {
                    prefs.edit().putString("username", response.body().getUsername()).apply();
                    goTo(HomeActivity.class);
                } else {
                    prefs.edit().clear().apply();
                    goTo(MainActivity.class);
                }
            }

            public void onFailure(Call<User> call, Throwable t) {
                Toast.makeText(SplashActivity.this, "No es pot connectar amb el servidor", Toast.LENGTH_LONG).show();
                goTo(MainActivity.class);
            }
        });
    }

    private void goTo(Class<?> activity) {
        long wait = MIN_TIME - (System.currentTimeMillis() - startTime);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing()) {
                return;
            }
            startActivity(new Intent(this, activity));
            finish();
        }, Math.max(wait, 0));
    }
}
