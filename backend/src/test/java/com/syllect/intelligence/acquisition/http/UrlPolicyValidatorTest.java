package com.syllect.intelligence.acquisition.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetAddress;
import java.util.List;
import org.junit.jupiter.api.Test;

class UrlPolicyValidatorTest {

    private UrlPolicyValidator validatorWithIp(String ip, AcquisitionProperties props) {
        DnsResolver resolver = host -> new InetAddress[] {InetAddress.getByName(ip)};
        return new UrlPolicyValidator(props, resolver);
    }

    @Test
    void allowsValidPublicHttpsUrl() {
        UrlPolicyValidator validator = validatorWithIp("93.184.216.34", new AcquisitionProperties());
        var validated = validator.validate("https://example.com/about/../contact");
        assertEquals("example.com", validated.host());
        assertEquals("https://example.com/contact", validated.uri().toString());
    }

    @Test
    void rejectsUnsafeSchemesMalformedAndUserinfoUrls() {
        UrlPolicyValidator validator = validatorWithIp("93.184.216.34", new AcquisitionProperties());

        assertThrows(UrlPolicyException.class, () -> validator.validate(null));
        assertThrows(UrlPolicyException.class, () -> validator.validate("   "));
        assertThrows(UrlPolicyException.class, () -> validator.validate("file:///etc/passwd"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("ftp://example.com/file"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("javascript:alert(1)"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("not a valid url"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("https://user:pass@example.com/"));
    }

    @Test
    void rejectsLocalhostInternalAndMetadataHostnames() {
        UrlPolicyValidator validator = validatorWithIp("93.184.216.34", new AcquisitionProperties());

        assertThrows(UrlPolicyException.class, () -> validator.validate("http://localhost:8080/api"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("http://app.localhost/"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("http://db.local/"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("http://service.internal/"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("http://metadata.google.internal/computeMetadata/v1/"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("http://169.254.169.254/latest/meta-data/"));
    }

    @Test
    void rejectsPrivateLoopbackLinkLocalCgnatAndIpv6UlaDestinations() {
        AcquisitionProperties props = new AcquisitionProperties();

        for (String privateIp : List.of(
                "127.0.0.1",
                "10.0.0.5",
                "172.16.10.1",
                "192.168.1.50",
                "169.254.169.254",
                "100.64.0.1",
                "0.0.0.0",
                "::1",
                "fc00::1"
        )) {
            UrlPolicyValidator validator = validatorWithIp(privateIp, props);
            assertThrows(UrlPolicyException.class,
                    () -> validator.validate("https://evil-rebinding.example/"),
                    "Expected rejection for IP " + privateIp);
        }
    }

    @Test
    void enforcesBlockedAndAllowedDomains() {
        AcquisitionProperties props = new AcquisitionProperties();
        props.setBlockedDomains(List.of("blocked.example"));
        props.setAllowedDomains(List.of("allowed.example"));

        UrlPolicyValidator validator = validatorWithIp("93.184.216.34", props);

        assertThrows(UrlPolicyException.class, () -> validator.validate("https://sub.blocked.example/"));
        assertThrows(UrlPolicyException.class, () -> validator.validate("https://other.example/"));
        assertEquals("sub.allowed.example", validator.validate("https://sub.allowed.example/page").host());
    }
}
