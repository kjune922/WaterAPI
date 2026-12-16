package com.kjune922.waterapi.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 시연용 계정을 만든다.
 * waterapi.demo-users.enabled=true 일 때만 동작하고, 운영 설정(prod)에서는 기본으로 꺼져 있다.
 * 이미 있는 아이디는 건너뛰므로 서버를 여러 번 켜도 중복으로 생기지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "waterapi.demo-users.enabled", havingValue = "true")
public class DemoUserInitializer implements ApplicationRunner {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${waterapi.demo-users.password:water1234!}")
    private String demoPassword;

    record DemoUser(String username, String displayName, Role role) {
    }

    static final List<DemoUser> DEMO_USERS = List.of(
            new DemoUser("inspector1", "김점검", Role.INSPECTOR),
            new DemoUser("inspector2", "이점검", Role.INSPECTOR),
            new DemoUser("reviewer1", "박검토", Role.REVIEWER),
            new DemoUser("admin", "관리자", Role.ADMIN)
    );

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (DemoUser demo : DEMO_USERS) {
            if (userRepository.existsByUsername(demo.username())) {
                continue;
            }
            userRepository.save(new AppUser(demo.username(), passwordEncoder.encode(demoPassword),
                    demo.displayName(), demo.role()));
            log.info("시연용 계정 생성: {} ({})", demo.username(), demo.role().getDescription());
        }
    }
}
