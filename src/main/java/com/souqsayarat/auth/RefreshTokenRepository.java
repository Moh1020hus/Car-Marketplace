package com.souqsayarat.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * Finds a refresh token by the SHA-256 hash of its raw value.
     *
     * @param tokenHash hex-encoded token hash
     * @return matching token when one exists
     */
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Finds the still-active tokens of one rotation family.
     *
     * @param familyId rotation family identifier
     * @return unrevoked tokens in the family
     */
    List<RefreshToken> findAllByFamilyIdAndRevokedAtIsNull(String familyId);

    /**
     * Finds every still-active token belonging to a dealer across all families.
     *
     * @param dealerId dealer identifier
     * @return unrevoked tokens for the dealer
     */
    List<RefreshToken> findAllByDealerIdAndRevokedAtIsNull(Long dealerId);
}
