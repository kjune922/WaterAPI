package com.kjune922.waterapi.dashboard;

import com.kjune922.waterapi.domain.RiskLevel;

/**
 * 확정된 분석 결과를 (AI가 매긴 등급, 검토자가 확정한 등급) 조합별로 센 결과 한 줄.
 * 예: AI는 "주의", 검토자는 "위험"으로 확정한 건이 3건이면 (CAUTION, WARNING, 3)
 */
public record RiskPairCount(RiskLevel aiRisk, RiskLevel confirmedRisk, Long total) {
}
