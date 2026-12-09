package io.github.biswajitsarkarsystems.employeeapi.repository;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Query("""
            SELECT rt FROM RefreshToken rt
            JOIN FETCH rt.userAccount ua
            LEFT JOIN FETCH ua.employee
            WHERE rt.tokenHash = :tokenHash
            """)
    Optional<RefreshToken> findByTokenHashWithUser(@Param("tokenHash") String tokenHash);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
            UPDATE RefreshToken rt
            SET rt.revokedAt = :revokedAt
            WHERE rt.tokenFamilyId = :familyId
              AND rt.revokedAt IS NULL
            """)
    int revokeActiveTokensInFamily(
            @Param("familyId") String familyId,
            @Param("revokedAt") Instant revokedAt);

    @Modifying
    @Query("""
            UPDATE RefreshToken rt
            SET rt.revokedAt = :revokedAt
            WHERE rt.userAccount.id = :userAccountId
              AND rt.revokedAt IS NULL
            """)
    int revokeAllActiveTokensForUser(
            @Param("userAccountId") Long userAccountId,
            @Param("revokedAt") Instant revokedAt);
}