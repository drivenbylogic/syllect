package com.syllect.intelligence.api;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.syllect.intelligence.acquisition.browser.BrowserAcquisitionClient;
import com.syllect.intelligence.acquisition.browser.BrowserFetchResult;
import com.syllect.intelligence.acquisition.http.DnsResolver;
import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Phase3DiscoveryAndAcquisitionIntegrationTest {

    private static final WireMockServer WIREMOCK = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        WIREMOCK.start();
    }

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("syllect.workflow.scheduler-enabled", () -> "true");
        registry.add("syllect.workflow.poll-interval-ms", () -> "50");
        registry.add("syllect.search.serper.base-url", () -> WIREMOCK.baseUrl());
        registry.add("syllect.search.serper.api-key", () -> "test-serper-key");
        registry.add("syllect.acquisition.allow-private-networks", () -> "true");
        registry.add("syllect.acquisition.max-response-bytes", () -> "4096");
        registry.add("syllect.acquisition.max-requests-per-domain-per-run", () -> "3");
        registry.add("syllect.acquisition.min-domain-delay-ms", () -> "0");
    }

    @AfterAll
    static void stopWireMock() {
        WIREMOCK.stop();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private BrowserAcquisitionClient browserAcquisitionClient;

    @MockitoBean
    private DnsResolver dnsResolver;

    @BeforeEach
    void resetWireMock() throws Exception {
        WIREMOCK.resetAll();
        when(dnsResolver.resolve(any())).thenReturn(new InetAddress[] {InetAddress.getByName("93.184.216.34")});
    }

    @Test
    void discoveryNormalizesDeduplicatesAndRegistersSources() throws Exception {
        WIREMOCK.stubFor(WireMock.post(urlEqualTo("/search"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "organic": [
                                    {"title": "Acme One", "link": "https://acme.example/about", "snippet": "First", "position": 1},
                                    {"title": "Acme Dup", "link": "https://acme.example/./about", "snippet": "Dup", "position": 2},
                                    {"title": "Bad Scheme", "link": "file:///etc/passwd", "snippet": "Unsafe", "position": 3},
                                    {"title": "Beta Corp", "link": "https://beta.example/", "snippet": "Second", "position": 4}
                                  ]
                                }
                                """)));

        MockHttpSession session = registerSession("disc-" + UUID.randomUUID() + "@example.com");

        Map<String, Object> payload = Map.of(
                "name", "Discovery Test",
                "nodes", List.of(
                        Map.of("nodeKey", "search", "capabilityId", "acquisition.search",
                                "params", Map.of("query", "logistics software", "limit", 10))
                )
        );

        MvcResult created = mockMvc.perform(post("/api/workflows")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();

        String workflowId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
        JsonNode finalState = awaitWorkflowTerminal(session, workflowId);

        assertEquals("COMPLETED", finalState.get("status").asText());
        JsonNode searchOutput = finalState.get("tasks").get(0).get("output");
        assertEquals(4, searchOutput.get("rawCount").asInt());
        assertEquals(2, searchOutput.get("registeredCount").asInt());
        assertEquals(1, searchOutput.get("duplicatesSkipped").asInt());
        assertEquals(1, searchOutput.get("policyRejected").asInt());

        mockMvc.perform(get("/api/workflows/" + workflowId + "/sources").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void httpAcquisitionHandlesRedirectsCapsSizeAndOnlyEscalatesToBrowserWhenNeeded() throws Exception {
        WIREMOCK.stubFor(WireMock.get(urlEqualTo("/redirect-source"))
                .willReturn(aResponse()
                        .withStatus(302)
                        .withHeader("Location", "/static-page")));

        WIREMOCK.stubFor(WireMock.get(urlEqualTo("/static-page"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "text/html; charset=utf-8")
                        .withBody("""
                                <html>
                                  <head>
                                    <title>Static Target</title>
                                    <link rel="canonical" href="https://canonical.example/static" />
                                  </head>
                                  <body>
                                    <p>This is a full static HTML page with plenty of meaningful enterprise content
                                    so browser escalation is not needed at all for this acquisition test.</p>
                                  </body>
                                </html>
                                """)));

        WIREMOCK.stubFor(WireMock.get(urlEqualTo("/spa-page"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "text/html")
                        .withBody("""
                                <html>
                                  <head><title>SPA</title><script src="/app.js"></script></head>
                                  <body><div id="root"></div><noscript>Enable JavaScript</noscript></body>
                                </html>
                                """)));

        WIREMOCK.stubFor(WireMock.get(urlEqualTo("/huge-page"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "text/plain")
                        .withBody("X".repeat(6000))));

        when(browserAcquisitionClient.fetch(any(), eq(WIREMOCK.baseUrl() + "/spa-page")))
                .thenReturn(new BrowserFetchResult(
                        WIREMOCK.baseUrl() + "/spa-page",
                        200,
                        "<html><head><title>Rendered SPA</title></head><body><p>Rendered dynamic content from Playwright browser fallback with enough text.</p></body></html>",
                        "hash-browser-123"
                ));

        MockHttpSession session = registerSession("acq-" + UUID.randomUUID() + "@example.com");

        // 1. Static page via redirect -> HTTP only (browser NOT invoked)
        Map<String, Object> staticWf = Map.of(
                "name", "Static HTTP Fetch",
                "nodes", List.of(
                        Map.of("nodeKey", "fetch_static", "capabilityId", "acquisition.fetch",
                                "params", Map.of("url", WIREMOCK.baseUrl() + "/redirect-source",
                                        "allowBrowserFallback", true))
                )
        );
        String staticWfId = createWorkflow(session, staticWf);
        JsonNode staticFinal = awaitWorkflowTerminal(session, staticWfId);
        assertEquals("COMPLETED", staticFinal.get("status").asText());
        JsonNode staticOut = staticFinal.get("tasks").get(0).get("output");
        assertEquals("HTTP", staticOut.get("acquisitionMethod").asText());
        assertEquals("Static Target", staticOut.get("title").asText());
        assertNotNull(staticOut.get("contentHash").asText());
        verifyNoInteractions(browserAcquisitionClient);

        // 2. SPA page with allowBrowserFallback=true -> escalates to BROWSER
        Map<String, Object> spaWf = Map.of(
                "name", "SPA Browser Fallback",
                "nodes", List.of(
                        Map.of("nodeKey", "fetch_spa", "capabilityId", "acquisition.fetch",
                                "params", Map.of("url", WIREMOCK.baseUrl() + "/spa-page",
                                        "allowBrowserFallback", true))
                )
        );
        String spaWfId = createWorkflow(session, spaWf);
        JsonNode spaFinal = awaitWorkflowTerminal(session, spaWfId);
        assertEquals("COMPLETED", spaFinal.get("status").asText());
        JsonNode spaOut = spaFinal.get("tasks").get(0).get("output");
        assertEquals("BROWSER", spaOut.get("acquisitionMethod").asText());
        assertEquals("Rendered SPA", spaOut.get("title").asText());
        verify(browserAcquisitionClient).fetch(any(), eq(WIREMOCK.baseUrl() + "/spa-page"));

        // 3. Oversized response (> 4096 bytes) -> FAILED
        Map<String, Object> hugeWf = Map.of(
                "name", "Oversized Response",
                "nodes", List.of(
                        Map.of("nodeKey", "fetch_huge", "capabilityId", "acquisition.fetch",
                                "params", Map.of("url", WIREMOCK.baseUrl() + "/huge-page"))
                )
        );
        String hugeWfId = createWorkflow(session, hugeWf);
        JsonNode hugeFinal = awaitWorkflowTerminal(session, hugeWfId);
        assertEquals("FAILED", hugeFinal.get("status").asText());

        // Sources endpoint lists owned sources
        mockMvc.perform(get("/api/sources").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3));
    }

    private String createWorkflow(MockHttpSession session, Map<String, Object> payload) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/workflows")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
    }

    private JsonNode awaitWorkflowTerminal(MockHttpSession session, String workflowId) throws Exception {
        long deadline = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < deadline) {
            MvcResult res = mockMvc.perform(get("/api/workflows/" + workflowId).session(session))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
            String status = json.get("status").asText();
            if ("COMPLETED".equals(status)
                    || "PARTIAL_SUCCESS".equals(status)
                    || "FAILED".equals(status)
                    || "CANCELLED".equals(status)) {
                return json;
            }
            Thread.sleep(60);
        }
        throw new AssertionError("Workflow " + workflowId + " did not finish in time");
    }

    private MockHttpSession registerSession(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "displayName", "Phase3 Operator",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
