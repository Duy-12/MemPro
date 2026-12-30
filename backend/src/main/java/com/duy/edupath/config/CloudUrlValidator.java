package com.duy.edupath.config;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class CloudUrlValidator {

    private static final Pattern NUMERIC_HOST = Pattern.compile("^(?:\\d+|0x[0-9a-f]+)$", Pattern.CASE_INSENSITIVE);
    private static final Set<String> BLOCKED_EXACT_HOSTS = Set.of(
            "localhost",
            "host.docker.internal",
            "gateway.docker.internal",
            "metadata.google.internal",
            "metadata.goog");
    private static final String[] BLOCKED_HOST_SUFFIXES = {
            ".localhost",
            ".local",
            ".internal",
            ".arpa"
    };

    private CloudUrlValidator() {
    }

    public static URI validate(String baseUrl, boolean allowLocalEndpoints) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("Cloud base URL must not be blank.");
        }
        URI uri = URI.create(baseUrl.trim());
        String scheme = uri.getScheme();
        if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Cloud base URL must use HTTP or HTTPS.");
        }
        if (uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("Cloud base URL must not contain credentials.");
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("Cloud base URL must not contain query parameters or fragments.");
        }
        String rawHost = uri.getHost();
        if (rawHost == null || rawHost.isBlank()) {
            throw new IllegalArgumentException("Cloud base URL must include a valid host.");
        }
        if (allowLocalEndpoints) {
            return uri;
        }
        String host = normalizeHost(rawHost);
        if (isBlockedHostname(host)) {
            throw new IllegalArgumentException("Cloud base URL host is not allowed.");
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(host)) {
                if (isBlockedAddress(address.getAddress(), address)) {
                    throw new IllegalArgumentException("Cloud base URL must not target a private or local network address.");
                }
            }
        } catch (UnknownHostException exception) {
            if (NUMERIC_HOST.matcher(host).matches()) {
                throw new IllegalArgumentException("Cloud base URL host is not allowed.");
            }
        }
        return uri;
    }

    private static String normalizeHost(String rawHost) {
        String host = rawHost.toLowerCase(Locale.ROOT);
        if (host.startsWith("[") && host.endsWith("]")) {
            host = host.substring(1, host.length() - 1);
        }
        while (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        return host;
    }

    private static boolean isBlockedHostname(String host) {
        if (BLOCKED_EXACT_HOSTS.contains(host)) {
            return true;
        }
        for (String suffix : BLOCKED_HOST_SUFFIXES) {
            if (host.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBlockedAddress(byte[] bytes, InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        if (bytes.length == 4) {
            return isBlockedIpv4(bytes[0] & 0xFF, bytes[1] & 0xFF, bytes[2] & 0xFF);
        }
        if (bytes.length == 16) {
            int first = bytes[0] & 0xFF;
            if ((first & 0xFE) == 0xFC) {
                return true;
            }
            if (isIpv4MappedOrCompatible(bytes)) {
                return isBlockedIpv4(bytes[12] & 0xFF, bytes[13] & 0xFF, bytes[14] & 0xFF);
            }
        }
        return false;
    }

    private static boolean isIpv4MappedOrCompatible(byte[] bytes) {
        for (int i = 0; i < 10; i++) {
            if (bytes[i] != 0) {
                return false;
            }
        }
        int b10 = bytes[10] & 0xFF;
        int b11 = bytes[11] & 0xFF;
        return (b10 == 0xFF && b11 == 0xFF) || (b10 == 0 && b11 == 0);
    }

    private static boolean isBlockedIpv4(int b0, int b1, int b2) {
        if (b0 == 0 || b0 == 10 || b0 == 127) {
            return true;
        }
        if (b0 == 100 && b1 >= 64 && b1 <= 127) {
            return true;
        }
        if (b0 == 169 && b1 == 254) {
            return true;
        }
        if (b0 == 172 && b1 >= 16 && b1 <= 31) {
            return true;
        }
        if (b0 == 192 && b1 == 0 && b2 == 0) {
            return true;
        }
        if (b0 == 192 && b1 == 168) {
            return true;
        }
        return b0 == 198 && (b1 == 18 || b1 == 19);
    }
}
