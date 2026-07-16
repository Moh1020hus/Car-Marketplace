package com.souqsayarat.dealer;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "dealers")
@Getter
@Setter
@NoArgsConstructor
public class Dealer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 255)
    private String email;

    // Nullable: Google-authenticated accounts have no local password.
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    // Nullable for Google accounts; collected later (e.g. when posting a listing).
    @Column(length = 30)
    private String phone;

    // Nullable for Google accounts; collected later.
    @Column(length = 100)
    private String city;

    // Google's stable user id (the ID token "sub"). Null for local accounts. Unique.
    @Column(name = "google_sub", length = 255)
    private String googleSub;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", nullable = false, length = 20)
    private AuthProvider authProvider = AuthProvider.LOCAL;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DealerRole role = DealerRole.DEALER;

    @Column(name = "banned_at")
    private Instant bannedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_tier", nullable = false, length = 20)
    private SubscriptionTier subscriptionTier = SubscriptionTier.FREE;

    // Nullable: no expiry for FREE, or an admin-granted indefinite paid tier.
    @Column(name = "subscription_expires_at")
    private Instant subscriptionExpiresAt;

    @Column(name = "boost_credits", nullable = false)
    private int boostCredits;

    // Set by the monthly tier grant; prevents double-granting within one window.
    @Column(name = "boost_credits_granted_at")
    private Instant boostCreditsGrantedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
