package org.jmgo.remote;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Minimal HTTP/1.1 request reader: request line, Content-Length and a small UTF-8 body. */
public final class HttpRequest {
    static final int MAX_HEADER_BYTES = 8 * 1024;
    static final int MAX_BODY_BYTES = 4 * 1024;

    private final String method;
    private final String path;
    private final Map<String, String> query;
    private final String body;

    private HttpRequest(String method, String path, Map<String, String> query, String body) {
        this.method = method;
        this.path = path;
        this.query = query;
        this.body = body;
    }

    public String method() { return method; }
    public String path() { return path; }
    public String body() { return body; }
    public String queryParam(String name) { return query.get(name); }

    /** Returns null when the bytes are not a request this server is willing to handle. */
    public static HttpRequest read(InputStream input) throws IOException {
        String head = readHead(input);
        if (head == null) return null;
        String[] lines = head.split("\r\n");
        String[] requestLine = lines[0].split(" ");
        if (requestLine.length != 3) return null;
        String method = requestLine[0];
        if (!method.equals("GET") && !method.equals("POST")) return null;

        int contentLength = 0;
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon <= 0) continue;
            if (lines[i].substring(0, colon).trim().toLowerCase(Locale.ROOT).equals("content-length")) {
                try {
                    contentLength = Integer.parseInt(lines[i].substring(colon + 1).trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        if (contentLength < 0 || contentLength > MAX_BODY_BYTES) return null;

        byte[] bodyBytes = new byte[contentLength];
        int offset = 0;
        while (offset < contentLength) {
            int count = input.read(bodyBytes, offset, contentLength - offset);
            if (count < 0) return null;
            offset += count;
        }

        String target = requestLine[1];
        int mark = target.indexOf('?');
        String path = mark < 0 ? target : target.substring(0, mark);
        Map<String, String> query = mark < 0
                ? new HashMap<String, String>() : parseQuery(target.substring(mark + 1));
        return new HttpRequest(method, path, query, new String(bodyBytes, StandardCharsets.UTF_8));
    }

    private static String readHead(InputStream input) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int matched = 0;
        while (buffer.size() < MAX_HEADER_BYTES) {
            int value = input.read();
            if (value < 0) return null;
            buffer.write(value);
            boolean expectCr = matched == 0 || matched == 2;
            if ((expectCr && value == '\r') || (!expectCr && value == '\n')) matched++;
            else matched = value == '\r' ? 1 : 0;
            if (matched == 4) return new String(buffer.toByteArray(), StandardCharsets.ISO_8859_1);
        }
        return null;
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> result = new HashMap<>();
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            int equals = pair.indexOf('=');
            String name = equals < 0 ? pair : pair.substring(0, equals);
            String value = equals < 0 ? "" : pair.substring(equals + 1);
            try {
                result.put(URLDecoder.decode(name, "UTF-8"), URLDecoder.decode(value, "UTF-8"));
            } catch (UnsupportedEncodingException | IllegalArgumentException ignored) {
                // A malformed pair is dropped; the token check then fails closed.
            }
        }
        return result;
    }
}
