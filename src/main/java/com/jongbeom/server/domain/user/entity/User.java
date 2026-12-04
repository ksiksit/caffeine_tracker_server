package com.jongbeom.server.domain.user.entity;

import com.jongbeom.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(nullable = false, length = 50)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    /** 토큰 버전. 리프레시 JWT 의 ver 와 같아야 재발급되고, access JWT 의 ver 와 같아야 API 가 통과한다. */
    @Column(name = "token_version", nullable = false)
    private int tokenVersion;

    private User(String email, String passwordHash, String nickname, UserRole role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.role = role;
    }

    public static User create(String email, String passwordHash, String nickname) {
        return new User(email, passwordHash, nickname, UserRole.USER);
    }

    /** 버전을 올려 지금까지 발급된 access·refresh 토큰을 전부 무효화한다(전 기기 로그아웃). */
    public void invalidateTokens() {
        this.tokenVersion++;
    }
}
