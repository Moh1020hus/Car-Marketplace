package com.souqsayarat.auth.application.port;

import com.souqsayarat.auth.VerificationPurpose;

public interface VerificationCodeSender {

    /**
     * Delivers a one-time verification code to a user-controlled destination.
     *
     * <p>The destination is channel-neutral: an email address for mail adapters or a phone
     * number for future SMS adapters. Implementations choose the message wording from the
     * supplied purpose.</p>
     *
     * @param destination email address or phone number receiving the code
     * @param code one-time verification code to deliver
     * @param purpose flow the code belongs to, used to word the message
     */
    void send(String destination, String code, VerificationPurpose purpose);
}
