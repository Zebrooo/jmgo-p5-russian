package org.jmgo.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class LinkPolicyTest {
    @Test public void keepsWebLinks() {
        assertEquals("https://vkvideo.ru/video-1_2", LinkPolicy.normalize("https://vkvideo.ru/video-1_2"));
        assertEquals("http://example.com/?a=1&b=2#x", LinkPolicy.normalize("  http://example.com/?a=1&b=2#x \n"));
        assertEquals("HTTPS://Example.com", LinkPolicy.normalize("HTTPS://Example.com"));
    }

    @Test public void addsHttpsToBareAddresses() {
        assertEquals("https://rutube.ru/video/abc", LinkPolicy.normalize("rutube.ru/video/abc"));
        assertEquals("https://example.com:8080/x", LinkPolicy.normalize("example.com:8080/x"));
    }

    @Test public void refusesOtherSchemes() {
        assertNull(LinkPolicy.normalize("intent://scan/#Intent;scheme=zxing;end"));
        assertNull(LinkPolicy.normalize("intent:#Intent;component=a/.B;end"));
        assertNull(LinkPolicy.normalize("file:///sdcard/secret.txt"));
        assertNull(LinkPolicy.normalize("content://settings/secure"));
        assertNull(LinkPolicy.normalize("javascript:alert(1)"));
        assertNull(LinkPolicy.normalize("tel:112"));
        assertNull(LinkPolicy.normalize("market://details?id=x"));
    }

    @Test public void refusesThingsThatAreNotLinks() {
        assertNull(LinkPolicy.normalize(null));
        assertNull(LinkPolicy.normalize("   "));
        assertNull(LinkPolicy.normalize("просто текст"));
        assertNull(LinkPolicy.normalize("слово"));
        assertNull(LinkPolicy.normalize("https://"));
        assertNull(LinkPolicy.normalize("https:///path"));
        assertNull(LinkPolicy.normalize("http://exa mple.com"));
        StringBuilder huge = new StringBuilder("https://example.com/");
        while (huge.length() <= LinkPolicy.MAX_LENGTH) huge.append('a');
        assertNull(LinkPolicy.normalize(huge.toString()));
    }

    @Test public void plainWordsBecomeASearch() {
        assertEquals("https://yandex.ru/search/?text=%D0%BF%D0%BE%D0%B3%D0%BE%D0%B4%D0%B0+%D1%81%D1%83%D1%85%D1%83%D0%BC",
                LinkPolicy.linkOrSearch("погода сухум"));
        assertEquals("https://yandex.ru/search/?text=a%26b%3Dc", LinkPolicy.linkOrSearch("a&b=c"));
        assertEquals("https://rutube.ru", LinkPolicy.linkOrSearch("rutube.ru"));
    }

    @Test public void otherSchemesAreRefusedNotSearched() {
        assertNull(LinkPolicy.linkOrSearch("intent://scan/#Intent;end"));
        assertNull(LinkPolicy.linkOrSearch("intent:#Intent;component=a/.B;end"));
        assertNull(LinkPolicy.linkOrSearch("file:///sdcard/x"));
        assertNull(LinkPolicy.linkOrSearch("javascript:alert(1)"));
        assertNull(LinkPolicy.linkOrSearch("   "));
        assertNull(LinkPolicy.linkOrSearch(null));
    }
}
