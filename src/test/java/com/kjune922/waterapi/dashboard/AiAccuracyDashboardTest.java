package com.kjune922.waterapi.dashboard;

import com.kjune922.waterapi.analysis.AiAnalysis;
import com.kjune922.waterapi.analysis.AiAnalysisConfirmForm;
import com.kjune922.waterapi.analysis.AiAnalysisService;
import com.kjune922.waterapi.domain.RiskLevel;
import com.kjune922.waterapi.facility.Facility;
import com.kjune922.waterapi.facility.FacilityRepository;
import com.kjune922.waterapi.facility.FacilityType;
import com.kjune922.waterapi.inspection.InspectionReport;
import com.kjune922.waterapi.inspection.InspectionReportService;
import com.kjune922.waterapi.user.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Stub AI는 항상 "주의(CAUTION)"를 돌려준다.
 * 검토자가 주의, 위험, 정상으로 각각 확정하면 일치 1, 과소평가 1, 과대평가 1이 되어야 한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN") // 화면 요청은 로그인이 필요해서 관리자로 로그인한 상태로 테스트
class AiAccuracyDashboardTest {

    @Autowired MockMvc mvc;
    @Autowired FacilityRepository facilities;
    @Autowired InspectionReportService inspections;
    @Autowired AiAnalysisService analyses;
    @Autowired DashboardService dashboard;
    @Autowired AppUserRepository users;

    private Facility facility;
    private final List<Long> inspectionIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        inspectionIds.forEach(inspections::deleteInspection);
        facilities.deleteById(facility.getId());
    }

    @Test
    void 검토자가_확정한_등급과_AI_등급을_비교해_대시보드에_보여준다() throws Exception {
        facility = facilities.save(new Facility("지표 테스트 펌프", FacilityType.PUMP, "부산"));

        analyzeAndConfirm(RiskLevel.CAUTION);  // AI 주의, 검토자 주의 -> 일치
        analyzeAndConfirm(RiskLevel.WARNING);  // AI 주의, 검토자 위험 -> 과소평가
        analyzeAndConfirm(RiskLevel.NORMAL);   // AI 주의, 검토자 정상 -> 과대평가

        AiAccuracySummary accuracy = dashboard.getAiAccuracy();
        assertThat(accuracy.confirmedCount()).isEqualTo(3);
        assertThat(accuracy.matchCount()).isEqualTo(1);
        assertThat(accuracy.underCount()).isEqualTo(1);
        assertThat(accuracy.overCount()).isEqualTo(1);
        assertThat(accuracy.missedWarningCount()).isEqualTo(1);
        assertThat(accuracy.count(RiskLevel.CAUTION, RiskLevel.WARNING)).isEqualTo(1);

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("AI 판단 검증")))
                .andExpect(content().string(containsString("33.3%")));
    }

    private void analyzeAndConfirm(RiskLevel confirmedRisk) {
        InspectionReport report = inspections.registerInspection(facility.getId(), "펌프 진동 관찰", LocalDate.now());
        inspectionIds.add(report.getId());
        AiAnalysis original = analyses.analyzeInspection(report.getId());

        AiAnalysisConfirmForm form = AiAnalysisConfirmForm.from(original);
        form.setRiskLevel(confirmedRisk);
        analyses.confirm(report.getId(), original.getId(), form, users.findByUsername("inspector1").orElseThrow().getId());
    }
}
