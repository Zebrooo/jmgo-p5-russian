package org.jmgo.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

public class RemoteRouterTest {
    private static final String TOKEN = "secret2345";

    private static final class FakeDevice implements RemoteRouter.Device {
        final List<String> calls = new ArrayList<>();
        boolean hasField = true;

        @Override public boolean press(RemoteCommand command) {
            calls.add("press:" + command);
            return true;
        }

        @Override public boolean enterText(String text, boolean submit) {
            calls.add("text:" + text + ":" + submit);
            return hasField;
        }

        @Override public boolean openLink(String url) {
            calls.add("open:" + url);
            return true;
        }

        @Override public boolean launch(AppShortcut shortcut) {
            calls.add("launch:" + shortcut);
            return true;
        }

        @Override public String describeScreen() {
            return "screen";
        }

        @Override public boolean movePointer(int dx, int dy) {
            calls.add("move:" + dx + "," + dy);
            return true;
        }

        @Override public boolean tap() {
            calls.add("tap");
            return true;
        }

        @Override public boolean scroll(int dx, int dy) {
            calls.add("scroll:" + dx + "," + dy);
            return true;
        }
    }

    private final FakeDevice device = new FakeDevice();
    private final RemoteRouter router = new RemoteRouter(TOKEN, device, "<html>page</html>");

    private static HttpRequest request(String raw) throws Exception {
        return HttpRequest.read(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private static String post(String target, String body) {
        int length = body.getBytes(StandardCharsets.UTF_8).length;
        return "POST " + target + " HTTP/1.1\r\nContent-Length: " + length + "\r\n\r\n" + body;
    }

    @Test public void servesPageOnlyWithToken() throws Exception {
        assertEquals(200, router.handle(request("GET /?k=" + TOKEN + " HTTP/1.1\r\n\r\n")).status);
        assertEquals(403, router.handle(request("GET / HTTP/1.1\r\n\r\n")).status);
        assertEquals(403, router.handle(request("GET /?k=wrong HTTP/1.1\r\n\r\n")).status);
    }

    @Test public void wrongTokenNeverReachesDevice() throws Exception {
        assertEquals(403, router.handle(request(post("/key?c=ok&k=nope", ""))).status);
        assertEquals(403, router.handle(request(post("/text?k=", "привет"))).status);
        assertTrue(device.calls.isEmpty());
    }

    @Test public void pressesKnownKey() throws Exception {
        assertEquals(200, router.handle(request(post("/key?c=volume_up&k=" + TOKEN, ""))).status);
        assertEquals("press:VOLUME_UP", device.calls.get(0));
    }

    @Test public void rejectsUnknownKey() throws Exception {
        assertEquals(400, router.handle(request(post("/key?c=reboot&k=" + TOKEN, ""))).status);
        assertTrue(device.calls.isEmpty());
    }

    @Test public void passesCyrillicTextAndSubmitFlag() throws Exception {
        assertEquals(200,
                router.handle(request(post("/text?submit=1&k=" + TOKEN, "Тейбл тайм"))).status);
        assertEquals("text:Тейбл тайм:true", device.calls.get(0));
    }

    @Test public void routesTouchpadGestures() throws Exception {
        assertEquals(200, router.handle(request(post("/pointer?dx=12&dy=-7&k=" + TOKEN, ""))).status);
        assertEquals(200, router.handle(request(post("/tap?k=" + TOKEN, ""))).status);
        assertEquals(200, router.handle(request(post("/scroll?dx=0&dy=-300&k=" + TOKEN, ""))).status);
        assertEquals("[move:12,-7, tap, scroll:0,-300]", device.calls.toString());
    }

    @Test public void rejectsMalformedOrHugeDeltas() throws Exception {
        assertEquals(400, router.handle(request(post("/pointer?dx=abc&dy=1&k=" + TOKEN, ""))).status);
        assertEquals(400, router.handle(request(post("/pointer?dx=1&k=" + TOKEN, ""))).status);
        assertEquals(400, router.handle(request(post("/scroll?dx=0&dy=99999&k=" + TOKEN, ""))).status);
        assertTrue(device.calls.isEmpty());
    }

    @Test public void opensOnlyWebLinks() throws Exception {
        assertEquals(200, router.handle(request(post("/open?k=" + TOKEN, "rutube.ru/video/abc"))).status);
        assertEquals(400, router.handle(request(post("/open?k=" + TOKEN, "intent:#Intent;end"))).status);
        assertEquals(403, router.handle(request(post("/open?k=bad", "https://example.com"))).status);
        assertEquals(200, router.handle(request(post("/open?k=" + TOKEN, "кот"))).status);
        assertEquals("[open:https://rutube.ru/video/abc, open:https://yandex.ru/search/?text=%D0%BA%D0%BE%D1%82]",
                device.calls.toString());
    }

    @Test public void launchesOnlyListedApps() throws Exception {
        assertEquals(200, router.handle(request(post("/app?id=rutube&k=" + TOKEN, ""))).status);
        assertEquals(400, router.handle(request(post("/app?id=com.android.settings&k=" + TOKEN, ""))).status);
        assertEquals("[launch:RUTUBE]", device.calls.toString());
    }

    @Test public void screenDescriptionNeedsTheToken() throws Exception {
        assertEquals("screen", router.handle(request("GET /tree?k=" + TOKEN + " HTTP/1.1\r\n\r\n")).body);
        assertEquals(403, router.handle(request("GET /tree HTTP/1.1\r\n\r\n")).status);
    }

    @Test public void reportsMissingField() throws Exception {
        device.hasField = false;
        assertEquals(409, router.handle(request(post("/text?k=" + TOKEN, "x"))).status);
    }

    @Test public void refusesOversizedBodyAndOtherMethods() throws Exception {
        assertNull(request("POST /text HTTP/1.1\r\nContent-Length: 999999\r\n\r\n"));
        assertNull(request("DELETE / HTTP/1.1\r\n\r\n"));
        assertEquals(400, router.handle(null).status);
    }

    @Test public void tokenIsRandomAndComparedExactly() {
        String token = AccessToken.generate(new Random(1));
        assertEquals(AccessToken.LENGTH, token.length());
        assertTrue(AccessToken.matches(token, token));
        assertFalse(AccessToken.matches(token, token + "x"));
        assertFalse(AccessToken.matches("", ""));
        assertFalse(AccessToken.matches(token, null));
    }
}
