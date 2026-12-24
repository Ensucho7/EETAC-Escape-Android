package edu.estudiantat.upc.EETACEscape;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeActivity extends AppCompatActivity {
    private static final String[] FRAGMENTS = {"FRAG_MV", "FRAG_CESA", "FRAG_INFO", "FRAG_ERM", "FRAG_ER"};
    private enum Tab { HOME, SHOP, INVENTORY, RANKING, PROFILE }

    private ApiService api;
    private String userId;
    private TextView textResponses, listTitle, eyebrow, pageTitle, pageLead, chipEcts;
    private LinearLayout extra;
    private ProgressBar requestProgress;
    private NestedScrollView scroll;
    private ListAdapter adapter;
    private final Map<Tab, TextView> tabs = new LinkedHashMap<>();
    private int pendingRequests;
    private boolean sessionValid;
    private Tab current = Tab.HOME;
    private User user;
    private TextView balanceView, deltaView;
    private final Map<String, Item> catalog = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();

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

        ((TextView) findViewById(R.id.brand)).setText(Ui.wordmark(this));
        textResponses = findViewById(R.id.textResponses);
        listTitle = findViewById(R.id.listTitle);
        eyebrow = findViewById(R.id.eyebrow);
        pageTitle = findViewById(R.id.pageTitle);
        pageLead = findViewById(R.id.pageLead);
        chipEcts = findViewById(R.id.chipEcts);
        extra = findViewById(R.id.extra);
        scroll = findViewById(R.id.scroll);
        requestProgress = findViewById(R.id.requestProgress);
        RecyclerView recycler = findViewById(R.id.recyclerList);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ListAdapter();
        recycler.setAdapter(adapter);

        tabs.put(Tab.HOME, findViewById(R.id.tabHome));
        tabs.put(Tab.SHOP, findViewById(R.id.tabShop));
        tabs.put(Tab.INVENTORY, findViewById(R.id.tabInventory));
        tabs.put(Tab.RANKING, findViewById(R.id.tabRanking));
        tabs.put(Tab.PROFILE, findViewById(R.id.tabProfile));
        for (Map.Entry<Tab, TextView> e : tabs.entrySet()) {
            e.getValue().setOnClickListener(v -> { if (sessionValid && pendingRequests == 0) open(e.getKey()); });
        }
        chipEcts.setOnClickListener(v -> { if (sessionValid) open(Tab.SHOP); });
        validateSession();
    }

    /* ---------- Sessió i navegació ---------- */

    private void validateSession() {
        enqueue(api.getUser(userId), "Sessió", u -> {
            if (!userId.equals(u.getId())) { logout(); return; }
            sessionValid = true;
            setUser(u);
            open(Tab.HOME);
        });
    }

    private void setUser(User u) {
        user = u;
        chipEcts.setText(Ui.number(u.getEcts()) + " ECTS");
    }

    private void open(Tab tab) {
        current = tab;
        for (Map.Entry<Tab, TextView> e : tabs.entrySet()) {
            int color = ContextCompat.getColor(this, e.getKey() == tab ? R.color.accent : R.color.muted);
            e.getValue().setTextColor(color);
            TextViewCompat.setCompoundDrawableTintList(e.getValue(), ColorStateList.valueOf(color));
            e.getValue().setSelected(e.getKey() == tab);
        }
        extra.removeAllViews();
        adapter.setRows(new ArrayList<>());
        listTitle.setVisibility(View.GONE);
        pageLead.setVisibility(View.GONE);
        textResponses.setText("");
        scroll.scrollTo(0, 0);
        switch (tab) {
            case HOME: showHome(); break;
            case SHOP: listShop(); break;
            case INVENTORY: showInventory(); break;
            case RANKING: showRanking(); break;
            case PROFILE: showProfile(); break;
        }
    }

    private void header(String label, String title, String lead) {
        eyebrow.setText(label);
        pageTitle.setText(title);
        pageLead.setText(lead == null ? "" : lead);
        pageLead.setVisibility(lead == null ? View.GONE : View.VISIBLE);
    }

    private void display(String title, List<ListAdapter.Row> rows, String empty) {
        listTitle.setText(title == null ? "" : title);
        listTitle.setVisibility(title == null ? View.GONE : View.VISIBLE);
        adapter.setRows(rows);
        textResponses.setText(rows.isEmpty() && empty != null ? empty : "");
    }

    /* ---------- Inici ---------- */

    private void showHome() {
        header(greeting() + ", " + user.getUsername(), "Següent parada:", null);
        enqueue(api.getLevels(), "Nivells", levels -> {
            levels.sort((a, b) -> Integer.compare(a.getOrdre(), b.getOrdre()));
            Level next = null;
            for (Level l : levels) if (l.getOrdre() == user.getNivellActual()) next = l;
            if (next == null && !levels.isEmpty()) next = levels.get(0);
            final Level target = next;
            if (target != null) {
                pageTitle.setText("Següent parada:\n" + Ui.levelCode(target) + ".");
                pageLead.setText(target.getOrdre() == 6
                        ? "Supera " + Ui.levelName(target) + " amb els cinc fragments i escapa de l'EETAC."
                        : "Supera " + Ui.levelName(target) + " i guanyaràs " + target.getRecompensaEcts() + " ECTS i un fragment nou.");
                pageLead.setVisibility(View.VISIBLE);
            }

            LinearLayout actions = row(12);
            actions.setPadding(0, dp(20), 0, 0);
            AppCompatButton play = button("Continua al joc  →", true);
            play.setOnClickListener(v -> newGame());
            actions.addView(play, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            AppCompatButton hints = button("Pistes", false);
            hints.setOnClickListener(v -> { if (target != null) showHints(target); });
            actions.addView(hints);
            AppCompatButton forum = button("Fòrum", false);
            forum.setOnClickListener(v -> showForum());
            actions.addView(forum, weight());
            extra.addView(actions);

            extra.addView(routeCard(levels));
            loadHomeStats();
        });
    }

    private void showForum() {
        extra.removeAllViews();
        header("Comunitat", "Fòrum", "Missatges de la comunitat de l'EETAC Escape.");
        enqueue(api.getForum(), "Fòrum", missatges -> {
            List<ListAdapter.Row> rows = new ArrayList<>();
            for (Foro f : missatges) {
                rows.add(new ListAdapter.Row(f.getUser() + " · " + f.getDate(), f.getMessage(), "", null));
            }
            display("Missatges del fòrum", rows, "Encara no hi ha missatges.");
        });
    }

    private View routeCard(List<Level> levels) {
        LinearLayout card = column(0);
        card.setBackgroundResource(R.drawable.bg_surface);
        card.setPadding(dp(20), dp(20), dp(20), dp(12));
        marginTop(card, 24);

        int done = 0;
        for (Level l : levels) if (l.getOrdre() < user.getNivellActual()) done++;
        LinearLayout head = row(10);
        TextView label = text("La teva ruta", R.style.Label);
        head.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.segBar(this, levels.size(), done));
        head.addView(text(done + "/" + levels.size(), R.style.Label));
        head.setPadding(0, 0, 0, dp(16));
        card.addView(head);

        for (int i = 0; i < levels.size(); i++) {
            Level level = levels.get(i);
            int state = level.getOrdre() < user.getNivellActual() ? StationView.DONE
                    : level.getOrdre() == user.getNivellActual() ? StationView.CURRENT : StationView.LOCKED;
            boolean last = i == levels.size() - 1;
            boolean nextDone = !last && levels.get(i + 1).getOrdre() <= user.getNivellActual();

            LinearLayout stop = row(14);
            stop.setPadding(0, 0, 0, 0);
            stop.setMinimumHeight(dp(60));
            stop.setGravity(Gravity.TOP);
            stop.setBackgroundResource(outValue());
            stop.setOnClickListener(v -> levelOptions(level));
            stop.setContentDescription(Ui.levelName(level));

            FrameLayout mark = new FrameLayout(this);
            if (!last) {
                View line = new View(this);
                line.setBackgroundColor(ContextCompat.getColor(this, nextDone ? R.color.accent : R.color.line));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(6), ViewGroup.LayoutParams.MATCH_PARENT);
                lp.gravity = Gravity.CENTER_HORIZONTAL;
                lp.topMargin = dp(22);
                mark.addView(line, lp);
            }
            StationView station = new StationView(this);
            station.setStation(Ui.levelCode(level), state);
            mark.addView(station, new FrameLayout.LayoutParams(dp(44), dp(44)));
            stop.addView(mark, new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.MATCH_PARENT));

            LinearLayout texts = column(0);
            texts.setPadding(0, dp(4), 0, dp(12));
            TextView code = text(Ui.levelCode(level), R.style.Label);
            if (state != StationView.LOCKED) code.setTextColor(ContextCompat.getColor(this, R.color.accent));
            TextView name = text(Ui.levelName(level), R.style.Body);
            if (state == StationView.LOCKED) name.setTextColor(ContextCompat.getColor(this, R.color.muted));
            texts.addView(code);
            texts.addView(name);
            stop.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            card.addView(stop);
        }
        TextView hint = text("Toca una estació per canviar de nivell o veure'n les pistes.", R.style.Body_Small);
        hint.setPadding(0, dp(4), 0, 0);
        card.addView(hint);
        return card;
    }

    private void loadHomeStats() {
        enqueue(api.getUserGames(userId), "Partides", games -> enqueue(api.getInventory(userId), "Inventari", inventory -> {
            if (current != Tab.HOME) return;
            int fragments = countFragments(inventory);
            int best = 0, time = 0;
            for (GameSession g : games) {
                if (g.isCompletat()) best = Math.max(best, g.getPuntuacio());
                time += g.getTempsEmprat();
            }
            LinearLayout grid = column(12);
            marginTop(grid, 16);
            LinearLayout r1 = row(12), r2 = row(12);
            r1.addView(stat("Saldo", Ui.number(user.getEcts()), "ECTS disponibles"), weight());
            r1.addView(stat("Fragments", fragments + "/5", "Els 5 obren EG"), weight());
            r2.addView(stat("Millor", best > 0 ? Ui.number(best) : "—", best > 0 ? "punts" : "Cap partida acabada"), weight());
            r2.addView(stat("Partides", String.valueOf(games.size()), games.isEmpty() ? "Comença al joc" : Ui.time(time)), weight());
            grid.addView(r1);
            grid.addView(r2);
            extra.addView(grid);
        }));
    }

    private void levelOptions(Level level) {
        if (pendingRequests != 0 || !sessionValid) return;
        boolean isCurrent = level.getOrdre() == user.getNivellActual();
        String[] options = isCurrent ? new String[]{"Consultar pistes"} : new String[]{"Seleccionar nivell", "Consultar pistes"};
        new AlertDialog.Builder(this).setTitle(Ui.levelCode(level) + " · " + Ui.levelName(level))
                .setItems(options, (dialog, which) -> {
                    if (!isCurrent && which == 0) setLevel(level);
                    else showHints(level);
                }).setNegativeButton("Cancel·la", null).show();
    }

    private void setLevel(Level level) {
        enqueue(api.updateLevel(userId, new LevelRequest(level.getOrdre())), "Canvi de nivell", u -> {
            setUser(u);
            open(Tab.HOME);
            textResponses.setText("Nivell canviat a " + Ui.levelName(level) + ".");
        });
    }

    private void showHints(Level level) {
        enqueue(api.getHints(level.getId()), "Pistes", hints -> {
            List<ListAdapter.Row> rows = new ArrayList<>();
            for (Hint hint : hints) rows.add(hintRow(level, hint, false));
            display("Pistes · " + Ui.levelCode(level), rows, "Aquesta assignatura no té pistes.");
            scroll.post(() -> scroll.smoothScrollTo(0, listTitle.getTop()));
        });
    }

    private ListAdapter.Row hintRow(Level level, Hint hint, boolean unlocked) {
        if (unlocked) return new ListAdapter.Row(hint.getText(), "Desbloquejada", "", null, "", "✓");
        return new ListAdapter.Row("Pista amagada", "Costa " + hint.getCost() + " ECTS",
                "Desbloqueja", () -> useHint(level, hint), "", "?");
    }

    private void useHint(Level level, Hint hint) {
        if (pendingRequests != 0) return;
        enqueue(api.useHint(userId, hint.getId()), "Pista", used -> {
            enqueue(api.getUser(userId), "Perfil", this::setUser);
            List<ListAdapter.Row> rows = new ArrayList<>();
            rows.add(hintRow(level, used, true));
            display("Pistes · " + Ui.levelCode(level), rows, null);
            textResponses.setText("Has gastat " + hint.getCost() + " ECTS.");
        });
    }

    private void newGame() {
        if (!sessionValid || pendingRequests != 0) return;
        new AlertDialog.Builder(this).setTitle("Començar joc")
                .setMessage("La connexió amb Unity encara no està disponible.")
                .setPositiveButton("D'acord", null).show();
    }

    /* ---------- Botiga ---------- */

    private void listShop() {
        header("Botiga", "Equipa't abans de la propera classe.", null);
        LinearLayout bal = row(8);
        bal.setGravity(Gravity.BOTTOM);
        marginTop(bal, 20);
        LinearLayout col = column(4);
        col.addView(text("El teu saldo", R.style.Label));
        LinearLayout value = row(6);
        value.setGravity(Gravity.BOTTOM);
        balanceView = text(Ui.number(user.getEcts()), R.style.Number);
        balanceView.setTextSize(30);
        value.addView(balanceView);
        value.addView(text("ECTS", R.style.Label));
        deltaView = text("", R.style.Number);
        deltaView.setTextSize(16);
        deltaView.setAlpha(0f);
        value.addView(deltaView);
        col.addView(value);
        bal.addView(col);
        extra.addView(bal);
        View spacer = new View(this);
        extra.addView(spacer, new LinearLayout.LayoutParams(1, dp(16)));

        enqueue(api.getShopItems(), "Botiga", items -> {
            List<ListAdapter.Row> rows = new ArrayList<>();
            catalog.clear();
            for (Item item : items) {
                catalog.put(item.getId(), item);
                rows.add(new ListAdapter.Row(Ui.itemName(item.getId(), item), Ui.itemDescription(item.getId(), item),
                        "Comprar", () -> buyItem(item), item.getId(), Ui.number(item.getPreu())).card());
            }
            display(null, rows, "No hi ha objectes a la botiga.");
        });
    }

    private void buyItem(Item item) {
        if (pendingRequests != 0) return;
        if (user.getEcts() < item.getPreu()) {
            textResponses.setText("No tens prou ECTS per a " + Ui.itemName(item.getId(), item) + ".");
            return;
        }
        int before = user.getEcts();
        enqueue(api.buyItem(userId, new InventoryRequest(item.getId(), 1)), "Compra", bought ->
                enqueue(api.getUser(userId), "Perfil", u -> {
                    setUser(u);
                    if (balanceView != null) Ui.countTo(balanceView, before, u.getEcts());
                    if (deltaView != null) Ui.floatDelta(deltaView, u.getEcts() - before);
                    achievement("Objecte comprat", Ui.itemName(item.getId(), item) + " · a l'inventari");
                }));
    }

    /* ---------- Inventari ---------- */

    private void showInventory() {
        header("Inventari", "La teva motxilla.", null);
        enqueue(api.getShopItems(), "Objectes", items -> {
            catalog.clear();
            for (Item item : items) catalog.put(item.getId(), item);
            enqueue(api.getInventory(userId), "Inventari", inventory -> {
                extra.removeAllViews();
                extra.addView(fragmentsCard(inventory));
                List<ListAdapter.Row> rows = new ArrayList<>();
                for (InventoryItem entry : inventory) {
                    if (entry.getQuantitat() <= 0 || entry.getItemId().startsWith("FRAG_")) continue;
                    Item info = catalog.get(entry.getItemId());
                    String name = Ui.itemName(entry.getItemId(), info);
                    String detail = "× " + entry.getQuantitat() + (info != null ? " · retorna'l per +" + info.getPreu() + " ECTS" : "");
                    rows.add(new ListAdapter.Row(name, detail, "Retorna", () -> returnItem(entry.getItemId()), entry.getItemId(), ""));
                }
                display("Objectes", rows, "Encara no tens objectes. Passa per la botiga.");
            });
        });
    }

    private View fragmentsCard(List<InventoryItem> inventory) {
        int got = countFragments(inventory);
        LinearLayout card = column(16);
        card.setBackgroundResource(R.drawable.bg_surface);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        marginTop(card, 20);
        LinearLayout head = row(10);
        head.addView(text("Fragments", R.style.Display_S), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.segBar(this, 5, got));
        card.addView(head);

        LinearLayout slots = row(8);
        for (int i = 0; i < FRAGMENTS.length; i++) {
            boolean has = false;
            for (InventoryItem e : inventory) if (FRAGMENTS[i].equals(e.getItemId()) && e.getQuantitat() > 0) has = true;
            LinearLayout slot = column(8);
            slot.setGravity(Gravity.CENTER_HORIZONTAL);
            slot.setPadding(0, dp(14), 0, dp(10));
            slot.setBackgroundResource(has ? R.drawable.bg_slot_got : R.drawable.bg_slot);
            StationView sv = new StationView(this);
            sv.setStation(Ui.STATIONS[i], has ? StationView.DONE : StationView.LOCKED);
            if (!has) sv.setAlpha(0.45f);
            slot.addView(sv, new LinearLayout.LayoutParams(dp(30), dp(30)));
            TextView code = text(Ui.STATIONS[i], R.style.Label);
            code.setGravity(Gravity.CENTER_HORIZONTAL);
            slot.addView(code);
            slot.setContentDescription("Fragment " + Ui.STATIONS[i] + (has ? ": obtingut" : ": pendent"));
            slots.addView(slot, weight());
        }
        card.addView(slots);
        card.addView(text(got == 5 ? "Ja pots obrir EG." : got + "/5 · Reuneix-los tots per obrir EG", R.style.Body_Small));
        return card;
    }

    private void returnItem(String id) {
        if (pendingRequests != 0) return;
        enqueue(api.returnItem(userId, id), "Retorn", item -> {
            enqueue(api.getUser(userId), "Perfil", this::setUser);
            showInventory();
        });
    }

    /* ---------- Rànquing ---------- */

    private void showRanking() {
        header("Rànquing", "Qui ha escapat més ràpid.", null);
        enqueue(api.getRanking(), "Rànquing", games -> {
            Map<String, GameSession> best = new LinkedHashMap<>();
            for (GameSession g : games) if (!best.containsKey(g.getUserId())) best.put(g.getUserId(), g);
            List<GameSession> list = new ArrayList<>(best.values());
            names.put(user.getId(), user.getUsername());
            int[] remaining = {0};
            List<String> missing = new ArrayList<>();
            for (int i = 0; i < Math.min(list.size(), 20); i++) {
                String id = list.get(i).getUserId();
                if (!names.containsKey(id) && !missing.contains(id)) missing.add(id);
            }
            if (missing.isEmpty()) { renderRanking(list); return; }
            remaining[0] = missing.size();
            for (String id : missing) {
                api.getUser(id).enqueue(new Callback<User>() {
                    @Override public void onResponse(Call<User> c, Response<User> r) {
                        if (r.isSuccessful() && r.body() != null) names.put(id, r.body().getUsername());
                        if (--remaining[0] == 0 && !isFinishing()) renderRanking(list);
                    }
                    @Override public void onFailure(Call<User> c, Throwable t) {
                        if (--remaining[0] == 0 && !isFinishing()) renderRanking(list);
                    }
                });
            }
        });
    }

    private String nameOf(String id) {
        String n = names.get(id);
        return n != null ? n : id;
    }

    private void renderRanking(List<GameSession> list) {
        if (current != Tab.RANKING) return;
        extra.removeAllViews();
        if (list.isEmpty()) {
            textResponses.setText("Encara no hi ha partides acabades. Sigues el primer!");
            return;
        }
        LinearLayout podium = row(8);
        podium.setGravity(Gravity.BOTTOM);
        marginTop(podium, 28);
        int[] order = {1, 0, 2};
        int[] heights = {150, 110, 84};
        int[] medals = {R.color.gold, R.color.silver, R.color.bronze};
        for (int place : order) {
            if (place >= list.size()) { podium.addView(new View(this), weight()); continue; }
            GameSession g = list.get(place);
            LinearLayout col = column(8);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView avatar = text(Ui.initial(nameOf(g.getUserId())), R.style.Display_S);
            avatar.setGravity(Gravity.CENTER);
            avatar.setBackgroundResource(place == 0 ? R.drawable.bg_avatar_accent : R.drawable.bg_avatar);
            avatar.setTextColor(ContextCompat.getColor(this, place == 0 ? R.color.on_accent : R.color.bg));
            int size = dp(place == 0 ? 52 : 44);
            col.addView(avatar, new LinearLayout.LayoutParams(size, size));
            TextView n = text(nameOf(g.getUserId()), R.style.Body_Strong);
            n.setSingleLine(true);
            n.setEllipsize(android.text.TextUtils.TruncateAt.END);
            n.setGravity(Gravity.CENTER);
            col.addView(n);
            TextView pts = text(Ui.number(g.getPuntuacio()) + " pts", R.style.Label);
            pts.setTextColor(ContextCompat.getColor(this, medals[place]));
            pts.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(pts);
            TextView block = text(String.valueOf(place + 1), R.style.Display_L);
            block.setTextSize(44);
            block.setGravity(Gravity.CENTER_HORIZONTAL);
            block.setPadding(0, dp(16), 0, 0);
            block.setBackgroundResource(place == 0 ? R.drawable.bg_podium_first : R.drawable.bg_podium);
            if (place == 0) block.setTextColor(ContextCompat.getColor(this, R.color.on_accent));
            col.addView(block, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(heights[place])));
            podium.addView(col, weight());
        }
        extra.addView(podium);

        List<ListAdapter.Row> rows = new ArrayList<>();
        for (int i = 3; i < Math.min(list.size(), 20); i++) {
            GameSession g = list.get(i);
            boolean me = g.getUserId().equals(userId);
            rows.add(new ListAdapter.Row(nameOf(g.getUserId()) + (me ? " (tu)" : ""), Ui.time(g.getTempsEmprat()), "", null, "",
                    String.format(java.util.Locale.ROOT, "%02d", i + 1)).score(Ui.number(g.getPuntuacio())).highlight(me));
        }
        display(rows.isEmpty() ? null : "Classificació", rows, null);
    }

    /* ---------- Perfil ---------- */

    private void showProfile() {
        header("Perfil", "El teu expedient.", null);
        enqueue(api.getUserGames(userId), "Partides", games -> enqueue(api.getInventory(userId), "Inventari", inventory -> {
            if (current != Tab.PROFILE) return;
            int best = 0, time = 0, hints = 0;
            for (GameSession g : games) {
                if (g.isCompletat()) best = Math.max(best, g.getPuntuacio());
                time += g.getTempsEmprat();
                hints += g.getPistesUsades();
            }
            LinearLayout card = column(14);
            card.setBackgroundResource(R.drawable.bg_surface);
            card.setPadding(dp(24), dp(24), dp(24), dp(20));
            marginTop(card, 20);
            LinearLayout who = row(16);
            TextView avatar = text(Ui.initial(user.getUsername()), R.style.Display_M);
            avatar.setGravity(Gravity.CENTER);
            avatar.setBackgroundResource(R.drawable.bg_avatar);
            avatar.setTextColor(ContextCompat.getColor(this, R.color.bg));
            who.addView(avatar, new LinearLayout.LayoutParams(dp(64), dp(64)));
            LinearLayout id = column(4);
            id.addView(text(user.getUsername(), R.style.Display_M));
            if (user.getEmail() != null && !user.getEmail().isEmpty()) id.addView(text(user.getEmail(), R.style.Body_Small));
            TextView chip = text("Nivell " + user.getNivellActual() + " · " + Ui.STATIONS[Math.max(0, Math.min(5, user.getNivellActual() - 1))], R.style.Label);
            chip.setTextColor(ContextCompat.getColor(this, R.color.accent_strong));
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setPadding(dp(10), dp(5), dp(10), dp(5));
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.topMargin = dp(6);
            id.addView(chip, chipLp);
            who.addView(id, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            card.addView(who);
            card.addView(divider());
            card.addView(kv("ECTS", Ui.number(user.getEcts())));
            card.addView(kv("Fragments", countFragments(inventory) + "/5"));
            card.addView(kv("Temps total", Ui.time(time)));
            extra.addView(card);

            LinearLayout stats = row(10);
            marginTop(stats, 12);
            stats.addView(stat("Partides", String.valueOf(games.size()), null), weight());
            stats.addView(stat("Millor", best > 0 ? Ui.number(best) : "—", null), weight());
            stats.addView(stat("Pistes", String.valueOf(hints), null), weight());
            extra.addView(stats);

            AppCompatButton out = button("Tanca la sessió", false);
            out.setOnClickListener(v -> logout());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
            lp.topMargin = dp(16);
            extra.addView(out, lp);

            List<ListAdapter.Row> rows = new ArrayList<>();
            for (int i = games.size() - 1; i >= 0; i--) {
                GameSession g = games.get(i);
                rows.add(new ListAdapter.Row(g.getData(), gameSummary(g), "Detall", () -> showGame(g.getId()), "", g.isCompletat() ? "✓" : "…"));
            }
            display("Historial de partides", rows, "Encara no has jugat cap partida.");
        }));
    }

    private String gameSummary(GameSession game) {
        return (game.isCompletat() ? "Completada" : "En curs") + " · " + Ui.number(game.getPuntuacio())
                + " punts · " + Ui.time(game.getTempsEmprat());
    }

    private void showGame(String id) {
        if (!sessionValid || pendingRequests != 0) return;
        enqueue(api.getGame(id), "Partida", game -> {
            if (!userId.equals(game.getUserId())) {
                textResponses.setText("Partida no disponible");
                return;
            }
            new AlertDialog.Builder(this).setTitle("Partida · " + game.getData())
                    .setMessage(gameSummary(game) + "\nErrors: " + game.getErrors()
                            + "\nPistes usades: " + game.getPistesUsades())
                    .setPositiveButton("Tanca", null).show();
        });
    }

    /* ---------- Peces d'interfície ---------- */

    private int countFragments(List<InventoryItem> inventory) {
        int n = 0;
        for (InventoryItem e : inventory) {
            for (String f : FRAGMENTS) if (f.equals(e.getItemId()) && e.getQuantitat() > 0) n++;
        }
        return n;
    }

    private String greeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h < 13 ? "Bon dia" : h < 20 ? "Bona tarda" : "Bona nit";
    }

    private void achievement(String title, String detail) {
        View toast = findViewById(R.id.toast);
        ((TextView) findViewById(R.id.toastTitle)).setText(title);
        ((TextView) findViewById(R.id.toastDetail)).setText(detail);
        toast.animate().cancel();
        toast.setVisibility(View.VISIBLE);
        toast.setAlpha(0f);
        toast.setTranslationY(dp(16));
        toast.animate().alpha(1f).translationY(0).setDuration(400).withEndAction(() ->
                toast.animate().alpha(0f).translationY(-dp(8)).setStartDelay(3000).setDuration(300)
                        .withEndAction(() -> toast.setVisibility(View.GONE)).start()).start();
    }

    private View stat(String label, String value, String note) {
        LinearLayout box = column(6);
        box.setBackgroundResource(R.drawable.bg_surface_m);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.addView(text(label, R.style.Label));
        TextView v = text(value, R.style.Number);
        v.setSingleLine(true);
        box.addView(v);
        if (note != null) box.addView(text(note, R.style.Body_Small));
        return box;
    }

    private View kv(String key, String value) {
        LinearLayout r = row(8);
        r.addView(text(key, R.style.Body_Small), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.addView(text(value, R.style.Body_Strong));
        return r;
    }

    private View divider() {
        View d = new View(this);
        d.setBackgroundColor(ContextCompat.getColor(this, R.color.line));
        d.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return d;
    }

    private AppCompatButton button(String label, boolean primary) {
        AppCompatButton b = new AppCompatButton(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setBackgroundResource(primary ? R.drawable.btn_primary : R.drawable.btn_ghost);
        TextViewCompat.setTextAppearance(b, R.style.Body_Strong);
        b.setTextColor(ContextCompat.getColor(this, primary ? R.color.on_accent : R.color.ink));
        b.setPadding(dp(18), 0, dp(18), dp(4));
        b.setMinHeight(dp(52));
        b.setMinimumHeight(dp(52));
        return b;
    }

    private TextView text(String value, int style) {
        TextView t = new TextView(this);
        TextViewCompat.setTextAppearance(t, style);
        t.setText(value);
        return t;
    }

    private LinearLayout row(int gapDp) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        if (gapDp > 0) { l.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE); l.setDividerDrawable(gap(gapDp)); }
        return l;
    }

    private LinearLayout column(int gapDp) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        if (gapDp > 0) { l.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE); l.setDividerDrawable(gap(gapDp)); }
        return l;
    }

    private android.graphics.drawable.Drawable gap(int dpSize) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setSize(dp(dpSize), dp(dpSize));
        g.setColor(0x00000000);
        return g;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    private void marginTop(View v, int dpTop) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(dpTop);
        v.setLayoutParams(lp);
    }

    private int outValue() {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        return tv.resourceId;
    }

    private int dp(float v) { return Ui.dp(this, v); }

    /* ---------- Xarxa ---------- */

    private <T> void enqueue(Call<T> call, String label, Consumer<T> success) {
        if (pendingRequests++ == 0) setLoading(true);
        call.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> call, Response<T> response) {
                try {
                    if (isFinishing() || isDestroyed()) return;
                    if (response.isSuccessful() && response.body() != null) success.accept(response.body());
                    else if (response.code() == 401 ||
                            ((label.equals("Sessió") || label.equals("Perfil")) && response.code() == 404)) logout();
                    else if (response.code() == 402) textResponses.setText("No tens prou ECTS.");
                    else textResponses.setText(label + ": error " + response.code());
                } finally { requestFinished(); }
            }
            @Override public void onFailure(Call<T> call, Throwable error) {
                try {
                    if (!isFinishing() && !isDestroyed()) textResponses.setText("No s'ha pogut connectar amb el servidor.");
                } finally { requestFinished(); }
            }
        });
    }
    private void requestFinished() {
        if (--pendingRequests == 0 && !isFinishing() && !isDestroyed()) setLoading(false);
    }
    private void setLoading(boolean loading) {
        requestProgress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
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
