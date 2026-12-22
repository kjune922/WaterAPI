package com.kjune922.waterapi.analysis;

import com.kjune922.waterapi.client.InspectionAiClient;
import com.kjune922.waterapi.domain.RiskLevel;
import com.kjune922.waterapi.dto.InspectionAnalysisResponse;
import com.kjune922.waterapi.exception.AlreadyConfirmedException;
import com.kjune922.waterapi.exception.DuplicateAnalysisException;
import com.kjune922.waterapi.exception.OpenAiAnalysisException;
import com.kjune922.waterapi.exception.ResourceNotFoundException;
import com.kjune922.waterapi.inspection.InspectionReport;
import com.kjune922.waterapi.inspection.InspectionReportRepository;
import com.kjune922.waterapi.notification.AnalysisConfirmedEvent;
import com.kjune922.waterapi.user.AppUser;
import com.kjune922.waterapi.user.AppUserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Validated
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiAnalysisService {

    private final InspectionReportRepository inspectionReportRepository;
    private final AiAnalysisRepository aiAnalysisRepository;
    private final InspectionAiClient inspectionAiClient;
    private final AnalysisResultWriter resultWriter;
    private final AppUserRepository appUserRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(propagation = Propagation.NEVER)
    public AiAnalysis analyzeInspection(Long inspectionReportId) {
        InspectionReport inspectionReport = inspectionReportRepository.findWithAnswers(inspectionReportId)
                .orElseThrow(() -> new ResourceNotFoundException("점검일지를 찾을 수 없습니다."));

        if(aiAnalysisRepository.existsByInspectionReportId(inspectionReportId)){
            throw new DuplicateAnalysisException("이미 AI 분석이 완료된 점검일지입니다.");
        }

        long revision = inspectionReport.getInputRevision();
        String input = AnalysisInput.from(inspectionReport);
        InspectionAnalysisResponse response = inspectionAiClient.analyze(input);
        validateResponse(response);
        return resultWriter.save(inspectionReportId, revision, response);
    }

    // 외부 시스템의 응답도 DB 제약과 업무 기준을 만족해야 저장한다.
    private void validateResponse(InspectionAnalysisResponse response) {
        if (response == null || response.getRiskLevel() == null) {
            throw new OpenAiAnalysisException(OpenAiAnalysisException.Reason.INVALID_RESPONSE, "AI 분석 결과의 필수 항목이 누락되었습니다.");
        }
        validateText(response.getSummary(), 500);
        validateText(response.getAbnormalityType(), 100);
        validateText(response.getRecommendedAction(), 1000);
    }

    private void validateText(String text, int maximumLength) {
        if (text == null || text.isBlank() || text.length() > maximumLength) {
            throw new OpenAiAnalysisException(OpenAiAnalysisException.Reason.INVALID_RESPONSE, "AI 분석 결과의 내용 또는 길이가 저장 기준에 맞지 않습니다.");
        }
    }

    /**
     * 검토 결과를 확정한다.
     * 확정한 사람(confirmedByUserId)은 컨트롤러가 로그인 정보에서 꺼내 넘긴다. 요청 값에서 받지 않는다.
     * 확정 내용과 확정한 사람을 UPDATE 한 문장으로 함께 저장해서, 동시에 확정해도 내용과 사람이 엇갈리지 않는다.
     */
    @Transactional
    public void confirm(Long inspectionId, Long analysisId, @NotNull @Valid AiAnalysisConfirmForm form,
                        @NotNull Long confirmedByUserId) {
        // getReferenceById는 DB를 조회하지 않고 id만 가진 대리 객체를 만든다. UPDATE에는 id만 필요하다.
        AppUser confirmedBy = appUserRepository.getReferenceById(confirmedByUserId);
        int changed = aiAnalysisRepository.confirmPending(inspectionId, analysisId, form.getSummary(),
                form.getAbnormalityType(), form.getRiskLevel(), form.getRecommendedAction(), LocalDateTime.now(),
                confirmedBy);
        if (changed == 1) {
            // 확정 알림. 지금 바로 보내지 않고, 이 트랜잭션이 커밋된 뒤 ConfirmationNoticeSender가 보낸다.
            eventPublisher.publishEvent(new AnalysisConfirmedEvent(inspectionId, confirmedByUserId, form.getRiskLevel()));
            return;
        }
        if (aiAnalysisRepository.existsByIdAndInspectionReportId(analysisId, inspectionId)) {
            throw new AlreadyConfirmedException();
        }
        throw new ResourceNotFoundException("해당 점검일지의 분석을 찾을 수 없습니다.");
    }

    public Optional<AiAnalysis> findAnalysis(Long inspectionReportId) {
        return aiAnalysisRepository.findByInspectionReportId(inspectionReportId);
    }

    public List<AiAnalysis> findAnalysisByRiskLevel(RiskLevel riskLevel) {
        return findAnalysisPage(riskLevel, null, Pageable.unpaged()).getContent();
    }

    public Page<AiAnalysis> findAnalysisPage(RiskLevel riskLevel, AnalysisReviewStatus status, Pageable pageable) {
        return aiAnalysisRepository.search(riskLevel, status, pageable);
    }
}
