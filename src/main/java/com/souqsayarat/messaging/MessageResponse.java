package com.souqsayarat.messaging;

import java.time.Instant;

public record MessageResponse(Long id, Long senderId, boolean mine, String body, Instant createdAt) {

    static MessageResponse from(Message message, Long viewerId) {
        return new MessageResponse(
                message.getId(),
                message.getSender().getId(),
                message.getSender().getId().equals(viewerId),
                message.getBody(),
                message.getCreatedAt());
    }
}
