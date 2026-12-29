package tv.murga.app;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

/** Exercises the local phone pairing, authenticated state and command endpoints. */
@RunWith(AndroidJUnit4.class)
public class PhoneRemoteServerTest {
    @Test public void pairsAndAcceptsAuthenticatedCommands() throws Exception {
        CountDownLatch commandReceived = new CountDownLatch(1);
        AtomicReference<String> action = new AtomicReference<>("");
        PhoneRemoteServer server = new PhoneRemoteServer(new PhoneRemoteServer.Listener() {
            @Override public JSONObject state() {
                JSONObject value = new JSONObject();
                try { value.put("section", "live"); value.put("playing", false); }
                catch (Exception ignored) {}
                return value;
            }
            @Override public JSONObject channels(String query, int offset) {
                JSONObject value = new JSONObject();
                try { value.put("items", new JSONArray()); value.put("total", 0); }
                catch (Exception ignored) {}
                return value;
            }
            @Override public void command(JSONObject command) {
                action.set(command.optString("action"));
                commandReceived.countDown();
            }
        });
        server.start();
        try {
            String health = null;
            for (int i = 0; i < 30 && health == null; i++) {
                try { health = request("/api/health", "GET", null, null); }
                catch (Exception ignored) { Thread.sleep(150); }
            }
            assertNotNull("Local remote server did not start", health);
            assertTrue(health.contains("\"ok\":true"));

            JSONObject pair = new JSONObject().put("pin", server.getPin());
            JSONObject paired = new JSONObject(request("/api/pair", "POST", pair.toString(), null));
            String token = paired.getString("token");
            assertFalse(token.isEmpty());

            String state = request("/api/state", "GET", null, token);
            assertTrue(state.contains("\"section\":\"live\""));

            String channels = request("/api/channels?q=kids&offset=0", "GET", null, token);
            assertTrue(channels.contains("\"total\":0"));

            request("/api/command", "POST", new JSONObject().put("action", "pause").toString(), token);
            assertTrue("Remote command did not reach the app listener",
                    commandReceived.await(3, TimeUnit.SECONDS));
            assertEquals("pause", action.get());
        } finally {
            server.close();
        }
    }

    private static String request(String path, String method, String body, String token) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL("http://127.0.0.1:" +
                PhoneRemoteServer.PORT + path).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        if (token != null) connection.setRequestProperty("X-Murga-Token", token);
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = body.getBytes("UTF-8");
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
        }
        int code = connection.getResponseCode();
        InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toString("UTF-8");
        } finally {
            connection.disconnect();
        }
    }
}
