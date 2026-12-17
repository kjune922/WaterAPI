package com.kjune922.waterapi.user;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 사용자 역할.
 * 점검자는 점검일지 작성, AI 분석, 결과 검토와 확정까지 하고, 관리자는 시설을 관리한다.
 */
@Getter
@RequiredArgsConstructor
public enum Role {
    INSPECTOR("점검자"),
    ADMIN("관리자");

    private final String description;

    /** 스프링 시큐리티는 역할 이름 앞에 "ROLE_"을 붙여서 권한을 비교한다 */
    public String authority() {
        return "ROLE_" + name();
    }
}
