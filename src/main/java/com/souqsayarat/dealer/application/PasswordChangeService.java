package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.application.RefreshTokenService;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordChangeService {

    private final DealerRepository dealerRepository;
    private final PasswordHasher passwordHasher;
    private final RefreshTokenService refreshTokenService;

    /**
     * Creates the password-change use case with persistence and security dependencies.
     *
     * @param dealerRepository repository used to load the authenticated account
     * @param passwordHasher abstraction used to verify and hash passwords
     * @param refreshTokenService service revoking other sessions after a change
     */
    public PasswordChangeService(DealerRepository dealerRepository, PasswordHasher passwordHasher,
                                 RefreshTokenService refreshTokenService) {
        this.dealerRepository = dealerRepository;
        this.passwordHasher = passwordHasher;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     * Replaces the password of the authenticated dealer.
     *
     * <p>Accounts that already have a password must prove the current one. Google-created
     * accounts without a local password may set their first password without a current
     * value, giving them a fallback sign-in when Google is unreachable. Roadmap feature 4
     * will additionally revoke refresh tokens here once they exist.</p>
     *
     * @param dealerId authenticated dealer identifier
     * @param currentPassword current password; may be {@code null} only for password-less accounts
     * @param newPassword replacement password
     * @throws ApplicationException when the account is missing or the current password check fails
     */
    @Transactional
    public void changePassword(Long dealerId, String currentPassword, String newPassword) {
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));

        if (dealer.getPasswordHash() != null
                && (currentPassword == null
                        || !passwordHasher.matches(currentPassword, dealer.getPasswordHash()))) {
            throw new ApplicationException(ErrorType.UNAUTHORIZED, "Current password is incorrect");
        }

        dealer.setPasswordHash(passwordHasher.hash(newPassword));
        refreshTokenService.revokeAll(dealerId);
    }
}
