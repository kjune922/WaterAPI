package com.kjune922.waterapi.security;

import com.kjune922.waterapi.user.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 모든 화면에 로그인한 사용자 정보를 넘겨준다. 상단 메뉴에 이름과 역할, 로그아웃 버튼을 보여주는 데 쓴다.
 * 로그인하지 않았으면 null이다.
 */
@ControllerAdvice
public class LoginUserModelAdvice {

    @ModelAttribute("loginUser")
    public LoginUser loginUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser loginUser) {
            return loginUser;
        }
        return null;
    }
}
