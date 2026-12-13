package org.jmgo.remote;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Runs the phone remote inside an accessibility service the device already has enabled.
 * The JMGO firmware lets only its own system package edit the enabled-services list, so the
 * remote cannot ship as a service of its own.
 */
public final class PhoneRemoteHost {
    private static final String TAG = "JmgoPhoneRemote";

    private static RemoteHttpServer server;
    private static AccessibilityRemoteDevice device;

    private PhoneRemoteHost() {}

    /** Call from {@code onServiceConnected}. Does nothing before Android 13 or if already running. */
    public static synchronized void start(AccessibilityService service) {
        if (server != null || Build.VERSION.SDK_INT < 33) return;
        try {
            AccessibilityRemoteDevice created = new AccessibilityRemoteDevice(service);
            RemoteHttpServer started = new RemoteHttpServer(new RemoteRouter(
                    RemoteSettings.token(service), created, readPage(service)));
            started.start();
            server = started;
            device = created;
        } catch (IOException e) {
            Log.e(TAG, "cannot start server: " + e.getMessage());
        }
    }

    /** Call from {@code onDestroy}. */
    public static synchronized void stop() {
        if (server != null) server.stop();
        if (device != null) device.destroy();
        server = null;
        device = null;
    }

    static synchronized boolean isRunning() {
        return server != null;
    }

    private static String readPage(AccessibilityService service) throws IOException {
        try (InputStream input = service.getAssets().open("phone-remote.html")) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int count;
            while ((count = input.read(chunk)) > 0) buffer.write(chunk, 0, count);
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
