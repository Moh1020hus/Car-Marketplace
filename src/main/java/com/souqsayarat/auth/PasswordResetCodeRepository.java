package com.souqsayarat.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

    /**
     * Finds the newest unconsumed code issued to a dealer for one verification purpose.
     *
     * @param dealerId dealer identifier
     * @param purpose verification flow the code belongs to
     * @return latest active code when one exists
     */
    Optional<PasswordResetCode> findTopByDealerIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
            Long dealerId, VerificationPurpose purpose);

    /**
     * Deletes every code issued to a dealer for one verification purpose.
     *
     * @param dealerId dealer identifier
     * @param purpose verification flow whose codes are invalidated
     */
    void deleteByDealerIdAndPurpose(Long dealerId, VerificationPurpose purpose);
}
