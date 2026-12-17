package com.hrodland.campusloop;

import com.hrodland.campusloop.dto.AuthResponse;
import com.hrodland.campusloop.dto.ChatMessageCreateRequest;
import com.hrodland.campusloop.dto.ExchangeRequestResponse;
import com.hrodland.campusloop.dto.LoginRequest;
import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.dto.ListingUpsertRequest;
import com.hrodland.campusloop.dto.RegisterRequest;
import com.hrodland.campusloop.dto.RequestCreateRequest;
import com.hrodland.campusloop.exception.ResourceNotFoundException;
import com.hrodland.campusloop.model.ExchangeRequestStatus;
import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.model.UserRole;
import com.hrodland.campusloop.repository.ChatMessageRepository;
import com.hrodland.campusloop.repository.FollowedListingRepository;
import com.hrodland.campusloop.repository.UserRepository;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureMockMvc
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

    @Autowired
    private FollowedListingRepository followedListings;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void bootstrapAdminGetsStaffRoleInItsJwt() {
        AuthResponse admin = authService.login(new LoginRequest("campus-admin@campus.test", "test-admin-password-123"));

        assertThat(admin.user().role()).isEqualTo(UserRole.ADMIN);
        assertThat(jwtAuthenticationConverter.convert(jwtDecoder.decode(admin.accessToken())).getAuthorities())
                .contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Test
    void newlyCreatedListingAppearsInPublicAndCategorySearch() throws Exception {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = authService.register(new RegisterRequest(
                "Visible Owner", "visible-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        ListingResponse listing = listingService.create(owner.user().email(),
                new ListingUpsertRequest("Visible Java textbook", "Newly published",
                        ListingCategory.BOOKS, ItemCondition.GOOD, TransactionType.FREE, null, null));

        mockMvc.perform(get("/api/listings").param("category", "BOOKS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id").value(org.hamcrest.Matchers.hasItem(listing.id().intValue())));
    }

    @Test
    void listingRequestCanBeAcceptedAndCompleted() {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = authService.register(new RegisterRequest(
                "Listing Owner", "owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse requester = authService.register(new RegisterRequest(
                "Listing Requester", "requester-" + suffix + "@iitu.edu.kz", "requester-pass-123"));
        AuthResponse secondRequester = authService.register(new RegisterRequest(
                "Second Requester", "second-" + suffix + "@iitu.edu.kz", "second-pass-123"));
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

        var ownerConfirmation = requestService.confirmClosure(owner.user().email(), created.id());
        assertThat(ownerConfirmation.ownerConfirmedClosure()).isTrue();
        assertThat(ownerConfirmation.status()).isEqualTo(ExchangeRequestStatus.ACCEPTED);
        assertThat(listingService.get(listing.id()).status()).isEqualTo(ListingStatus.RESERVED);
        var requesterConfirmation = requestService.confirmClosure(requester.user().email(), created.id());
        assertThat(requesterConfirmation.requesterConfirmedClosure()).isTrue();
        assertThat(requesterConfirmation.status()).isEqualTo(ExchangeRequestStatus.COMPLETED);
        assertThat(listingService.get(listing.id()).status()).isEqualTo(ListingStatus.COMPLETED);
        assertThat(listingService.search(null, null, null, null, null,
                org.springframework.data.domain.PageRequest.of(0, 100)).getContent())
                .noneMatch(item -> item.id().equals(listing.id()));
        assertThat(listingService.getAllForModeration(org.springframework.data.domain.PageRequest.of(0, 100))
                .getContent()).anyMatch(item -> item.id().equals(listing.id()));
        assertThatThrownBy(() -> listingService.delete(owner.user().email(), listing.id()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> listingService.moderateDelete(
                "campus-admin@campus.test", listing.id(), "Remove completed listing"))
                .isInstanceOf(BusinessException.class);
        assertThat(chatMessages.count()).isEqualTo(1);
        assertThat(listingService.getOwnedListings(owner.user().email()))
                .anyMatch(item -> item.id().equals(listing.id())
                        && item.status() == ListingStatus.COMPLETED);
    }

    @Test
    void adminCanBanAndUnbanUsersAndBannedListingsAreHidden() throws Exception {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = authService.register(new RegisterRequest(
                "Ban Test User", "ban-test-" + suffix + "@iitu.edu.kz", "ban-test-password"));
        AuthResponse admin = authService.login(new LoginRequest(
                "campus-admin@campus.test", "test-admin-password-123"));
        ListingResponse listing = listingService.create(owner.user().email(),
                new ListingUpsertRequest("Hidden while banned", "Listing owned by banned user",
                        ListingCategory.BOOKS, ItemCondition.GOOD, TransactionType.FREE, null, null));

        mockMvc.perform(post("/api/admin/users/{id}/ban", owner.user().id())
                        .header("Authorization", "Bearer " + admin.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.banned").value(true));

        assertThatThrownBy(() -> authService.login(new LoginRequest(owner.user().email(), "ban-test-password")))
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class);
        assertThat(listingService.search(null, null, null, null, null,
                org.springframework.data.domain.PageRequest.of(0, 100)).getContent())
                .noneMatch(item -> item.id().equals(listing.id()));
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + owner.accessToken()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/admin/users/{id}/unban", owner.user().id())
                        .header("Authorization", "Bearer " + admin.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.banned").value(false));
        assertThat(authService.login(new LoginRequest(owner.user().email(), "ban-test-password"))
                .accessToken()).isNotBlank();
        assertThat(listingService.search(null, null, null, null, null,
                org.springframework.data.domain.PageRequest.of(0, 100)).getContent())
                .anyMatch(item -> item.id().equals(listing.id()));
    }

    @Test
    void usersCanFollowListingsAndCompletedListingsDisappearFromFollowed() throws Exception {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = authService.register(new RegisterRequest(
                "Followed Listing Owner", "follow-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse follower = authService.register(new RegisterRequest(
                "Listing Follower", "follower-" + suffix + "@iitu.edu.kz", "follower-pass-123"));
        ListingResponse listing = listingService.create(owner.user().email(),
                new ListingUpsertRequest("Follow me", "A listing to follow",
                        ListingCategory.BOOKS, ItemCondition.GOOD, TransactionType.FREE, null, null));

        mockMvc.perform(post("/api/users/me/followed/{id}", listing.id())
                        .header("Authorization", "Bearer " + follower.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listing.id()));
        mockMvc.perform(get("/api/users/me/followed")
                        .header("Authorization", "Bearer " + follower.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.hasItem(listing.id().intValue())));
        mockMvc.perform(delete("/api/users/me/followed/{id}", listing.id())
                        .header("Authorization", "Bearer " + follower.accessToken()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/users/me/followed")
                        .header("Authorization", "Bearer " + follower.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(post("/api/users/me/followed/{id}", listing.id())
                        .header("Authorization", "Bearer " + follower.accessToken()))
                .andExpect(status().isOk());

        var request = requestService.create(follower.user().email(), listing.id(),
                new RequestCreateRequest(null));
        requestService.accept(owner.user().email(), request.id());
        requestService.confirmClosure(owner.user().email(), request.id());
        requestService.confirmClosure(follower.user().email(), request.id());
        mockMvc.perform(get("/api/users/me/followed")
                        .header("Authorization", "Bearer " + follower.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        assertThat(followedListings.existsByUserIdAndListingId(follower.user().id(), listing.id())).isFalse();

    }

    @Test
    void adminModerationArchivesListingAndStoresAuditableReason() throws Exception {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = authService.register(new RegisterRequest(
                "Moderation Owner", "moderation-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse admin = authService.login(new LoginRequest(
                "campus-admin@campus.test", "test-admin-password-123"));
        ListingResponse listing = listingService.create(owner.user().email(),
                new ListingUpsertRequest("Archived book", "To be archived",
                        ListingCategory.BOOKS, ItemCondition.GOOD, TransactionType.FREE, null, null));

        assertThatThrownBy(() -> listingService.create(admin.user().email(),
                new ListingUpsertRequest("Forbidden", "Admin listing",
                        ListingCategory.BOOKS, ItemCondition.GOOD, TransactionType.FREE, null, null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> requestService.create(admin.user().email(), listing.id(),
                new RequestCreateRequest(null))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> requestService.accept(admin.user().email(), 1L))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> requestService.decline(admin.user().email(), 1L))
                .isInstanceOf(BusinessException.class);

        mockMvc.perform(delete("/api/admin/listings/{id}", listing.id())
                        .header("Authorization", "Bearer " + admin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Duplicate listing\"}"))
                .andExpect(status().isNoContent());

        assertThatThrownBy(() -> listingService.get(listing.id())).isInstanceOf(ResourceNotFoundException.class);
        assertThat(listingService.search(null, null, null, null, null,
                org.springframework.data.domain.PageRequest.of(0, 100)).getContent())
                .noneMatch(item -> item.id().equals(listing.id()));
        assertThat(listingService.getOwnedListings(owner.user().email()))
                .noneMatch(item -> item.id().equals(listing.id()));
        assertThat(listingService.getAllForModeration(org.springframework.data.domain.PageRequest.of(0, 100))
                .getContent()).filteredOn(item -> item.id().equals(listing.id()))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.deletedAt()).isNotNull();
                    assertThat(item.status()).isEqualTo(ListingStatus.AVAILABLE);
                });
        assertThat(listingService.getModerationHistory(listing.id()))
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.listingId()).isEqualTo(listing.id());
                    assertThat(entry.adminId()).isEqualTo(admin.user().id());
                    assertThat(entry.reason()).isEqualTo("Duplicate listing");
                    assertThat(entry.action()).isEqualTo("ARCHIVE");
                    assertThat(entry.createdAt()).isNotNull();
                });

        mockMvc.perform(get("/api/admin/listings")
                        .header("Authorization", "Bearer " + admin.accessToken()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/listings/{id}", listing.id())
                        .header("Authorization", "Bearer " + admin.accessToken()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + admin.accessToken()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/listings")
                        .header("Authorization", "Bearer " + owner.accessToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + owner.accessToken()))
                .andExpect(status().isForbidden());
        String moderatorEmail = "moderator-" + suffix + "@iitu.edu.kz";
        users.save(new AppUser("Test Moderator", moderatorEmail,
                passwordEncoder.encode("moderator-pass-123"), UserRole.MODERATOR));
        AuthResponse moderator = authService.login(new LoginRequest(moderatorEmail, "moderator-pass-123"));
        mockMvc.perform(get("/api/admin/listings")
                        .header("Authorization", "Bearer " + moderator.accessToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/listings/{id}", listing.id())
                        .header("Authorization", "Bearer " + moderator.accessToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/listings")
                        .header("Authorization", "Bearer " + admin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }
}
