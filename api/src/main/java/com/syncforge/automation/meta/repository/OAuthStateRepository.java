package com.syncforge.automation.meta.repository;

import com.syncforge.automation.meta.entity.OAuthState;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OAuthStateRepository extends JpaRepository<OAuthState, UUID> {

    /** Travado: duas voltas da Meta com o mesmo state não passam as duas. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OAuthState> findLockedByStateHash(byte[] stateHash);

    @Modifying
    @Query("delete from OAuthState s where s.expiresAt < :instant")
    void deleteExpiredBefore(@Param("instant") Instant instant);
}
