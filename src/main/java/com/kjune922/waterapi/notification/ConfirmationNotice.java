package com.kjune922.waterapi.notification;

/**
 * 브라우저로 보내는 확정 알림 내용 (JSON으로 바뀌어 전달된다).
 */
public record ConfirmationNotice(Long inspectionId, String confirmedByName, String riskLevel,
                                 String riskLevelDescription, String message) {
}
