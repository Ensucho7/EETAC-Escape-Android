package edu.estudiantat.upc.EETACEscape;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeActivity extends AppCompatActivity {
    private enum Tab { HOME, SHOP, INVENTORY, RANKING, PROFILE, ECTS }

    private ApiService api;
    private String userId;
    private User user;
    private TextView status, purse, avatar;
    private FrameLayout page;
    private View requestProgress;
    private NestedScrollView scroll;
    private final Map<Tab, TextView> tabs = new LinkedHashMap<>();
    private final Map<String, String> names = new HashMap<>();
    private int pendingRequests;
    private boolean sessionValid;
    private Tab current = Tab.HOME, previous = Tab.HOME;
    private OnBackPressedCallback backFromEcts;
    private CheckoutDialog checkout;

    @Override protected void onCreate(Bundle savedInstanceState) {
        Ui.applyLight(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        SharedPreferences prefs = getSharedPreferences("session", MODE_PRIVATE);
        userId = prefs.getString("userId", "");
        if (userId == null || userId.trim().isEmpty()) { logout(); return; }
        api = RetrofitClient.getApiService();

        page = findViewById(R.id.page);
        status = findViewById(R.id.status);
        purse = findViewById(R.id.purse);
        avatar = findViewById(R.id.avatar);
        scroll = findViewById(R.id.scroll);
        requestProgress = findViewById(R.id.requestProgress);
        Ui.wireSwitch(findViewById(R.id.lightSwitch));

        tabs.put(Tab.HOME, findViewById(R.id.tabHome));
        tabs.put(Tab.SHOP, findViewById(R.id.tabShop));
        tabs.put(Tab.INVENTORY, findViewById(R.id.tabInventory));
        tabs.put(Tab.RANKING, findViewById(R.id.tabRanking));
        tabs.put(Tab.PROFILE, findViewById(R.id.tabProfile));
        for (Map.Entry<Tab, TextView> e : tabs.entrySet()) e.getValue().setOnClickListener(v -> go(e.getKey()));
        purse.setOnClickListener(v -> go(Tab.ECTS));
        avatar.setOnClickListener(v -> go(Tab.PROFILE));
        backFromEcts = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() { go(previous); }
        };
        getOnBackPressedDispatcher().addCallback(this, backFromEcts);
        if (savedInstanceState != null) {
            current = Tab.valueOf(savedInstanceState.getString("tab", Tab.HOME.name()));
            previous = Tab.valueOf(savedInstanceState.getString("previous", Tab.HOME.name()));
        }
        validateSession();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("tab", current.name());
        out.putString("previous", previous.name());
    }

    @Override protected void onDestroy() {
        if (checkout != null) checkout.dismiss();
        super.onDestroy();
    }

    /* ---------- Sessió i navegació ---------- */

    private void validateSession() {
        enqueue(api.getUser(userId), "Sessió", u -> {
            if (!userId.equals(u.getId())) { logout(); return; }
            sessionValid = true;
            setUser(u);
            open(current);
        });
    }

    private void setUser(User u) {
        user = u;
        purse.setText(Ui.number(u.getEcts()) + " ECTS");
        avatar.setText(Ui.initial(u.getUsername()));
    }

    private void go(Tab tab) {
        if (!sessionValid) validateSession();
        else if (pendingRequests == 0) open(tab);
    }

    private void open(Tab tab) {
        if (tab != Tab.ECTS) previous = tab;
        else if (current != Tab.ECTS) previous = current;
        current = tab;
        backFromEcts.setEnabled(tab == Tab.ECTS);
        for (Map.Entry<Tab, TextView> e : tabs.entrySet()) {
            boolean on = e.getKey() == tab;
            int color = color(on ? R.color.field : R.color.on_field);
            e.getValue().setTextColor(color);
            TextViewCompat.setCompoundDrawableTintList(e.getValue(), ColorStateList.valueOf(color));
            e.getValue().setBackgroundResource(on ? R.drawable.bg_nav_on : 0);
            e.getValue().setSelected(on);
        }
        purse.setSelected(tab == Tab.ECTS);
        purse.setTextColor(color(tab == Tab.ECTS ? R.color.field : R.color.on_field));
        status.setVisibility(View.GONE);
        scroll.scrollTo(0, 0);
        switch (tab) {
            case HOME: showHome(); break;
            case SHOP: showShop(); break;
            case INVENTORY: showInventory(); break;
            case RANKING: showRanking(); break;
            case PROFILE: showProfile(); break;
            case ECTS: showEcts(); break;
        }
    }

    private View show(int layout) {
        page.removeAllViews();
        return getLayoutInflater().inflate(layout, page, true);
    }

    /* ---------- Inici: el plànol i la fitxa de l'aula triada ---------- */

    private List<Level> levels = new ArrayList<>();
    private Level selected;
    private ListAdapter<Hint> hints;
    private final Map<String, String> unlocked = new HashMap<>();

    private void showHome() {
        show(R.layout.page_home);
        findViewById(R.id.play).setOnClickListener(v -> newGame());
        ((PlanView) findViewById(R.id.map)).setOnPick(code -> {
            for (Level l : levels) if (Ui.levelCode(l).equals(code)) selectRoom(l);
        });
        findViewById(R.id.goRoom).setOnClickListener(v -> setLevel(selected));
        hints = list(R.id.hints, R.layout.item_hint, (row, hint, i) -> {
            String text = unlocked.get(hint.getId());
            row.text(R.id.hintText, text != null ? text : "Hi ha una pista per a aquesta aula.");
            TextView buy = row.text(R.id.hintBuy, "Compra-la per " + hint.getCost() + " ECTS");
            buy.setVisibility(text != null ? View.GONE : View.VISIBLE);
            buy.setOnClickListener(v -> useHint(hint));
        });
        homeFacts(0, 0, 0, 0);

        enqueue(api.getLevels(), "Aules", list -> {
            if (current != Tab.HOME) return;
            list.sort((a, b) -> Integer.compare(a.getOrdre(), b.getOrdre()));
            levels = list;
            if (levels.isEmpty()) { showStatus("El servidor no té cap aula carregada.", true); return; }
            renderHome();
            selectRoom(currentLevel());
        });
        enqueue(api.getUserGames(userId), "Partides", games -> enqueue(api.getInventory(userId), "Inventari", inventory -> {
            if (current != Tab.HOME) return;
            homeFacts(fragments(inventory).size(), bestScore(games), games.size(), totalTime(games));
        }));
    }

    private void homeFacts(int fragments, int best, int games, int time) {
        facts(Ui.number(user.getEcts()), "ECTS disponibles",
                fragments + " de 5", "Fragments del plànol",
                best > 0 ? Ui.number(best) : "Cap", "Millor puntuació",
                String.valueOf(games), games > 0 ? "Partides, " + Ui.time(time) + " en total" : "Partides");
    }

    private Level currentLevel() {
        for (Level l : levels) if (l.getOrdre() == user.getNivellActual()) return l;
        return levels.get(0);
    }

    private void renderHome() {
        Level here = currentLevel();
        List<String> done = new ArrayList<>();
        for (Level l : levels) if (l.getOrdre() < user.getNivellActual()) done.add(Ui.levelCode(l));
        ((PlanView) findViewById(R.id.map)).setPlayer(Ui.levelCode(here), done);

        SpannableString title = new SpannableString("• Ets a " + Ui.levelCode(here));
        title.setSpan(new DotSpan(color(R.color.you)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView titleView = findViewById(R.id.title);
        titleView.setText(title);
        titleView.setContentDescription("Ets a " + Ui.levelCode(here));
        int left = levels.size() - here.getOrdre();
        ((TextView) findViewById(R.id.lead)).setText(left > 0
                ? user.getUsername() + ", supera " + Ui.levelName(here) + " i et "
                    + (left == 1 ? "quedarà 1 aula" : "quedaran " + left + " aules") + " fins a la sortida."
                : user.getUsername() + ", és l'última aula. Amb els cinc fragments, la porta s'obre.");
    }

    /** Triar una aula només n'ensenya la fitxa; el nivell canvia amb el botó. */
    private void selectRoom(Level level) {
        selected = level;
        String code = Ui.levelCode(level);
        ((PlanView) findViewById(R.id.map)).setSelectedRoom(code);
        boolean here = level.getOrdre() == user.getNivellActual(), done = level.getOrdre() < user.getNivellActual();
        findViewById(R.id.sheet).setVisibility(View.VISIBLE);
        ((StationView) findViewById(R.id.roomMark)).setStation(code, false);
        ((TextView) findViewById(R.id.roomName)).setText(Ui.levelName(level));
        ((TextView) findViewById(R.id.roomState)).setText(here ? "Hi ets ara" : done ? "Superada" : "Pendent");
        ((TextView) findViewById(R.id.roomReward)).setText(Ui.number(level.getRecompensaEcts()) + " ECTS"
                + (level.getOrdre() < 6 ? " i un fragment" : " i la sortida"));
        TextView goRoom = findViewById(R.id.goRoom);
        goRoom.setText("Vés a " + code);
        goRoom.setVisibility(here ? View.GONE : View.VISIBLE);

        hints.setRows(Collections.emptyList());
        View noHints = findViewById(R.id.noHints);
        noHints.setVisibility(View.GONE);
        enqueue(api.getHints(level.getId()), "Pistes", list -> {
            if (current != Tab.HOME || selected != level) return;
            hints.setRows(list);
            noHints.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void setLevel(Level level) {
        if (pendingRequests != 0) return;
        enqueue(api.updateLevel(userId, new LevelRequest(level.getOrdre())), "Canvi d'aula", u -> {
            setUser(u);
            renderHome();
            selectRoom(level);
            showStatus("Ara ets a " + Ui.levelName(level) + ".", false);
        });
    }

    private void useHint(Hint hint) {
        if (pendingRequests != 0) return;
        enqueue(api.useHint(userId, hint.getId()), "Pista", used -> {
            unlocked.put(hint.getId(), used.getText());
            hints.notifyDataSetChanged();
            showStatus("Pista comprada per " + hint.getCost() + " ECTS.", false);
            int before = user.getEcts();
            enqueue(api.getUser(userId), "Perfil", u -> {
                setUser(u);
                LinearLayout facts = findViewById(R.id.facts);
                if (current == Tab.HOME && facts != null) Ui.countTo(facts.findViewById(R.id.factValue), before, u.getEcts(), 500);
            });
        });
    }

    private void newGame() {
        new AlertDialog.Builder(this).setTitle("Començar joc")
                .setMessage("La connexió amb Unity encara no està disponible.")
                .setPositiveButton("D'acord", null).show();
    }

    /* ---------- Botiga: la màquina expenedora ---------- */

    private Item chosen;
    private RecyclerView shelves;

    private void showShop() {
        show(R.layout.page_shop);
        findViewById(R.id.glass).setClipToOutline(true);
        ((TextView) findViewById(R.id.balance)).setText(Ui.number(user.getEcts()));
        TextView recharge = findViewById(R.id.recharge);
        link(recharge);
        recharge.setOnClickListener(v -> go(Tab.ECTS));
        findViewById(R.id.buy).setOnClickListener(v -> buyItem(chosen));
        shelves = findViewById(R.id.shelves);
        chosen = null;
        ListAdapter<Item> adapter = list(R.id.shelves, R.layout.item_shelf, (row, item, i) -> {
            LinearLayout units = row.find(R.id.units);
            for (int n = 0; n < units.getChildCount(); n++) ((ImageView) units.getChildAt(n)).setImageResource(Ui.artFor(item.getId()));
            row.text(R.id.shelfName, Ui.itemName(item.getId(), item));
            row.text(R.id.shelfPrice, Ui.number(item.getPreu()) + " ECTS");
            boolean on = item == chosen;
            row.find(R.id.rail).setBackgroundColor(on ? color(R.color.warn) : 0xFFC9D8D0);
            row.itemView.setSelected(on);
            row.itemView.setTag(item.getId());
            row.itemView.setOnClickListener(v -> choose(item));
        });
        enqueue(api.getShopItems(), "Botiga", items -> {
            if (current != Tab.SHOP) return;
            adapter.setRows(items);
            if (items.isEmpty()) showStatus("La màquina és buida. Torna-hi més tard.", false);
            else choose(items.get(0));
        });
    }

    private void choose(Item item) {
        chosen = item;
        if (shelves.getAdapter() != null) shelves.getAdapter().notifyDataSetChanged();
        ((TextView) findViewById(R.id.productName)).setText(Ui.itemName(item.getId(), item));
        ((TextView) findViewById(R.id.productText)).setText(Ui.itemDescription(item.getId(), item));
        ((TextView) findViewById(R.id.productPrice)).setText(Ui.number(item.getPreu()) + " ECTS");
        findViewById(R.id.buy).setVisibility(View.VISIBLE);
    }

    private void buyItem(Item item) {
        if (pendingRequests != 0 || item == null) return;
        String name = Ui.itemName(item.getId(), item);
        int before = user.getEcts();
        if (before < item.getPreu()) {
            showStatus("Et falten " + (item.getPreu() - before) + " ECTS per comprar " + name + ".", true);
            return;
        }
        enqueue(api.buyItem(userId, new InventoryRequest(item.getId(), 1)), "Compra", bought ->
                enqueue(api.getUser(userId), "Perfil", u -> {
                    setUser(u);
                    showStatus("", false);
                    Ui.countTo(findViewById(R.id.balance), before, u.getEcts(), 500);
                    TextView delta = findViewById(R.id.delta);
                    Ui.floatDelta(delta, u.getEcts() - before);
                    delta.setTextColor(0xFFFF7A80); // la pantalleta sempre és fosca
                    vend(item, () -> toast(name + " comprat", "El tens a l'inventari"));
                }));
    }

    /** El producte cau a la safata i la màquina reposa el forat. */
    private void vend(Item item, Runnable after) {
        View shelf = shelves.findViewWithTag(item.getId());
        if (shelf == null || Ui.animationsOff(this)) { after.run(); return; }
        LinearLayout units = shelf.findViewById(R.id.units);
        View unit = units.getChildAt((int) (Math.random() * units.getChildCount()));
        FrameLayout glass = findViewById(R.id.glass);
        View tray = findViewById(R.id.tray);
        Rect from = new Rect(0, 0, unit.getWidth(), unit.getHeight());
        glass.offsetDescendantRectToMyCoords(unit, from);

        ImageView falling = new ImageView(this);
        falling.setImageResource(Ui.artFor(item.getId()));
        glass.addView(falling, 1, new FrameLayout.LayoutParams(from.width(), from.height()));
        falling.setX(from.left);
        falling.setY(from.top);
        unit.setAlpha(0f);
        falling.animate().scaleX(1.12f).scaleY(1.12f).setDuration(200).withEndAction(() ->
                falling.animate().y(glass.getHeight()).rotation(70).setInterpolator(new AccelerateInterpolator()).setDuration(600)
                        .withEndAction(() -> {
                            glass.removeView(falling);
                            tray.animate().translationY(Ui.dp(this, 5)).setDuration(90)
                                    .withEndAction(() -> tray.animate().translationY(0).setDuration(200).start()).start();
                            unit.setTranslationY(-Ui.dp(this, 24));
                            unit.animate().alpha(1f).translationY(0).setDuration(400).start();
                            after.run();
                        }).start()).start();
    }

    /* ---------- Inventari ---------- */

    private void showInventory() {
        show(R.layout.page_inventory);
        renderFragments(Collections.emptyList());
        TextView empty = findViewById(R.id.empty);
        SpannableString text = new SpannableString("No hi portes res. Compra alguna cosa a la màquina");
        text.setSpan(new android.text.style.UnderlineSpan(), 18, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        empty.setText(text);
        empty.setOnClickListener(v -> go(Tab.SHOP));

        Map<String, Item> catalog = new HashMap<>();
        ListAdapter<InventoryItem> objects = list(R.id.list, R.layout.item_object, (row, entry, i) -> {
            String id = entry.getItemId();
            Item info = catalog.get(id);
            ((ImageView) row.find(R.id.objArt)).setImageResource(Ui.artFor(id));
            row.text(R.id.objName, Ui.itemName(id, info));
            row.text(R.id.objText, Ui.itemDescription(id, info));
            row.text(R.id.objQty, "×" + entry.getQuantitat());
            row.text(R.id.objReturn, info != null ? "Retorna'n un per " + info.getPreu() + " ECTS" : "Retorna'n un")
                    .setOnClickListener(v -> returnItem(id, Ui.itemName(id, info)));
        });
        enqueue(api.getShopItems(), "Objectes", items -> {
            for (Item item : items) catalog.put(item.getId(), item);
            loadInventory(objects);
        });
        returnTo = objects;
    }

    private ListAdapter<InventoryItem> returnTo;

    private void loadInventory(ListAdapter<InventoryItem> objects) {
        enqueue(api.getInventory(userId), "Inventari", inventory -> {
            if (current != Tab.INVENTORY) return;
            renderFragments(fragments(inventory));
            List<InventoryItem> rows = new ArrayList<>();
            for (InventoryItem e : inventory) if (e.getQuantitat() > 0 && !e.getItemId().startsWith("FRAG_")) rows.add(e);
            objects.setRows(rows);
            findViewById(R.id.empty).setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void renderFragments(List<String> got) {
        boolean all = got.size() == 5;
        PlanView map = findViewById(R.id.map);
        map.setFragments(got);
        map.setContentDescription("Plànol amb " + got.size() + " de 5 fragments");
        ((TextView) findViewById(R.id.title)).setText(all ? "El plànol, sencer" : "El plànol, a trossos");
        ((TextView) findViewById(R.id.lead)).setText(all ? "Ja veus el camí. Entra a Expressió gràfica i surt."
                : "Tens " + got.size() + " de 5 fragments. Cada aula que superes n'hi posa un, i amb tots cinc s'obre Expressió gràfica.");
        LinearLayout box = findViewById(R.id.fragments);
        box.removeAllViews();
        for (int i = 0; i < 5; i++) {
            String code = Ui.STATIONS[i];
            boolean has = got.contains(code);
            View row = getLayoutInflater().inflate(R.layout.item_fragment, box, false);
            ((StationView) row.findViewById(R.id.fragMark)).setStation(code, !has);
            ((TextView) row.findViewById(R.id.fragName)).setText(Ui.levelName(code));
            ((TextView) row.findViewById(R.id.fragState)).setText(has ? "El tens" : "Pendent");
            box.addView(row);
        }
    }

    private void returnItem(String id, String name) {
        if (pendingRequests != 0) return;
        enqueue(api.returnItem(userId, id), "Retorn", item -> {
            enqueue(api.getUser(userId), "Perfil", this::setUser);
            loadInventory(returnTo);
            showStatus(name + " retornat.", false);
        });
    }

    /* ---------- Rànquing: registre de sortides ---------- */

    private void showRanking() {
        show(R.layout.page_ranking);
        float[] sizes = {34, 28, 24};
        ListAdapter<GameSession> log = list(R.id.list, R.layout.item_log, (row, g, i) -> {
            boolean me = g.getUserId().equals(userId);
            float size = i < 3 ? sizes[i] : 21;
            String name = names.get(g.getUserId());
            row.text(R.id.logPos, String.valueOf(i + 1)).setTextSize(size);
            TextView who = row.text(R.id.logWho, (name != null ? name : "Jugador") + (me ? " (tu)" : ""));
            who.setTextSize(size);
            who.setTextColor(color(me ? R.color.you : R.color.ink));
            row.text(R.id.logTime, Ui.time(g.getTempsEmprat()));
            TextView score = row.text(R.id.logScore, Ui.number(g.getPuntuacio()));
            score.setTextSize(size);
            score.setTextColor(color(me ? R.color.you : R.color.ink));
        });
        enqueue(api.getRanking(), "Rànquing", games -> {
            if (current != Tab.RANKING) return;
            Map<String, GameSession> best = new LinkedHashMap<>();
            for (GameSession g : games) if (best.size() < 20 && !best.containsKey(g.getUserId())) best.put(g.getUserId(), g);
            List<GameSession> rows = new ArrayList<>(best.values());
            names.put(user.getId(), user.getUsername());
            findViewById(R.id.empty).setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);

            List<String> missing = new ArrayList<>();
            for (String id : best.keySet()) if (!names.containsKey(id)) missing.add(id);
            if (missing.isEmpty()) { log.setRows(rows); return; }
            int[] remaining = {missing.size()};
            for (String id : missing) {
                api.getUser(id).enqueue(new Callback<User>() {
                    @Override public void onResponse(@NonNull Call<User> c, @NonNull Response<User> r) {
                        if (r.isSuccessful() && r.body() != null) names.put(id, r.body().getUsername());
                        if (--remaining[0] == 0) log.setRows(rows);
                    }
                    @Override public void onFailure(@NonNull Call<User> c, @NonNull Throwable t) {
                        if (--remaining[0] == 0) log.setRows(rows);
                    }
                });
            }
        });
    }

    /* ---------- Perfil: el carnet ---------- */

    private void showProfile() {
        show(R.layout.page_profile);
        findViewById(R.id.idcard).setClipToOutline(true);
        ((TextView) findViewById(R.id.cardRoom)).setText("Aula " + Ui.STATIONS[Math.max(0, Math.min(5, user.getNivellActual() - 1))]);
        ((TextView) findViewById(R.id.cardAvatar)).setText(Ui.initial(user.getUsername()));
        ((TextView) findViewById(R.id.cardName)).setText(user.getUsername());
        TextView email = findViewById(R.id.cardEmail);
        email.setText(user.getEmail());
        email.setVisibility(user.getEmail() == null || user.getEmail().isEmpty() ? View.GONE : View.VISIBLE);
        ((BarcodeView) findViewById(R.id.bars)).setUsername(user.getUsername());
        findViewById(R.id.logout).setOnClickListener(v -> logout());
        profileFacts(0, Collections.emptyList());

        ListAdapter<GameSession> table = list(R.id.list, R.layout.item_game, (row, g, i) -> {
            row.text(R.id.gameDate, g.getData() == null ? "Sense data" : g.getData());
            row.text(R.id.gameInfo, (g.isCompletat() ? "Acabada" : "En curs") + ", " + Ui.time(g.getTempsEmprat()) + ", " + errors(g.getErrors()));
            row.text(R.id.gameScore, g.isCompletat() ? Ui.number(g.getPuntuacio()) : "Pendents")
                    .setTextColor(color(g.isCompletat() ? R.color.ink : R.color.muted));
            row.itemView.setOnClickListener(v -> showGame(g.getId()));
        });
        enqueue(api.getUserGames(userId), "Partides", games -> enqueue(api.getInventory(userId), "Inventari", inventory -> {
            if (current != Tab.PROFILE) return;
            profileFacts(fragments(inventory).size(), games);
            List<GameSession> rows = new ArrayList<>(games);
            Collections.reverse(rows);
            table.setRows(rows);
            findViewById(R.id.empty).setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        }));
    }

    private void profileFacts(int fragments, List<GameSession> games) {
        int best = bestScore(games), used = 0;
        for (GameSession g : games) used += g.getPistesUsades();
        facts(Ui.number(user.getEcts()), "ECTS",
                fragments + " de 5", "Fragments",
                best > 0 ? Ui.number(best) : "Cap", "Millor puntuació",
                Ui.time(totalTime(games)), "Temps jugat",
                String.valueOf(used), "Pistes usades");
    }

    private void showGame(String id) {
        if (pendingRequests != 0) return;
        enqueue(api.getGame(id), "Partida", game -> {
            if (!userId.equals(game.getUserId())) { showStatus("Partida no disponible.", true); return; }
            new AlertDialog.Builder(this).setTitle("Partida del " + game.getData())
                    .setMessage((game.isCompletat() ? "Acabada" : "En curs") + "\nPunts: " + Ui.number(game.getPuntuacio())
                            + "\nTemps: " + Ui.time(game.getTempsEmprat()) + "\nErrors: " + game.getErrors()
                            + "\nPistes usades: " + game.getPistesUsades())
                    .setPositiveButton("Tanca", null).show();
        });
    }

    private static String errors(int n) { return n == 1 ? "1 error" : n + " errors"; }

    /* ---------- Paquets d'ECTS (compra simulada) ---------- */

    private void showEcts() {
        show(R.layout.page_ects);
        ((TextView) findViewById(R.id.balance)).setText(Ui.number(user.getEcts()));
        String strong = "El pagament és simulat.";
        SpannableString notice = new SpannableString(strong + " És una demostració per al projecte de DSA: no es cobra res"
                + " ni es demana cap dada bancària. Els ECTS sí que s'afegeixen al compte.");
        notice.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), 0, strong.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ((TextView) findViewById(R.id.notice)).setText(notice);
        ListAdapter<EctsPack> packs = list(R.id.list, R.layout.item_pack, (row, p, i) -> {
            row.text(R.id.packName, p.getNom());
            row.text(R.id.packEcts, Ui.number(p.getEcts()) + " ECTS");
            row.text(R.id.packBonus, "i " + Ui.number(p.getBonus()) + " de regal").setVisibility(p.getBonus() > 0 ? View.VISIBLE : View.GONE);
            row.text(R.id.packPrice, Ui.euros(p.getPreuCentims()));
            TextView buy = row.find(R.id.packBuy);
            buy.setBackgroundResource(p.isDestacat() ? R.drawable.btn_primary : R.drawable.btn_ghost);
            buy.setTextColor(color(p.isDestacat() ? R.color.on_accent : R.color.accent));
            buy.setContentDescription("Compra " + p.getNom() + " per " + Ui.euros(p.getPreuCentims()) + ", pagament simulat");
            buy.setOnClickListener(v -> openCheckout(p));
        });
        enqueue(api.getEctsPacks(), "Paquets", list -> {
            if (current == Tab.ECTS) packs.setRows(list);
        });
    }

    private void openCheckout(EctsPack pack) {
        if (pendingRequests != 0) return;
        int before = user.getEcts();
        checkout = new CheckoutDialog(this, pack);
        checkout.setOnPay(() -> enqueue(api.buyEcts(userId, new EctsPurchaseRequest(pack.getId())), "Compra", receipt -> {
            setUser(receipt.getUser());
            checkout.paid(receipt);
        }, checkout::failed));
        checkout.setOnShop(() -> go(Tab.SHOP));
        checkout.setOnDismissListener(d -> {
            int after = user.getEcts();
            if (after == before || current != Tab.ECTS || isFinishing() || isDestroyed()) return;
            Ui.countTo(findViewById(R.id.balance), before, after, 900);
            Ui.floatDelta(findViewById(R.id.delta), after - before);
            flyCoins();
            toast(Ui.number(after - before) + " ECTS afegits", "Ja els tens al compte");
        });
        checkout.show();
    }

    /** Monedes que volen fins al saldo de la capçalera. */
    private void flyCoins() {
        if (Ui.animationsOff(this)) return;
        FrameLayout root = findViewById(R.id.main);
        View balance = findViewById(R.id.balance);
        int[] origin = new int[2], from = new int[2], to = new int[2];
        root.getLocationInWindow(origin);
        balance.getLocationInWindow(from);
        purse.getLocationInWindow(to);
        int size = Ui.dp(this, 20);
        float tx = to[0] - origin[0] + purse.getWidth() / 2f, ty = to[1] - origin[1] + purse.getHeight() / 2f;
        for (int i = 0; i < 12; i++) {
            View coin = new View(this);
            coin.setBackgroundResource(R.drawable.coin);
            root.addView(coin, new FrameLayout.LayoutParams(size, size));
            // El FrameLayout ja té el padding de les barres del sistema: treballem en coordenades absolutes
            coin.setX(from[0] - origin[0] + (float) Math.random() * balance.getWidth());
            coin.setY(from[1] - origin[1] + (float) Math.random() * balance.getHeight());
            coin.setAlpha(0f);
            coin.animate().alpha(1f).setStartDelay(i * 35L).setDuration(120).withEndAction(() ->
                    coin.animate().x(tx - size / 2f).y(ty - size / 2f).scaleX(.5f).scaleY(.5f).setStartDelay(0)
                            .setInterpolator(new AccelerateInterpolator()).setDuration(700).withEndAction(() -> {
                                root.removeView(coin);
                                purse.setScaleX(1.12f);
                                purse.setScaleY(1.12f);
                                purse.animate().scaleX(1f).scaleY(1f).setDuration(250).start();
                            }).start()).start();
        }
    }

    /* ---------- Peces d'interfície ---------- */

    private <T> ListAdapter<T> list(int id, int layout, ListAdapter.Binder<T> binder) {
        RecyclerView recycler = findViewById(id);
        ListAdapter<T> adapter = new ListAdapter<>(layout, binder);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setItemAnimator(null);
        recycler.setAdapter(adapter);
        return adapter;
    }

    /** Dades de dues en dues entre filets gruixuts: valor, etiqueta, valor, etiqueta… */
    private void facts(String... data) {
        LinearLayout box = findViewById(R.id.facts);
        box.removeAllViews();
        box.addView(rule());
        for (int i = 0; i < data.length; i += 4) {
            LinearLayout row = new LinearLayout(this);
            for (int j = i; j < i + 4; j += 2) {
                View fact = getLayoutInflater().inflate(R.layout.item_fact, row, false);
                if (j < data.length) {
                    ((TextView) fact.findViewById(R.id.factValue)).setText(data[j]);
                    ((TextView) fact.findViewById(R.id.factLabel)).setText(data[j + 1]);
                }
                row.addView(fact);
            }
            box.addView(row);
        }
        box.addView(rule());
    }

    private View rule() {
        View v = new View(this);
        v.setBackgroundColor(color(R.color.ink));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 2)));
        return v;
    }

    private List<String> fragments(List<InventoryItem> inventory) {
        List<String> got = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            for (InventoryItem e : inventory) {
                if (("FRAG_" + Ui.STATIONS[i]).equals(e.getItemId()) && e.getQuantitat() > 0) { got.add(Ui.STATIONS[i]); break; }
            }
        }
        return got;
    }
    private static int bestScore(List<GameSession> games) {
        int best = 0;
        for (GameSession g : games) if (g.isCompletat()) best = Math.max(best, g.getPuntuacio());
        return best;
    }
    private static int totalTime(List<GameSession> games) {
        int time = 0;
        for (GameSession g : games) time += g.getTempsEmprat();
        return time;
    }

    private int color(int id) { return ContextCompat.getColor(this, id); }

    private static void link(TextView view) { view.setPaintFlags(view.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG); }

    private void showStatus(String message, boolean error) {
        // A l'Inici l'avís surt just sota la fitxa; a la resta, al final de la pàgina
        TextView own = page.findViewById(R.id.pageStatus);
        TextView status = own != null ? own : this.status;
        status.setText(message);
        status.setTextColor(color(error ? R.color.stop : R.color.accent));
        status.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        if (!message.isEmpty()) status.post(() ->
                status.requestRectangleOnScreen(new Rect(0, 0, status.getWidth(), status.getHeight() + Ui.dp(this, 24))));
    }

    private void toast(String title, String detail) {
        View toast = findViewById(R.id.toast);
        ((TextView) findViewById(R.id.toastTitle)).setText(title);
        ((TextView) findViewById(R.id.toastDetail)).setText(detail);
        toast.animate().cancel();
        toast.setVisibility(View.VISIBLE);
        toast.setAlpha(0f);
        toast.setTranslationY(Ui.dp(this, 24));
        toast.announceForAccessibility(title + ". " + detail);
        toast.animate().alpha(1f).translationY(0).setStartDelay(0).setDuration(400).withEndAction(() ->
                toast.animate().alpha(0f).translationY(Ui.dp(this, 24)).setStartDelay(3000).setDuration(250)
                        .withEndAction(() -> toast.setVisibility(View.GONE)).start()).start();
    }

    /* ---------- Xarxa ---------- */

    private <T> void enqueue(Call<T> call, String label, Consumer<T> success) { enqueue(call, label, success, null); }

    private <T> void enqueue(Call<T> call, String label, Consumer<T> success, Runnable failure) {
        if (pendingRequests++ == 0) requestProgress.setVisibility(View.VISIBLE);
        call.enqueue(new Callback<T>() {
            @Override public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) {
                try {
                    if (isFinishing() || isDestroyed()) return;
                    if (response.isSuccessful() && response.body() != null) { success.accept(response.body()); return; }
                    if (failure != null) failure.run();
                    if (response.code() == 401 ||
                            ((label.equals("Sessió") || label.equals("Perfil")) && response.code() == 404)) logout();
                    else if (response.code() == 402) showStatus("No tens prou ECTS.", true);
                    else showStatus(label + ": error " + response.code() + ".", true);
                } finally { requestFinished(); }
            }
            @Override public void onFailure(@NonNull Call<T> call, @NonNull Throwable error) {
                try {
                    if (isFinishing() || isDestroyed()) return;
                    if (failure != null) failure.run();
                    showStatus("No s'ha pogut connectar amb el servidor.", true);
                } finally { requestFinished(); }
            }
        });
    }
    private void requestFinished() {
        if (--pendingRequests == 0 && !isFinishing() && !isDestroyed()) requestProgress.setVisibility(View.INVISIBLE);
    }
    private void logout() {
        getSharedPreferences("session", MODE_PRIVATE).edit().clear().apply();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
