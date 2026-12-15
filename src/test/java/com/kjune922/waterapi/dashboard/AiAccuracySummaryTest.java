package com.kjune922.waterapi.dashboard;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.kjune922.waterapi.domain.RiskLevel.CAUTION;
import static com.kjune922.waterapi.domain.RiskLevel.NORMAL;
import static com.kjune922.waterapi.domain.RiskLevel.WARNING;
import static org.assertj.core.api.Assertions.assertThat;

class AiAccuracySummaryTest {

    @Test
    void 일치_과소평가_과대평가를_나눠서_센다() {
        AiAccuracySummary summary = AiAccuracySummary.from(List.of(
                new RiskPairCount(CAUTION, CAUTION, 6L),   // 일치
                new RiskPairCount(NORMAL, WARNING, 1L),    // 과소평가, 위험을 놓침
                new RiskPairCount(CAUTION, WARNING, 1L),   // 과소평가, 위험을 놓침
                new RiskPairCount(WARNING, NORMAL, 2L)     // 과대평가
        ));

        assertThat(summary.confirmedCount()).isEqualTo(10);
        assertThat(summary.matchCount()).isEqualTo(6);
        assertThat(summary.underCount()).isEqualTo(2);
        assertThat(summary.overCount()).isEqualTo(2);
        assertThat(summary.missedWarningCount()).isEqualTo(2);
        assertThat(summary.confirmedWarningCount()).isEqualTo(2);

        assertThat(summary.matchRate()).isEqualTo(60.0);
        assertThat(summary.underRate()).isEqualTo(20.0);
        assertThat(summary.overRate()).isEqualTo(20.0);
        assertThat(summary.count(NORMAL, WARNING)).isEqualTo(1);
    }

    @Test
    void 비율은_소수점_첫째_자리까지_반올림한다() {
        AiAccuracySummary summary = AiAccuracySummary.from(List.of(
                new RiskPairCount(NORMAL, NORMAL, 2L),
                new RiskPairCount(NORMAL, CAUTION, 1L)
        ));

        assertThat(summary.matchRate()).isEqualTo(66.7);
        assertThat(summary.underRate()).isEqualTo(33.3);
    }

    @Test
    void 확정된_결과가_없으면_비율은_0이고_데이터_없음으로_표시한다() {
        AiAccuracySummary summary = AiAccuracySummary.from(List.of());

        assertThat(summary.hasData()).isFalse();
        assertThat(summary.matchRate()).isZero();
        assertThat(summary.underRate()).isZero();
    }

    @Test
    void 등급이_비어_있는_줄은_계산에서_뺀다() {
        AiAccuracySummary summary = AiAccuracySummary.from(List.of(
                new RiskPairCount(CAUTION, null, 3L),
                new RiskPairCount(CAUTION, CAUTION, 1L)
        ));

        assertThat(summary.confirmedCount()).isEqualTo(1);
        assertThat(summary.matchRate()).isEqualTo(100.0);
    }
}
