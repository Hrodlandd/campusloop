package com.hrodland.campusloop.service;

import com.hrodland.campusloop.dto.ChatConversationResponse;
import com.hrodland.campusloop.dto.ChatMessageCreateRequest;
import com.hrodland.campusloop.dto.ChatMessageResponse;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.exception.ResourceNotFoundException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.model.ChatMessage;
import com.hrodland.campusloop.model.ExchangeRequest;
import com.hrodland.campusloop.model.ExchangeRequestStatus;
import com.hrodland.campusloop.model.UserRole;
import com.hrodland.campusloop.repository.ChatMessageRepository;
import com.hrodland.campusloop.repository.ExchangeRequestRepository;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {
    private final ExchangeRequestRepository requests;
    private final ChatMessageRepository messages;
    private final UserRepository users;

    public ChatService(ExchangeRequestRepository requests, ChatMessageRepository messages, UserRepository users) {
        this.requests = requests;
        this.messages = messages;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public ChatConversationResponse getConversation(String email, Long requestId) {
        return getConversation(email, requestId, null);
    }

    @Transactional(readOnly = true)
    public ChatConversationResponse getConversation(String email, Long requestId, Long afterId) {
        AppUser currentUser = findUser(email);
        ExchangeRequest request = findAcceptedRequest(requestId);
        requireParticipant(request, currentUser);
        AppUser otherParticipant = otherParticipant(request, currentUser);
        return new ChatConversationResponse(requestId, request.getListing().getId(), request.getListing().getTitle(),
                otherParticipant.getFullName(),
                messages.findMessagesAfterId(requestId, afterId).stream().map(this::toResponse).toList());
    }

    @Transactional
    public ChatMessageResponse sendMessage(String email, Long requestId, ChatMessageCreateRequest input) {
        AppUser sender = findUser(email);
        ExchangeRequest request = findAcceptedRequest(requestId);
        requireParticipant(request, sender);
        String content = input.content().trim();
        if (content.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Message cannot be blank");
        }
        return toResponse(messages.save(new ChatMessage(request, sender, content)));
    }

    private ExchangeRequest findAcceptedRequest(Long requestId) {
        ExchangeRequest request = requests.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        if (request.getListing().getDeletedAt() != null) {
            throw new ResourceNotFoundException("Conversation not found");
        }
        if (request.getListing().getOwner().isBanned() || request.getRequester().isBanned()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Banned participants cannot use chat");
        }
        if (request.getStatus() != ExchangeRequestStatus.ACCEPTED) {
            throw new BusinessException(HttpStatus.CONFLICT, "Chat is available after a request is accepted");
        }
        return request;
    }

    private void requireParticipant(ExchangeRequest request, AppUser user) {
        if (user.isBanned()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Banned users cannot use chat");
        }
        if (user.getRole() == UserRole.ADMIN) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Admins cannot participate in marketplace chats");
        }
        boolean isRequester = request.getRequester().getId().equals(user.getId());
        boolean isOwner = request.getListing().getOwner().getId().equals(user.getId());
        if (!isRequester && !isOwner) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "You are not a participant in this conversation");
        }
    }

    private AppUser otherParticipant(ExchangeRequest request, AppUser user) {
        return request.getRequester().getId().equals(user.getId())
                ? request.getListing().getOwner()
                : request.getRequester();
    }

    private AppUser findUser(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private ChatMessageResponse toResponse(ChatMessage message) {
        return new ChatMessageResponse(message.getId(), message.getSender().getId(),
                message.getSender().getFullName(), message.getContent(), message.getCreatedAt());
    }
}
