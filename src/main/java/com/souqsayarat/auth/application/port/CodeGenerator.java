package com.souqsayarat.auth.application.port;

public interface CodeGenerator {

    /**
     * Generates a fresh one-time verification code.
     *
     * @return unpredictable code of the configured length
     */
    String generate();
}
