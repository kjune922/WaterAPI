package com.kjune922.waterapi.dashboard;

import com.kjune922.waterapi.analysis.AiAnalysisRepository;
import com.kjune922.waterapi.analysis.AnalysisReviewStatus;
import com.kjune922.waterapi.domain.RiskLevel;
import com.kjune922.waterapi.facility.FacilityRepository;
import com.kjune922.waterapi.inspection.InspectionReportRepository;
import com.kjune922.waterapi.inspection.ProcessingStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final FacilityRepository facilityRepository;
    private final InspectionReportRepository inspectionReportRepository;
    private final AiAnalysisRepository aiAnalysisRepository;

    public DashboardSummary getSummary() {
        return new DashboardSummary(
                facilityRepository.count(),
                inspectionReportRepository.count(),

                inspectionReportRepository.countByProcessingStatus(
                        ProcessingStatus.PENDING
                ),
                inspectionReportRepository.countByProcessingStatus(
                        ProcessingStatus.IN_PROGRESS
                ),
                inspectionReportRepository.countByProcessingStatus(
                        ProcessingStatus.COMPLETED
                ),

                aiAnalysisRepository.count(),
                aiAnalysisRepository.countByReviewStatus(AnalysisReviewStatus.PENDING_REVIEW),

                aiAnalysisRepository.countByReviewStatusAndConfirmedRiskLevel(AnalysisReviewStatus.CONFIRMED,
                        RiskLevel.NORMAL
                ),
                aiAnalysisRepository.countByReviewStatusAndConfirmedRiskLevel(AnalysisReviewStatus.CONFIRMED,
                        RiskLevel.CAUTION
                ),
                aiAnalysisRepository.countByReviewStatusAndConfirmedRiskLevel(AnalysisReviewStatus.CONFIRMED,
                        RiskLevel.WARNING
                )
        );
    }

    // AI 판단과 검토자 판단을 비교한 지표
    public AiAccuracySummary getAiAccuracy() {
        return AiAccuracySummary.from(aiAnalysisRepository.countConfirmedRiskPairs());
    }
}
