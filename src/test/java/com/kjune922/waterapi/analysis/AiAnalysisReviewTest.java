package com.kjune922.waterapi.analysis;

import com.kjune922.waterapi.dashboard.DashboardService;
import com.kjune922.waterapi.domain.RiskLevel;
import com.kjune922.waterapi.facility.Facility;
import com.kjune922.waterapi.facility.FacilityRepository;
import com.kjune922.waterapi.facility.FacilityType;
import com.kjune922.waterapi.inspection.InspectionReport;
import com.kjune922.waterapi.inspection.InspectionReportService;
import com.kjune922.waterapi.user.AppUser;
import com.kjune922.waterapi.user.AppUserRepository;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@WithUserDetails("inspector1") // 확정한 사람을 로그인 정보에서 가져오므로, 실제 시연용 점검자 계정으로 로그인
class AiAnalysisReviewTest {
    @Autowired MockMvc mvc;
    @Autowired FacilityRepository facilities;
    @Autowired InspectionReportService inspections;
    @Autowired AiAnalysisService analyses;

    @Autowired TransactionTemplate transactions;
    @Autowired DashboardService dashboard;
    @Autowired AppUserRepository users;
    @Autowired AiAnalysisRepository analysisRepository;

    @AfterEach
    void cleanUp() {
        inspections.deleteInspection(inspection.getId());
        facilities.deleteById(inspection.getFacility().getId());
    }

    private InspectionReport inspection;
    private AiAnalysis original;

    @BeforeEach
    void analyzeWithStub() {
        Facility facility = facilities.save(new Facility("펌프", FacilityType.PUMP, "부산"));
        inspection = inspections.registerInspection(facility.getId(), "점검 중 진동 관찰", LocalDate.now());
        original = analyses.analyzeInspection(inspection.getId());
    }

    @Test
    void 최초_확정본과_AI_원본을_같은_트랜잭션에서_조회한다() throws Exception {
        String detail = "/inspections/" + inspection.getId();
        mvc.perform(get(detail))
                .andExpect(content().string(containsString(original.getSummary())))
                .andExpect(content().string(containsString("검토 결과 확정")));

        assertThat(dashboard.getSummary().reviewPendingCount()).isEqualTo(1);
        assertThat(dashboard.getSummary().cautionCount()).isZero();
        AiAnalysis confirmed = transactions.execute(tx -> {
            assertThat(analyses.findAnalysis(inspection.getId()).orElseThrow().getReviewStatus())
                    .isEqualTo(AnalysisReviewStatus.PENDING_REVIEW);
            AiAnalysisConfirmForm form = AiAnalysisConfirmForm.from(original);
            form.setSummary("현장 재확인");
            form.setRiskLevel(RiskLevel.WARNING);
            form.setAbnormalityType("누수");
            form.setRecommendedAction("밸브 점검");
            analyses.confirm(inspection.getId(), original.getId(), form, user("inspector1").getId());
            return analyses.findAnalysis(inspection.getId()).orElseThrow();
        });
        assertThat(confirmed.getReviewStatus()).isEqualTo(AnalysisReviewStatus.CONFIRMED);
        assertThat(confirmed.getConfirmedAt()).isNotNull();
        assertThat(confirmed.getConfirmedSummary()).isEqualTo("현장 재확인");
        assertThat(confirmed.getConfirmedRiskLevel()).isEqualTo(RiskLevel.WARNING);
        assertThat(confirmed.getConfirmedAbnormalityType()).isEqualTo("누수");
        assertThat(confirmed.getConfirmedRecommendedAction()).isEqualTo("밸브 점검");
        assertThat(confirmed.getSummary()).isEqualTo(original.getSummary());
        assertThat(confirmed.getAbnormalityType()).isEqualTo(original.getAbnormalityType());
        assertThat(confirmed.getRecommendedAction()).isEqualTo(original.getRecommendedAction());
        assertThat(confirmed.getRiskLevel()).isEqualTo(original.getRiskLevel());

        mvc.perform(get(detail)).andExpect(content().string(containsString("사용자 확정본")))
                .andExpect(content().string(containsString("현장 재확인")))
                .andExpect(content().string(not(containsString("검토 결과 확정"))));

        mvc.perform(get("/analyses").param("reviewStatus", "CONFIRMED").param("riskLevel", "WARNING").param("size", "1"))
                .andExpect(content().string(containsString(original.getSummary())));
        mvc.perform(get("/analyses").param("riskLevel", "CAUTION"))
                .andExpect(content().string(not(containsString(original.getSummary()))));

        long listed = analyses.findAnalysisPage(RiskLevel.WARNING, AnalysisReviewStatus.CONFIRMED,
                PageRequest.of(0, 1)).getTotalElements();
        assertThat(listed).isEqualTo(1);
        assertThat(dashboard.getSummary().warningCount()).isEqualTo(listed);
        assertThat(dashboard.getSummary().reviewPendingCount()).isZero();
        mvc.perform(get("/")).andExpect(content().string(containsString("reviewStatus=CONFIRMED&amp;riskLevel=WARNING")));

        mvc.perform(confirmRequest().param("summary", "두 번째 요청").param("riskLevel", "NORMAL")
                        .param("abnormalityType", "없음").param("recommendedAction", "관찰"))
                .andExpect(status().isConflict());
        AiAnalysis reread = analyses.findAnalysis(inspection.getId()).orElseThrow();
        assertThat(reread.getConfirmedSummary()).isEqualTo(confirmed.getConfirmedSummary());
        assertThat(reread.getConfirmedAt()).isEqualTo(confirmed.getConfirmedAt());
    }

    @Test
    void 검토_폼을_확정하면_상세로_돌아가고_확정값이_보인다() throws Exception {
        String detail = "/inspections/" + inspection.getId();
        mvc.perform(confirmRequest().param("summary", "현장 확인 완료").param("riskLevel", "WARNING")
                        .param("abnormalityType", "누수").param("recommendedAction", "연결부 확인"))
                .andExpect(redirectedUrl(detail));
        mvc.perform(get(detail))
                .andExpect(content().string(containsString("사용자 검토 및 확정 완료")))
                .andExpect(content().string(containsString("현장 확인 완료")));
    }

    @Test
    void 잘못된_입력은_필드_오류로_표시하고_확정하지_않는다() throws Exception {
        mvc.perform(confirmRequest().param("summary", " ").param("abnormalityType", "가".repeat(101))
                        .param("riskLevel", "OTHER").param("recommendedAction", "가".repeat(1001)))
                .andExpect(status().isBadRequest())
                .andExpect(model().attributeHasFieldErrors("confirmForm", "summary", "abnormalityType",
                        "riskLevel", "recommendedAction"))
                .andExpect(view().name("inspections/detail"));
        assertThat(analyses.findAnalysis(inspection.getId()).orElseThrow().getReviewStatus())
                .isEqualTo(AnalysisReviewStatus.PENDING_REVIEW);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "INVALID")
    void 위험도_오류에서_다른_필드만_수정해도_확정되지_않는다(String invalidRisk) throws Exception {
        mvc.perform(get("/inspections/{id}", inspection.getId()))
                .andExpect(content().string(matchesPattern(
                        "(?s).*<option(?=[^>]*value=\"CAUTION\")(?=[^>]*selected)[^>]*>.*")));

        MockHttpServletRequestBuilder invalid = confirmRequest().param("summary", "입력 유지")
                .param("abnormalityType", "진동").param("recommendedAction", "");
        if (invalidRisk != null) {
            invalid.param("riskLevel", invalidRisk);
        }
        mvc.perform(invalid)
                .andExpect(status().isBadRequest())
                .andExpect(model().attributeHasFieldErrors("confirmForm", "riskLevel", "recommendedAction"))
                .andExpect(content().string(containsString("입력 유지")))
                .andExpect(content().string(matchesPattern(
                        "(?s).*<select[^>]*id=\"riskLevel\"[^>]*>\\s*<option[^>]*value=\"\"[^>]*>위험도 선택</option>.*")))
                .andExpect(content().string(not(matchesPattern(
                        "(?s).*<option(?=[^>]*value=\"(?:NORMAL|CAUTION|WARNING)\")(?=[^>]*selected)[^>]*>.*"))));

        mvc.perform(confirmRequest().param("summary", "입력 유지").param("riskLevel", "")
                        .param("abnormalityType", "진동").param("recommendedAction", "재점검"))
                .andExpect(status().isBadRequest())
                .andExpect(model().attributeHasFieldErrors("confirmForm", "riskLevel"));
        assertThat(analyses.findAnalysis(inspection.getId()).orElseThrow().getReviewStatus())
                .isEqualTo(AnalysisReviewStatus.PENDING_REVIEW);
    }

    @Test
    void 재분석_후_오래된_폼은_새_분석을_확정할_수_없다() throws Exception {
        inspections.updateInspection(inspection.getId(), "배관 누수 확인", LocalDate.now());
        AiAnalysis replacement = analyses.analyzeInspection(inspection.getId());
        mvc.perform(confirmRequest().param("summary", "예전 결과").param("riskLevel", "NORMAL")
                        .param("abnormalityType", "없음").param("recommendedAction", "관찰"))
                .andExpect(status().isNotFound());
        assertThat(analyses.findAnalysis(inspection.getId()).orElseThrow().getId()).isEqualTo(replacement.getId());
        assertThat(replacement.getReviewStatus()).isEqualTo(AnalysisReviewStatus.PENDING_REVIEW);
    }

    @Test
    void 다른_점검일지_ID로_확정할_수_없다() throws Exception {
        mvc.perform(post("/inspections/{id}/analysis/{analysisId}/confirm", inspection.getId() + 1, original.getId()).with(csrf())
                        .param("summary", "요약").param("riskLevel", "NORMAL")
                        .param("abnormalityType", "없음").param("recommendedAction", "관찰"))
                .andExpect(status().isNotFound());
        assertThat(analyses.findAnalysis(inspection.getId()).orElseThrow().getReviewStatus())
                .isEqualTo(AnalysisReviewStatus.PENDING_REVIEW);
    }

    @Test
    void 서비스_직접_호출도_입력값을_검증한다() {
        AiAnalysisConfirmForm form = AiAnalysisConfirmForm.from(original);
        form.setSummary("가".repeat(501));
        assertThatThrownBy(() -> analyses.confirm(inspection.getId(), original.getId(), form, user("inspector1").getId()))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void 확정하면_로그인한_사용자가_확정한_사람으로_저장되고_상세에_보인다() throws Exception {
        mvc.perform(confirmRequest().param("summary", "현장 확인").param("riskLevel", "WARNING")
                        .param("abnormalityType", "누수").param("recommendedAction", "밸브 교체"))
                .andExpect(redirectedUrl("/inspections/" + inspection.getId()));

        AiAnalysis confirmed = analyses.findAnalysis(inspection.getId()).orElseThrow();
        assertThat(confirmed.getConfirmedBy().getUsername()).isEqualTo("inspector1");

        mvc.perform(get("/inspections/{id}", inspection.getId()))
                .andExpect(content().string(containsString("확정한 사람")))
                .andExpect(content().string(containsString("김점검 (점검자)")));
    }

    @Test
    void 요청에_다른_사용자_번호를_넣어도_확정한_사람은_바뀌지_않는다() throws Exception {
        Long adminId = user("admin").getId();
        // 폼에 없는 값을 억지로 넣어 보낸다. 서버는 이 값을 쓰지 않아야 한다.
        mvc.perform(confirmRequest().param("summary", "조작 시도").param("riskLevel", "NORMAL")
                        .param("abnormalityType", "없음").param("recommendedAction", "관찰")
                        .param("confirmedBy", String.valueOf(adminId))
                        .param("confirmedById", String.valueOf(adminId))
                        .param("confirmedBy.id", String.valueOf(adminId)))
                .andExpect(status().is3xxRedirection());

        AiAnalysis confirmed = analyses.findAnalysis(inspection.getId()).orElseThrow();
        assertThat(confirmed.getConfirmedBy().getUsername()).isEqualTo("inspector1");
    }

    @Test
    void 확정한_사람이_없는_예전_기록은_기록_없음으로_보인다() throws Exception {
        // 로그인 기능 이전에 확정된 기록처럼 확정한 사람 없이 확정한다
        transactions.executeWithoutResult(tx -> analysisRepository.confirmPending(inspection.getId(), original.getId(),
                "예전 확정", "UNKNOWN", RiskLevel.CAUTION, "확인", java.time.LocalDateTime.now(), null));

        mvc.perform(get("/inspections/{id}", inspection.getId()))
                .andExpect(content().string(containsString("예전 확정")))
                .andExpect(content().string(containsString("기록 없음")));
    }

    private AppUser user(String username) {
        return users.findByUsername(username).orElseThrow();
    }

    private MockHttpServletRequestBuilder confirmRequest() {
        return post("/inspections/{id}/analysis/{analysisId}/confirm", inspection.getId(), original.getId()).with(csrf());
    }
}
