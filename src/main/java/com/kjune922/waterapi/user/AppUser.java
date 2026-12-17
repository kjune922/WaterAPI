package com.kjune922.waterapi.user;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 로그인하는 사용자.
 * 테이블 이름을 users가 아니라 app_users로 한 이유: user, users는 DB에 따라 예약어라서 충돌할 수 있다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    // 암호화된 비밀번호만 저장한다. 원래 비밀번호는 저장하지 않는다.
    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false, length = 50)
    private String displayName;

    // MySQL에서 enum 타입이 아니라 VARCHAR로 저장 (V4 마이그레이션과 맞춤)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Role role;

    public AppUser(String username, String encodedPassword, String displayName, Role role) {
        this.username = username;
        this.password = encodedPassword;
        this.displayName = displayName;
        this.role = role;
    }
}
