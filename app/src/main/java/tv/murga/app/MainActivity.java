package tv.murga.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.Shader;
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
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ScrollView;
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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(8, 11, 20);
    private static final int PANEL = Color.rgb(20, 25, 42);
    private static final int PURPLE = Color.rgb(124, 92, 220);
    private static final String[] LABELS = {"TV EN VIVO", "LATINOAMÉRICA", "PERÚ", "NOTICIAS", "DEPORTES", "PELÍCULAS", "SERIES", "DOCUMENTALES", "MÚSICA", "KIDS 🌈", "FAVORITOS"};
    private static final String[] SECTIONS = {"live", "latam", "peru", "news", "sports", "movies", "series", "documentary", "music", "kids", "favorites"};

    private final Handler main = new Handler(Looper.getMainLooper());
    private CatalogRepository repository;
    private ArchiveMetadataRepository archiveMetadata;
    private ThumbnailLoader thumbnailLoader;
    private LinearLayout root, nav;
    private ScrollView navScroll;
    private RecyclerView grid;
    private TextView status, pageTitle;
    private EditText search;
    private ChannelAdapter adapter;
    private List<Channel> current = new ArrayList<>();
    private int selectedSection = 0;
    private ExoPlayer player;
    private PlayerView playerView;
    private boolean inPlayer = false;
    private PhoneRemoteServer phoneRemote;
    private String currentPlayingName = "";
    private boolean adProtectionEnabled = true;
    private Button adProtectionButton;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        adProtectionEnabled = AdBlocker.isEnabled(this);
        repository = new CatalogRepository(this);
        archiveMetadata = new ArchiveMetadataRepository(this);
        thumbnailLoader = new ThumbnailLoader();
        buildUi();
        phoneRemote = new PhoneRemoteServer(new PhoneRemoteServer.Listener() {
            @Override public JSONObject state() { return remoteState(); }
            @Override public JSONObject channels(String query, int offset) { return remoteChannels(query, offset); }
            @Override public void command(JSONObject command) { main.post(() -> handleRemoteCommand(command)); }
        });
        phoneRemote.start();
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
        adProtectionButton = button(adProtectionLabel());
        adProtectionButton.setOnClickListener(v -> showAdProtectionDialog());
        header.addView(adProtectionButton, new LinearLayout.LayoutParams(dp(190), dp(48)));
        Button refresh = button("ACTUALIZAR");
        refresh.setOnClickListener(v -> refreshCurrent());
        header.addView(refresh, new LinearLayout.LayoutParams(dp(135), dp(48)));
        Button mobile = button("CONTROL MÓVIL");
        mobile.setOnClickListener(v -> showPhoneRemote());
        header.addView(mobile, new LinearLayout.LayoutParams(dp(160), dp(48)));
        root.addView(header);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(-1, 0, 1);
        bodyLp.topMargin = dp(10);
        root.addView(body, bodyLp);

        navScroll = new ScrollView(this);
        navScroll.setFillViewport(true);
        navScroll.setVerticalScrollBarEnabled(false);
        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.VERTICAL);
        nav.setPadding(dp(6), dp(8), dp(10), dp(8));
        navScroll.addView(nav, new ScrollView.LayoutParams(-1, -2));
        body.addView(navScroll, new LinearLayout.LayoutParams(dp(205), -1));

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
            b.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    focusFirstCard();
                    return true;
                }
                return false;
            });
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
        if (grid != null) grid.setLayoutManager(new GridLayoutManager(this, 3));
        for (int i=0; i<nav.getChildCount(); i++) {
            Button b=(Button)nav.getChildAt(i);
            b.setBackground(round(i==index ? PURPLE : PANEL, 12));
        }
        if ("favorites".equals(SECTIONS[index])) {
            current = readFavorites();
            adapter.setItems(current);
            status.setText(current.size() + " favoritos guardados en este televisor");
        } else {
            loadCatalogSection(SECTIONS[index], false);
        }
        if (focusNav && nav.getChildCount() > index) nav.getChildAt(index).requestFocus();
    }

    private void focusFirstCard() {
        grid.post(() -> {
            RecyclerView.ViewHolder first = grid.findViewHolderForAdapterPosition(0);
            if (first != null) first.itemView.requestFocus();
            else grid.requestFocus();
        });
    }

    private void refreshCurrent() {
        String section = SECTIONS[selectedSection];
        if ("favorites".equals(section)) {
            current = readFavorites();
            adapter.setItems(current);
            status.setText(current.size() + " favoritos guardados en este televisor");
            return;
        }
        loadCatalogSection(section, true);
    }

    private void loadCatalogSection(String section, boolean force) {
        List<Channel> cached = repository.cached(section);
        current = prepareSectionItems(section, cached);
        adapter.setItems("series".equals(section) ? seriesGroups(current) : current);
        status.setText(catalogStatus(section, current.size(), 0, !cached.isEmpty(), false));

        repository.refresh(section, force, (items, failed) -> main.post(() -> {
            if (isFinishing() || isDestroyed() || !section.equals(SECTIONS[selectedSection])) return;
            current = prepareSectionItems(section, items);
            adapter.setItems("series".equals(section) ? seriesGroups(current) : current);
            status.setText(catalogStatus(section, current.size(), failed, false, true));
        }));
    }

    private List<Channel> prepareSectionItems(String section, List<Channel> items) {
        if (!"kids".equals(section)) return new ArrayList<>(items);
        ArrayList<Channel> merged = new ArrayList<>();
        java.util.HashSet<String> urls = new java.util.HashSet<>();
        for (Channel official : KidsCatalog.build()) {
            if (urls.add(official.url)) merged.add(official);
        }
        for (Channel stream : items) {
            if (urls.add(stream.url)) merged.add(stream);
        }
        return merged;
    }

    private String catalogStatus(String section, int count, int failed, boolean cached, boolean refreshed) {
        String label = "kids".equals(section)
                ? "canales infantiles y accesos oficiales"
                : "latam".equals(section) ? "canales de Latinoamérica y en español"
                : "catálogo";
        StringBuilder value = new StringBuilder();
        value.append(count).append(" canales · ").append(label);
        if (cached && !refreshed) value.append(" · mostrando caché mientras actualiza");
        if (failed > 0) value.append(" · ").append(failed).append(" fuentes no disponibles");
        if (count == 0) value.append(" · sin resultados: comprueba internet o actualiza");
        if ("kids".equals(section)) value.append(" · supervisión adulta recomendada; los emisores pueden mostrar anuncios");
        return value.toString();
    }

    private void onItem(Channel c) {
        if ("kids_external".equals(c.kind)) {
            openKidsItem(c);
            return;
        }
        if ("series".equals(SECTIONS[selectedSection])) {
            showSeriesEpisodes(c);
            return;
        }
        boolean vod = c.isVod() || "movies".equals(SECTIONS[selectedSection]);
        if (!vod) { play(c); return; }
        showDetails(c);
    }

    private void showSeriesEpisodes(Channel series) {
        String group = series.group == null ? "" : series.group.trim();
        ArrayList<Channel> episodes = new ArrayList<>();
        if (group.isEmpty()) episodes.add(series);
        else for (Channel episode : current) if (group.equals(episode.group)) episodes.add(episode);

        if (episodes.isEmpty()) {
            Toast.makeText(this, "No se encontraron episodios para esta serie.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[episodes.size()];
        for (int i = 0; i < episodes.size(); i++) {
            Channel episode = episodes.get(i);
            labels[i] = episode.name + (episode.year.isEmpty() ? "" : " · " + episode.year);
        }
        new AlertDialog.Builder(this)
                .setTitle(group.isEmpty() ? series.name : group)
                .setItems(labels, (dialog, which) -> showDetails(episodes.get(which)))
                .setNegativeButton("CERRAR", null)
                .show();
    }

    private void showDetails(Channel c) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(c.name)
                .setMessage(detailsMessage(c, null))
                .setPositiveButton("REPRODUCIR", (d,w) -> play(c))
                .setNeutralButton(isFavorite(c) ? "QUITAR FAVORITO" : "AÑADIR FAVORITO", (d,w) -> toggleFavorite(c))
                .setNegativeButton("CERRAR", null)
                .show();

        if (!c.sourceUrl.isEmpty()) {
            archiveMetadata.fetch(c, metadata -> {
                if (metadata != null && !isFinishing() && !isDestroyed() && dialog.isShowing()) {
                    dialog.setMessage(detailsMessage(c, metadata));
                }
            });
        }
    }

    private String detailsMessage(Channel c, ArchiveMetadataRepository.Metadata metadata) {
        StringBuilder message = new StringBuilder();
        String year = !c.year.isEmpty() ? c.year : (metadata == null ? "" : metadata.date);
        if (!year.isEmpty()) message.append("Año/fecha: ").append(year).append("\n");
        if (!c.rating.isEmpty()) message.append("Calificación: ").append(c.rating).append("\n");
        if (!c.group.isEmpty()) message.append("Categoría: ").append(c.group).append("\n");
        message.append("Fuente del catálogo: ").append(c.source).append("\n");
        message.append("Licencia declarada: ").append(c.license.isEmpty() ? "Sin declarar" : c.license);
        if (!c.tier.isEmpty()) message.append("\nNivel de fuente: ").append(c.tier);
        if (metadata != null) {
            if (!metadata.creator.isEmpty()) message.append("\nAutoría: ").append(metadata.creator);
            if (!metadata.licenseUrl.isEmpty()) message.append("\nLicencia en archivo: ").append(metadata.licenseUrl);
            if (!metadata.subjects.isEmpty()) message.append("\nTemas: ").append(metadata.subjects);
        }
        String description = metadata != null && !metadata.description.isEmpty() ? metadata.description : c.plot;
        if (!description.isEmpty()) message.append("\n\n").append(description);
        else if (!c.sourceUrl.isEmpty()) message.append("\n\nConsultando la ficha del archivo…");
        else message.append("\n\nLa lista no proporcionó una sinopsis para este elemento.");
        if (!c.sourceUrl.isEmpty()) message.append("\n\nRegistro: ").append(c.sourceUrl);
        return message.toString();
    }

    private void play(Channel c) {
        currentPlayingName = c.name;
        inPlayer = true;
        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setControllerAutoShow(true);
        playerView.setBackgroundColor(Color.BLACK);
        setContentView(playerView);
        player = MediaPlayerFactory.create(this, c.headers, adProtectionEnabled);
        playerView.setPlayer(player);
        final boolean[] errorDialogVisible = {false};
        player.addListener(new Player.Listener() {
            @Override public void onPlayerError(PlaybackException error) {
                if (errorDialogVisible[0] || isFinishing() || isDestroyed()) return;
                errorDialogVisible[0] = true;
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("No se pudo reproducir este canal")
                        .setMessage("Código: " + error.getErrorCodeName() +
                                "\n\nLa emisión puede estar temporalmente caída, restringida por región o usar un formato no compatible. Puedes intentar conectarte otra vez.")
                        .setPositiveButton("REINTENTAR", (dialog, which) -> {
                            errorDialogVisible[0] = false;
                            if (player != null) {
                                player.seekToDefaultPosition();
                                player.prepare();
                                player.play();
                            }
                        })
                        .setNegativeButton("VOLVER A CANALES", (dialog, which) -> exitPlayer())
                        .setOnCancelListener(dialog -> errorDialogVisible[0] = false)
                        .show();
            }
        });
        player.setMediaItem(MediaItem.fromUri(c.url));
        player.prepare();
        player.play();
    }

    private void exitPlayer() {
        if (player != null) { player.release(); player = null; }
        currentPlayingName = "";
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
                o.put("country",x.country); o.put("language",x.language);
                o.put("kind",x.kind); o.put("source",x.source); o.put("sourceUrl",x.sourceUrl);
                o.put("year",x.year); o.put("rating",x.rating); o.put("plot",x.plot);
                o.put("license",x.license); o.put("tier",x.tier);
                JSONObject headers = new JSONObject();
                for (Map.Entry<String, String> entry : x.headers.entrySet()) headers.put(entry.getKey(), entry.getValue());
                o.put("headers", headers);
                arr.put(o);
            }
        } catch (Exception ignored) {}
        getSharedPreferences("murga", MODE_PRIVATE).edit().putString("favorites",arr.toString()).apply();
        Toast.makeText(this, removed ? "Favorito eliminado" : "Añadido a favoritos", Toast.LENGTH_SHORT).show();
        if ("favorites".equals(SECTIONS[selectedSection])) { current=readFavorites(); adapter.setItems(current); }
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
                c.group=o.optString("group"); c.country=o.optString("country"); c.language=o.optString("language");
                c.kind=o.optString("kind"); c.source=o.optString("source");
                c.sourceUrl=o.optString("sourceUrl"); c.year=o.optString("year"); c.rating=o.optString("rating");
                c.plot=o.optString("plot"); c.license=o.optString("license","Sin declarar"); c.tier=o.optString("tier");
                JSONObject headers = o.optJSONObject("headers");
                if (headers != null) {
                    java.util.Iterator<String> keys = headers.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        c.headers.put(key, headers.optString(key));
                    }
                }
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
            ImageView logo = new ImageView(MainActivity.this);
            logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            logo.setBackground(round(PANEL, 10));
            card.addView(logo,new LinearLayout.LayoutParams(-1,dp(86)));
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
            h.title.setText("series".equals(SECTIONS[selectedSection]) && !c.group.isEmpty() ? c.group : c.name);
            String detail;
            if ("kids_external".equals(c.kind)) {
                detail = c.group + " · acceso oficial";
                h.logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                h.logo.setBackground(null);
                h.logo.setImageBitmap(createKidsTile(c));
                h.logo.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(112)));
            } else {
                if ("series".equals(SECTIONS[selectedSection])) detail = countEpisodes(c) + " episodios";
                else detail = !c.year.isEmpty() ? c.year : c.group;
                if (!c.country.isEmpty()) detail += (detail.isEmpty()?"":" · ") + c.country;
                if (!c.language.isEmpty()) detail += (detail.isEmpty()?"":" · ") + c.language;
                if (!c.source.isEmpty()) detail += (detail.isEmpty()?"":" · ") + c.source;
                h.logo.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(86)));
                h.logo.setBackground(round(PANEL, 10));
                thumbnailLoader.load(c.logo, h.logo, c.isVod());
            }
            h.sub.setText(detail);
            h.itemView.setOnClickListener(v -> onItem(c));
            h.itemView.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    int adapterPosition = h.getBindingAdapterPosition();
                    if (adapterPosition >= 0 && adapterPosition % 3 == 0 &&
                            selectedSection < nav.getChildCount()) {
                        nav.getChildAt(selectedSection).requestFocus();
                        return true;
                    }
                }
                return false;
            });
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
                    c.group.toLowerCase(Locale.ROOT).contains(needle) || c.country.toLowerCase(Locale.ROOT).contains(needle) ||
                    c.language.toLowerCase(Locale.ROOT).contains(needle) || c.source.toLowerCase(Locale.ROOT).contains(needle)) shown.add(c);
            notifyDataSetChanged();
        }
    }

    private static class ChannelHolder extends RecyclerView.ViewHolder {
        final TextView title,sub;
        final ImageView logo;
        ChannelHolder(View v,TextView t,TextView s,ImageView l){super(v);title=t;sub=s;logo=l;}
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
        if (phoneRemote != null) { phoneRemote.close(); phoneRemote = null; }
        if (repository != null) repository.shutdown();
        if (archiveMetadata != null) archiveMetadata.shutdown();
        if (thumbnailLoader != null) thumbnailLoader.shutdown();
        super.onDestroy();
    }

    private List<Channel> seriesGroups(List<Channel> episodes) {
        LinkedHashMap<String, Channel> groups = new LinkedHashMap<>();
        for (Channel episode : episodes) {
            String group = episode.group == null ? "" : episode.group.trim();
            String key = group.isEmpty() ? "single:" + episode.url : "group:" + group.toLowerCase(Locale.ROOT);
            groups.putIfAbsent(key, episode);
        }
        return new ArrayList<>(groups.values());
    }

    private int countEpisodes(Channel series) {
        if (series.group == null || series.group.trim().isEmpty()) return 1;
        int count = 0;
        for (Channel episode : current) if (series.group.equals(episode.group)) count++;
        return Math.max(1, count);
    }



    private Bitmap createKidsTile(Channel channel) {
        int first = 0xFF7157C8;
        int second = 0xFF242044;
        String emoji = "🌈";
        String name = channel.name == null ? "" : channel.name.toLowerCase(Locale.ROOT);
        if (name.contains("isa")) { first = 0xFFE48DB3; second = 0xFF704D96; emoji = "🧸"; }
        else if (name.contains("roma")) { first = 0xFF4B9BD3; second = 0xFF274879; emoji = "🚗"; }
        else if (name.contains("blippi")) { first = 0xFFED9C48; second = 0xFF245C99; emoji = "🧭"; }
        else if (name.contains("plim")) { first = 0xFFDD76B0; second = 0xFF6956B7; emoji = "🌈"; }

        Bitmap bitmap = Bitmap.createBitmap(560, 220, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, 560, 220, first, second, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(0, 0, 560, 220, 34, 34, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextSize(124);
        canvas.drawText(emoji, 280, 155, paint);
        return bitmap;
    }

    private void openKidsItem(Channel c) {
        new AlertDialog.Builder(this)
                .setTitle(c.name)
                .setMessage(c.plot + "\n\nMURGA TV abre el servicio oficial. YouTube puede mostrar anuncios en su modalidad gratuita; la app no los elimina ni los bloquea.")
                .setPositiveButton("ABRIR CONTENIDO", (d,w) -> {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(c.url))); }
                    catch (Exception e) { Toast.makeText(this, "No hay una aplicación compatible para abrir este enlace.", Toast.LENGTH_LONG).show(); }
                })
                .setNegativeButton("VOLVER", null)
                .show();
    }

    private String adProtectionLabel() {
        return "ANTI-ANUNCIOS: " + (adProtectionEnabled ? "ON" : "OFF");
    }

    private void showAdProtectionDialog() {
        String explanation = "Estado: " + (adProtectionEnabled ? "ACTIVADA" : "DESACTIVADA") +
                "\\n\\nProtege únicamente el reproductor interno de MURGA TV contra solicitudes dirigidas a dominios publicitarios conocidos. La lista de dominios se actualiza desde AdGuard DNS Filter cuando hay conexión." +
                "\\n\\nNo utiliza VPN ni cambia el DNS del televisor. No afecta a otras aplicaciones." +
                "\\n\\nNo puede retirar anuncios insertados dentro del mismo flujo de vídeo ni los anuncios de YouTube o de páginas externas. Si un canal legítimo deja de reproducir, desactiva el filtro y vuelve a abrirlo." +
                "\\n\\nEl cambio se aplica al iniciar el siguiente canal.";
        new AlertDialog.Builder(this)
                .setTitle("PROTECCIÓN DE ANUNCIOS")
                .setMessage(explanation)
                .setPositiveButton(adProtectionEnabled ? "DESACTIVAR" : "ACTIVAR", (dialog, which) -> {
                    adProtectionEnabled = !adProtectionEnabled;
                    AdBlocker.setEnabled(this, adProtectionEnabled);
                    adProtectionButton.setText(adProtectionLabel());
                    if (adProtectionEnabled) AdBlocker.initialize(this);
                    Toast.makeText(this,
                            adProtectionEnabled ? "Protección activada para el próximo canal."
                                    : "Protección desactivada para el próximo canal.",
                            Toast.LENGTH_LONG).show();
                })
                .setNegativeButton("CERRAR", null)
                .show();
    }

    private void showPhoneRemote() {
        if (phoneRemote == null) return;
        StringBuilder message = new StringBuilder();
        message.append("Conecta el iPhone y el televisor a la misma red Wi-Fi.\n\n");
        for (String ip : phoneRemote.getAddresses().split("\\n")) {
            if (!ip.trim().isEmpty()) message.append("http://").append(ip.trim()).append(":")
                    .append(PhoneRemoteServer.PORT).append("\n");
        }
        message.append("\nCódigo de emparejamiento: ").append(phoneRemote.getPin());
        String failure = phoneRemote.getFailure();
        if (!failure.isEmpty()) message.append("\n\nError del servidor: ").append(failure);
        new AlertDialog.Builder(this).setTitle("CONTROL DESDE IPHONE")
                .setMessage(message.toString())
                .setPositiveButton("ENTENDIDO", null).show();
    }

    private JSONObject remoteState() {
        if (Looper.myLooper() == Looper.getMainLooper()) return makeRemoteState();
        final JSONObject[] value = new JSONObject[1];
        CountDownLatch latch = new CountDownLatch(1);
        main.post(() -> { value[0] = makeRemoteState(); latch.countDown(); });
        try { latch.await(3, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return value[0] == null ? new JSONObject() : value[0];
    }

    private JSONObject makeRemoteState() {
        JSONObject value = new JSONObject();
        try {
            value.put("section", SECTIONS[selectedSection]);
            value.put("sectionLabel", LABELS[selectedSection]);
            value.put("playingTitle", currentPlayingName);
            value.put("playing", player != null && player.isPlaying());
        } catch (Exception ignored) {}
        return value;
    }

    private JSONObject remoteChannels(String query, int offset) {
        if (Looper.myLooper() == Looper.getMainLooper()) return makeRemoteChannels(query, offset);
        final JSONObject[] value = new JSONObject[1];
        CountDownLatch latch = new CountDownLatch(1);
        main.post(() -> { value[0] = makeRemoteChannels(query, offset); latch.countDown(); });
        try { latch.await(3, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return value[0] == null ? new JSONObject() : value[0];
    }

    private JSONObject makeRemoteChannels(String query, int offset) {
        JSONArray rows = new JSONArray();
        List<Channel> visible = visibleRemoteItems();
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        ArrayList<Channel> filtered = new ArrayList<>();
        for (Channel c : visible) {
            String name = c.name == null ? "" : c.name.toLowerCase(Locale.ROOT);
            String group = c.group == null ? "" : c.group.toLowerCase(Locale.ROOT);
            if (needle.isEmpty() || name.contains(needle) || group.contains(needle)) filtered.add(c);
        }
        int safeOffset = Math.max(0, Math.min(offset, filtered.size()));
        int end = Math.min(filtered.size(), safeOffset + 60);
        for (int i = safeOffset; i < end; i++) {
            Channel c = filtered.get(i);
            JSONObject item = new JSONObject();
            try {
                item.put("index", visible.indexOf(c));
                item.put("name", c.name);
                item.put("group", c.group);
                item.put("source", c.source);
                rows.put(item);
            } catch (Exception ignored) {}
        }
        JSONObject wrapper = new JSONObject();
        try {
            wrapper.put("items", rows);
            wrapper.put("total", filtered.size());
            wrapper.put("offset", safeOffset);
        } catch (Exception ignored) {}
        return wrapper;
    }

    private List<Channel> visibleRemoteItems() {
        return "series".equals(SECTIONS[selectedSection]) ? seriesGroups(current) : new ArrayList<>(current);
    }

    private void handleRemoteCommand(JSONObject command) {
        String action = command.optString("action", "");
        switch (action) {
            case "section": {
                String section = command.optString("section", "");
                for (int i = 0; i < SECTIONS.length; i++) {
                    if (SECTIONS[i].equals(section)) { showSection(i, false); return; }
                }
                break;
            }
            case "play": {
                int index = command.optInt("index", -1);
                List<Channel> items = visibleRemoteItems();
                if (index >= 0 && index < items.size()) onItem(items.get(index));
                break;
            }
            case "pause":
                if (player != null) player.pause();
                break;
            case "resume":
                if (player != null) player.play();
                break;
            case "stop":
                if (inPlayer) exitPlayer();
                break;
            case "volumeUp":
            case "volumeDown": {
                AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
                if (audio != null) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                        "volumeUp".equals(action) ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI);
                break;
            }
            case "refresh":
                refreshCurrent();
                break;
            default:
                Toast.makeText(this, "Acción remota no reconocida.", Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(float value){return (int)(value*getResources().getDisplayMetrics().density+0.5f);}
}