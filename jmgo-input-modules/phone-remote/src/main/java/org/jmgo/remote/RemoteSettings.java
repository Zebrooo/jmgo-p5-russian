package org.jmgo.remote;

import android.content.Context;
import android.content.SharedPreferences;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.security.SecureRandom;
import java.util.Collections;

/** Token storage and the link the QR screen shows. */
final class RemoteSettings {
    private static final String PREFS = "phone_remote";
    private static final String KEY_TOKEN = "token";

    private RemoteSettings() {}

    static synchronized String token(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String token = prefs.getString(KEY_TOKEN, null);
        if (token == null) {
            token = AccessToken.generate(new SecureRandom());
            prefs.edit().putString(KEY_TOKEN, token).apply();
        }
        return token;
    }

    /** IPv4 address on the home network, or null while Wi-Fi is down. */
    static String localAddress() {
        try {
            for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!network.isUp() || network.isLoopback()) continue;
                for (InetAddress address : Collections.list(network.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (SocketException ignored) { }
        return null;
    }

    static String url(Context context) {
        String address = localAddress();
        if (address == null) return null;
        return "http://" + address + ":" + RemoteHttpServer.PORT + "/?k=" + token(context);
    }
}
