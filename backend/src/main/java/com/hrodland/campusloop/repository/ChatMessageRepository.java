package com.hrodland.campusloop.repository;

import com.hrodland.campusloop.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    @EntityGraph(attributePaths = "sender")
    List<ChatMessage> findByRequestIdOrderByCreatedAtAsc(Long requestId);

    @EntityGraph(attributePaths = "sender")
    @Query("select m from ChatMessage m where m.request.id = :requestId and (:afterId is null or m.id > :afterId) order by m.createdAt asc")
    List<ChatMessage> findMessagesAfterId(@Param("requestId") Long requestId, @Param("afterId") Long afterId);
}
