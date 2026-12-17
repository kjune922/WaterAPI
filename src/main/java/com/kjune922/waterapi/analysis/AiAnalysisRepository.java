package com.kjune922.waterapi.analysis;

import com.kjune922.waterapi.dashboard.RiskPairCount;
import com.kjune922.waterapi.domain.RiskLevel;
import com.kjune922.waterapi.user.AppUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AiAnalysisRepository extends JpaRepository<AiAnalysis, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update AiAnalysis a
               set a.confirmedSummary = :summary, a.confirmedAbnormalityType = :abnormalityType,
                   a.confirmedRiskLevel = :riskLevel, a.confirmedRecommendedAction = :recommendedAction,
                   a.confirmedAt = :confirmedAt, a.confirmedBy = :confirmedBy, a.reviewStatus = CONFIRMED
             where a.inspectionReport.id = :inspectionId and a.id = :analysisId
               and a.reviewStatus = PENDING_REVIEW
            """)
    int confirmPending(Long inspectionId, Long analysisId, String summary, String abnormalityType,
                       RiskLevel riskLevel, String recommendedAction, LocalDateTime confirmedAt,
                       AppUser confirmedBy);

    boolean existsByIdAndInspectionReportId(Long id, Long inspectionReportId);

    // 이미 분석된 점검일지 인지 체크
    boolean existsByInspectionReportId(Long inspectionReportId);

    // 특정 점검일지의 분석 결과 조회 (확정한 사람도 함께 가져온다. 상세 화면에서 이름을 보여주기 때문)
    @EntityGraph(attributePaths = "confirmedBy")
    Optional<AiAnalysis> findByInspectionReportId(Long inspectionReportId);

    @EntityGraph(attributePaths = {"inspectionReport", "inspectionReport.facility"})
    @Query("""
            select a from AiAnalysis a
            where (:status is null or a.reviewStatus = :status)
              and (:risk is null or (a.reviewStatus = CONFIRMED and a.confirmedRiskLevel = :risk)
                   or (a.reviewStatus = PENDING_REVIEW and a.riskLevel = :risk))
            order by a.analyzedAt desc, a.id desc
            """)
    Page<AiAnalysis> search(RiskLevel risk, AnalysisReviewStatus status, Pageable pageable);

    // 점검일지 삭제 메소드 추가
    void deleteByInspectionReport_Id(Long inspectionId);

    // 위험도에따른 총집계하는 메소드 추가
    long countByReviewStatusAndConfirmedRiskLevel(AnalysisReviewStatus status, RiskLevel riskLevel);

    long countByReviewStatus(AnalysisReviewStatus status);

    // AI 등급과 검토자 확정 등급을 조합별로 센다 (AI 검증 지표용)
    @Query("""
            select new com.kjune922.waterapi.dashboard.RiskPairCount(a.riskLevel, a.confirmedRiskLevel, count(a))
            from AiAnalysis a
            where a.reviewStatus = CONFIRMED
            group by a.riskLevel, a.confirmedRiskLevel
            """)
    List<RiskPairCount> countConfirmedRiskPairs();
}
