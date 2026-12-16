package com.hrodland.campusloop;

import com.hrodland.campusloop.dto.AuthResponse;
import com.hrodland.campusloop.dto.ChatMessageCreateRequest;
import com.hrodland.campusloop.dto.ExchangeRequestResponse;
import com.hrodland.campusloop.dto.LoginRequest;
import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.dto.ListingUpsertRequest;
import com.hrodland.campusloop.dto.RegisterRequest;
import com.hrodland.campusloop.dto.RequestCreateRequest;
import com.hrodland.campusloop.model.ExchangeRequestStatus;
import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.model.UserRole;
import com.hrodland.campusloop.repository.ChatMessageRepository;
import com.hrodland.campusloop.service.AuthService;
import com.hrodland.campusloop.service.ChatService;
import com.hrodland.campusloop.service.ListingService;
import com.hrodland.campusloop.service.RequestService;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class CampusLoopWorkflowTests {
    @Autowired
    private AuthService authService;

    @Autowired
    private ListingService listingService;

    @Autowired
    private RequestService requestService;

    @Autowired
    private ChatService chatService;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @Autowired
    private ChatMessageRepository chatMessages;

    @Test
    void bootstrapAdminGetsStaffRoleInItsJwt() {
        AuthResponse admin = authService.login(new LoginRequest("campus-admin@campus.test", "test-admin-password-123"));

        assertThat(admin.user().role()).isEqualTo(UserRole.ADMIN);
        assertThat(jwtAuthenticationConverter.convert(jwtDecoder.decode(admin.accessToken())).getAuthorities())
                .contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Test
    void listingRequestCanBeAcceptedAndCompleted() {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = authService.register(new RegisterRequest(
                "Listing Owner", "owner-" + suffix + "@campus.test", "owner-pass-123"));
        AuthResponse requester = authService.register(new RegisterRequest(
                "Listing Requester", "requester-" + suffix + "@campus.test", "requester-pass-123"));
        AuthResponse secondRequester = authService.register(new RegisterRequest(
                "Second Requester", "second-" + suffix + "@campus.test", "second-pass-123"));
        assertThat(requester.user().role()).isEqualTo(UserRole.USER);
        assertThat(authService.login(new LoginRequest(
                requester.user().email(), "requester-pass-123")).accessToken()).isNotBlank();
        ListingResponse listing = listingService.create(owner.user().email(),
                new ListingUpsertRequest("Java textbook", "A useful textbook",
                        ListingCategory.BOOKS, ItemCondition.GOOD, TransactionType.FREE, null, null));

        ExchangeRequestResponse created = requestService.create(requester.user().email(), listing.id(),
                new RequestCreateRequest("I would like this book"));
        assertThatThrownBy(() -> chatService.getConversation(requester.user().email(), created.id()))
                .isInstanceOf(BusinessException.class);
        requestService.create(secondRequester.user().email(), listing.id(),
                new RequestCreateRequest(null));
        ExchangeRequestResponse accepted = requestService.accept(owner.user().email(), created.id());

        assertThat(accepted.status()).isEqualTo(ExchangeRequestStatus.ACCEPTED);
        assertThat(requestService.getSent(secondRequester.user().email()).getFirst().status())
                .isEqualTo(ExchangeRequestStatus.DECLINED);
        assertThat(listingService.get(listing.id()).status()).isEqualTo(ListingStatus.RESERVED);

        chatService.sendMessage(requester.user().email(), created.id(),
                new ChatMessageCreateRequest("When can we meet on campus?"));
        assertThat(chatService.getConversation(owner.user().email(), created.id()).messages())
                .singleElement()
                .satisfies(message -> {
                    assertThat(message.senderName()).isEqualTo("Listing Requester");
                    assertThat(message.content()).isEqualTo("When can we meet on campus?");
                });
        assertThatThrownBy(() -> chatService.getConversation(secondRequester.user().email(), created.id()))
                .isInstanceOf(BusinessException.class);

        requestService.completeListing(owner.user().email(), listing.id());
        assertThat(listingService.get(listing.id()).status()).isEqualTo(ListingStatus.COMPLETED);
        listingService.delete(owner.user().email(), listing.id());
        assertThat(chatMessages.count()).isZero();
    }
}
