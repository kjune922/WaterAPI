package com.kjune922.waterapi.notification;

import com.kjune922.waterapi.user.AppUser;
import com.kjune922.waterapi.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 확정 알림을 WebSocket으로 보낸다.
 *
 * AFTER_COMMIT: 확정이 DB에 실제로 저장(커밋)된 뒤에만 보낸다.
 * 저장 중에 보냈다가 롤백되면, 확정되지 않았는데 "확정됐다"는 알림이 나가기 때문이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConfirmationNoticeSender {

    static final String TOPIC = "/topic/inspections/";

    private final SimpMessageSendingOperations messagingTemplate;
    private final AppUserRepository userRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(AnalysisConfirmedEvent event) {
        try {
            String name = userRepository.findById(event.confirmedByUserId())
                    .map(AppUser::getDisplayName)
                    .orElse("다른 사용자");
            String level = event.riskLevel().getDescription();
            ConfirmationNotice notice = new ConfirmationNotice(event.inspectionId(), name,
                    event.riskLevel().name(), level,
                    name + "님이 이 점검일지의 분석을 \"" + level + "\"(으)로 확정했습니다.");
            messagingTemplate.convertAndSend(TOPIC + event.inspectionId(), notice);
        } catch (RuntimeException e) {
            // 알림은 부가 기능이다. 알림 발송이 실패해도 이미 저장된 확정은 그대로 두고 기록만 남긴다.
            log.warn("확정 알림 발송 실패: inspectionId={}", event.inspectionId(), e);
        }
    }
}
