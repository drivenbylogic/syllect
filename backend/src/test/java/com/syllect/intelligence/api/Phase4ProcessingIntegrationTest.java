package com.syllect.intelligence.api;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Phase4ProcessingIntegrationTest {

    private static final WireMockServer WIREMOCK = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    @TempDir
    static Path tempStorageDir;

    static {
        WIREMOCK.start();
    }

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("syllect.workflow.scheduler-enabled", () -> "true");
        registry.add("syllect.workflow.poll-interval-ms", () -> "50");
        registry.add("syllect.acquisition.allow-private-networks", () -> "true");
        registry.add("syllect.acquisition.min-domain-delay-ms", () -> "0");
        registry.add("syllect.storage.local-root", () -> tempStorageDir.toString());
    }

    @AfterAll
    static void stopWireMock() {
        WIREMOCK.stop();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void resetWireMock() {
        WIREMOCK.resetAll();
    }

    @Test
    void fetchProcessAndExtractHtmlAndPdfPipelines() throws Exception {
        WIREMOCK.stubFor(WireMock.get(urlEqualTo("/company.html"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "text/html; charset=utf-8")
                        .withBody("""
                                <html lang="en">
                                  <head><title>Northwind Freight</title></head>
                                  <body>
                                    <h1>Services</h1>
                                    <p>Published December 2, 2026. Contact sales@northwind.example for automation.</p>
                                    <a href="/pricing">Pricing</a>
                                  </body>
                                </html>
                                """)));

        byte[] pdfBytes = createPdf("Northwind CSR Policy", "Official CSR contact csr@northwind.example");
        WIREMOCK.stubFor(WireMock.get(urlEqualTo("/csr-report.pdf"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/pdf")
                        .withBody(pdfBytes)));

        MockHttpSession alice = registerSession("p4-alice-" + UUID.randomUUID() + "@example.com");
        MockHttpSession bob = registerSession("p4-bob-" + UUID.randomUUID() + "@example.com");

        // 1. HTML pipeline: fetch -> process -> extract (raw HTML NOT stored in artifactKey)
        String htmlWfId = startPipeline(alice, "HTML Pipeline", WIREMOCK.baseUrl() + "/company.html");
        JsonNode htmlFinal = awaitWorkflowTerminal(alice, htmlWfId);
        assertEquals("COMPLETED", htmlFinal.get("status").asText());

        String htmlDocId = findTaskOutput(htmlFinal, "extract").get("documentId").asText();
        MvcResult htmlDocRes = mockMvc.perform(get("/api/documents/" + htmlDocId).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"))
                .andExpect(jsonPath("$.detectedMimeType").value("text/html"))
                .andReturn();

        JsonNode htmlDocJson = objectMapper.readTree(htmlDocRes.getResponse().getContentAsString());
        assertTrue(htmlDocJson.get("artifactKey").isNull());
        assertTrue(htmlDocJson.get("sections").size() >= 1);
        assertEquals("sales@northwind.example",
                htmlDocJson.get("extractedData").get("emails").get(0).asText());
        assertEquals("2026-12-02",
                htmlDocJson.get("extractedData").get("dates").get(0).asText());

        // 2. PDF pipeline: fetch -> process -> extract (binary PDF artifact stored)
        String pdfWfId = startPipeline(alice, "PDF Pipeline", WIREMOCK.baseUrl() + "/csr-report.pdf");
        JsonNode pdfFinal = awaitWorkflowTerminal(alice, pdfWfId);
        assertEquals("COMPLETED", pdfFinal.get("status").asText());

        String pdfDocId = findTaskOutput(pdfFinal, "extract").get("documentId").asText();
        MvcResult pdfDocRes = mockMvc.perform(get("/api/documents/" + pdfDocId).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"))
                .andExpect(jsonPath("$.detectedMimeType").value("application/pdf"))
                .andExpect(jsonPath("$.pageCount").value(1))
                .andReturn();

        JsonNode pdfDocJson = objectMapper.readTree(pdfDocRes.getResponse().getContentAsString());
        assertNotNull(pdfDocJson.get("artifactKey").asText());
        assertEquals("page:1", pdfDocJson.get("sections").get(0).get("locator").asText());
        assertEquals("csr@northwind.example",
                pdfDocJson.get("extractedData").get("emails").get(0).asText());

        // Ownership isolation on /api/documents
        mockMvc.perform(get("/api/documents").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));
        mockMvc.perform(get("/api/documents/" + htmlDocId).session(bob))
                .andExpect(status().isNotFound());
    }

    private String startPipeline(MockHttpSession session, String name, String url) throws Exception {
        Map<String, Object> payload = Map.of(
                "name", name,
                "nodes", List.of(
                        Map.of("nodeKey", "fetch", "capabilityId", "acquisition.fetch",
                                "params", Map.of("url", url)),
                        Map.of("nodeKey", "process", "capabilityId", "processing.document",
                                "dependsOn", List.of("fetch"), "params", Map.of()),
                        Map.of("nodeKey", "extract", "capabilityId", "processing.extract",
                                "dependsOn", List.of("process"), "params", Map.of("schema", "organization-profile"))
                )
        );
        MvcResult created = mockMvc.perform(post("/api/workflows")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
    }

    private JsonNode findTaskOutput(JsonNode workflowJson, String nodeKey) {
        for (JsonNode task : workflowJson.get("tasks")) {
            if (nodeKey.equals(task.get("nodeKey").asText())) {
                return task.get("output");
            }
        }
        throw new AssertionError("Task not found: " + nodeKey);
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
                                "displayName", "Phase4 Operator",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private byte[] createPdf(String title, String text) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.getDocumentInformation().setTitle(title);
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(text);
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }
}
