package com.csit321g4.zenzone.adaptilearn.repository;

import com.csit321g4.zenzone.adaptilearn.entity.RememberedAccount;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RememberedAccountRepository extends JpaRepository<RememberedAccount, Long> {

    @EntityGraph(attributePaths = "user")
    List<RememberedAccount> findAllByDeviceTokenHashAndExpiresAtAfterOrderByCreatedAtAsc(
            String deviceTokenHash,
            Instant now);

    @EntityGraph(attributePaths = "user")
    Optional<RememberedAccount> findByDeviceTokenHashAndUser_IdAndExpiresAtAfter(
            String deviceTokenHash,
            Long userId,
            Instant now);

    Optional<RememberedAccount> findByDeviceTokenHashAndUser_Id(
            String deviceTokenHash,
            Long userId);

    boolean existsByDeviceTokenHashAndExpiresAtAfter(String deviceTokenHash, Instant now);

    long deleteByDeviceTokenHashAndUser_Id(String deviceTokenHash, Long userId);

    long deleteByDeviceTokenHashAndExpiresAtLessThanEqual(String deviceTokenHash, Instant now);

    long deleteByExpiresAtLessThanEqual(Instant now);
}
