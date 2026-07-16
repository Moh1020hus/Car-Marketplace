package com.souqsayarat.auth;

public enum VerificationPurpose {
    PASSWORD_RESET("password reset"),
    EMAIL_VERIFICATION("email verification"),
    PHONE_VERIFICATION("phone verification");

    private final String description;

    /**
     * Associates a verification purpose with the phrase used in delivered messages.
     *
     * @param description short human-readable purpose phrase
     */
    VerificationPurpose(String description) {
        this.description = description;
    }

    /**
     * Returns the human-readable phrase describing this purpose in messages to users.
     *
     * @return purpose phrase
     */
    public String description() {
        return description;
    }
}
