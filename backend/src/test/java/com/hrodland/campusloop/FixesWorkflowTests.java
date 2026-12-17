package com.hrodland.campusloop;

import com.hrodland.campusloop.dto.AuthResponse;
import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.dto.ListingUpsertRequest;
import com.hrodland.campusloop.dto.RequestCreateRequest;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.model.ExchangeRequestStatus;
import com.hrodland.campusloop.repository.ListingRepository;
import com.hrodland.campusloop.repository.ExchangeRequestRepository;
import com.hrodland.campusloop.repository.UserRepository;
import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;
import com.hrodland.campusloop.service.AuthService;
import com.hrodland.campusloop.service.ChatService;
import com.hrodland.campusloop.service.ListingImageStorage;
import com.hrodland.campusloop.service.ListingService;
import com.hrodland.campusloop.service.RequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FixesWorkflowTests {
    @Autowired
    AuthService auth;

    @Autowired
    ListingService listingService;

    @Autowired
    RequestService requestService;

    @Autowired
    ExchangeRequestRepository requestRepository;

    @Autowired
    ListingRepository listingRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ChatService chatService;

    @Autowired
    ListingImageStorage imageStorage;

    @Autowired
    MockMvc mockMvc;

    @Test
    void forgedImageUrlCannotAssignAnotherUsersImageOrDeleteIt() throws Exception {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Image Owner", "image-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse other = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Other Owner", "image-other-" + suffix + "@iitu.edu.kz", "other-pass-123"));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", bytes);
        ListingResponse ownerListing = listingService.create(owner.user().email(),
                listing("Owner image", null), new MockMultipartFile("image", "owner.png", "image/png", bytes.toByteArray()));
        String imageUrl = ownerListing.imageUrl();
        Path storedFile = imageStorage.getLocation().resolve(imageUrl.substring("/uploads/".length()));

        assertThatThrownBy(() -> listingService.create(other.user().email(), listing("Forged create", imageUrl)))
                .isInstanceOf(BusinessException.class);
        ListingResponse otherListing = listingService.create(other.user().email(), listing("Other listing", null));
        assertThatThrownBy(() -> listingService.update(other.user().email(), otherListing.id(),
                listing("Forged update", imageUrl))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> listingService.update(other.user().email(), otherListing.id(),
                listing("External image", "https://tracker.example/image.png"))).isInstanceOf(BusinessException.class);
        assertThat(Files.exists(storedFile)).isTrue();
    }

    @Test
    void publicAndModerationListingEndpointsRejectSensitiveSortFields() throws Exception {
        mockMvc.perform(get("/api/listings").param("sort", "owner.passwordHash"))
                .andExpect(status().isBadRequest());
        var admin = auth.login(new com.hrodland.campusloop.dto.LoginRequest(
                "campus-admin@campus.test", "test-admin-password-123"));
        mockMvc.perform(get("/api/admin/listings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.accessToken())
                        .param("sort", "owner.email"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registrationRejectsPasswordsOverBcryptByteLimit() throws Exception {
        String password = "я".repeat(37);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"UTF User\",\"email\":\"utf-" + System.nanoTime()
                                + "@iitu.edu.kz\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginEndpointReturnsTooManyRequestsAfterFiveAttemptsForSameIpAndEmail() throws Exception {
        String email = "rate-limit-" + System.nanoTime() + "@iitu.edu.kz";
        String body = "{\"email\":\"" + email + "\",\"password\":\"invalid-password\"}";
        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void registrationAttemptsAreLimitedBeforeRequestValidation() throws Exception {
        String remoteAddress = "198.51.100.77";
        for (int attempt = 0; attempt < 3; attempt++) {
            mockMvc.perform(post("/api/auth/register")
                            .with(request -> {
                                request.setRemoteAddr(remoteAddress);
                                return request;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"\",\"email\":\"invalid\",\"password\":\"short\"}"))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/api/auth/register")
                        .with(request -> {
                            request.setRemoteAddr(remoteAddress);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"email\":\"invalid\",\"password\":\"short\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void categoriesEndpointReturnsCountsAndCorsDoesNotAllowArbitraryOrigins() throws Exception {
        mockMvc.perform(get("/api/listings/category-counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.BOOKS").exists())
                .andExpect(jsonPath("$.OTHER").exists());
        mockMvc.perform(options("/api/listings")
                        .header("Origin", "https://attacker.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(result -> assertThat(result.getResponse().getHeader("Access-Control-Allow-Origin")).isNull());
    }

    @Test
    void pendingAndAcceptedRequestsCanBeCancelledAndListingReopened() {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Cancel Owner", "cancel-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse requester = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Cancel Requester", "cancel-requester-" + suffix + "@iitu.edu.kz", "requester-pass-123"));
        ListingResponse listing = listingService.create(owner.user().email(), listing("Cancel listing", null));
        var pending = requestService.create(requester.user().email(), listing.id(), new RequestCreateRequest(null));

        assertThat(requestService.cancel(requester.user().email(), pending.id()).status())
                .isEqualTo(ExchangeRequestStatus.CANCELLED);
        assertThat(requestService.getSent(requester.user().email()))
                .noneMatch(request -> request.id().equals(pending.id()));
        assertThat(requestService.getReceived(owner.user().email()))
                .noneMatch(request -> request.id().equals(pending.id()));
        assertThat(requestRepository.findById(pending.id()))
                .get()
                .satisfies(request -> assertThat(request.getStatus()).isEqualTo(ExchangeRequestStatus.CANCELLED));
        var accepted = requestService.create(requester.user().email(), listing.id(), new RequestCreateRequest(null));
        requestService.accept(owner.user().email(), accepted.id());
        requestService.confirmClosure(owner.user().email(), accepted.id());
        assertThat(requestService.cancel(requester.user().email(), accepted.id()).status())
                .isEqualTo(ExchangeRequestStatus.CANCELLED);
        assertThat(requestService.getReceived(owner.user().email()))
                .noneMatch(request -> request.id().equals(accepted.id()));
        assertThat(requestRepository.findById(accepted.id()))
                .get()
                .satisfies(request -> {
                    assertThat(request.getStatus()).isEqualTo(ExchangeRequestStatus.CANCELLED);
                    assertThat(request.isOwnerConfirmedClosure()).isFalse();
                    assertThat(request.isRequesterConfirmedClosure()).isFalse();
                });
        assertThat(listingService.get(listing.id()).status()).isEqualTo(ListingStatus.AVAILABLE);
    }

    @Test
    void unbannedParticipantCanReleaseBannedParticipantsRequestAndDeclineTheirPendingRequest() {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse acceptedOwner = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Banned Accepted Owner", "banned-accepted-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse acceptedRequester = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Active Accepted Requester", "active-accepted-requester-" + suffix + "@iitu.edu.kz", "requester-pass-123"));
        ListingResponse acceptedListing = listingService.create(acceptedOwner.user().email(),
                listing("Banned accepted listing", null));
        var accepted = requestService.create(acceptedRequester.user().email(), acceptedListing.id(),
                new RequestCreateRequest(null));
        requestService.accept(acceptedOwner.user().email(), accepted.id());
        setBanned(acceptedOwner.user().id());

        assertThatThrownBy(() -> requestService.confirmClosure(acceptedRequester.user().email(), accepted.id()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> chatService.getConversation(acceptedRequester.user().email(), accepted.id()))
                .isInstanceOf(BusinessException.class);
        assertThat(requestService.cancel(acceptedRequester.user().email(), accepted.id()).status())
                .isEqualTo(ExchangeRequestStatus.CANCELLED);
        assertThat(listingRepository.findById(acceptedListing.id()))
                .get()
                .satisfies(item -> assertThat(item.getStatus()).isEqualTo(ListingStatus.AVAILABLE));

        AuthResponse pendingOwner = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Active Pending Owner", "active-pending-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse pendingRequester = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Banned Pending Requester", "banned-pending-requester-" + suffix + "@iitu.edu.kz", "requester-pass-123"));
        ListingResponse pendingListing = listingService.create(pendingOwner.user().email(),
                listing("Banned pending requester", null));
        var pending = requestService.create(pendingRequester.user().email(), pendingListing.id(),
                new RequestCreateRequest(null));
        setBanned(pendingRequester.user().id());

        assertThatThrownBy(() -> requestService.accept(pendingOwner.user().email(), pending.id()))
                .isInstanceOf(BusinessException.class);
        assertThat(requestService.decline(pendingOwner.user().email(), pending.id()).status())
                .isEqualTo(ExchangeRequestStatus.DECLINED);
    }

    @Test
    void ownerDeletionDeclinesPendingAndModerationCancelsAcceptedRequests() {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Delete Owner", "delete-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse requester = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Delete Requester", "delete-requester-" + suffix + "@iitu.edu.kz", "requester-pass-123"));
        ListingResponse availableListing = listingService.create(owner.user().email(), listing("Delete pending", null));
        var pending = requestService.create(requester.user().email(), availableListing.id(),
                new RequestCreateRequest(null));
        listingService.delete(owner.user().email(), availableListing.id());
        assertThat(requestService.getSent(requester.user().email()))
                .filteredOn(item -> item.id().equals(pending.id()))
                .singleElement()
                .satisfies(item -> assertThat(item.status()).isEqualTo(ExchangeRequestStatus.DECLINED));

        ListingResponse reservedListing = listingService.create(owner.user().email(), listing("Moderate accepted", null));
        var accepted = requestService.create(requester.user().email(), reservedListing.id(),
                new RequestCreateRequest(null));
        requestService.accept(owner.user().email(), accepted.id());
        assertThatThrownBy(() -> listingService.delete(owner.user().email(), reservedListing.id()))
                .isInstanceOf(BusinessException.class);
        listingService.moderateDelete("campus-admin@campus.test", reservedListing.id(), "Policy violation");
        assertThat(requestService.getSent(requester.user().email()))
                .noneMatch(item -> item.id().equals(accepted.id()));
        assertThat(requestRepository.findById(accepted.id()))
                .get()
                .satisfies(item -> assertThat(item.getStatus()).isEqualTo(ExchangeRequestStatus.CANCELLED));
    }

    @Test
    void chatAfterIdReturnsOnlyMessagesAfterTheCursor() {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Chat Owner", "chat-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse requester = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Chat Requester", "chat-requester-" + suffix + "@iitu.edu.kz", "requester-pass-123"));
        ListingResponse listing = listingService.create(owner.user().email(), listing("Chat item", null));
        var request = requestService.create(requester.user().email(), listing.id(), new RequestCreateRequest(null));
        requestService.accept(owner.user().email(), request.id());
        var first = chatService.sendMessage(requester.user().email(), request.id(),
                new com.hrodland.campusloop.dto.ChatMessageCreateRequest("first"));
        chatService.sendMessage(owner.user().email(), request.id(),
                new com.hrodland.campusloop.dto.ChatMessageCreateRequest("second"));

        assertThat(chatService.getConversation(requester.user().email(), request.id(), first.id()).messages())
                .singleElement()
                .satisfies(message -> assertThat(message.content()).isEqualTo("second"));
    }

    @Test
    void concurrentClosureConfirmationsCompleteTheRequest() throws Exception {
        String suffix = Long.toString(System.nanoTime());
        AuthResponse owner = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Race Owner", "race-owner-" + suffix + "@iitu.edu.kz", "owner-pass-123"));
        AuthResponse requester = auth.register(new com.hrodland.campusloop.dto.RegisterRequest(
                "Race Requester", "race-requester-" + suffix + "@iitu.edu.kz", "requester-pass-123"));
        ListingResponse listing = listingService.create(owner.user().email(), listing("Race listing", null));
        var request = requestService.create(requester.user().email(), listing.id(), new RequestCreateRequest(null));
        requestService.accept(owner.user().email(), request.id());

        var executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            var ownerConfirmation = executor.submit(() -> {
                start.await();
                return requestService.confirmClosure(owner.user().email(), request.id());
            });
            var requesterConfirmation = executor.submit(() -> {
                start.await();
                return requestService.confirmClosure(requester.user().email(), request.id());
            });
            start.countDown();
            ownerConfirmation.get(10, TimeUnit.SECONDS);
            requesterConfirmation.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertThat(requestService.getSent(requester.user().email()))
                .filteredOn(item -> item.id().equals(request.id()))
                .singleElement()
                .satisfies(item -> assertThat(item.status()).isEqualTo(ExchangeRequestStatus.COMPLETED));
    }

    private ListingUpsertRequest listing(String title, String imageUrl) {
        return new ListingUpsertRequest(title, "Description",
                ListingCategory.BOOKS, ItemCondition.GOOD, TransactionType.FREE, null, imageUrl);
    }

    private void setBanned(Long userId) {
        var user = userRepository.findById(userId).orElseThrow();
        user.setBanned(true);
        userRepository.saveAndFlush(user);
    }
}
