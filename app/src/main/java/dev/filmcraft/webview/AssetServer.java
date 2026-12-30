package dev.filmcraft.webview;

import android.content.res.AssetManager;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Sirve assets/www como si fuera el hosting estático de FilmCraft. */
final class AssetServer {
    private static final String BRIDGE_PATH = "__android/puente.js";
    private static final String BRIDGE_TAG = "<script src=\"/" + BRIDGE_PATH + "\"></script>";

    private AssetServer() {
    }

    static WebResourceResponse serve(AssetManager assets, String path) {
        if (path == null || path.isEmpty() || path.equals("/")) {
            path = "/index.html";
        }
        String name = path.substring(1);
        if (name.contains("..")) {
            return notFound();
        }
        name = name.equals(BRIDGE_PATH) ? "puente.js" : "www/" + name;
        try {
            InputStream body = assets.open(name, AssetManager.ACCESS_STREAMING);
            if (name.equals("www/index.html")) {
                body = withBridge(body);
            }
            String mime = mimeFor(name);
            // Sin cabecera Content-Type propia: WebView la toma de "mime" y duplicarla rompe el .wasm.
            Map<String, String> headers = new HashMap<>();
            headers.put("Cache-Control", "no-cache");
            String charset = mime.startsWith("text/") ? "utf-8" : null;
            return new WebResourceResponse(mime, charset, 200, "OK", headers, body);
        } catch (IOException e) {
            return notFound();
        }
    }

    /** Añade el puente Android al servir la página; el archivo original no se modifica. */
    private static InputStream withBridge(InputStream page) throws IOException {
        String html;
        try (InputStream in = page) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                bytes.write(buffer, 0, n);
            }
            html = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        }
        int head = html.indexOf("<head>");
        if (head < 0) {
            throw new IOException("index.html no tiene <head>");
        }
        int at = head + "<head>".length();
        html = html.substring(0, at) + BRIDGE_TAG + html.substring(at);
        return new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8));
    }

    private static String mimeFor(String name) {
        String extension = name.substring(name.lastIndexOf('.') + 1);
        switch (extension) {
            case "html":
                return "text/html";
            case "js":
                return "text/javascript";
            case "wasm":
                return "application/wasm";
            case "png":
                return "image/png";
            case "otf":
                return "font/otf";
            case "ttf":
                return "font/ttf";
            case "json":
                return "application/json";
            case "txt":
            case "md":
                return "text/plain";
            default:
                return "application/octet-stream";
        }
    }

    private static WebResourceResponse notFound() {
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                Collections.<String, String>emptyMap(), new ByteArrayInputStream(new byte[0]));
    }
}
