package dev.filmcraft.webview;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Guarda en Descargas/FilmCraft lo que la web "descargaría". Un WebView ignora las descargas
 * de URLs blob:, así que puente.js manda los bytes por aquí en trozos.
 */
public final class Downloads {
    private static final String TAG = "FilmCraft";
    private static final String FOLDER = "FilmCraft";

    private static final class Pending {
        final Uri uri;
        final OutputStream out;
        final String name;

        Pending(Uri uri, OutputStream out, String name) {
            this.uri = uri;
            this.out = out;
            this.name = name;
        }
    }

    private final Context context;
    private final ContentResolver resolver;
    private final Map<Integer, Pending> pending = new HashMap<>();
    private int nextId = 1;

    Downloads(Context context) {
        this.context = context.getApplicationContext();
        this.resolver = this.context.getContentResolver();
    }

    /** Devuelve un identificador, o -1 si no se pudo crear el archivo. */
    @JavascriptInterface
    public synchronized int begin(String requested) {
        String name = safeName(requested);
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, mimeFor(name));
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER);
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            OutputStream out = uri == null ? null : resolver.openOutputStream(uri);
            if (out != null) {
                int id = nextId++;
                pending.put(id, new Pending(uri, out, name));
                return id;
            }
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "No se pudo crear " + name, e);
        }
        if (uri != null) {
            resolver.delete(uri, null, null);
        }
        toast(context.getString(R.string.save_failed, name));
        return -1;
    }

    @JavascriptInterface
    public synchronized boolean append(int id, String base64) {
        Pending file = pending.get(id);
        if (file == null) {
            return false;
        }
        try {
            file.out.write(Base64.decode(base64, Base64.DEFAULT));
            return true;
        } catch (IOException | IllegalArgumentException e) {
            Log.e(TAG, "No se pudo escribir " + file.name, e);
            return false;
        }
    }

    @JavascriptInterface
    public synchronized boolean finish(int id) {
        Pending file = pending.get(id);
        if (file == null) {
            return false;
        }
        try {
            file.out.close();
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            resolver.update(file.uri, values, null, null);
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "No se pudo cerrar " + file.name, e);
            return false;
        }
        pending.remove(id);
        toast(context.getString(R.string.saved, file.name));
        return true;
    }

    @JavascriptInterface
    public synchronized void abort(int id) {
        Pending file = pending.remove(id);
        if (file == null) {
            return;
        }
        try {
            file.out.close();
        } catch (IOException e) {
            Log.w(TAG, "Al descartar " + file.name, e);
        }
        resolver.delete(file.uri, null, null);
        toast(context.getString(R.string.save_failed, file.name));
    }

    synchronized void abortAll() {
        for (Integer id : new ArrayList<>(pending.keySet())) {
            abort(id);
        }
    }

    private void toast(String text) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(context, text, Toast.LENGTH_LONG).show());
    }

    private static String safeName(String requested) {
        String name = requested == null ? "" : requested.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (name.isEmpty() || name.startsWith(".")) {
            name = "filmcraft" + name;
        }
        if (name.length() > 120) {
            name = name.substring(name.length() - 120);
        }
        return name;
    }

    /** El tipo debe coincidir con la extensión o Android añade otra al nombre. */
    private static String mimeFor(String name) {
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
        return mime == null ? "application/octet-stream" : mime;
    }
}
