package com.syncforge.automation.meta.repository;

import com.syncforge.automation.meta.entity.InstagramAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstagramAccountRepository extends JpaRepository<InstagramAccount, UUID> {

    Optional<InstagramAccount> findByIgUserId(String igUserId);
}
