package com.kjune922.waterapi.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    // 시연용 계정이 켜져 있을 때만 로그인 화면에 계정 안내를 보여준다
    @Value("${waterapi.demo-users.enabled:false}")
    private boolean demoUsersEnabled;

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("demoUsersEnabled", demoUsersEnabled);
        return "login";
    }
}
