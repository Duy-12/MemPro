package com.duy.edupath.ingestion;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Maps an ingestion failure to a stable error {@code code} plus a specific,
 * user-facing Vietnamese message without leaking stack traces or secrets.
 *
 * <p>The code is persisted by prefixing the stored {@code errorMessage} with
 * {@code [CODE] } (see {@link #withCodePrefix}); DTO/SSE layers recover it via
 * {@link #extractCode}. This avoids a DB column + Flyway migration for what is
 * display metadata, and rows written before codes existed simply yield
 * {@code null}. Codes are part of the API contract (documented in
 * {@code docs/architecture/api-specification.md}) and must not be renamed.
 */
final class IngestionErrorClassifier {

    /** Failure that never reached the classifier: the processing queue was full. */
    static final String QUEUE_FULL_CODE = "INGESTION_QUEUE_FULL";

    private static final Pattern CODE_PREFIX = Pattern.compile("^\\[(INGESTION_[A-Z_]+)] ");

    record Classification(String code, String message) {
    }

    private IngestionErrorClassifier() {
    }

    static String userMessage(Throwable failure) {
        return classify(failure).message();
    }

    static Classification classify(Throwable failure) {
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
            return new Classification("INGESTION_CONTENT_FILTER",
                    "AI bị bộ lọc nội dung chặn khi đọc tài liệu này (ví dụ trang sách bị coi là "
                            + "sao chép nguyên văn). Hãy thử lại, chia nhỏ tài liệu, hoặc chuyển ingestion "
                            + "sang Ollama local trong Cài đặt AI.");
        }
        if (containsAny(text, "429", "rate limit", "rate_limit", "quota", "resource_exhausted",
                "too many requests")) {
            return new Classification("INGESTION_RATE_LIMIT",
                    "AI đang bị giới hạn tần suất gọi (rate limit/quota). Hãy chờ vài phút rồi "
                            + "tải lại, hoặc chuyển sang Ollama local trong Cài đặt AI.");
        }
        if (containsAny(text, "401", "403", "unauthorized", "forbidden", "api key", "api_key",
                "invalid authentication", "permission denied")) {
            return new Classification("INGESTION_AUTH",
                    "API key AI không hợp lệ hoặc không có quyền truy cập. Hãy kiểm tra lại key "
                            + "trong Cài đặt AI (hoặc biến CLOUD_AI_API_KEY) rồi tải lại.");
        }
        if (containsAny(text, "404", "model not found", "not found for api version",
                "is not supported", "unknown model")) {
            return new Classification("INGESTION_MODEL_NOT_FOUND",
                    "Model AI được cấu hình không tồn tại hoặc không khả dụng với key hiện tại. "
                            + "Hãy kiểm tra tên model trong Cài đặt AI rồi tải lại.");
        }
        if (containsAny(text, "connect", "timeout", "timed out", "unknownhost", "connection refused",
                "resourceaccessexception")) {
            return new Classification("INGESTION_CONNECTION",
                    "Không kết nối được tới dịch vụ AI. Hãy kiểm tra mạng/Ollama đang chạy rồi "
                            + "tải lại.");
        }
        if (containsAny(text, "no readable text", "empty transcription", "contains no pages",
                "unsupported or mismatched", "document is empty")) {
            return new Classification("INGESTION_UNREADABLE_FILE",
                    "Không đọc được nội dung từ tài liệu này. Hãy kiểm tra file (PDF/DOCX/PPTX/ảnh "
                            + "hợp lệ, không hỏng) rồi tải lại.");
        }
        if (containsAny(text, "exceeds the configured")) {
            return new Classification("INGESTION_TOO_LARGE",
                    "Tài liệu vượt quá giới hạn xử lý (số trang hoặc độ dài nội dung). "
                            + "Hãy chia nhỏ tài liệu rồi tải lại.");
        }
        return new Classification("INGESTION_UNKNOWN",
                "Xử lý tài liệu thất bại. Hãy kiểm tra tài liệu và Cài đặt AI rồi tải lại; "
                        + "nếu vẫn lỗi, xem log backend để biết nguyên nhân chi tiết.");
    }

    /** Stored/displayed form: {@code [CODE] message}. */
    static String withCodePrefix(Classification classification) {
        return "[" + classification.code() + "] " + classification.message();
    }

    static String withCodePrefix(String code, String message) {
        return "[" + code + "] " + message;
    }

    /** Recovers the code from a stored {@code errorMessage}; {@code null} for legacy rows. */
    static String extractCode(String errorMessage) {
        if (errorMessage == null) {
            return null;
        }
        Matcher matcher = CODE_PREFIX.matcher(errorMessage);
        return matcher.find() ? matcher.group(1) : null;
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
