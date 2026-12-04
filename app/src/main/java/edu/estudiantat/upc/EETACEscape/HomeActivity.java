package edu.estudiantat.upc.EETACEscape;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.Gson;

import java.io.IOException;
import java.util.function.Consumer;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeActivity extends AppCompatActivity {
    private ApiService api;
    private String userId;
    private String username;
    private TextView textUser;
    private TextView textResponses;
    private Spinner spinnerLevels;
    private EditText editItemId;
    private ProgressBar requestProgress;
    private View listShopButton;
    private View buyItemButton;
    private View returnItemButton;
    private int pendingRequests;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        SharedPreferences prefs = getSharedPreferences("session", MODE_PRIVATE);
        userId = prefs.getString("userId", "");
        username = prefs.getString("username", "");
        if (userId.equals("")) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        api = RetrofitClient.getApiService();
        textUser = findViewById(R.id.textUser);
        textResponses = findViewById(R.id.textResponses);
        spinnerLevels = findViewById(R.id.spinnerLevels);

        String[] levels = {"1", "2", "3", "4", "5", "6"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, levels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerLevels.setAdapter(adapter);
        editItemId = findViewById(R.id.editItemId);
        requestProgress = findViewById(R.id.requestProgress);
        listShopButton = findViewById(R.id.buttonListShop);
        buyItemButton = findViewById(R.id.buttonBuyItem);
        returnItemButton = findViewById(R.id.buttonReturnItem);

        listShopButton.setOnClickListener(v -> listShop());
        buyItemButton.setOnClickListener(v -> buyItem());
        returnItemButton.setOnClickListener(v -> returnItem());
        findViewById(R.id.buttonSetLevel).setOnClickListener(v -> setLevel());
        findViewById(R.id.buttonInventory).setOnClickListener(v -> showInventory());
        findViewById(R.id.buttonNewGame).setOnClickListener(v -> newGame());
        findViewById(R.id.buttonLogout).setOnClickListener(v -> logout());

        loadUser();
    }

    private void loadUser() {
        enqueue(api.getUser(userId), "GET usuari", response -> {
            if (response.isSuccessful() && response.body() != null) {
                User user = response.body();
                textUser.setText("Usuari: " + username + "\nECTS: " + user.getEcts()
                        + "\nNivell actual: " + user.getNivellActual());
            }
        });
    }

    private void listShop() {
        enqueue(api.getShopItems(), "GET tienda");
    }

    private void buyItem() {
        String itemId = editItemId.getText().toString();
        if (itemId.equals("")) {
            String oldText = textResponses.getText().toString();
            textResponses.setText("ItemId obligatori\n\n" + oldText);
            return;
        }
        enqueue(api.buyItem(userId, new InventoryRequest(itemId, 1)), "POST comprar",
                response -> refreshInventory());
    }

    private void returnItem() {
        String itemId = editItemId.getText().toString();
        if (itemId.equals("")) {
            String oldText = textResponses.getText().toString();
            textResponses.setText("ItemId obligatori\n\n" + oldText);
            return;
        }
        enqueue(api.returnItem(userId, itemId), "DELETE retornar", response -> refreshInventory());
    }

    private void setLevel() {
        int ordre = Integer.parseInt(spinnerLevels.getSelectedItem().toString());
        enqueue(api.updateLevel(userId, new LevelRequest(ordre)), "PUT nivell " + ordre, response -> {
            if (response.isSuccessful()) {
                loadUser();
            }
        });
    }

    private void showInventory() {
        enqueue(api.getInventory(userId), "GET inventari");
    }

    private void refreshInventory() {
        loadUser();
        showInventory();
    }

    private void newGame() {
        enqueue(api.createGame(new GameRequest(userId)), "POST partida");
    }

    private <T> void enqueue(Call<T> call, String label) {
        enqueue(call, label, null);
    }

    private <T> void enqueue(Call<T> call, String label, Consumer<Response<T>> afterResponse) {
        if (pendingRequests++ == 0) {
            setLoading(true);
        }
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> call, Response<T> response) {
                try {
                    if (!isFinishing() && !isDestroyed()) {
                        showResponse(label, response);
                        if (afterResponse != null) {
                            afterResponse.accept(response);
                        }
                    }
                } finally {
                    requestFinished();
                }
            }

            @Override
            public void onFailure(Call<T> call, Throwable error) {
                try {
                    if (!isFinishing() && !isDestroyed()) {
                        showFailure(label, error);
                    }
                } finally {
                    requestFinished();
                }
            }
        });
    }

    private void requestFinished() {
        if (--pendingRequests == 0 && !isFinishing() && !isDestroyed()) {
            setLoading(false);
        }
    }

    private void setLoading(boolean loading) {
        requestProgress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
        listShopButton.setEnabled(!loading);
        buyItemButton.setEnabled(!loading);
        returnItemButton.setEnabled(!loading);
    }

    private void showResponse(String label, Response<?> response) {
        String body;
        if (response.isSuccessful()) {
            body = new Gson().toJson(response.body());
        } else if (response.errorBody() != null) {
            try {
                body = response.errorBody().string();
            } catch (IOException e) {
                body = e.getMessage();
            }
        } else {
            body = response.message();
        }
        String oldText = textResponses.getText().toString();
        textResponses.setText(label + " HTTP " + response.code() + "\n" + body + "\n\n" + oldText);
    }

    private void showFailure(String label, Throwable t) {
        String oldText = textResponses.getText().toString();
        textResponses.setText(label + " error: " + t.getMessage() + "\n\n" + oldText);
    }

    private void logout() {
        SharedPreferences prefs = getSharedPreferences("session", MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.clear();
        editor.apply();
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
    }
}
