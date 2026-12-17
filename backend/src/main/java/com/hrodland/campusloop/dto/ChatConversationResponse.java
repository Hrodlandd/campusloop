package com.hrodland.campusloop.dto;

import java.util.List;

public record ChatConversationResponse(
        Long requestId,
        Long listingId,
        String listingTitle,
        String otherParticipantName,
        List<ChatMessageResponse> messages
) {
}
