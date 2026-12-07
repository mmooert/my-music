package com.mymusic.app;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;

/** Lets the link reader (NewPipe Extractor) go online. */
final class NpDownloader extends Downloader {
    static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0";

    @Override
    public Response execute(Request request) throws IOException, ReCaptchaException {
        HttpURLConnection c = (HttpURLConnection) new URL(request.url()).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestMethod(request.httpMethod());
        c.setRequestProperty("User-Agent", USER_AGENT);
        for (Map.Entry<String, List<String>> h : request.headers().entrySet()) {
            c.setRequestProperty(h.getKey(), null);
            for (String v : h.getValue()) c.addRequestProperty(h.getKey(), v);
        }
        byte[] data = request.dataToSend();
        if (data != null) {
            c.setDoOutput(true);
            try (OutputStream o = c.getOutputStream()) { o.write(data); }
        }
        int code = c.getResponseCode();
        if (code == 429) {
            c.disconnect();
            throw new ReCaptchaException("YouTube is asking to prove you're human. Try again later.", request.url());
        }
        String body;
        try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
            body = in == null ? "" : read(in);
        } finally {
            c.disconnect();
        }
        Map<String, List<String>> headers = new java.util.HashMap<>();
        for (Map.Entry<String, List<String>> h : c.getHeaderFields().entrySet()) if (h.getKey() != null) headers.put(h.getKey(), h.getValue());
        return new Response(code, c.getResponseMessage(), headers, body, c.getURL().toString());
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toString("UTF-8");
    }
}
