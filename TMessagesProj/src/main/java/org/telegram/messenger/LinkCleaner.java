package org.telegram.messenger;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Removes tracking parameters from web links and leaves every other byte of the link as it was. */
public final class LinkCleaner {

    private LinkCleaner() {}

    private static final Pattern LINK = Pattern.compile("https?://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);

    private static final Set<String> EVERYWHERE = set(
        "fbclid", "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid", "ttclid",
        "igshid", "igsh", "mc_cid", "mc_eid", "_hsenc", "_hsmi", "mkt_tok", "vero_id", "oly_anon_id", "oly_enc_id", "_openstat");

    private static final String[][] BY_SITE = {
        {"youtube.com", "si", "pp", "feature"},
        {"youtu.be", "si", "pp", "feature"},
        {"spotify.com", "si", "context"},
        {"twitter.com", "s", "t", "ref_src", "ref_url"},
        {"x.com", "s", "t", "ref_src", "ref_url"},
        {"tiktok.com", "_r", "_t", "is_from_webapp", "sender_device"},
        {"reddit.com", "share_id", "rdt"},
        {"facebook.com", "mibextid", "fref"},
    };

    private static Set<String> set(String... names) {
        return new HashSet<>(Arrays.asList(names));
    }

    public static CharSequence cleanIfLink(CharSequence text) {
        BrinaConfig.load();
        if (!BrinaConfig.cleanLinks || text == null) {
            return text;
        }
        final String value = text.toString();
        return LINK.matcher(value).matches() ? clean(value) : text;
    }

    public static String cleanAll(String text) {
        BrinaConfig.load();
        if (!BrinaConfig.cleanLinks || text == null || text.indexOf('?') < 0) {
            return text;
        }
        final Matcher matcher = LINK.matcher(text);
        final StringBuilder out = new StringBuilder(text.length());
        int from = 0;
        while (matcher.find()) {
            out.append(text, from, matcher.start()).append(clean(matcher.group()));
            from = matcher.end();
        }
        return out.append(text, from, text.length()).toString();
    }

    static String clean(String link) {
        final int query = link.indexOf('?');
        final int fragment = link.indexOf('#');
        if (query < 0 || fragment >= 0 && fragment < query) {
            return link;
        }
        final int end = fragment < 0 ? link.length() : fragment;
        final String host = host(link);
        final StringBuilder kept = new StringBuilder();
        boolean removed = false;
        for (String pair : link.substring(query + 1, end).split("&", -1)) {
            final int equals = pair.indexOf('=');
            if (isTracking(host, (equals < 0 ? pair : pair.substring(0, equals)).toLowerCase(Locale.ROOT))) {
                removed = true;
                continue;
            }
            kept.append(kept.length() == 0 ? "" : "&").append(pair);
        }
        if (!removed) {
            return link;
        }
        return link.substring(0, query) + (kept.length() == 0 ? "" : "?" + kept) + link.substring(end);
    }

    private static boolean isTracking(String host, String name) {
        if (name.startsWith("utm_") || EVERYWHERE.contains(name)) {
            return true;
        }
        for (String[] site : BY_SITE) {
            if (host.equals(site[0]) || host.endsWith("." + site[0])) {
                return Arrays.asList(site).indexOf(name) > 0;
            }
        }
        return false;
    }

    private static String host(String link) {
        final int start = link.indexOf("://") + 3;
        int end = start;
        while (end < link.length() && "/?#:".indexOf(link.charAt(end)) < 0) {
            end++;
        }
        return link.substring(start, end).toLowerCase(Locale.ROOT);
    }
}
