package com.syllect.intelligence.acquisition.http;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Centralized URL validation, normalization, allow/block-list enforcement, and SSRF protection.
 */
@Service
public class UrlPolicyValidator {

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");
    private static final Set<String> BLOCKED_HOSTNAMES = Set.of(
            "localhost",
            "localhost.localdomain",
            "metadata.google.internal",
            "metadata.goog",
            "169.254.169.254"
    );

    private final AcquisitionProperties properties;
    private final DnsResolver dnsResolver;

    public UrlPolicyValidator(AcquisitionProperties properties, DnsResolver dnsResolver) {
        this.properties = properties;
        this.dnsResolver = dnsResolver;
    }

    public ValidatedUrl validate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new UrlPolicyException("URL must not be blank");
        }

        URI uri;
        try {
            uri = new URI(rawUrl.trim()).normalize();
        } catch (URISyntaxException e) {
            throw new UrlPolicyException("Malformed URL: " + rawUrl, e);
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!ALLOWED_SCHEMES.contains(scheme)) {
            throw new UrlPolicyException("Unsupported URL scheme '" + scheme + "'; only HTTP/HTTPS allowed");
        }

        if (uri.getRawUserInfo() != null) {
            throw new UrlPolicyException("URL userinfo is not permitted");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new UrlPolicyException("URL must include a valid host");
        }
        String normalizedHost = host.toLowerCase(Locale.ROOT);

        if (!properties.isAllowPrivateNetworks()) {
            if (BLOCKED_HOSTNAMES.contains(normalizedHost)
                    || normalizedHost.endsWith(".localhost")
                    || normalizedHost.endsWith(".local")
                    || normalizedHost.endsWith(".internal")) {
                throw new UrlPolicyException("Blocked internal or localhost host: " + normalizedHost);
            }
        }

        checkDomainLists(normalizedHost);

        InetAddress[] addresses;
        try {
            addresses = dnsResolver.resolve(normalizedHost);
        } catch (UnknownHostException e) {
            throw new UrlPolicyException("Unable to resolve host: " + normalizedHost, e);
        }

        if (addresses == null || addresses.length == 0) {
            throw new UrlPolicyException("Host resolved to no IP addresses: " + normalizedHost);
        }

        if (!properties.isAllowPrivateNetworks()) {
            for (InetAddress addr : addresses) {
                if (isDisallowedIp(addr)) {
                    throw new UrlPolicyException(
                            "URL resolves to a disallowed private/internal IP address: " + addr.getHostAddress());
                }
            }
        }

        return new ValidatedUrl(uri, normalizedHost, Arrays.asList(addresses));
    }

    private void checkDomainLists(String host) {
        for (String blocked : properties.getBlockedDomains()) {
            if (matchesDomain(host, blocked)) {
                throw new UrlPolicyException("Domain is on blocklist: " + host);
            }
        }
        List<String> allowed = properties.getAllowedDomains();
        if (allowed != null && !allowed.isEmpty()) {
            boolean matched = allowed.stream().anyMatch(pattern -> matchesDomain(host, pattern));
            if (!matched) {
                throw new UrlPolicyException("Domain is not on allowlist: " + host);
            }
        }
    }

    private boolean matchesDomain(String host, String pattern) {
        if (pattern == null || pattern.isBlank()) {
            return false;
        }
        String p = pattern.trim().toLowerCase(Locale.ROOT);
        return host.equals(p) || host.endsWith("." + p);
    }

    private boolean isDisallowedIp(InetAddress addr) {
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }

        byte[] bytes = addr.getAddress();
        if (addr instanceof Inet4Address && bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            // 100.64.0.0/10 (Carrier-grade NAT)
            if (b0 == 100 && b1 >= 64 && b1 <= 127) {
                return true;
            }
            // 0.0.0.0/8 ("this" network)
            if (b0 == 0) {
                return true;
            }
            // 192.0.0.0/24, 198.18.0.0/15 (benchmarking), 240.0.0.0/4 (reserved)
            if (b0 == 198 && (b1 == 18 || b1 == 19)) {
                return true;
            }
            if (b0 >= 240) {
                return true;
            }
        } else if (addr instanceof Inet6Address && bytes.length == 16) {
            int b0 = bytes[0] & 0xFF;
            // Unique local IPv6 (fc00::/7)
            if ((b0 & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    public record ValidatedUrl(URI uri, String host, List<InetAddress> resolvedAddresses) {
    }
}
