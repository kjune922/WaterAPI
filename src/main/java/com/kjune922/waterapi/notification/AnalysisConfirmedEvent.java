package com.kjune922.waterapi.notification;

import com.kjune922.waterapi.domain.RiskLevel;

/**
 * 분석 결과가 확정되었다는 사건. AiAnalysisService가 확정에 성공했을 때 발행한다.
 * 실제 알림 발송은 ConfirmationNoticeSender가 DB 저장이 끝난 뒤에 한다.
 */
public record AnalysisConfirmedEvent(Long inspectionId, Long confirmedByUserId, RiskLevel riskLevel) {
}
