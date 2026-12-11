package com.jongbeom.server.domain.user.repository;

import com.jongbeom.server.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** 토큰 버전만 읽는다 — 인증 요청마다 불리므로 엔티티를 올리지 않는다. 사용자가 없으면 empty. */
    @Query("select u.tokenVersion from User u where u.id = :id")
    Optional<Integer> findTokenVersionById(@Param("id") Long id);

    /** {@code SELECT ... FOR UPDATE}. 직접 쓰지 말고 {@link com.jongbeom.server.domain.user.UserWriteLock}을 거친다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockById(@Param("id") Long id);
}
