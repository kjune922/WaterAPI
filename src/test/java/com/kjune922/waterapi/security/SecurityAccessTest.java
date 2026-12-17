package com.kjune922.waterapi.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 로그인과 역할별 접근 권한 테스트.
 * 시연용 계정(DemoUserInitializer)이 테스트에서도 만들어지므로 그 계정으로 로그인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTest {

    private static final String DEMO_PASSWORD = "water1234!";

    @Autowired MockMvc mvc;

    @Test
    void 로그인하지_않으면_로그인_화면으로_보낸다() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void 로그인_화면과_상태_확인_주소는_로그인_없이_열린다() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("시연용 계정")));
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void 올바른_비밀번호로_로그인하면_대시보드로_이동한다() throws Exception {
        mvc.perform(formLogin("/login").user("inspector1").password(DEMO_PASSWORD))
                .andExpect(authenticated().withUsername("inspector1").withRoles("INSPECTOR"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void 비밀번호가_틀리면_로그인되지_않는다() throws Exception {
        mvc.perform(formLogin("/login").user("inspector1").password("wrong-password"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @WithUserDetails("inspector1")
    void 로그인하면_상단에_이름과_역할이_보인다() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("김점검")))
                .andExpect(content().string(containsString("점검자")))
                .andExpect(content().string(containsString("로그아웃")));
    }

    @Test
    @WithUserDetails("inspector1")
    void 점검자는_시설을_등록할_수_없다() throws Exception {
        mvc.perform(get("/facilities/new"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/facilities").with(csrf())
                        .param("name", "펌프").param("facilityType", "PUMP").param("location", "부산"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("admin")
    void 관리자는_시설_등록_화면을_열_수_있다() throws Exception {
        mvc.perform(get("/facilities/new"))
                .andExpect(status().isOk());
    }

    @Test
    @WithUserDetails("inspector1")
    void 점검자는_점검일지_작성_화면을_열_수_있다() throws Exception {
        mvc.perform(get("/inspections/new"))
                .andExpect(status().isOk());
    }

    @Test
    @WithUserDetails("inspector1")
    void 점검자는_AI_분석_결과_확정_주소에_들어갈_수_있다() throws Exception {
        // 권한 검사는 통과하고(403 아님), 없는 분석이라 404가 나와야 한다
        mvc.perform(post("/inspections/999999/analysis/999999/confirm").with(csrf())
                        .param("summary", "요약").param("riskLevel", "NORMAL")
                        .param("abnormalityType", "없음").param("recommendedAction", "관찰"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithUserDetails("admin")
    void CSRF_토큰이_없는_요청은_관리자라도_막는다() throws Exception {
        mvc.perform(post("/facilities")
                        .param("name", "펌프").param("facilityType", "PUMP").param("location", "부산"))
                .andExpect(status().isForbidden());
    }
}
