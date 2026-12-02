package com.syllect.intelligence.acquisition.document;

import com.syllect.intelligence.platform.source.DocumentStatus;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.tika.Tika;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/**
 * Validates content type/size, extracts normalized text, metadata, links, and section locators
 * from HTML (Jsoup), PDF (PDFBox), and plain text formats, using Apache Tika for MIME detection.
 */
@Component
public class DocumentProcessor {

    private static final Set<String> HTML_MIMES = Set.of("text/html", "application/xhtml+xml");
    private static final Set<String> TEXT_MIMES = Set.of(
            "text/plain", "text/markdown", "text/x-markdown", "text/csv", "application/json", "application/xml", "text/xml");

    private final Tika tika = new Tika();
    private final ProcessingProperties properties;
    private final TextNormalizer textNormalizer;

    public DocumentProcessor(ProcessingProperties properties, TextNormalizer textNormalizer) {
        this.properties = properties;
        this.textNormalizer = textNormalizer;
    }

    public ProcessedDocument process(byte[] rawBytes, String declaredContentType, String baseUrl) {
        if (rawBytes == null || rawBytes.length == 0) {
            return ProcessedDocument.failed("application/octet-stream", "Document content is empty");
        }
        if (rawBytes.length > properties.getMaxBytes()) {
            return ProcessedDocument.failed(
                    normalizeMime(declaredContentType),
                    "Document exceeds maxBytes limit (" + properties.getMaxBytes() + ")"
            );
        }

        String detected = tika.detect(rawBytes, baseUrl);
        String mime = chooseMime(detected, declaredContentType);

        if (HTML_MIMES.contains(mime)) {
            return processHtml(rawBytes, mime, baseUrl);
        }
        if ("application/pdf".equals(mime)) {
            return processPdf(rawBytes, mime);
        }
        if (TEXT_MIMES.contains(mime) || mime.startsWith("text/")) {
            return processPlainText(rawBytes, mime);
        }

        return ProcessedDocument.unsupported(mime, "Unsupported document MIME type: " + mime);
    }

    private ProcessedDocument processHtml(byte[] rawBytes, String mime, String baseUrl) {
        String html = decodeBytes(rawBytes);
        Document doc = Jsoup.parse(html, baseUrl != null ? baseUrl : "");
        doc.select("script, style, noscript, svg").remove();

        String title = textNormalizer.normalizeText(doc.title());
        String language = doc.selectFirst("html") != null
                ? textNormalizer.normalizeText(doc.selectFirst("html").attr("lang"))
                : "";

        Map<String, String> metadata = new LinkedHashMap<>();
        Element descEl = doc.selectFirst("meta[name=description], meta[property=og:description]");
        if (descEl != null && !descEl.attr("content").isBlank()) {
            metadata.put("description", textNormalizer.normalizeText(descEl.attr("content")));
        }
        Element canonicalEl = doc.selectFirst("link[rel=canonical]");
        if (canonicalEl != null) {
            String canonical = canonicalEl.absUrl("href");
            if (!canonical.isBlank()) {
                textNormalizer.normalizeUrl(canonical).ifPresent(u -> metadata.put("canonicalUrl", u));
            }
        }

        Set<String> links = new LinkedHashSet<>();
        for (Element anchor : doc.select("a[href]")) {
            textNormalizer.normalizeUrl(anchor.absUrl("href")).ifPresent(u -> {
                if (u.startsWith("http://") || u.startsWith("https://")) {
                    links.add(u);
                }
            });
            if (links.size() >= 100) {
                break;
            }
        }

        List<SectionDraft> sections = extractHtmlSections(doc);
        return buildSuccess(mime, title, language, null, metadata, new ArrayList<>(links), sections);
    }

    private List<SectionDraft> extractHtmlSections(Document doc) {
        List<SectionDraft> sections = new ArrayList<>();
        Element body = doc.body();
        if (body == null) {
            return sections;
        }

        String currentHeading = "Introduction";
        StringBuilder currentText = new StringBuilder();
        int blockIdx = 0;

        for (Element el : body.select("h1, h2, h3, h4, p, li, article, section")) {
            String tag = el.tagName().toLowerCase(Locale.ROOT);
            if (tag.startsWith("h")) {
                flushHtmlSection(sections, currentHeading, "section:" + blockIdx, currentText.toString());
                blockIdx++;
                currentHeading = textNormalizer.normalizeText(el.text());
                currentText.setLength(0);
            } else if ("p".equals(tag) || "li".equals(tag)) {
                String txt = textNormalizer.normalizeText(el.text());
                if (!txt.isBlank()) {
                    if (!currentText.isEmpty()) {
                        currentText.append('\n');
                    }
                    currentText.append(txt);
                }
            }
            if (sections.size() >= properties.getMaxSections()) {
                break;
            }
        }
        flushHtmlSection(sections, currentHeading, "section:" + blockIdx, currentText.toString());

        if (sections.isEmpty()) {
            String fallback = textNormalizer.normalizeText(body.text());
            if (!fallback.isBlank()) {
                chunkIntoSections(sections, titleOrDefault(doc.title(), "Body"), "section:0", fallback);
            }
        }
        return sections;
    }

    private void flushHtmlSection(List<SectionDraft> sections, String heading, String locator, String text) {
        String normalized = textNormalizer.normalizeText(text);
        if (!normalized.isBlank() && sections.size() < properties.getMaxSections()) {
            chunkIntoSections(sections, heading, locator, normalized);
        }
    }

    private ProcessedDocument processPdf(byte[] rawBytes, String mime) {
        try (PDDocument pdf = Loader.loadPDF(rawBytes)) {
            int pages = pdf.getNumberOfPages();
            if (pages <= 0) {
                return ProcessedDocument.failed(mime, "PDF contains no pages");
            }
            if (pages > properties.getMaxPdfPages()) {
                return ProcessedDocument.failed(
                        mime,
                        "PDF page count (" + pages + ") exceeds maxPdfPages (" + properties.getMaxPdfPages() + ")"
                );
            }

            PDDocumentInformation info = pdf.getDocumentInformation();
            String title = info != null && info.getTitle() != null
                    ? textNormalizer.normalizeText(info.getTitle())
                    : "";
            Map<String, String> metadata = new LinkedHashMap<>();
            if (info != null && info.getAuthor() != null && !info.getAuthor().isBlank()) {
                metadata.put("author", textNormalizer.normalizeText(info.getAuthor()));
            }
            metadata.put("pageCount", String.valueOf(pages));

            PDFTextStripper stripper = new PDFTextStripper();
            List<SectionDraft> sections = new ArrayList<>();
            for (int p = 1; p <= pages && sections.size() < properties.getMaxSections(); p++) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                String pageText = textNormalizer.normalizeText(stripper.getText(pdf));
                if (!pageText.isBlank()) {
                    chunkIntoSections(sections, "Page " + p, "page:" + p, pageText);
                }
            }

            return buildSuccess(mime, title, "", pages, metadata, List.of(), sections);
        } catch (IOException ex) {
            return ProcessedDocument.failed(mime, "Malformed or unreadable PDF: " + ex.getMessage());
        }
    }

    private ProcessedDocument processPlainText(byte[] rawBytes, String mime) {
        String text = textNormalizer.normalizeText(decodeBytes(rawBytes));
        if (text.isBlank()) {
            return ProcessedDocument.failed(mime, "Document text is empty after normalization");
        }
        List<SectionDraft> sections = new ArrayList<>();
        chunkIntoSections(sections, "Content", "chunk:0", text);
        return buildSuccess(mime, "", "", null, Map.of(), List.of(), sections);
    }

    private ProcessedDocument buildSuccess(
            String mime,
            String title,
            String language,
            Integer pageCount,
            Map<String, String> metadata,
            List<String> links,
            List<SectionDraft> sections) {
        int totalChars = sections.stream().mapToInt(s -> s.normalizedText().length()).sum();
        if (totalChars == 0) {
            return ProcessedDocument.failed(mime, "No extractable text content found");
        }
        StringBuilder previewBuilder = new StringBuilder();
        for (SectionDraft sec : sections) {
            if (!previewBuilder.isEmpty()) {
                previewBuilder.append("\n\n");
            }
            previewBuilder.append(sec.normalizedText());
            if (previewBuilder.length() >= properties.getPreviewChars()) {
                break;
            }
        }
        String preview = previewBuilder.length() > properties.getPreviewChars()
                ? previewBuilder.substring(0, properties.getPreviewChars())
                : previewBuilder.toString();

        return new ProcessedDocument(
                DocumentStatus.PROCESSED,
                mime,
                title,
                language,
                pageCount,
                totalChars,
                preview,
                metadata,
                links,
                sections,
                null
        );
    }

    private void chunkIntoSections(List<SectionDraft> out, String heading, String baseLocator, String text) {
        int maxChunk = Math.max(200, properties.getMaxChunkChars());
        if (text.length() <= maxChunk) {
            out.add(new SectionDraft(heading, baseLocator, text));
            return;
        }
        int start = 0;
        int part = 0;
        while (start < text.length() && out.size() < properties.getMaxSections()) {
            int end = Math.min(text.length(), start + maxChunk);
            if (end < text.length()) {
                int lastSpace = text.lastIndexOf(' ', end);
                if (lastSpace > start + (maxChunk / 2)) {
                    end = lastSpace;
                }
            }
            String chunk = text.substring(start, end).trim();
            if (!chunk.isEmpty()) {
                String locator = part == 0 ? baseLocator : baseLocator + "#part:" + part;
                out.add(new SectionDraft(heading, locator, chunk));
                part++;
            }
            start = end;
        }
    }

    private String decodeBytes(byte[] bytes) {
        if (bytes.length >= 2 && bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16BE);
        }
        if (bytes.length >= 2 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16LE);
        }
        if (bytes.length >= 3 && bytes[0] == (byte) 0xEF && bytes[1] == (byte) 0xBB && bytes[2] == (byte) 0xBF) {
            return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        }
        return new String(bytes, Charset.forName("UTF-8"));
    }

    private String chooseMime(String detected, String declared) {
        String det = normalizeMime(detected);
        String dec = normalizeMime(declared);
        if (!det.isBlank() && !"application/octet-stream".equals(det) && !"text/plain".equals(det)) {
            return det;
        }
        if (!dec.isBlank() && !"application/octet-stream".equals(dec)) {
            return dec;
        }
        return det.isBlank() ? "application/octet-stream" : det;
    }

    private String normalizeMime(String raw) {
        if (raw == null) {
            return "";
        }
        int semi = raw.indexOf(';');
        String base = semi >= 0 ? raw.substring(0, semi) : raw;
        return base.trim().toLowerCase(Locale.ROOT);
    }

    private String titleOrDefault(String title, String fallback) {
        return title != null && !title.isBlank() ? textNormalizer.normalizeText(title) : fallback;
    }

    public record SectionDraft(String heading, String locator, String normalizedText) {
    }

    public record ProcessedDocument(
            DocumentStatus status,
            String detectedMimeType,
            String title,
            String language,
            Integer pageCount,
            int normalizedCharCount,
            String preview,
            Map<String, String> metadata,
            List<String> links,
            List<SectionDraft> sections,
            String failureReason) {

        public static ProcessedDocument failed(String mime, String reason) {
            return new ProcessedDocument(
                    DocumentStatus.FAILED, mime, "", "", null, 0, "", Map.of(), List.of(), List.of(), reason);
        }

        public static ProcessedDocument unsupported(String mime, String reason) {
            return new ProcessedDocument(
                    DocumentStatus.UNSUPPORTED, mime, "", "", null, 0, "", Map.of(), List.of(), List.of(), reason);
        }
    }
}
