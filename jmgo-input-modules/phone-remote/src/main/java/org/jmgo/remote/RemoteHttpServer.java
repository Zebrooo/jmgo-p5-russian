package org.jmgo.remote;

import android.util.Log;

import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** One-request-per-connection HTTP server for the phone page. Lives inside the host service. */
final class RemoteHttpServer {
    static final int PORT = 8765;
    private static final String TAG = "JmgoPhoneRemote";
    private static final int SOCKET_TIMEOUT_MS = 5000;

    private final RemoteRouter router;
    private final ExecutorService workers = new ThreadPoolExecutor(
            2, 4, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(32),
            new ThreadPoolExecutor.DiscardPolicy());
    private volatile ServerSocket serverSocket;

    RemoteHttpServer(RemoteRouter router) {
        this.router = router;
    }

    void start() throws IOException {
        final ServerSocket socket = new ServerSocket(PORT);
        serverSocket = socket;
        Thread acceptor = new Thread(new Runnable() {
            @Override public void run() { acceptLoop(socket); }
        }, "phone-remote-accept");
        acceptor.setDaemon(true);
        acceptor.start();
    }

    void stop() {
        ServerSocket socket = serverSocket;
        serverSocket = null;
        if (socket != null) {
            try { socket.close(); } catch (IOException ignored) { }
        }
        workers.shutdownNow();
    }

    private void acceptLoop(ServerSocket socket) {
        while (!socket.isClosed()) {
            try {
                final Socket client = socket.accept();
                workers.execute(new Runnable() {
                    @Override public void run() { serve(client); }
                });
            } catch (IOException e) {
                if (!socket.isClosed()) Log.w(TAG, "accept failed: " + e.getMessage());
            }
        }
    }

    private void serve(Socket client) {
        try (Socket socket = client) {
            socket.setSoTimeout(SOCKET_TIMEOUT_MS);
            RemoteRouter.Response response;
            try {
                response = router.handle(HttpRequest.read(socket.getInputStream()));
            } catch (RuntimeException e) {
                Log.w(TAG, "request failed: " + e.getClass().getSimpleName());
                response = new RemoteRouter.Response(500, "text/plain; charset=utf-8", "error");
            }
            byte[] body = response.body.getBytes(StandardCharsets.UTF_8);
            String head = "HTTP/1.1 " + response.status + " " + reason(response.status) + "\r\n"
                    + "Content-Type: " + response.contentType + "\r\n"
                    + "Content-Length: " + body.length + "\r\n"
                    + "Cache-Control: no-store\r\n"
                    + "Referrer-Policy: no-referrer\r\n"
                    + "Connection: close\r\n\r\n";
            OutputStream output = socket.getOutputStream();
            output.write(head.getBytes(StandardCharsets.ISO_8859_1));
            output.write(body);
            output.flush();
        } catch (IOException ignored) {
            // The phone went away mid-request; nothing to clean up.
        }
    }

    private static String reason(int status) {
        switch (status) {
            case 200: return "OK";
            case 400: return "Bad Request";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 409: return "Conflict";
            default: return "Internal Server Error";
        }
    }
}
