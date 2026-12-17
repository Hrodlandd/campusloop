package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.dto.ChatConversationResponse;
import com.hrodland.campusloop.dto.ChatMessageCreateRequest;
import com.hrodland.campusloop.dto.ChatMessageResponse;
import com.hrodland.campusloop.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/requests/{requestId}")
public class ChatController {
    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/chat")
    public ChatConversationResponse getConversation(Authentication authentication, @PathVariable Long requestId,
                                                    @RequestParam(required = false) Long afterId) {
        return chatService.getConversation(authentication.getName(), requestId, afterId);
    }

    @PostMapping("/messages")
    public ChatMessageResponse sendMessage(Authentication authentication, @PathVariable Long requestId,
                                           @Valid @RequestBody ChatMessageCreateRequest request) {
        return chatService.sendMessage(authentication.getName(), requestId, request);
    }
}
