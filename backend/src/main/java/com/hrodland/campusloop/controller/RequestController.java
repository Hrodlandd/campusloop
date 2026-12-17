package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.dto.ExchangeRequestResponse;
import com.hrodland.campusloop.dto.RequestCreateRequest;
import com.hrodland.campusloop.service.RequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RequestController {
    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping("/listings/{listingId}/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public ExchangeRequestResponse create(Authentication authentication, @PathVariable Long listingId,
                                          @Valid @RequestBody(required = false) RequestCreateRequest request) {
        return requestService.create(authentication.getName(), listingId,
                request == null ? new RequestCreateRequest(null) : request);
    }

    @GetMapping("/users/me/requests/sent")
    public List<ExchangeRequestResponse> sent(Authentication authentication) {
        return requestService.getSent(authentication.getName());
    }

    @GetMapping("/users/me/requests/received")
    public List<ExchangeRequestResponse> received(Authentication authentication) {
        return requestService.getReceived(authentication.getName());
    }

    @PostMapping("/requests/{requestId}/accept")
    public ExchangeRequestResponse accept(Authentication authentication, @PathVariable Long requestId) {
        return requestService.accept(authentication.getName(), requestId);
    }

    @PostMapping("/requests/{requestId}/decline")
    public ExchangeRequestResponse decline(Authentication authentication, @PathVariable Long requestId) {
        return requestService.decline(authentication.getName(), requestId);
    }

    @PostMapping("/requests/{requestId}/confirm-close")
    public ExchangeRequestResponse confirmClose(Authentication authentication, @PathVariable Long requestId) {
        return requestService.confirmClosure(authentication.getName(), requestId);
    }

    @PostMapping("/requests/{requestId}/cancel")
    public ExchangeRequestResponse cancel(Authentication authentication, @PathVariable Long requestId) {
        return requestService.cancel(authentication.getName(), requestId);
    }
}
