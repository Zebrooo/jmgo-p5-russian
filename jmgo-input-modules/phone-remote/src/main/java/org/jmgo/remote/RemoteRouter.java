package org.jmgo.remote;

/** Maps an HTTP request to a device action. Holds no Android types so it runs in JVM tests. */
public final class RemoteRouter {
    /** What the device does for the phone. Implemented by the accessibility service. */
    public interface Device {
        boolean press(RemoteCommand command);
        /** Puts text into the field being edited; returns false when no such field exists. */
        boolean enterText(String text, boolean submit);
        /** Moves the on-screen cursor by a relative amount of screen pixels. */
        boolean movePointer(int dx, int dy);
        /** Touches the screen where the cursor is. */
        boolean tap();
        /** Swipes from the cursor by the given amount, which scrolls the content under it. */
        boolean scroll(int dx, int dy);
        /** Opens an already validated http(s) link in the device's browser. */
        boolean openLink(String url);
        /** Starts one of the apps from the fixed shortcut list. */
        boolean launch(AppShortcut shortcut);
        /** Lists what is on screen, one element per line. For diagnosing apps the remote misreads. */
        String describeScreen();
    }

    /** Largest single move or swipe; anything bigger is a malformed request, not a gesture. */
    static final int MAX_DELTA = 2000;

    public static final class Response {
        public final int status;
        public final String contentType;
        public final String body;

        Response(int status, String contentType, String body) {
            this.status = status;
            this.contentType = contentType;
            this.body = body;
        }
    }

    private static final String TEXT = "text/plain; charset=utf-8";
    private static final String HTML = "text/html; charset=utf-8";

    private final String token;
    private final Device device;
    private final String page;

    public RemoteRouter(String token, Device device, String page) {
        this.token = token;
        this.device = device;
        this.page = page;
    }

    public Response handle(HttpRequest request) {
        if (request == null) return new Response(400, TEXT, "bad request");
        if (!AccessToken.matches(token, request.queryParam("k"))) {
            return new Response(403, TEXT, "forbidden");
        }
        String path = request.path();
        if (request.method().equals("GET") && path.equals("/")) return new Response(200, HTML, page);
        if (request.method().equals("GET") && path.equals("/tree")) {
            return new Response(200, TEXT, device.describeScreen());
        }
        if (!request.method().equals("POST")) return new Response(404, TEXT, "not found");

        if (path.equals("/key")) {
            RemoteCommand command = RemoteCommand.parse(request.queryParam("c"));
            if (command == null) return new Response(400, TEXT, "unknown key");
            return device.press(command) ? ok() : new Response(500, TEXT, "failed");
        }
        if (path.equals("/pointer") || path.equals("/scroll")) {
            Integer dx = delta(request.queryParam("dx"));
            Integer dy = delta(request.queryParam("dy"));
            if (dx == null || dy == null) return new Response(400, TEXT, "bad delta");
            boolean done = path.equals("/pointer")
                    ? device.movePointer(dx, dy) : device.scroll(dx, dy);
            return done ? ok() : new Response(500, TEXT, "failed");
        }
        if (path.equals("/tap")) {
            return device.tap() ? ok() : new Response(500, TEXT, "failed");
        }
        if (path.equals("/app")) {
            AppShortcut shortcut = AppShortcut.parse(request.queryParam("id"));
            if (shortcut == null) return new Response(400, TEXT, "unknown app");
            return device.launch(shortcut) ? ok() : new Response(404, TEXT, "not installed");
        }
        if (path.equals("/open")) {
            String link = LinkPolicy.linkOrSearch(request.body());
            if (link == null) return new Response(400, TEXT, "not a link");
            return device.openLink(link) ? ok() : new Response(500, TEXT, "failed");
        }
        if (path.equals("/text")) {
            boolean submit = "1".equals(request.queryParam("submit"));
            return device.enterText(request.body(), submit)
                    ? ok() : new Response(409, TEXT, "no field");
        }
        return new Response(404, TEXT, "not found");
    }

    private static Integer delta(String value) {
        if (value == null) return null;
        try {
            int parsed = Integer.parseInt(value);
            return Math.abs(parsed) > MAX_DELTA ? null : parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Response ok() { return new Response(200, TEXT, "ok"); }
}
