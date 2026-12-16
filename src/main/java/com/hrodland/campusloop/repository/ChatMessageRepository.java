package com.hrodland.campusloop.repository;

import com.hrodland.campusloop.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByRequestIdOrderByCreatedAtAsc(Long requestId);

    void deleteByRequestListingId(Long listingId);
}
