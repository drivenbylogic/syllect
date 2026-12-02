package com.syllect.intelligence.acquisition.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.syllect.intelligence.acquisition.document.DocumentProcessor.ProcessedDocument;
import com.syllect.intelligence.platform.source.DocumentStatus;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DocumentProcessorTest {

    private DocumentProcessor processor;

    @BeforeEach
    void setUp() {
        ProcessingProperties props = new ProcessingProperties();
        props.setMaxBytes(64_000);
        props.setMaxPdfPages(5);
        props.setMaxChunkChars(250);
        processor = new DocumentProcessor(props, new TextNormalizer());
    }

    @Test
    void processesHtmlWithHeadingsLinksAndMetadata() {
        String html = """
                <html lang="en">
                  <head>
                    <title>About Acme</title>
                    <meta name="description" content="Logistics software" />
                    <link rel="canonical" href="https://acme.example/about" />
                  </head>
                  <body>
                    <h1>Overview</h1>
                    <p>Acme builds modern dispatch tools for regional fleets.</p>
                    <h2>Contact</h2>
                    <p>Reach us at partnerships@acme.example for integrations.</p>
                    <a href="/careers">Careers</a>
                  </body>
                </html>
                """;
        ProcessedDocument result = processor.process(
                html.getBytes(StandardCharsets.UTF_8), "text/html", "https://acme.example/");
        assertEquals(DocumentStatus.PROCESSED, result.status());
        assertEquals("text/html", result.detectedMimeType());
        assertEquals("About Acme", result.title());
        assertEquals("en", result.language());
        assertTrue(result.sections().size() >= 2);
        assertEquals("Overview", result.sections().get(0).heading());
        assertTrue(result.links().contains("https://acme.example/careers"));
    }

    @Test
    void processesValidPdfAndPreservesPageLocators() throws Exception {
        byte[] pdfBytes = createPdfBytes("Acme Annual CSR Report 2026", "Page 1 corporate sustainability grants");
        ProcessedDocument result = processor.process(pdfBytes, "application/pdf", "https://acme.example/csr.pdf");
        assertEquals(DocumentStatus.PROCESSED, result.status());
        assertEquals("application/pdf", result.detectedMimeType());
        assertEquals(1, result.pageCount());
        assertEquals("page:1", result.sections().getFirst().locator());
        assertTrue(result.sections().getFirst().normalizedText().contains("sustainability grants"));
    }

    @Test
    void handlesEmptyOversizedMalformedAndUnsupportedFilesSafely() {
        ProcessedDocument empty = processor.process(new byte[0], "text/plain", "https://acme.example/empty.txt");
        assertEquals(DocumentStatus.FAILED, empty.status());
        assertTrue(empty.failureReason().contains("empty"));

        byte[] oversized = new byte[70_000];
        ProcessedDocument big = processor.process(oversized, "text/plain", "https://acme.example/big.txt");
        assertEquals(DocumentStatus.FAILED, big.status());
        assertTrue(big.failureReason().contains("maxBytes"));

        ProcessedDocument badPdf = processor.process(
                "%PDF-1.4\ncorrupted-bytes".getBytes(StandardCharsets.US_ASCII),
                "application/pdf",
                "https://acme.example/bad.pdf");
        assertEquals(DocumentStatus.FAILED, badPdf.status());

        // PNG header -> unsupported binary type
        byte[] pngHeader = new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        ProcessedDocument png = processor.process(pngHeader, "image/png", "https://acme.example/logo.png");
        assertEquals(DocumentStatus.UNSUPPORTED, png.status());
    }

    @Test
    void handlesUtf8BomEncodedPlainText() {
        byte[] bomText = new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] content = "Hello   UTF-8 BOM".getBytes(StandardCharsets.UTF_8);
        byte[] combined = new byte[bomText.length + content.length];
        System.arraycopy(bomText, 0, combined, 0, bomText.length);
        System.arraycopy(content, 0, combined, bomText.length, content.length);

        ProcessedDocument doc = processor.process(combined, "text/plain", "https://acme.example/readme.txt");
        assertEquals(DocumentStatus.PROCESSED, doc.status());
        assertEquals("Hello UTF-8 BOM", doc.sections().getFirst().normalizedText());
    }

    private byte[] createPdfBytes(String title, String bodyText) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.getDocumentInformation().setTitle(title);
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(bodyText);
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }
}
