package com.kjune922.waterapi.dashboard;

import com.kjune922.waterapi.domain.RiskLevel;

import java.util.List;

/**
 * AI 판단이 검토자 판단과 얼마나 맞았는지 보여주는 지표.
 *
 * 검토자가 확정한 등급을 정답으로 보고 AI 등급과 비교한다.
 * 등급 순서는 정상(NORMAL) < 주의(CAUTION) < 위험(WARNING) 이다.
 *
 * 과소평가: AI가 실제보다 낮게 본 경우 (예: AI 정상, 검토자 위험). 현장에서 가장 위험한 실수라 따로 센다.
 * 과대평가: AI가 실제보다 높게 본 경우 (예: AI 위험, 검토자 정상). 불필요한 출동이 생길 수 있다.
 */
public record AiAccuracySummary(
        long confirmedCount,
        long matchCount,
        long underCount,
        long overCount,
        long missedWarningCount,
        long[][] matrix
) {

    private static final RiskLevel[] LEVELS = RiskLevel.values();

    public static AiAccuracySummary from(List<RiskPairCount> pairs) {
        long[][] matrix = new long[LEVELS.length][LEVELS.length];
        long confirmed = 0;
        long match = 0;
        long under = 0;
        long over = 0;
        long missedWarning = 0;

        for (RiskPairCount pair : pairs) {
            // 확정 전 데이터나 비어 있는 값은 비교할 수 없으므로 건너뛴다
            if (pair.aiRisk() == null || pair.confirmedRisk() == null || pair.total() == null) {
                continue;
            }
            int ai = pair.aiRisk().ordinal();
            int human = pair.confirmedRisk().ordinal();
            long count = pair.total();

            matrix[ai][human] += count;
            confirmed += count;

            if (ai == human) {
                match += count;
            } else if (ai < human) {
                under += count;
            } else {
                over += count;
            }

            // 검토자가 "위험"으로 확정했는데 AI는 위험으로 보지 못한 경우
            if (pair.confirmedRisk() == RiskLevel.WARNING && pair.aiRisk() != RiskLevel.WARNING) {
                missedWarning += count;
            }
        }
        return new AiAccuracySummary(confirmed, match, under, over, missedWarning, matrix);
    }

    public boolean hasData() {
        return confirmedCount > 0;
    }

    /** 일치율 (%). 확정 건이 없으면 0 */
    public double matchRate() {
        return percent(matchCount, confirmedCount);
    }

    /** 과소평가율 (%) */
    public double underRate() {
        return percent(underCount, confirmedCount);
    }

    /** 과대평가율 (%) */
    public double overRate() {
        return percent(overCount, confirmedCount);
    }

    /** 검토자가 "위험"으로 확정한 건 수 */
    public long confirmedWarningCount() {
        long total = 0;
        for (long[] row : matrix) {
            total += row[RiskLevel.WARNING.ordinal()];
        }
        return total;
    }

    /** 표의 한 칸: AI가 aiRisk로, 검토자가 confirmedRisk로 판단한 건 수 */
    public long count(RiskLevel aiRisk, RiskLevel confirmedRisk) {
        return matrix[aiRisk.ordinal()][confirmedRisk.ordinal()];
    }

    public List<RiskLevel> levels() {
        return List.of(LEVELS);
    }

    private static double percent(long part, long whole) {
        if (whole == 0) {
            return 0.0;
        }
        // 소수점 첫째 자리까지 반올림
        return Math.round(part * 1000.0 / whole) / 10.0;
    }
}
