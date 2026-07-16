package com.souqsayarat.dealer;

/**
 * How a dealer account was created / authenticates.
 * LOCAL = email + password (BCrypt). GOOGLE = Google Sign-In (no password).
 */
public enum AuthProvider {
    LOCAL,
    GOOGLE
}
