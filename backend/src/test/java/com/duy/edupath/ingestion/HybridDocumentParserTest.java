package com.duy.edupath.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duy.edupath.auth.User;
import com.duy.edupath.config.DynamicAiClientFactory;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDFormContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

class HybridDocumentParserTest {

    @Test
    void extractsTextFromPdfWithoutCallingVisionModel() throws Exception {
        DynamicAiClientFactory aiClientFactory = mock(DynamicAiClientFactory.class);
        HybridDocumentParser parser = new HybridDocumentParser(aiClientFactory, 100_000, 20);
        AtomicInteger progress = new AtomicInteger();

        ParsedDocument parsed = parser.parse(textPdf("Matrix multiplication"), "notes.pdf", student(), progress::set);

        assertThat(parsed.fileType()).isEqualTo("pdf");
        assertThat(parsed.markdown()).contains("Matrix multiplication");
        assertThat(progress.get()).isEqualTo(35);
        org.mockito.Mockito.verifyNoInteractions(aiClientFactory);
    }

    @Test
    void sendsPdfPagesContainingImagesToVisionModel() throws Exception {
        DynamicAiClientFactory aiClientFactory = mock(DynamicAiClientFactory.class);
        ChatModel chatModel = mock(ChatModel.class);
        when(aiClientFactory.getVisionClient(any(User.class))).thenReturn(chatModel);
        when(chatModel.call(any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(
                        new AssistantMessage("Recognized equation: $$x^2 + y^2 = z^2$$")))));
        HybridDocumentParser parser = new HybridDocumentParser(aiClientFactory, 100_000, 20);

        ParsedDocument parsed = parser.parse(imagePdf(), "figure.pdf", student(), ignored -> { });

        assertThat(parsed.markdown()).contains("$$x^2 + y^2 = z^2$$");
        verify(aiClientFactory).getVisionClient(any(User.class));
    }

    @Test
    void sendsPdfPagesWithImagesNestedInFormXObjectsToVisionModel() throws Exception {
        DynamicAiClientFactory aiClientFactory = mock(DynamicAiClientFactory.class);
        ChatModel chatModel = mock(ChatModel.class);
        when(aiClientFactory.getVisionClient(any(User.class))).thenReturn(chatModel);
        when(chatModel.call(any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(
                        new AssistantMessage("Nested figure transcription")))));
        HybridDocumentParser parser = new HybridDocumentParser(aiClientFactory, 100_000, 20);

        ParsedDocument parsed = parser.parse(
                pdfWithImageNestedInForm(),
                "nested-figure.pdf",
                student(),
                ignored -> { });

        assertThat(parsed.markdown()).contains("Nested figure transcription");
        verify(aiClientFactory).getVisionClient(any(User.class));
    }

    @Test
    void visionFailureOnPageFallsBackToExtractedText() throws Exception {
        DynamicAiClientFactory aiClientFactory = mock(DynamicAiClientFactory.class);
        ChatModel chatModel = mock(ChatModel.class);
        when(aiClientFactory.getVisionClient(any(User.class))).thenReturn(chatModel);
        when(chatModel.call(any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenThrow(new RuntimeException(
                        "Cannot deserialize finish_reason \"content_filter: RECITATION\""));
        HybridDocumentParser parser = new HybridDocumentParser(aiClientFactory, 100_000, 20);

        ParsedDocument parsed = parser.parse(
                imagePdfWithText("Distributed operating systems overview"),
                "book.pdf", student(), ignored -> { });

        assertThat(parsed.markdown()).contains("Distributed operating systems overview");
        assertThat(parsed.visionFallbackPages()).isEqualTo(1);
    }

    @Test
    void visionFailureOnEveryVisualPageWithoutTextFailsDocument() throws Exception {
        DynamicAiClientFactory aiClientFactory = mock(DynamicAiClientFactory.class);
        ChatModel chatModel = mock(ChatModel.class);
        when(aiClientFactory.getVisionClient(any(User.class))).thenReturn(chatModel);
        when(chatModel.call(any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenThrow(new RuntimeException("429 rate limit"));
        HybridDocumentParser parser = new HybridDocumentParser(aiClientFactory, 100_000, 20);

        assertThatThrownBy(() -> parser.parse(imagePdf(), "figure.pdf", student(), ignored -> { }))
                .isInstanceOf(java.io.IOException.class)
                .hasMessageContaining("every visual page");
    }

    private byte[] imagePdfWithText(String text) throws Exception {
        BufferedImage image = new BufferedImage(100, 80, BufferedImage.TYPE_INT_RGB);
        image.setRGB(20, 20, Color.BLUE.getRGB());
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDImageXObject imageObject = PDImageXObject.createFromByteArray(document, png.toByteArray(), "diagram.png");
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.drawImage(imageObject, 30, 30, 100, 80);
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText(text);
                content.endText();
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] textPdf(String text) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            try (PDPageContentStream content = new PDPageContentStream(document, document.getPage(0))) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText(text);
                content.endText();
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    @Test
    void extractsBeyondTikaDefaultLimitAndEnforcesConfiguredLimit() throws Exception {
        DynamicAiClientFactory factory = mock(DynamicAiClientFactory.class);
        byte[] pdf = textPdf("x".repeat(110_000));
        assertThat(new HybridDocumentParser(factory, 150_000, 20)
                .parse(pdf, "long.pdf", student(), ignored -> { }).markdown()).hasSize(110_000);
        assertThatThrownBy(() -> new HybridDocumentParser(factory, 100, 20)
                .parse(pdf, "long.pdf", student(), ignored -> { }))
                .isInstanceOf(java.io.IOException.class).hasMessageContaining("text limit");
    }

    @Test
    void rejectsPdfPageLimitBeforeVisionCalls() throws Exception {
        DynamicAiClientFactory factory = mock(DynamicAiClientFactory.class);
        assertThatThrownBy(() -> new HybridDocumentParser(factory, 100_000, 0)
                .parse(imagePdf(), "large.pdf", student(), ignored -> { }))
                .isInstanceOf(java.io.IOException.class).hasMessageContaining("page limit");
        org.mockito.Mockito.verifyNoInteractions(factory);
    }

    private byte[] imagePdf() throws Exception {
        BufferedImage image = new BufferedImage(100, 80, BufferedImage.TYPE_INT_RGB);
        image.setRGB(20, 20, Color.BLUE.getRGB());
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDImageXObject imageObject = PDImageXObject.createFromByteArray(document, png.toByteArray(), "diagram.png");
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.drawImage(imageObject, 30, 30, 100, 80);
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] pdfWithImageNestedInForm() throws Exception {
        BufferedImage image = new BufferedImage(100, 80, BufferedImage.TYPE_INT_RGB);
        image.setRGB(20, 20, Color.BLUE.getRGB());
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDImageXObject imageObject = PDImageXObject.createFromByteArray(document, png.toByteArray(), "nested.png");
            PDFormXObject form = new PDFormXObject(document);
            form.setBBox(new PDRectangle(0, 0, 100, 80));
            form.setResources(new PDResources());
            try (PDFormContentStream formContent = new PDFormContentStream(form)) {
                formContent.drawImage(imageObject, 0, 0, 100, 80);
            }
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.drawForm(form);
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private User student() {
        return new User("student@example.com", "hash", "Student");
    }
}
