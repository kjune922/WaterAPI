package com.kjune922.waterapi.notification;

import com.kjune922.waterapi.analysis.AiAnalysis;
import com.kjune922.waterapi.analysis.AiAnalysisConfirmForm;
import com.kjune922.waterapi.analysis.AiAnalysisService;
import com.kjune922.waterapi.domain.RiskLevel;
import com.kjune922.waterapi.exception.AlreadyConfirmedException;
import com.kjune922.waterapi.facility.Facility;
import com.kjune922.waterapi.facility.FacilityRepository;
import com.kjune922.waterapi.facility.FacilityType;
import com.kjune922.waterapi.inspection.InspectionReport;
import com.kjune922.waterapi.inspection.InspectionReportService;
import com.kjune922.waterapi.user.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.support.AbstractSubscribableChannel;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 확정 알림 테스트.
 * 브라우저를 띄우지 않고, 서버가 구독자에게 보내는 메시지가 지나가는 통로(brokerChannel)를 엿봐서 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ConfirmationNoticeTest {

    @Autowired MockMvc mvc;
    @Autowired FacilityRepository facilities;
    @Autowired InspectionReportService inspections;
    @Autowired AiAnalysisService analyses;
    @Autowired AppUserRepository users;
    @Autowired TransactionTemplate transactions;
    @Autowired @Qualifier("brokerChannel") AbstractSubscribableChannel brokerChannel;

    private final List<Message<?>> sent = new CopyOnWriteArrayList<>();
    private final ChannelInterceptor recorder = new ChannelInterceptor() {
        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            sent.add(message);
            return message;
        }
    };

    private InspectionReport inspection;
    private AiAnalysis original;

    @BeforeEach
    void setUp() {
        brokerChannel.addInterceptor(recorder);
        Facility facility = facilities.save(new Facility("알림 테스트 펌프", FacilityType.PUMP, "부산"));
        inspection = inspections.registerInspection(facility.getId(), "펌프 진동 관찰", LocalDate.now());
        original = analyses.analyzeInspection(inspection.getId());
    }

    @AfterEach
    void cleanUp() {
        brokerChannel.removeInterceptor(recorder);
        inspections.deleteInspection(inspection.getId());
        facilities.deleteById(inspection.getFacility().getId());
    }

    @Test
    void 확정하면_그_점검일지를_구독한_사람에게_누가_어떤_등급으로_확정했는지_보낸다() {
        analyses.confirm(inspection.getId(), original.getId(), form(RiskLevel.WARNING), userId("inspector2"));

        List<Message<?>> notices = noticesFor(inspection.getId());
        assertThat(notices).hasSize(1);
        String body = new String((byte[]) notices.get(0).getPayload(), StandardCharsets.UTF_8);
        assertThat(body).contains("이점검").contains("WARNING").contains("위험");
    }

    @Test
    void 이미_확정된_분석을_다시_확정하면_알림을_보내지_않는다() {
        analyses.confirm(inspection.getId(), original.getId(), form(RiskLevel.CAUTION), userId("inspector1"));
        sent.clear();

        assertThatThrownBy(() -> analyses.confirm(inspection.getId(), original.getId(),
                form(RiskLevel.WARNING), userId("inspector2")))
                .isInstanceOf(AlreadyConfirmedException.class);
        assertThat(noticesFor(inspection.getId())).isEmpty();
    }

    @Test
    void 확정이_롤백되면_알림을_보내지_않는다() {
        // 바깥 트랜잭션 안에서 확정한 뒤 일부러 롤백한다. 커밋되지 않았으므로 알림도 나가면 안 된다.
        transactions.executeWithoutResult(tx -> {
            analyses.confirm(inspection.getId(), original.getId(), form(RiskLevel.WARNING), userId("inspector1"));
            tx.setRollbackOnly();
        });

        assertThat(noticesFor(inspection.getId())).isEmpty();
        assertThat(analyses.findAnalysis(inspection.getId()).orElseThrow().getConfirmedAt()).isNull();
    }

    @Test
    @WithUserDetails("inspector1")
    void 상세_화면은_알림_스크립트와_점검일지_번호를_넣어서_보낸다() throws Exception {
        mvc.perform(get("/inspections/{id}", inspection.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/js/confirm-notice.js")))
                .andExpect(content().string(containsString("data-inspection-id=\"" + inspection.getId() + "\"")))
                .andExpect(content().string(containsString("id=\"confirm-notice\"")));
    }

    @Test
    void 로그인하지_않으면_WebSocket에_연결할_수_없다() throws Exception {
        mvc.perform(get("/ws"))
                .andExpect(redirectedUrl("/login"));
    }

    private List<Message<?>> noticesFor(Long inspectionId) {
        String destination = ConfirmationNoticeSender.TOPIC + inspectionId;
        return sent.stream()
                .filter(m -> destination.equals(SimpMessageHeaderAccessor.getDestination(m.getHeaders())))
                .toList();
    }

    private AiAnalysisConfirmForm form(RiskLevel riskLevel) {
        AiAnalysisConfirmForm form = AiAnalysisConfirmForm.from(original);
        form.setRiskLevel(riskLevel);
        return form;
    }

    private Long userId(String username) {
        return users.findByUsername(username).orElseThrow().getId();
    }
}
