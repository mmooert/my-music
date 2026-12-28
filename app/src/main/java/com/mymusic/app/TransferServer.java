package com.mymusic.app;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lets your laptop fetch your songs over your own Wi-Fi: no account and nothing on the internet.
 * It only answers someone who has your transfer key, and it can only read the songs My Music shows.
 */
final class TransferServer {
    static final int PORT = 47800;
    static final String ABC = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"; // no I, L, O, U: easy to mix up

    static final class Item { long id, size, added; int fav; /* 0 = not a favorite, 1 = your oldest favorite, 2 the next… */ String name, style; }

    interface Source {
        List<Item> items() throws Exception;
        InputStream open(long id) throws Exception; // null = not one of the songs
    }

    final String phone, phoneId;
    final int secret; // 28 bits
    final Source source;
    private ServerSocket server;
    private ExecutorService pool;
    private int wrong = 0;
    private long blockedUntil = 0;
    /** When a laptop with the right key last fetched something. */
    volatile long lastUsed = 0;

    TransferServer(String phone, String phoneId, int secret, Source source) {
        this.phone = phone; this.phoneId = phoneId; this.secret = secret & 0xFFFFFFF; this.source = source;
    }

    synchronized void start() throws IOException {
        if (server != null) return;
        ServerSocket s = new ServerSocket();
        s.setReuseAddress(true);
        try { s.bind(new java.net.InetSocketAddress(PORT)); } catch (IOException e) { s.close(); throw e; }
        ExecutorService p = Executors.newFixedThreadPool(6);
        server = s;
        pool = p;
        Thread t = new Thread(() -> {
            while (!s.isClosed()) {
                try { Socket c = s.accept(); p.execute(() -> handle(c)); }
                catch (Exception e) { if (s.isClosed()) return; }
            }
        }, "transfer");
        t.setDaemon(true);
        t.start();
    }

    synchronized void stop() {
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        if (pool != null) pool.shutdownNow();
        server = null;
        pool = null;
    }

    // ---------- the key: this phone's address on your Wi-Fi + the secret, as 12 letters and numbers ----------
    static String key(int ip, int secret) {
        long v = ((ip & 0xFFFFFFFFL) << 28) | (secret & 0xFFFFFFF);
        StringBuilder b = new StringBuilder();
        for (int i = 11; i >= 0; i--) { b.append(ABC.charAt((int) (v >> (i * 5)) & 31)); if (i % 4 == 0 && i > 0) b.append('-'); }
        return b.toString();
    }

    /** This phone's address on the Wi-Fi, 0 = not on Wi-Fi. */
    static int wifiAddress() {
        int found = 0;
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                String nm = n.getName();
                if (nm.startsWith("rmnet") || nm.startsWith("ccmni") || nm.startsWith("tun") || nm.startsWith("ppp")) continue; // mobile data, VPN
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    byte[] b = a.getAddress();
                    int v = (b[0] & 255) << 24 | (b[1] & 255) << 16 | (b[2] & 255) << 8 | (b[3] & 255);
                    if (nm.startsWith("wlan")) return v;
                    found = v;
                }
            }
        } catch (Exception ignored) { }
        return found;
    }

    // ---------- answering the laptop ----------
    private void handle(Socket c) {
        try (Socket sock = c) {
            sock.setSoTimeout(15000);
            InputStream in = new BufferedInputStream(sock.getInputStream());
            OutputStream out = sock.getOutputStream();
            String first = line(in);
            int left = 60;
            for (String h = line(in); h != null && !h.isEmpty() && left-- > 0; h = line(in)) { /* the other lines don't matter */ }
            String[] p = first == null ? new String[0] : first.split(" ");
            if (p.length < 2) return;
            if (p[0].equals("OPTIONS")) { head(out, "204 No Content", "text/plain", 0); return; }
            if (!p[0].equals("GET")) { text(out, "405 Method Not Allowed", "{}"); return; }
            int q = p[1].indexOf('?');
            String path = q < 0 ? p[1] : p[1].substring(0, q), query = q < 0 ? "" : p[1].substring(q + 1);
            if (path.equals("/hello")) { text(out, "200 OK", "{\"app\":\"mymusic\",\"id\":" + json(phoneId) + "}"); return; }
            synchronized (this) {
                if (System.currentTimeMillis() < blockedUntil) { text(out, "429 Too Many Requests", "{}"); return; }
                if (!String.valueOf(secret).equals(param(query, "k"))) {
                    if (++wrong >= 10) { wrong = 0; blockedUntil = System.currentTimeMillis() + 60000; } // no guessing
                    text(out, "403 Forbidden", "{}");
                    return;
                }
                wrong = 0;
                lastUsed = System.currentTimeMillis();
            }
            if (path.equals("/list")) {
                StringBuilder b = new StringBuilder("{\"phone\":" + json(phone) + ",\"id\":" + json(phoneId) + ",\"songs\":[");
                boolean comma = false;
                for (Item i : source.items()) {
                    if (comma) b.append(',');
                    comma = true;
                    b.append("{\"id\":").append(i.id).append(",\"size\":").append(i.size).append(",\"added\":").append(i.added).append(",\"fav\":").append(i.fav)
                            .append(",\"name\":").append(json(i.name)).append(",\"style\":").append(json(i.style)).append('}');
                }
                text(out, "200 OK", b.append("]}").toString());
            } else if (path.equals("/song")) {
                long id;
                try { id = Long.parseLong(param(query, "id")); } catch (Exception e) { text(out, "400 Bad Request", "{}"); return; }
                InputStream song = null;
                try { song = source.open(id); } catch (Exception ignored) { }
                if (song == null) { text(out, "404 Not Found", "{}"); return; }
                try (InputStream s = song) {
                    head(out, "200 OK", "application/octet-stream", -1);
                    byte[] buf = new byte[65536];
                    for (int n; (n = s.read(buf)) > 0; ) { out.write(buf, 0, n); lastUsed = System.currentTimeMillis(); }
                    out.flush();
                }
            } else text(out, "404 Not Found", "{}");
        } catch (Exception ignored) { /* the laptop went away */ }
    }

    private static void head(OutputStream out, String status, String type, long len) throws IOException {
        out.write(("HTTP/1.1 " + status + "\r\nContent-Type: " + type + "\r\n" + (len >= 0 ? "Content-Length: " + len + "\r\n" : "")
                + "Connection: close\r\nCache-Control: no-store\r\nAccess-Control-Allow-Origin: *\r\n"
                + "Access-Control-Allow-Private-Network: true\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
    }

    private static void text(OutputStream out, String status, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        head(out, status, "application/json; charset=utf-8", b.length);
        out.write(b);
        out.flush();
    }

    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (int c; (c = in.read()) >= 0; ) {
            if (c == '\n') return b.toString("UTF-8").trim();
            if (b.size() > 8192) return null;
            b.write(c);
        }
        return b.size() == 0 ? null : b.toString("UTF-8").trim();
    }

    private static String param(String query, String name) throws IOException {
        for (String s : query.split("&")) if (s.startsWith(name + "=")) return URLDecoder.decode(s.substring(name.length() + 1), "UTF-8");
        return "";
    }

    static String json(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : (s == null ? "" : s).toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32 || Character.isSurrogate(c) || c == 0x2028 || c == 0x2029) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }
}
