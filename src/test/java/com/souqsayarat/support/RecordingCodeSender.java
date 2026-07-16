package com.souqsayarat.support;

import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.auth.application.port.VerificationCodeSender;

import java.util.ArrayList;
import java.util.List;

public final class RecordingCodeSender implements VerificationCodeSender {

    private final List<SentCode> sentCodes = new ArrayList<>();

    /**
     * Records the delivery request instead of sending anything.
     *
     * @param destination email address or phone number the code is addressed to
     * @param code one-time verification code
     * @param purpose flow the code belongs to
     */
    @Override
    public void send(String destination, String code, VerificationPurpose purpose) {
        sentCodes.add(new SentCode(destination, code, purpose));
    }

    /**
     * Returns every delivery recorded by this fixture in send order.
     *
     * @return recorded deliveries
     */
    public List<SentCode> sentCodes() {
        return List.copyOf(sentCodes);
    }

    public record SentCode(String destination, String code, VerificationPurpose purpose) {
    }
}
