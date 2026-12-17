package com.kjune922.waterapi.analysis;

import com.kjune922.waterapi.domain.RiskLevel;
import com.kjune922.waterapi.inspection.InspectionReport;
import com.kjune922.waterapi.user.AppUser;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor
@Table(name = "ai_analysis")
public class AiAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_report_id", nullable = false, unique = true)
    private InspectionReport inspectionReport;

    @Column(nullable = false, length = 500)
    private String summary;

    @Column(nullable = false, length = 100)
    private String abnormalityType; // 비정상 유형

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RiskLevel riskLevel;

    @Column(nullable = false, length = 1000)
    private String recommendedAction;

    @Column(nullable = false)
    private LocalDateTime analyzedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ColumnDefault("'PENDING_REVIEW'")
    private AnalysisReviewStatus reviewStatus = AnalysisReviewStatus.PENDING_REVIEW; // 검토 대기

    @Column(length = 500)
    private String confirmedSummary;

    @Column(length = 100)
    private String confirmedAbnormalityType;

    @Enumerated(EnumType.STRING)
    private RiskLevel confirmedRiskLevel;

    @Column(length = 1000)
    private String confirmedRecommendedAction;

    private LocalDateTime confirmedAt;

    // 결과를 확정한 사람. 로그인 기능을 넣기 전에 확정된 기록은 알 수 없어서 null이다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmed_by_id")
    private AppUser confirmedBy;

    public RiskLevel getDisplayRisk() {
        return reviewStatus == AnalysisReviewStatus.CONFIRMED ? confirmedRiskLevel : riskLevel;
    }

    public AiAnalysis(InspectionReport inspectionReport, String summary, String abnormalityType, RiskLevel riskLevel, String recommendedAction, LocalDateTime analyzedAt) {
        this.inspectionReport = inspectionReport;
        this.summary = summary;
        this.abnormalityType = abnormalityType;
        this.riskLevel = riskLevel;
        this.recommendedAction = recommendedAction;
        this.analyzedAt = analyzedAt;
    }
}
