package com.duy.edupath.ingestion;

import java.util.Locale;

/**
 * Maps an ingestion failure to a specific, user-facing Vietnamese message without
 * leaking stack traces or secrets.
 */
final class IngestionErrorClassifier {

    private IngestionErrorClassifier() {
    }

    static String userMessage(Throwable failure) {
        StringBuilder chain = new StringBuilder();
        for (Throwable current = failure; current != null; current = current.getCause()) {
            chain.append(current.getClass().getSimpleName()).append(' ');
            if (current.getMessage() != null) {
                chain.append(current.getMessage()).append(' ');
            }
            if (current.getCause() == current) {
                break;
            }
        }
        String text = chain.toString().toLowerCase(Locale.ROOT);

        if (containsAny(text, "recitation", "content_filter", "content filter", "safety")) {
            return "AI bị bộ lọc nội dung chặn khi đọc tài liệu này (ví dụ trang sách bị coi là "
                    + "sao chép nguyên văn). Hãy thử lại, chia nhỏ tài liệu, hoặc chuyển ingestion "
                    + "sang Ollama local trong Cài đặt AI.";
        }
        if (containsAny(text, "429", "rate limit", "rate_limit", "quota", "resource_exhausted",
                "too many requests")) {
            return "AI đang bị giới hạn tần suất gọi (rate limit/quota). Hãy chờ vài phút rồi "
                    + "tải lại, hoặc chuyển sang Ollama local trong Cài đặt AI.";
        }
        if (containsAny(text, "401", "403", "unauthorized", "forbidden", "api key", "api_key",
                "invalid authentication", "permission denied")) {
            return "API key AI không hợp lệ hoặc không có quyền truy cập. Hãy kiểm tra lại key "
                    + "trong Cài đặt AI (hoặc biến CLOUD_AI_API_KEY) rồi tải lại.";
        }
        if (containsAny(text, "404", "model not found", "not found for api version",
                "is not supported", "unknown model")) {
            return "Model AI được cấu hình không tồn tại hoặc không khả dụng với key hiện tại. "
                    + "Hãy kiểm tra tên model trong Cài đặt AI rồi tải lại.";
        }
        if (containsAny(text, "connect", "timeout", "timed out", "unknownhost", "connection refused",
                "resourceaccessexception")) {
            return "Không kết nối được tới dịch vụ AI. Hãy kiểm tra mạng/Ollama đang chạy rồi "
                    + "tải lại.";
        }
        if (containsAny(text, "no readable text", "empty transcription", "contains no pages",
                "unsupported or mismatched", "document is empty")) {
            return "Không đọc được nội dung từ tài liệu này. Hãy kiểm tra file (PDF/DOCX/PPTX/ảnh "
                    + "hợp lệ, không hỏng) rồi tải lại.";
        }
        if (containsAny(text, "exceeds the configured")) {
            return "Tài liệu vượt quá giới hạn xử lý (số trang hoặc độ dài nội dung). "
                    + "Hãy chia nhỏ tài liệu rồi tải lại.";
        }
        return "Xử lý tài liệu thất bại. Hãy kiểm tra tài liệu và Cài đặt AI rồi tải lại; "
                + "nếu vẫn lỗi, xem log backend để biết nguyên nhân chi tiết.";
    }

    private static boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
