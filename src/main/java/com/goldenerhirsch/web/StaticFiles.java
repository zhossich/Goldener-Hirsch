package com.goldenerhirsch.web;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// HTML, сурет және дыбыс src/main/resources/web ішінен оқылады.
final class StaticFiles {
    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("html", "text/html; charset=utf-8"), Map.entry("js", "text/javascript; charset=utf-8"),
            Map.entry("css", "text/css; charset=utf-8"), Map.entry("webp", "image/webp"),
            Map.entry("jpg", "image/jpeg"), Map.entry("png", "image/png"), Map.entry("svg", "image/svg+xml"),
            Map.entry("woff", "font/woff"), Map.entry("ogg", "audio/ogg"), Map.entry("txt", "text/plain; charset=utf-8"));
    private static final Pattern RANGE = Pattern.compile("bytes=(\\d*)-(\\d*)");

    static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            boolean head = ex.getRequestMethod().equals("HEAD");
            if (!head && !ex.getRequestMethod().equals("GET")) {
                ex.getResponseHeaders().set("Allow", "GET, HEAD");
                ex.sendResponseHeaders(405, -1);
                return;
            }
            String path = ex.getRequestURI().getPath();
            if (path.equals("/")) path = "/index.html";
            if (!path.matches("/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*")) {
                ex.sendResponseHeaders(404, -1);
                return;
            }
            try (InputStream stream = StaticFiles.class.getResourceAsStream("/web" + path)) {
                if (stream == null) {
                    ex.sendResponseHeaders(404, -1);
                    return;
                }
                byte[] file = stream.readAllBytes();
                String extension = path.substring(path.lastIndexOf('.') + 1);
                ex.getResponseHeaders().set("Content-Type", TYPES.getOrDefault(extension, "application/octet-stream"));
                ex.getResponseHeaders().set("Accept-Ranges", "bytes");
                int first = 0;
                int last = file.length - 1;
                int status = 200;
                String range = ex.getRequestHeaders().getFirst("Range");
                if (range != null && !head) {
                    // Браузер әуеннің бір бөлігін сұраса, тек сол байттарды береміз.
                    Matcher match = RANGE.matcher(range);
                    try {
                        if (!match.matches()) throw new IllegalArgumentException();
                        if (match.group(1).isEmpty()) {
                            long suffix = Long.parseLong(match.group(2));
                            first = (int) Math.max(0, file.length - suffix);
                        } else {
                            first = Integer.parseInt(match.group(1));
                            if (!match.group(2).isEmpty()) {
                                last = (int) Math.min(last, Long.parseLong(match.group(2)));
                            }
                        }
                        if (first > last) throw new IllegalArgumentException();
                    } catch (IllegalArgumentException invalidRange) {
                        ex.getResponseHeaders().set("Content-Range", "bytes */" + file.length);
                        ex.sendResponseHeaders(416, -1);
                        return;
                    }
                    status = 206;
                    ex.getResponseHeaders().set("Content-Range", "bytes " + first + "-" + last + "/" + file.length);
                }
                int length = last - first + 1;
                ex.getResponseHeaders().set("Content-Length", Integer.toString(length));
                ex.sendResponseHeaders(status, head ? -1 : length);
                if (!head) ex.getResponseBody().write(file, first, length);
            }
        }
    }
}
