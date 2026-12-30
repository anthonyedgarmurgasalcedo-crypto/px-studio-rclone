package tv.murga.app;

import org.json.JSONObject;
import org.json.JSONArray;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Same-Wi-Fi browser remote. A short-lived PIN pairs the iPhone with this TV. */
public final class PhoneRemoteServer implements Closeable {
    public interface Listener {
        JSONObject state();
        JSONObject channels(String query, int offset);
        void command(JSONObject command);
    }

    public static final int PORT = 8765;
    private final Listener listener;
    private final String pin;
    private volatile String token = "";
    private volatile boolean closed = false;
    private volatile String failure = "";
    private volatile ServerSocket serverSocket;
    private final ExecutorService clients = Executors.newFixedThreadPool(4);
    private volatile int failedPairAttempts = 0;
    private volatile long pairBlockedUntilMs = 0L;

    public PhoneRemoteServer(Listener listener) {
        this.listener = listener;
        int number = new SecureRandom().nextInt(900000) + 100000;
        this.pin = String.valueOf(number);
    }

    public void start() {
        Thread t = new Thread(() -> {
            try (ServerSocket server = new ServerSocket()) {
                server.setReuseAddress(true);
                server.bind(new InetSocketAddress(PORT));
                server.setSoTimeout(1000);
                serverSocket = server;
                while (!closed) {
                    try {
                        Socket client = server.accept();
                        clients.execute(() -> handle(client));
                    } catch (SocketTimeoutException ignored) {
                        // Allows a clean shutdown check once per second.
                    }
                }
            } catch (Exception e) {
                if (!closed) failure = e.getClass().getSimpleName() + ": " + e.getMessage();
            }
        }, "murga-phone-remote");
        t.setDaemon(true);
        t.start();
    }

    public String getPin() { return pin; }
    public String getFailure() { return failure; }

    public String getAddresses() {
        ArrayList<String> addresses = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> found = ni.getInetAddresses();
                while (found.hasMoreElements()) {
                    InetAddress address = found.nextElement();
                    if (address instanceof Inet4Address && address.isSiteLocalAddress() && !address.isLoopbackAddress()) {
                        String candidate = address.getHostAddress();
                        if (!addresses.contains(candidate)) addresses.add(candidate);
                    }
                }
            }
        } catch (Exception ignored) {}
        if (addresses.isEmpty()) return "No se detectó una IP Wi-Fi";
        StringBuilder joined = new StringBuilder();
        for (String address : addresses) {
            if (joined.length() > 0) joined.append("\n");
            joined.append(address);
        }
        return joined.toString();
    }

    private void handle(Socket socket) {
        try (Socket client = socket) {
            client.setSoTimeout(5000);
            BufferedInputStream in = new BufferedInputStream(client.getInputStream());
            OutputStream out = client.getOutputStream();
            String request = readLine(in);
            if (request == null || request.trim().isEmpty()) return;
            String[] parts = request.split(" ");
            if (parts.length < 2) { respond(out, 400, "text/plain; charset=utf-8", "Solicitud inválida"); return; }
            String method = parts[0].toUpperCase(Locale.ROOT);
            String target = parts[1];
            String[] targetParts = target.split("\\?", 2);
            String path = targetParts[0];
            Map<String, String> query = new HashMap<>();
            if (targetParts.length > 1) {
                for (String entry : targetParts[1].split("&")) {
                    int equals = entry.indexOf('=');
                    if (equals > 0) {
                        String key = java.net.URLDecoder.decode(entry.substring(0, equals), "UTF-8");
                        String value = java.net.URLDecoder.decode(entry.substring(equals + 1), "UTF-8");
                        query.put(key, value);
                    }
                }
            }
            Map<String, String> headers = new HashMap<>();
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0) headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT), line.substring(colon + 1).trim());
            }
            int length = 0;
            try { length = Integer.parseInt(headers.getOrDefault("content-length", "0")); } catch (Exception ignored) {}
            if (length < 0 || length > 16384) { respond(out, 413, "text/plain; charset=utf-8", "Solicitud demasiado grande"); return; }
            byte[] bodyBytes = new byte[length];
            int read = 0;
            while (read < length) {
                int n = in.read(bodyBytes, read, length - read);
                if (n < 0) break;
                read += n;
            }
            String body = new String(bodyBytes, 0, read, StandardCharsets.UTF_8);

            if ("GET".equals(method) && "/".equals(path)) {
                respond(out, 200, "text/html; charset=utf-8", page());
                return;
            }
            if ("POST".equals(method) && "/api/pair".equals(path)) {
                long now = System.currentTimeMillis();
                if (now < pairBlockedUntilMs) {
                    respond(out, 429, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"Demasiados intentos. Espera un minuto y vuelve a probar.\"}");
                    return;
                }
                JSONObject data = json(body);
                String candidate = data.optString("pin", "");
                if (!constantEquals(pin, candidate)) {
                    failedPairAttempts++;
                    if (failedPairAttempts >= 5) {
                        failedPairAttempts = 0;
                        pairBlockedUntilMs = now + 60000L;
                    }
                    respond(out, 401, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"Código incorrecto\"}");
                    return;
                }
                failedPairAttempts = 0;
                pairBlockedUntilMs = 0L;
                token = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
                respond(out, 200, "application/json; charset=utf-8", new JSONObject().put("ok", true).put("token", token).toString());
                return;
            }
            if ("GET".equals(method) && "/api/health".equals(path)) {
                respond(out, 200, "application/json; charset=utf-8", "{\"ok\":true}");
                return;
            }
            if (token.isEmpty() || !constantEquals(token, headers.getOrDefault("x-murga-token", ""))) {
                respond(out, 401, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"Empareja el celular con el código que aparece en el televisor\"}");
                return;
            }
            if ("GET".equals(method) && "/api/state".equals(path)) {
                JSONObject state = listener.state();
                respond(out, 200, "application/json; charset=utf-8", state == null ? "{}" : state.toString());
            } else if ("GET".equals(method) && "/api/channels".equals(path)) {
                int offset = 0;
                try { offset = Math.max(0, Integer.parseInt(query.getOrDefault("offset", "0"))); } catch (Exception ignored) {}
                JSONObject items = listener.channels(query.getOrDefault("q", ""), offset);
                respond(out, 200, "application/json; charset=utf-8", items == null ? "{}" : items.toString());
            } else if ("POST".equals(method) && "/api/command".equals(path)) {
                listener.command(json(body));
                respond(out, 200, "application/json; charset=utf-8", "{\"ok\":true}");
            } else {
                respond(out, 404, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"Ruta no encontrada\"}");
            }
        } catch (Exception ignored) {
            // A disconnected phone should not stop the TV server.
        }
    }

    private static JSONObject json(String body) {
        try { return new JSONObject(body == null || body.isEmpty() ? "{}" : body); }
        catch (Exception e) { return new JSONObject(); }
    }

    private static String readLine(InputStream in) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c != '\r') bytes.write(c);
            if (bytes.size() > 8192) throw new IllegalArgumentException("Header demasiado largo");
        }
        if (c == -1 && bytes.size() == 0) return null;
        return bytes.toString("UTF-8");
    }

    private static boolean constantEquals(String expected, String actual) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }

    private static void respond(OutputStream out, int status, String mime, String body) throws Exception {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        String reason = status == 200 ? "OK" : status == 400 ? "Bad Request" : status == 401 ? "Unauthorized" :
                status == 404 ? "Not Found" : status == 413 ? "Payload Too Large" : status == 429 ? "Too Many Requests" : "Error";
        String header = "HTTP/1.1 " + status + " " + reason + "\r\n" +
                "Content-Type: " + mime + "\r\n" +
                "Content-Length: " + data.length + "\r\n" +
                "Cache-Control: no-store\r\n" +
                "Connection: close\r\n" +
                "X-Content-Type-Options: nosniff\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.write(data);
        out.flush();
    }

    private static String page() {
        return "<!doctype html><html lang='es'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'><meta name='theme-color' content='#17132b'><title>MURGA TV Remote</title>" +
        "<style>*{box-sizing:border-box}body{margin:0;background:#100e1b;color:#f8f6ff;font:16px system-ui,-apple-system,sans-serif}header{padding:20px;background:linear-gradient(135deg,#32215c,#19152b)}h1{margin:0;font-size:25px}small,.muted{color:#c4bddb}.wrap{max-width:760px;margin:auto;padding:14px}.panel{background:#201b32;border:1px solid #39304f;border-radius:18px;padding:15px;margin:12px 0}.row{display:flex;gap:8px;flex-wrap:wrap}.btn,button,select,input{font:inherit;border:0;border-radius:13px;padding:13px;background:#33294d;color:white}.btn,button{cursor:pointer}.btn.primary{background:#805de2}.btn.soft{background:#3b3550}.btn:active,button:active{transform:scale(.98)}input{width:100%;background:#171326;border:1px solid #54476e}.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:9px}.channel{min-height:74px;text-align:left;background:#312746;border:1px solid #55436f}.channel b{display:block}.channel small{display:block;margin-top:5px}.tabs{display:grid;grid-template-columns:repeat(3,1fr);gap:7px}.tabs button{padding:11px 5px;font-size:13px}.status{font-size:13px;color:#c4bddb}.hidden{display:none!important}.controls button{flex:1;min-width:110px;font-size:15px}.big{padding:17px}.warn{color:#ffcf9e;font-size:12px}</style></head><body><header><h1>💜 MURGA TV</h1><div class='muted'>Control remoto · misma red Wi-Fi</div></header><main class='wrap'><section id='pair' class='panel'><h2>Conectar con tu televisor</h2><p class='muted'>Escribe el código de 6 dígitos que aparece en MURGA TV.</p><input id='pin' inputmode='numeric' maxlength='6' placeholder='Código de emparejamiento'><div class='row' style='margin-top:10px'><button class='primary' onclick='pair()'>Conectar</button></div><p id='pairMsg' class='status'></p></section><section id='remote' class='hidden'><div class='panel'><div id='state' class='status'>Conectando…</div><div class='tabs' style='margin-top:12px'><button onclick=\"section('live')\">En vivo</button><button onclick=\"section('latam')\">LatAm</button><button onclick=\"section('peru')\">Perú</button><button onclick=\"section('news')\">Noticias</button><button onclick=\"section('sports')\">Deportes</button><button onclick=\"section('entertainment')\">Entretenimiento</button><button onclick=\"section('education')\">Educación</button><button onclick=\"section('movies')\">Películas</button><button onclick=\"section('series')\">Series</button><button onclick=\"section('documentary')\">Documentales</button><button onclick=\"section('animation')\">Animación</button><button onclick=\"section('music')\">Música</button><button onclick=\"section('radio')\">Radio</button><button onclick=\"section('quality')\">4K / HD</button><button onclick=\"section('openmedia')\">Video abierto</button><button onclick=\"section('kids')\">Kids 🌈</button><button onclick=\"section('favorites')\">Favoritos</button></div></div><div class='panel'><h3 id='heading'>Canales</h3><input id='search' placeholder='Buscar canal o programa…' oninput='searchChanged()'><div id='channels' class='grid' style='margin-top:12px'></div><p class='status' id='count'></p><button id='more' class='btn soft hidden' onclick='loadMore()'>Cargar más resultados</button></div><div class='panel'><h3>Reproductor</h3><div class='row controls'><button class='big' onclick=\"command('pause')\">⏸ Pausar</button><button class='big' onclick=\"command('resume')\">▶ Continuar</button><button class='big' onclick=\"command('stop')\">■ Salir</button></div><div class='row controls' style='margin-top:9px'><button onclick=\"command('volumeDown')\">－ Volumen</button><button onclick=\"command('volumeUp')\">＋ Volumen</button><button onclick=\"command('refresh')\">↻ Actualizar</button></div></div><p class='warn'>Solo controla el reproductor MURGA TV en esta red local. Los enlaces de terceros conservan sus propias reglas y posibles anuncios.</p><button class='btn soft' onclick='disconnect()'>Desvincular este celular</button></section></main><script>let token=localStorage.getItem('murga-tv-token')||'';let items=[];let current='live';let lastSection='';let total=0;let offset=0;let searchTimer=null;const $=id=>document.getElementById(id);async function api(path,method='GET',body=null){let h={};if(token)h['X-Murga-Token']=token;if(body!==null)h['Content-Type']='application/json';let r=await fetch(path,{method,headers:h,body:body===null?undefined:JSON.stringify(body)});let d=await r.json().catch(()=>({}));if(r.status===401)throw new Error(d.error||'Vuelve a emparejar');if(!r.ok)throw new Error(d.error||('HTTP '+r.status));return d}async function pair(){try{let d=await api('/api/pair','POST',{pin:$('pin').value.trim()});token=d.token;localStorage.setItem('murga-tv-token',token);$('pair').classList.add('hidden');$('remote').classList.remove('hidden');await sync()}catch(e){$('pairMsg').textContent=e.message}}function disconnect(){token='';localStorage.removeItem('murga-tv-token');$('remote').classList.add('hidden');$('pair').classList.remove('hidden');$('pairMsg').textContent='Celular desvinculado.'}async function command(action,extra={}){try{await api('/api/command','POST',{action,...extra});setTimeout(()=>sync(action==='refresh'),250)}catch(e){showError(e)}}async function section(s){current=s;items=[];try{await command('section',{section:s});setTimeout(()=>sync(true),900)}catch(e){showError(e)}}function render(){$('channels').innerHTML='';items.forEach(x=>{let b=document.createElement('button');b.className='channel';let title=document.createElement('b');title.textContent=x.name;let sub=document.createElement('small');sub.textContent=x.group||x.source||'';b.append(title,sub);b.onclick=()=>command('play',{index:x.index});$('channels').append(b)});$('count').textContent=items.length+' de '+total+' elementos';$('more').classList.toggle('hidden',offset>=total||items.length===0)}async function loadChannels(reset=true){if(reset){offset=0;items=[]}try{let a=await api('/api/channels?q='+encodeURIComponent($('search').value)+'&offset='+offset);let rows=a.items||[];items=reset?rows:items.concat(rows);total=a.total||0;offset=items.length;render()}catch(e){showError(e)}}function searchChanged(){clearTimeout(searchTimer);searchTimer=setTimeout(()=>loadChannels(true),350)}async function loadMore(){await loadChannels(false)}async function sync(forceChannels=false){try{let s=await api('/api/state');current=s.section||current;$('state').textContent=(s.sectionLabel||current)+' · '+(s.playingTitle||'Sin reproducción')+' · '+(s.playing?'Reproduciendo':'En espera');$('heading').textContent=s.sectionLabel||'Canales';if(forceChannels||lastSection!==current||items.length===0){lastSection=current;$('search').value='';await loadChannels(true)}$('pair').classList.add('hidden');$('remote').classList.remove('hidden')}catch(e){showError(e)}}function showError(e){$('state').textContent=e.message;if(String(e.message).toLowerCase().includes('empareja')){$('remote').classList.add('hidden');$('pair').classList.remove('hidden')}}if(token){api('/api/state').then(()=>sync()).catch(()=>{token='';localStorage.removeItem('murga-tv-token')})}setInterval(()=>{if(token&&!$('remote').classList.contains('hidden'))sync()},3500);</script></body></html>";
    }

    @Override public void close() {
        closed = true;
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        clients.shutdownNow();
    }
}
