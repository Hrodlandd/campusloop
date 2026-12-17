package com.hrodland.campusloop.dto;

import java.time.Instant;

public record ChatMessageResponse(Long id, Long senderId, String senderName, String content, Instant createdAt) {
}
