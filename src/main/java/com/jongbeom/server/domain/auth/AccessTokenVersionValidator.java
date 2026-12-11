package com.jongbeom.server.domain.auth;

import com.jongbeom.server.domain.user.repository.UserRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * access 토큰 즉시 무효화 — 요청마다 토큰의 사용자가 아직 있고 ver 클레임이 users.token_version 과 같은지 본다.
 * 로그아웃(버전 +1)·탈퇴(행 삭제) 뒤 남은 access 토큰은 만료 전이라도 401 이 된다. 무효화 수단은 여전히 버전 하나뿐이고
 * 토큰 자체는 DB 에 저장하지 않는다. 비용은 인증 요청당 PK 조회 1회.
 *
 * <p>ver 가 없는 토큰은 이 검사 도입 전 발급분이다. 버전 대조 없이 사용자 존재만 보고 통과시킨다 —
 * access 수명(1시간)이 지나면 사라지므로 배포 때 전 사용자를 다시 로그인시키지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccessTokenVersionValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error REVOKED =
            new OAuth2Error("invalid_token", "무효화된 토큰입니다.", null);

    private final UserRepository userRepository;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Optional<Integer> current = currentVersion(jwt.getSubject());
        if (current.isEmpty()) {
            log.info("access 토큰 거부(사용자 없음) sub={}", jwt.getSubject());
            return OAuth2TokenValidatorResult.failure(REVOKED);
        }
        Number version = jwt.getClaim(JwtTokenProvider.VERSION_CLAIM);
        if (version != null && version.intValue() != current.get()) {
            log.info("access 토큰 거부(버전 불일치 — 로그아웃됨) userId={}", jwt.getSubject());
            return OAuth2TokenValidatorResult.failure(REVOKED);
        }
        return OAuth2TokenValidatorResult.success();
    }

    private Optional<Integer> currentVersion(String subject) {
        try {
            return userRepository.findTokenVersionById(Long.parseLong(subject));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
