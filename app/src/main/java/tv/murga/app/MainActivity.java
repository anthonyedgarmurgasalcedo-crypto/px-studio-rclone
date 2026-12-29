package tv.murga.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(8, 11, 20);
    private static final int PANEL = Color.rgb(20, 25, 42);
    private static final int PURPLE = Color.rgb(124, 92, 220);
    private static final String[] LABELS = {"TV EN VIVO", "PERÚ", "PELÍCULAS", "SERIES", "FAVORITOS"};
    private static final String[] SECTIONS = {"live", "peru", "movies", "series", "favorites"};

    private final Handler main = new Handler(Looper.getMainLooper());
    private CatalogRepository repository;
    private LinearLayout root, nav;
    private RecyclerView grid;
    private TextView status, pageTitle;
    private EditText search;
    private ChannelAdapter adapter;
    private List<Channel> current = new ArrayList<>();
    private int selectedSection = 0;
    private ExoPlayer player;
    private PlayerView playerView;
    private boolean inPlayer = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        repository = new CatalogRepository(this);
        buildUi();
        showSection(0, true);
    }

    private void buildUi() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(18), dp(12), dp(18), dp(12));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("MURGA TV", 28, Color.WHITE, true);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(54), 1));
        TextView tagline = text("TELEVISIÓN ABIERTA · CATÁLOGOS GRATUITOS", 12, 0xFF9CA3B8, true);
        header.addView(tagline);
        Button refresh = button("ACTUALIZAR");
        refresh.setOnClickListener(v -> refreshCurrent());
        header.addView(refresh, new LinearLayout.LayoutParams(dp(150), dp(48)));
        root.addView(header);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(-1, 0, 1);
        bodyLp.topMargin = dp(10);
        root.addView(body, bodyLp);

        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.VERTICAL);
        nav.setPadding(dp(6), dp(8), dp(10), dp(8));
        body.addView(nav, new LinearLayout.LayoutParams(dp(205), -1));

        LinearLayout mainPanel = new LinearLayout(this);
        mainPanel.setOrientation(LinearLayout.VERTICAL);
        body.addView(mainPanel, new LinearLayout.LayoutParams(0, -1, 1));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        pageTitle = text("TV EN VIVO", 20, Color.WHITE, true);
        titleRow.addView(pageTitle, new LinearLayout.LayoutParams(0, dp(44), 1));
        mainPanel.addView(titleRow);

        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xFF8A91A5);
        search.setHint("Buscar canal, película o serie…");
        search.setTextSize(16);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackground(round(PANEL, 12));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(-1, dp(48));
        searchLp.bottomMargin = dp(8);
        mainPanel.addView(search, searchLp);

        status = text("Preparando catálogo…", 13, 0xFF9CA3B8, false);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, dp(30));
        mainPanel.addView(status, statusLp);

        grid = new RecyclerView(this);
        grid.setBackgroundColor(Color.TRANSPARENT);
        grid.setFocusable(true);
        grid.setLayoutManager(new GridLayoutManager(this, 3));
        adapter = new ChannelAdapter();
        grid.setAdapter(adapter);
        mainPanel.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView footer = text("Los enlaces proceden de catálogos públicos de terceros. Disponibilidad y derechos dependen de cada emisor.", 10, 0xFF727B91, false);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(footer, new LinearLayout.LayoutParams(-1, dp(24)));

        for (int i = 0; i < LABELS.length; i++) {
            final int index = i;
            Button b = button(LABELS[i]);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setOnClickListener(v -> showSection(index, true));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(54));
            lp.bottomMargin = dp(7);
            nav.addView(b, lp);
        }
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int st, int before, int count) { adapter.filter(s.toString()); }
            @Override public void afterTextChanged(android.text.Editable e) {}
        });
        setContentView(root);
    }

    private void showSection(int index, boolean focusNav) {
        selectedSection = index;
        if (search != null) search.setText("");
        pageTitle.setText(LABELS[index]);
        for (int i=0; i<nav.getChildCount(); i++) {
            Button b=(Button)nav.getChildAt(i);
            b.setBackground(round(i==index ? PURPLE : PANEL, 12));
        }
        if ("favorites".equals(SECTIONS[index])) {
            current = readFavorites();
            adapter.setItems(current);
            status.setText(current.size() + " favoritos guardados en este televisor");
        } else {
            current = repository.cached(SECTIONS[index]);
            adapter.setItems(current);
            status.setText(current.isEmpty() ? "Sin caché todavía. Descargando listas…" : current.size() + " elementos en caché · actualizando fuentes…");
            final String section = SECTIONS[index];
            repository.refresh(section, false, (items, failed) -> main.post(() -> {
                if (!section.equals(SECTIONS[selectedSection])) return;
                current = items;
                adapter.setItems(current);
                status.setText(items.size() + " elementos · " + failed + " fuentes no disponibles");
                if (items.isEmpty()) status.setText("No se recibió catálogo. Comprueba la conexión o pulsa ACTUALIZAR.");
            }));
        }
        if (focusNav && nav.getChildCount() > index) nav.getChildAt(index).requestFocus();
    }

    private void refreshCurrent() {
        if ("favorites".equals(SECTIONS[selectedSection])) {
            current = readFavorites(); adapter.setItems(current);
            status.setText(current.size() + " favoritos guardados");
        } else {
            status.setText("Actualizando fuentes…");
            final String section = SECTIONS[selectedSection];
            repository.refresh(section, true, (items, failed) -> main.post(() -> {
                if (!section.equals(SECTIONS[selectedSection])) return;
                current = items; adapter.setItems(items);
                status.setText(items.size() + " elementos · " + failed + " fuentes no disponibles");
            }));
        }
    }

    private void onItem(Channel c) {
        boolean vod = c.isVod() || selectedSection==2 || selectedSection==3;
        if (!vod) { play(c); return; }
        String message = "";
        if (!c.year.isEmpty()) message += "Año: " + c.year + "\n";
        if (!c.rating.isEmpty()) message += "Calificación: " + c.rating + "\n";
        if (!c.group.isEmpty()) message += "Categoría: " + c.group + "\n";
        message += "Fuente: " + c.source + "\nLicencia declarada: " + c.license;
        if (!c.tier.isEmpty()) message += "\nNivel de fuente: " + c.tier;
        if (!c.plot.isEmpty()) message += "\n\n" + c.plot;
        else message += "\n\nLa lista no proporcionó una sinopsis para este elemento.";
        new AlertDialog.Builder(this)
                .setTitle(c.name)
                .setMessage(message)
                .setPositiveButton("REPRODUCIR", (d,w) -> play(c))
                .setNeutralButton(isFavorite(c) ? "QUITAR FAVORITO" : "AÑADIR FAVORITO", (d,w) -> toggleFavorite(c))
                .setNegativeButton("CERRAR", null)
                .show();
    }

    private void play(Channel c) {
        inPlayer = true;
        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setControllerAutoShow(true);
        playerView.setBackgroundColor(Color.BLACK);
        setContentView(playerView);
        java.util.HashMap<String, String> requestHeaders = new java.util.HashMap<>();
        requestHeaders.put("User-Agent", "MURGA-TV/1.0.1 (Android TV)");
        requestHeaders.putAll(c.headers);
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(requestHeaders.get("User-Agent"))
                .setDefaultRequestProperties(requestHeaders)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(25000);
        player = new ExoPlayer.Builder(this).setMediaSourceFactory(
                new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this)
                        .setDataSourceFactory(http)).build();
        playerView.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override public void onPlayerError(PlaybackException error) {
                Toast.makeText(MainActivity.this, "No se pudo reproducir esta fuente. Puede estar caída o restringida.", Toast.LENGTH_LONG).show();
            }
        });
        player.setMediaItem(MediaItem.fromUri(c.url));
        player.prepare();
        player.play();
    }

    private void exitPlayer() {
        if (player != null) { player.release(); player = null; }
        playerView = null;
        inPlayer = false;
        setContentView(root);
    }

    @Override public void onBackPressed() {
        if (inPlayer) { exitPlayer(); return; }
        super.onBackPressed();
    }

    private void toggleFavorite(Channel c) {
        ArrayList<Channel> list = readFavorites();
        boolean removed = false;
        for (int i=0; i<list.size(); i++) if (list.get(i).url.equals(c.url)) { list.remove(i); removed=true; break; }
        if (!removed) list.add(c);
        JSONArray arr = new JSONArray();
        try {
            for (Channel x : list) {
                JSONObject o = new JSONObject();
                o.put("name",x.name); o.put("url",x.url); o.put("logo",x.logo); o.put("group",x.group);
                o.put("kind",x.kind); o.put("source",x.source); o.put("year",x.year); o.put("rating",x.rating);
                o.put("plot",x.plot); o.put("license",x.license); o.put("tier",x.tier); arr.put(o);
            }
        } catch (Exception ignored) {}
        getSharedPreferences("murga", MODE_PRIVATE).edit().putString("favorites",arr.toString()).apply();
        Toast.makeText(this, removed ? "Favorito eliminado" : "Añadido a favoritos", Toast.LENGTH_SHORT).show();
        if (selectedSection==4) { current=readFavorites(); adapter.setItems(current); }
    }

    private boolean isFavorite(Channel c) {
        for (Channel x : readFavorites()) if (x.url.equals(c.url)) return true;
        return false;
    }

    private ArrayList<Channel> readFavorites() {
        ArrayList<Channel> list = new ArrayList<>();
        String raw = getSharedPreferences("murga", MODE_PRIVATE).getString("favorites","[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i=0;i<a.length();i++) {
                JSONObject o=a.getJSONObject(i); Channel c=new Channel();
                c.name=o.optString("name"); c.url=o.optString("url"); c.logo=o.optString("logo");
                c.group=o.optString("group"); c.kind=o.optString("kind"); c.source=o.optString("source");
                c.year=o.optString("year"); c.rating=o.optString("rating"); c.plot=o.optString("plot");
                c.license=o.optString("license","Sin declarar"); c.tier=o.optString("tier");
                list.add(c);
            }
        } catch (Exception ignored) {}
        return list;
    }

    private class ChannelAdapter extends RecyclerView.Adapter<ChannelHolder> {
        private final ArrayList<Channel> all = new ArrayList<>();
        private final ArrayList<Channel> shown = new ArrayList<>();
        @Override public ChannelHolder onCreateViewHolder(android.view.ViewGroup parent, int type) {
            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14),dp(12),dp(14),dp(12));
            card.setFocusable(true); card.setClickable(true);
            card.setBackground(round(PANEL,14));
            TextView logo = text("▶",28,0xFFB9A4FF,true); logo.setGravity(Gravity.CENTER);
            card.addView(logo,new LinearLayout.LayoutParams(-1,dp(52)));
            TextView title = text("",15,Color.WHITE,true);
            title.setMaxLines(2);
            card.addView(title,new LinearLayout.LayoutParams(-1,dp(42)));
            TextView sub = text("",11,0xFF9CA3B8,false);
            sub.setMaxLines(2);
            card.addView(sub,new LinearLayout.LayoutParams(-1,dp(30)));
            return new ChannelHolder(card,title,sub,logo);
        }
        @Override public void onBindViewHolder(ChannelHolder h,int position) {
            Channel c=shown.get(position);
            h.title.setText(c.name);
            String detail = !c.year.isEmpty() ? c.year : c.group;
            if (!c.source.isEmpty()) detail += (detail.isEmpty()?"":" · ") + c.source;
            h.sub.setText(detail);
            h.logo.setText(c.isVod() ? "▶" : "▣");
            h.itemView.setOnClickListener(v -> onItem(c));
            h.itemView.setOnLongClickListener(v -> { toggleFavorite(c); return true; });
            h.itemView.setOnFocusChangeListener((v,focused) -> {
                v.setScaleX(focused?1.035f:1f); v.setScaleY(focused?1.035f:1f);
                v.setBackground(round(focused?PURPLE:PANEL,14));
            });
        }
        @Override public int getItemCount(){return shown.size();}
        void setItems(List<Channel> items) {
            all.clear(); all.addAll(items); shown.clear(); shown.addAll(items); notifyDataSetChanged();
        }
        void filter(String q) {
            String needle=q==null?"":q.trim().toLowerCase(Locale.ROOT);
            shown.clear();
            for(Channel c:all) if(needle.isEmpty() || c.name.toLowerCase(Locale.ROOT).contains(needle) ||
                    c.group.toLowerCase(Locale.ROOT).contains(needle) || c.country.toLowerCase(Locale.ROOT).contains(needle)) shown.add(c);
            notifyDataSetChanged();
        }
    }

    private static class ChannelHolder extends RecyclerView.ViewHolder {
        final TextView title,sub,logo;
        ChannelHolder(View v,TextView t,TextView s,TextView l){super(v);title=t;sub=s;logo=l;}
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label); b.setTextColor(Color.WHITE); b.setTextSize(13); b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        b.setAllCaps(false); b.setFocusable(true); b.setBackground(round(PANEL,12));
        b.setOnFocusChangeListener((v,focused)-> { if(focused) v.setBackground(round(PURPLE,12)); else {
            int idx=nav==null?-1:nav.indexOfChild(v);
            v.setBackground(round(idx==selectedSection?PURPLE:PANEL,12));
        }});
        return b;
    }
    private TextView text(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private GradientDrawable round(int color,int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    @Override protected void onDestroy() {
        if (player != null) { player.release(); player = null; }
        if (repository != null) repository.shutdown();
        super.onDestroy();
    }

    private int dp(float value){return (int)(value*getResources().getDisplayMetrics().density+0.5f);}
}