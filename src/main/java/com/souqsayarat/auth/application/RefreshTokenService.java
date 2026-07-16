package com.souqsayarat.auth.application;

import com.souqsayarat.auth.RefreshToken;
import com.souqsayarat.auth.RefreshTokenRepository;
import com.souqsayarat.auth.application.port.TokenIssuer;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(30);
    private static final int RAW_TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenIssuer tokenIssuer;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Creates the refresh-token use case with persistence, access-token, and time dependencies.
     *
     * @param refreshTokenRepository repository for hashed refresh tokens
     * @param tokenIssuer abstraction issuing short-lived access tokens
     * @param clock clock used for expiry and revocation timestamps
     */
    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository,
                               TokenIssuer tokenIssuer, Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenIssuer = tokenIssuer;
        this.clock = clock;
    }

    /**
     * Starts a new session: issues an access token plus the first refresh token of a new family.
     *
     * @param dealer authenticated dealer
     * @return access and refresh token pair; the refresh token is only ever returned here
     */
    @Transactional
    public IssuedTokens issue(Dealer dealer) {
        String accessToken = tokenIssuer.generateToken(
                dealer.getId(), dealer.getEmail(), dealer.getRole());
        String rawRefreshToken = persistNewToken(dealer, UUID.randomUUID().toString());
        return new IssuedTokens(accessToken, rawRefreshToken);
    }

    /**
     * Exchanges a valid refresh token for a fresh access/refresh pair and retires the old one.
     *
     * <p>Presenting an already-rotated token is treated as theft: the entire rotation family
     * is revoked so neither the attacker nor the stale client keeps a working session. That
     * revocation must survive the rejection, so the transaction does not roll back on the
     * uniform error.</p>
     *
     * @param rawRefreshToken raw refresh token presented by the client
     * @return replacement access and refresh token pair
     * @throws ApplicationException when the token is unknown, reused, or expired
     */
    @Transactional(noRollbackFor = ApplicationException.class)
    public IssuedTokens rotate(String rawRefreshToken) {
        RefreshToken current = refreshTokenRepository.findByTokenHash(hashToken(rawRefreshToken))
                .orElseThrow(this::invalidToken);

        Instant now = clock.instant();
        if (current.getRevokedAt() != null) {
            revokeFamily(current.getFamilyId(), now);
            throw invalidToken();
        }
        if (!current.getExpiresAt().isAfter(now)) {
            throw invalidToken();
        }

        Dealer dealer = current.getDealer();
        String accessToken = tokenIssuer.generateToken(
                dealer.getId(), dealer.getEmail(), dealer.getRole());
        String rawSuccessor = persistNewToken(dealer, current.getFamilyId());
        current.setRevokedAt(now);
        current.setReplacedBy(latestTokenId(current.getFamilyId()));
        return new IssuedTokens(accessToken, rawSuccessor);
    }

    /**
     * Revokes the rotation family of a presented token when it belongs to the caller.
     *
     * <p>Unknown tokens and tokens owned by another account are ignored silently so logout
     * stays idempotent and cannot be used to probe or revoke other users' sessions.</p>
     *
     * @param rawRefreshToken raw refresh token presented at logout
     * @param dealerId authenticated caller identifier
     */
    @Transactional
    public void revoke(String rawRefreshToken, Long dealerId) {
        refreshTokenRepository.findByTokenHash(hashToken(rawRefreshToken))
                .filter(token -> token.getDealer().getId().equals(dealerId))
                .ifPresent(token -> revokeFamily(token.getFamilyId(), clock.instant()));
    }

    /**
     * Revokes every active session of a dealer, e.g. after a password change or reset.
     *
     * @param dealerId dealer whose sessions are terminated
     */
    @Transactional
    public void revokeAll(Long dealerId) {
        Instant now = clock.instant();
        refreshTokenRepository.findAllByDealerIdAndRevokedAtIsNull(dealerId)
                .forEach(token -> token.setRevokedAt(now));
    }

    /**
     * Persists a hashed refresh token for a dealer and returns its raw value.
     *
     * @param dealer token owner
     * @param familyId rotation family the token joins
     * @return raw token for the client
     */
    private String persistNewToken(Dealer dealer, String familyId) {
        byte[] bytes = new byte[RAW_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken token = new RefreshToken();
        token.setDealer(dealer);
        token.setTokenHash(hashToken(rawToken));
        token.setFamilyId(familyId);
        token.setExpiresAt(clock.instant().plus(REFRESH_TOKEN_LIFETIME));
        refreshTokenRepository.save(token);
        return rawToken;
    }

    /**
     * Revokes every active token in one rotation family.
     *
     * @param familyId rotation family identifier
     * @param now revocation timestamp
     */
    private void revokeFamily(String familyId, Instant now) {
        refreshTokenRepository.findAllByFamilyIdAndRevokedAtIsNull(familyId)
                .forEach(token -> token.setRevokedAt(now));
    }

    /**
     * Returns the identifier of the newest token in a family for the rotation audit link.
     *
     * @param familyId rotation family identifier
     * @return newest active token identifier, or {@code null} when none exists
     */
    private Long latestTokenId(String familyId) {
        return refreshTokenRepository.findAllByFamilyIdAndRevokedAtIsNull(familyId).stream()
                .map(RefreshToken::getId)
                .max(Long::compareTo)
                .orElse(null);
    }

    /**
     * Hashes a raw refresh token for storage and lookup.
     *
     * @param rawToken raw token value
     * @return hex-encoded SHA-256 hash
     */
    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required but unavailable", exception);
        }
    }

    /**
     * Creates the uniform error used for every rotation failure to avoid oracle behavior.
     *
     * @return unauthorized application exception
     */
    private ApplicationException invalidToken() {
        return new ApplicationException(ErrorType.UNAUTHORIZED, "Invalid refresh token");
    }

    public record IssuedTokens(String accessToken, String refreshToken) {
    }
}
