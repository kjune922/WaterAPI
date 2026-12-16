package com.kjune922.waterapi.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 로그인과 주소(URL)별 권한 설정.
 *
 * 역할별로 할 수 있는 일
 * - 점검자(INSPECTOR): 점검일지 작성
 * - 검토자(REVIEWER): AI 분석 결과 확정
 * - 관리자(ADMIN): 시설 등록, 수정, 삭제 + 모든 기능
 *
 * 여기서는 "이 역할이 이 주소에 들어올 수 있는가"만 검사한다.
 * "이 사람이 이 점검일지의 주인인가"는 주소만 봐서는 알 수 없으므로 서비스에서 따로 검사한다.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // 로그인 없이 볼 수 있는 곳
                        .requestMatchers("/login", "/css/**", "/error", "/actuator/health").permitAll()

                        // 시설 관리: 관리자만
                        .requestMatchers("/facilities/new", "/facilities/*/edit").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/facilities", "/facilities/*/edit", "/facilities/*/delete")
                        .hasRole("ADMIN")

                        // 점검일지 작성: 점검자, 관리자
                        .requestMatchers("/inspections/new", "/inspections/new/**").hasAnyRole("INSPECTOR", "ADMIN")

                        // AI 분석 결과 확정: 검토자, 관리자
                        .requestMatchers(HttpMethod.POST, "/inspections/*/analysis/*/confirm")
                        .hasAnyRole("REVIEWER", "ADMIN")

                        // 나머지는 로그인만 하면 됨
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error")
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutSuccessUrl("/login?logout")
                        .permitAll()
                );
        // CSRF 보호는 기본으로 켜져 있다. Thymeleaf의 th:action 폼에는 토큰이 자동으로 들어간다.
        return http.build();
    }

    /**
     * 비밀번호 암호화.
     * 저장 형식이 "{bcrypt}암호문"처럼 방식 이름을 앞에 붙여서, 나중에 방식을 바꿔도 예전 비밀번호를 읽을 수 있다.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
