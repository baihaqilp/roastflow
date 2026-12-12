package com.flx.porto.roastflow.security;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UserManagementIntegrationTest {

    private static final String PASSWORD = "owner-password-123";
    private static final String OPERATOR_PASSWORD = "operator-password-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void shouldLetOwnerCreateACashierWhoCanSignIn() throws Exception {
        String username = "cashier-" + suffix();

        createOperator(ownerToken(), username, OPERATOR_PASSWORD, "CASHIER")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CASHIER"));

        login(username, OPERATOR_PASSWORD);
    }

    @Test
    void shouldLetOwnerCreateOperatorWhoCanThenWorkInTheirArea() throws Exception {
        String owner = ownerToken();
        String username = "roaster-" + suffix();

        createOperator(owner, username, OPERATOR_PASSWORD, "ROASTING_OPERATOR")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROASTING_OPERATOR"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String operator = login(username, OPERATOR_PASSWORD).get("accessToken").asString();
        mockMvc.perform(get("/api/v1/roasting-batches").header("Authorization", "Bearer " + operator)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + operator)).andExpect(status().isForbidden());
    }

    @Test
    void shouldRefuseSecondOwnerDuplicateNamesAndWeakPasswords() throws Exception {
        String owner = ownerToken();
        String username = "proc-" + suffix();
        createOperator(owner, username, OPERATOR_PASSWORD, "PROCESSING_OPERATOR").andExpect(status().isCreated());

        createOperator(owner, "boss-" + suffix(), OPERATOR_PASSWORD, "OWNER")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Only operator accounts can be created"));
        createOperator(owner, username.toUpperCase(), OPERATOR_PASSWORD, "PROCESSING_OPERATOR").andExpect(status().isConflict());
        createOperator(owner, "short-" + suffix(), "too-short", "PROCESSING_OPERATOR")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Password must be at least 12 characters"));
        // 40 two-byte characters pass a character count but are 80 bytes, which BCrypt cannot encode.
        createOperator(owner, "bytes-" + suffix(), "é".repeat(40), "PROCESSING_OPERATOR")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Password must not exceed 72 bytes"));
    }

    @Test
    void shouldEndOperatorSessionsWhenDisabledAndAllowLoginAgainWhenEnabled() throws Exception {
        String owner = ownerToken();
        String username = "roaster-" + suffix();
        UUID operatorId = id(createOperator(owner, username, OPERATOR_PASSWORD, "ROASTING_OPERATOR"));
        String refreshToken = login(username, OPERATOR_PASSWORD).get("refreshToken").asString();

        mockMvc.perform(post("/api/v1/users/{id}/disable", operatorId).header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        refresh(refreshToken).andExpect(status().isUnauthorized());
        mockMvc.perform(loginRequest(username, OPERATOR_PASSWORD)).andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/users/{id}/enable", operatorId).header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk());
        mockMvc.perform(loginRequest(username, OPERATOR_PASSWORD)).andExpect(status().isOk());
        // A token from before the disable (e.g. on a lost phone) must not come back to life on re-enable.
        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldNeverLetTheOwnerAccountBeDisabledOrResetThroughTheApi() throws Exception {
        String ownerName = createUser(Role.OWNER);
        String owner = login(ownerName, PASSWORD).get("accessToken").asString();
        UUID ownerId = userAccountRepository.findByUsernameIgnoreCase(ownerName).orElseThrow().getId();

        mockMvc.perform(post("/api/v1/users/{id}/disable", ownerId).header("Authorization", "Bearer " + owner))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("The owner account cannot be managed here"));
        mockMvc.perform(post("/api/v1/users/{id}/reset-password", ownerId).header("Authorization", "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"newPassword\":\"hijacked-password-1\"}"))
                .andExpect(status().isUnprocessableContent());
        assertThat(userAccountRepository.findById(ownerId).orElseThrow().isEnabled()).isTrue();
    }

    @Test
    void shouldResetOperatorPasswordAndRevokeTheirSessions() throws Exception {
        String owner = ownerToken();
        String username = "proc-" + suffix();
        UUID operatorId = id(createOperator(owner, username, OPERATOR_PASSWORD, "PROCESSING_OPERATOR"));
        String refreshToken = login(username, OPERATOR_PASSWORD).get("refreshToken").asString();

        mockMvc.perform(post("/api/v1/users/{id}/reset-password", operatorId).header("Authorization", "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"newPassword\":\"brand-new-password\"}"))
                .andExpect(status().isNoContent());

        refresh(refreshToken).andExpect(status().isUnauthorized());
        mockMvc.perform(loginRequest(username, OPERATOR_PASSWORD)).andExpect(status().isUnauthorized());
        mockMvc.perform(loginRequest(username, "brand-new-password")).andExpect(status().isOk());
    }

    @Test
    void shouldLetAnOperatorChangeTheirOwnPasswordWithTheCurrentOne() throws Exception {
        String owner = ownerToken();
        String username = "proc-" + suffix();
        createOperator(owner, username, OPERATOR_PASSWORD, "PROCESSING_OPERATOR").andExpect(status().isCreated());
        JsonNode session = login(username, OPERATOR_PASSWORD);
        String access = session.get("accessToken").asString();

        changePassword(access, "not-my-password", "another-password-1")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));

        changePassword(access, OPERATOR_PASSWORD, "another-password-1").andExpect(status().isNoContent());

        refresh(session.get("refreshToken").asString()).andExpect(status().isUnauthorized());
        mockMvc.perform(loginRequest(username, "another-password-1")).andExpect(status().isOk());
    }

    @Test
    void shouldStopGuessingTheCurrentPasswordAndShareTheLimitWithLogin() throws Exception {
        String username = createUser(Role.OWNER);
        String token = login(username, PASSWORD).get("accessToken").asString();

        for (int attempt = 0; attempt < 5; attempt++) {
            changePasswordFrom(token, "wrong-password-" + attempt, "new-owner-password-1", addressOf(username))
                    .andExpect(status().isUnprocessableContent());
        }

        changePasswordFrom(token, PASSWORD, "new-owner-password-1", addressOf(username))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        mockMvc.perform(loginRequest(username, PASSWORD)).andExpect(status().isTooManyRequests());
        // Another address is not locked out, so a guess storm cannot lock the owner out of every device.
        changePasswordFrom(token, PASSWORD, "new-owner-password-1", "10.250.0.9").andExpect(status().isNoContent());
    }

    @Test
    void shouldResetTheCountAfterASuccessfulPasswordChange() throws Exception {
        String username = createUser(Role.OWNER);
        String token = login(username, PASSWORD).get("accessToken").asString();
        String address = addressOf(username);

        for (int attempt = 0; attempt < 4; attempt++) {
            changePasswordFrom(token, "wrong-password-" + attempt, "new-owner-password-1", address);
        }
        changePasswordFrom(token, PASSWORD, "new-owner-password-1", address).andExpect(status().isNoContent());

        String fresh = login(username, "new-owner-password-1").get("accessToken").asString();
        for (int attempt = 0; attempt < 4; attempt++) {
            changePasswordFrom(fresh, "wrong-password-" + attempt, "new-owner-password-2", address)
                    .andExpect(status().isUnprocessableContent());
        }
    }

    @Test
    void shouldRequireLoginToChangePassword() throws Exception {
        mockMvc.perform(post("/api/v1/auth/change-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"a\",\"newPassword\":\"b\"}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions createOperator(String token, String username, String password, String role) throws Exception {
        return mockMvc.perform(post("/api/v1/users").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("username", username, "password", password, "role", role))));
    }

    private ResultActions changePassword(String token, String current, String next) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/change-password").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("currentPassword", current, "newPassword", next))));
    }

    private ResultActions changePasswordFrom(String token, String current, String next, String address) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/change-password").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("currentPassword", current, "newPassword", next)))
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                }));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    private UUID id(ResultActions created) throws Exception {
        return UUID.fromString(objectMapper.readTree(created.andReturn().getResponse().getContentAsString()).get("id").asString());
    }

    private String ownerToken() throws Exception {
        return login(createUser(Role.OWNER), PASSWORD).get("accessToken").asString();
    }

    private String createUser(Role role) {
        String username = "owner-" + suffix();
        userAccountRepository.save(new UserAccount(username, passwordEncoder.encode(PASSWORD), role));
        return username;
    }

    private JsonNode login(String username, String password) throws Exception {
        String body = mockMvc.perform(loginRequest(username, password))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    // Each test logs in from its own address so login throttling in the shared context never interferes.
    // One address per username, so throttling in one test never spills into another through the shared limiter.
    private static String addressOf(String username) {
        return "10.9." + (Math.abs(username.hashCode()) % 250) + ".1";
    }

    private MockHttpServletRequestBuilder loginRequest(String username, String password) throws Exception {
        String address = addressOf(username);
        // These tests exercise the body transport; the cookie transport is covered by RefreshTokenCookieIntegrationTest.
        return post("/api/v1/auth/login").header("X-Refresh-Token-Transport", "body").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("username", username, "password", password)))
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                });
    }

    private static String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
