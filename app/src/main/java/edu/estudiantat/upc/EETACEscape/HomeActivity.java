package edu.estudiantat.upc.EETACEscape;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeActivity extends AppCompatActivity {
    private ApiService api;
    private String userId;
    private String username;
    private TextView textUser, textResponses, listTitle;
    private ProgressBar requestProgress;
    private ListAdapter adapter;
    private View[] actions;
    private int pendingRequests;
    private int currentLevel;
    private final Map<String, Item> catalog = new HashMap<>();

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        SharedPreferences prefs = getSharedPreferences("session", MODE_PRIVATE);
        userId = prefs.getString("userId", "");
        username = prefs.getString("username", "");
        if (userId.isEmpty()) { logout(); return; }
        api = RetrofitClient.getApiService();
        textUser = findViewById(R.id.textUser);
        textResponses = findViewById(R.id.textResponses);
        listTitle = findViewById(R.id.listTitle);
        requestProgress = findViewById(R.id.requestProgress);
        RecyclerView recycler = findViewById(R.id.recyclerList);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.addItemDecoration(new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));
        adapter = new ListAdapter();
        recycler.setAdapter(adapter);
        actions = new View[]{findViewById(R.id.buttonListShop), findViewById(R.id.buttonInventory),
                findViewById(R.id.buttonLevels), findViewById(R.id.buttonRanking), findViewById(R.id.buttonNewGame)};
        actions[0].setOnClickListener(v -> listShop());
        actions[1].setOnClickListener(v -> showInventory());
        actions[2].setOnClickListener(v -> showLevels());
        actions[3].setOnClickListener(v -> showRanking());
        actions[4].setOnClickListener(v -> newGame());
        findViewById(R.id.buttonLogout).setOnClickListener(v -> logout());
        loadUser();
        listShop();
    }

    private void loadUser() {
        enqueue(api.getUser(userId), "Perfil", user -> {
            currentLevel = user.getNivellActual();
            textUser.setText("Usuari: " + user.getUsername() + "\nECTS: " + user.getEcts() + "\nNivell actual: " + currentLevel);
        });
    }
    private void openList(String title) {
        listTitle.setText(title);
        textResponses.setText("");
        adapter.setRows(new ArrayList<>());
    }
    private void display(List<ListAdapter.Row> rows) {
        adapter.setRows(rows);
        textResponses.setText(rows.isEmpty() ? "No hi ha elements" : "");
    }
    private void listShop() {
        openList("Botiga");
        enqueue(api.getShopItems(), "Botiga", items -> {
            List<ListAdapter.Row> rows = new ArrayList<>();
            catalog.clear();
            for (Item item : items) {
                catalog.put(item.getId(), item);
                rows.add(new ListAdapter.Row(item.getNom(), item.getDescripcio() + "\n" + item.getPreu() + " ECTS", "Comprar", () -> buyItem(item.getId())));
            }
            display(rows);
        });
    }
    private void buyItem(String id) {
        if (pendingRequests != 0) return;
        enqueue(api.buyItem(userId, new InventoryRequest(id, 1)), "Compra", item -> {
            loadUser();
            textResponses.setText("Compra realitzada");
        });
    }
    private void showInventory() {
        openList("Inventari");
        enqueue(api.getShopItems(), "Objectes", items -> {
            catalog.clear();
            for (Item item : items) catalog.put(item.getId(), item);
            enqueue(api.getInventory(userId), "Inventari", inventory -> {
                List<ListAdapter.Row> rows = new ArrayList<>();
                for (InventoryItem item : inventory) {
                    Item info = catalog.get(item.getItemId());
                    String name = info == null ? item.getItemId() : info.getNom();
                    rows.add(new ListAdapter.Row(name, "Quantitat: " + item.getQuantitat(), "Retornar", () -> returnItem(item.getItemId())));
                }
                display(rows);
            });
        });
    }
    private void returnItem(String id) {
        if (pendingRequests != 0) return;
        enqueue(api.returnItem(userId, id), "Retorn", item -> { loadUser(); showInventory(); });
    }
    private void showLevels() {
        openList("Nivells");
        enqueue(api.getLevels(), "Nivells", levels -> {
            levels.sort((a,b) -> Integer.compare(a.getOrdre(), b.getOrdre()));
            List<ListAdapter.Row> rows = new ArrayList<>();
            for (Level level : levels) {
                String detail = level.getAssignatura() + "\nRecompensa: " + level.getRecompensaEcts() + " ECTS";
                if (level.getOrdre() == currentLevel) detail += "\nNivell actual";
                rows.add(new ListAdapter.Row(level.getOrdre() + ". " + level.getNom(), detail, "Seleccionar", () -> setLevel(level)));
            }
            display(rows);
        });
    }
    private void setLevel(Level level) {
        if (pendingRequests != 0) return;
        enqueue(api.updateLevel(userId, new LevelRequest(level.getOrdre())), "Canvi de nivell", user -> {
            currentLevel = user.getNivellActual();
            loadUser();
            showLevels();
        });
    }
    private void showRanking() {
        openList("Rànquing");
        enqueue(api.getRanking(), "Rànquing", games -> {
            List<ListAdapter.Row> rows = new ArrayList<>();
            int position = 1;
            for (GameSession game : games) {
                rows.add(new ListAdapter.Row(position++ + ". " + game.getUserId(), game.getPuntuacio() + " punts · " + game.getTempsEmprat() + " s", "", null));
            }
            display(rows);
        });
    }
    private void newGame() {
        enqueue(api.createGame(new GameRequest(userId)), "Partida", game -> textResponses.setText("Partida creada: " + game.getId()));
    }
    private <T> void enqueue(Call<T> call, String label, Consumer<T> success) {
        if (pendingRequests++ == 0) setLoading(true);
        call.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> call, Response<T> response) {
                try {
                    if (isFinishing() || isDestroyed()) return;
                    if (response.isSuccessful() && response.body() != null) success.accept(response.body());
                    else textResponses.setText(label + ": HTTP " + response.code());
                } finally { requestFinished(); }
            }
            @Override public void onFailure(Call<T> call, Throwable error) {
                try {
                    if (!isFinishing() && !isDestroyed()) textResponses.setText(label + ": error de connexió");
                } finally { requestFinished(); }
            }
        });
    }
    private void requestFinished() {
        if (--pendingRequests == 0 && !isFinishing() && !isDestroyed()) setLoading(false);
    }
    private void setLoading(boolean loading) {
        requestProgress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
        for (View action : actions) action.setEnabled(!loading);
        adapter.setEnabled(!loading);
    }
    private void logout() {
        getSharedPreferences("session", MODE_PRIVATE).edit().clear().apply();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
