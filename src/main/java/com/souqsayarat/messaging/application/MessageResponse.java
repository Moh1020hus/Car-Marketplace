package com.souqsayarat.messaging.application;

import com.souqsayarat.messaging.Message;

import java.time.Instant;

public record MessageResponse(Long id, Long senderId, boolean mine, String body, Instant createdAt) {

    /**
     * Maps a message and marks whether it belongs to the current viewer.
     *
     * @param message message entity
     * @param viewerId dealer viewing the message
     * @return viewer-relative message response
     */
    static MessageResponse from(Message message, Long viewerId) {
        return new MessageResponse(
                message.getId(),
                message.getSender().getId(),
                message.getSender().getId().equals(viewerId),
                message.getBody(),
                message.getCreatedAt());
    }
}
