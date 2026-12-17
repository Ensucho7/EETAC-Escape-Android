package edu.estudiantat.upc.EETACEscape;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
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
    private TextView textUser, textResponses, listTitle;
    private ProgressBar requestProgress;
    private ListAdapter adapter;
    private View[] actions;
    private int pendingRequests;
    private int currentLevel;
    private boolean sessionValid;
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
        if (userId == null || userId.trim().isEmpty()) { logout(); return; }
        api = RetrofitClient.getApiService();
        textUser = findViewById(R.id.textUser);
        textResponses = findViewById(R.id.textResponses);
        listTitle = findViewById(R.id.listTitle);
        requestProgress = findViewById(R.id.requestProgress);
        RecyclerView recycler = findViewById(R.id.recyclerList);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ListAdapter();
        recycler.setAdapter(adapter);
        actions = new View[]{findViewById(R.id.buttonListShop), findViewById(R.id.buttonInventory),
                findViewById(R.id.buttonLevels), findViewById(R.id.buttonRanking), findViewById(R.id.buttonNewGame), findViewById(R.id.buttonHistory)};
        actions[0].setOnClickListener(v -> listShop());
        actions[1].setOnClickListener(v -> showInventory());
        actions[2].setOnClickListener(v -> showLevels());
        actions[3].setOnClickListener(v -> showRanking());
        actions[4].setOnClickListener(v -> newGame());
        actions[5].setOnClickListener(v -> showHistory());
        findViewById(R.id.buttonFAQs).setOnClickListener(v -> startActivity(new Intent(this, FAQActivity.class)));
        findViewById(R.id.buttonLogout).setOnClickListener(v -> logout());
        validateSession();
    }

    private void validateSession() {
        enqueue(api.getUser(userId), "Sessió", user -> {
            if (!userId.equals(user.getId())) { logout(); return; }
            sessionValid = true;
            showUser(user);
            listShop();
        });
    }
    private void showUser(User user) {
        currentLevel = user.getNivellActual();
        textUser.setText(user.getUsername() + "\n◈ " + user.getEcts() + " ECTS     ·     Nivell " + currentLevel + " / 6");
    }
    private void loadUser() {
        enqueue(api.getUser(userId), "Perfil", user -> {
            showUser(user);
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
                rows.add(new ListAdapter.Row(item.getNom(), item.getDescripcio() + "\n" + item.getPreu() + " ECTS", "Comprar", () -> buyItem(item.getId()), item.getId(), ""));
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
                    rows.add(new ListAdapter.Row(name, "Quantitat: " + item.getQuantitat(), "Retornar", () -> returnItem(item.getItemId()), item.getItemId(), ""));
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
                rows.add(new ListAdapter.Row(level.getOrdre() + ". " + level.getNom(), detail, "Opcions", () -> levelOptions(level), "", level.getOrdre() == currentLevel ? "↗" : String.valueOf(level.getOrdre())));
            }
            display(rows);
        });
    }
    private void levelOptions(Level level) {
        if (pendingRequests != 0 || !sessionValid) return;
        new AlertDialog.Builder(this).setTitle(level.getNom())
                .setItems(new String[]{"Seleccionar nivell", "Consultar pistes"}, (dialog, which) -> {
                    if (which == 0) setLevel(level);
                    else showHints(level);
                }).setNegativeButton("Cancel·lar", null).show();
    }
    private void showHints(Level level) {
        openList("Pistes: " + level.getNom());
        enqueue(api.getHints(level.getId()), "Pistes", hints -> {
            List<ListAdapter.Row> rows = new ArrayList<>();
            for (Hint hint : hints) {
                rows.add(new ListAdapter.Row(hint.getText(), "Cost: " + hint.getCost() + " ECTS", "", null, "PISTA", ""));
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
                rows.add(new ListAdapter.Row(position + ". " + game.getUserId(), game.getPuntuacio() + " punts · " + game.getTempsEmprat() + " s", "", null, "", position <= 3 ? "★ " + position : String.valueOf(position)));
                position++;
            }
            display(rows);
        });
    }
    private void showHistory() {
        openList("Les meves partides");
        enqueue(api.getUserGames(userId), "Partides", games -> {
            List<ListAdapter.Row> rows = new ArrayList<>();
            for (GameSession game : games) {
                rows.add(new ListAdapter.Row(game.getData(), gameSummary(game), "Detall", () -> showGame(game.getId())));
            }
            display(rows);
        });
    }
    private String gameSummary(GameSession game) {
        return (game.isCompletat() ? "Completada" : "En curs") + " · " + game.getPuntuacio()
                + " punts · " + game.getTempsEmprat() + " s";
    }
    private void showGame(String id) {
        if (!sessionValid || pendingRequests != 0) return;
        enqueue(api.getGame(id), "Partida", game -> {
            if (!userId.equals(game.getUserId())) {
                textResponses.setText("Partida no disponible");
                return;
            }
            new AlertDialog.Builder(this).setTitle("Partida: " + game.getData())
                    .setMessage(gameSummary(game) + "\nErrors: " + game.getErrors()
                            + "\nPistes usades: " + game.getPistesUsades())
                    .setPositiveButton("Tancar", null).show();
        });
    }
    private void newGame() {
        if (!sessionValid || pendingRequests != 0) return;
        new AlertDialog.Builder(this).setTitle("Començar joc")
                .setMessage("La connexió amb Unity encara no està disponible.")
                .setPositiveButton("D'acord", null).show();
    }
    private <T> void enqueue(Call<T> call, String label, Consumer<T> success) {
        if (pendingRequests++ == 0) setLoading(true);
        call.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> call, Response<T> response) {
                try {
                    if (isFinishing() || isDestroyed()) return;
                    if (response.isSuccessful() && response.body() != null) success.accept(response.body());
                    else if (response.code() == 401 ||
                            ((label.equals("Sessió") || label.equals("Perfil")) && response.code() == 404)) logout();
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
        for (View action : actions) action.setEnabled(!loading && sessionValid);
        adapter.setEnabled(!loading && sessionValid);
    }
    private void logout() {
        getSharedPreferences("session", MODE_PRIVATE).edit().clear().apply();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
