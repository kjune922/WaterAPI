package com.kjune922.waterapi.exception;

/**
 * AI 분석 요청이 실패했을 때 던지는 예외.
 * 실패 원인(Reason)을 함께 들고 있어서, 화면에는 원인에 맞는 안내를 보여주고 로그에는 원인을 남긴다.
 */
public class OpenAiAnalysisException extends RuntimeException {

    /** 실패 원인. 화면에 보여줄 안내 문구를 함께 가진다. */
    public enum Reason {
        CONFIGURATION("AI 분석 실패!! 분석 설정에 문제가 있습니다. 관리자에게 문의해 주세요."),
        AUTHENTICATION("AI 분석 실패!! AI 서비스 인증에 실패했습니다. 관리자에게 문의해 주세요."),
        RATE_LIMIT("AI 분석 실패!! 요청이 많아 잠시 처리할 수 없습니다. 잠시 후 다시 시도해 주세요."),
        NETWORK("AI 분석 실패!! AI 서버와 연결하지 못했습니다. 잠시 후 다시 시도해 주세요."),
        SERVER("AI 분석 실패!! AI 서버에 일시적인 문제가 있습니다. 잠시 후 다시 시도해 주세요."),
        INVALID_RESPONSE("AI 분석 실패!! AI 응답을 해석하지 못했습니다. 다시 시도해 주세요."),
        UNKNOWN("AI 분석 실패!! 다시 시도해 주세요");

        private final String userMessage;

        Reason(String userMessage) {
            this.userMessage = userMessage;
        }

        public String userMessage() {
            return userMessage;
        }
    }

    private final Reason reason;

    public OpenAiAnalysisException(String message) {
        this(Reason.UNKNOWN, message, null);
    }

    public OpenAiAnalysisException(String message, Throwable cause) {
        this(Reason.UNKNOWN, message, cause);
    }

    public OpenAiAnalysisException(Reason reason, String message) {
        this(reason, message, null);
    }

    public OpenAiAnalysisException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
