package com.hrodland.campusloop;

import com.hrodland.campusloop.dto.AuthResponse;
import com.hrodland.campusloop.dto.ProfileUpdateRequest;
import com.hrodland.campusloop.dto.RegisterRequest;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.service.AuthService;
import com.hrodland.campusloop.service.ProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProfileWorkflowTests {
    @Autowired
    private AuthService authService;

    @Autowired
    private ProfileService profileService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void registrationRequiresUniversityEmail() {
        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Campus User", "student@example.com", "student-password")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("@iitu.edu.kz");
    }

    @Test
    void profileUpdatesBioWithoutChangingIdentity() {
        String email = "profile-" + System.nanoTime() + "@iitu.edu.kz";
        AuthResponse registered = authService.register(
                new RegisterRequest("Campus User", email, "student-password"));

        var updated = profileService.updateProfile(email, new ProfileUpdateRequest("Books, coffee, and campus life."));

        assertThat(updated.fullName()).isEqualTo("Campus User");
        assertThat(updated.email()).isEqualTo(email);
        assertThat(updated.bio()).isEqualTo("Books, coffee, and campus life.");
        assertThat(registered.user().id()).isEqualTo(updated.id());
    }

    @Test
    void profileEndpointCannotChangeNameOrEmail() throws Exception {
        String email = "immutable-" + System.nanoTime() + "@iitu.edu.kz";
        AuthResponse registered = authService.register(
                new RegisterRequest("Campus User", email, "student-password"));

        mockMvc.perform(patch("/api/users/me")
                        .header("Authorization", "Bearer " + registered.accessToken())
                        .contentType("application/json")
                        .content("{\"fullName\":\"Changed Name\",\"email\":\"changed@example.com\",\"bio\":\"Updated bio\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Campus User"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.bio").value("Updated bio"));
    }

    @Test
    void profilePicturesAreValidatedAndServedThroughTheProfileEndpoint() throws Exception {
        String email = "picture-" + System.nanoTime() + "@iitu.edu.kz";
        AuthResponse registered = authService.register(
                new RegisterRequest("Campus User", email, "student-password"));
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB), "png", png);
        MockMultipartFile file = new MockMultipartFile("image", "avatar.png", "image/png", png.toByteArray());

        mockMvc.perform(multipart("/api/users/me/profile-image")
                        .file(file)
                        .header("Authorization", "Bearer " + registered.accessToken()))
                .andExpect(status().isOk());

        var updated = profileService.getProfile(email);
        assertThat(updated.profileImageUrl()).startsWith("/api/users/");
        mockMvc.perform(get(updated.profileImageUrl()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));

        MockMultipartFile invalid = new MockMultipartFile("image", "avatar.svg", "image/svg+xml",
                "<svg/>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/users/me/profile-image")
                        .file(invalid)
                        .header("Authorization", "Bearer " + registered.accessToken()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/users/me/profile-image")
                        .header("Authorization", "Bearer " + registered.accessToken()))
                .andExpect(status().isOk());
    }
}
