package com.jongbeom.server.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.jongbeom.server.domain.user.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class AccessTokenVersionValidatorTest {

    UserRepository userRepository;
    AccessTokenVersionValidator validator;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        validator = new AccessTokenVersionValidator(userRepository);
    }

    @Test
    void ver가_현재_버전과_같으면_통과한다() {
        given(userRepository.findTokenVersionById(7L)).willReturn(Optional.of(2));

        assertThat(validator.validate(jwt("7", b -> b.claim("ver", 2))).hasErrors()).isFalse();
    }

    @Test
    void ver가_현재_버전과_다르면_거부한다() {
        given(userRepository.findTokenVersionById(7L)).willReturn(Optional.of(3));

        assertThat(validator.validate(jwt("7", b -> b.claim("ver", 2))).hasErrors()).isTrue();
    }

    @Test
    void 사용자가_없으면_거부한다() {
        given(userRepository.findTokenVersionById(7L)).willReturn(Optional.empty());

        assertThat(validator.validate(jwt("7", b -> b.claim("ver", 0))).hasErrors()).isTrue();
    }

    @Test
    void ver가_없는_이전_발급분은_사용자가_있으면_통과한다() {
        given(userRepository.findTokenVersionById(7L)).willReturn(Optional.of(5));

        assertThat(validator.validate(jwt("7", b -> { })).hasErrors()).isFalse();
    }

    @Test
    void ver가_없는_이전_발급분도_사용자가_없으면_거부한다() {
        given(userRepository.findTokenVersionById(7L)).willReturn(Optional.empty());

        assertThat(validator.validate(jwt("7", b -> { })).hasErrors()).isTrue();
    }

    @Test
    void subject가_숫자가_아니면_조회없이_거부한다() {
        assertThat(validator.validate(jwt("abc", b -> b.claim("ver", 0))).hasErrors()).isTrue();
        verify(userRepository, never()).findTokenVersionById(anyLong());
    }

    private static Jwt jwt(String subject, Consumer<Jwt.Builder> customizer) {
        Jwt.Builder builder = Jwt.withTokenValue("t")
                .header("alg", "HS256")
                .subject(subject)
                .issuedAt(Instant.parse("2026-06-01T00:00:00Z"))
                .expiresAt(Instant.parse("2026-06-01T01:00:00Z"));
        customizer.accept(builder);
        return builder.build();
    }
}
