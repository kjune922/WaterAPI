package com.kjune922.waterapi.notification;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket(STOMP) 설정.
 *
 * 브라우저는 /ws 로 연결한 뒤 /topic/inspections/{점검일지 id} 를 구독한다.
 * 서버는 그 점검일지의 분석이 확정되면 같은 주소로 알림을 보낸다.
 *
 * /ws 연결 요청도 일반 요청처럼 SecurityConfig를 거치므로, 로그인한 사람만 연결할 수 있다.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // 서버 메모리 안의 간단한 브로커. 서버가 한 대일 때 충분하다.
        // 서버를 여러 대로 늘리면 Redis나 RabbitMQ 같은 외부 브로커로 바꿔야 모든 서버의 구독자에게 전달된다.
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }
}
