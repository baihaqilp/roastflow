package com.flx.porto.roastflow.security;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtEncoder jwtEncoder;

    @Test
    void shouldRejectApiRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/suppliers"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Authentication required"))
                .andExpect(jsonPath("$.path").value("/api/v1/suppliers"));
    }

    @Test
    void shouldNotRevealWhetherAnUnknownRouteExists() throws Exception {
        mockMvc.perform(get("/api/v1/no-such-resource"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldGiveTheSameAnswerForUnknownUserAndWrongPassword() throws Exception {
        String username = createUser(Role.OWNER);

        mockMvc.perform(loginRequest(username, "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
        mockMvc.perform(loginRequest("nobody-" + UUID.randomUUID(), PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void shouldAllowOwnerEverywhereAfterLogin() throws Exception {
        String token = accessToken(createUser(Role.OWNER));

        mockMvc.perform(get("/api/v1/suppliers").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/purchases").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/inventory/reconciliation").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
    }

    @Test
    void shouldAcceptUsernameInAnyCase() throws Exception {
        String username = createUser(Role.OWNER);

        mockMvc.perform(loginRequest(username.toUpperCase(), PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void shouldKeepPricesAndSuppliersAwayFromRoastingOperator() throws Exception {
        String token = accessToken(createUser(Role.ROASTING_OPERATOR));

        mockMvc.perform(get("/api/v1/roasting-batches").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/green-bean-lots").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        // Disposition notes may name the buyer and the price; the lot itself stays readable.
        UUID anyLot = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/green-bean-lots/{id}/dispositions", anyLot).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/green-bean-lots/{id}/dispositions", anyLot).header("Authorization", "Bearer " + accessToken(createUser(Role.OWNER))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/purchases").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));
        mockMvc.perform(get("/api/v1/suppliers").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/processing-batches").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/green-bean-lots").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldKeepCashierAwayFromPricesStockLotsAndSuppliers() throws Exception {
        String token = accessToken(createUser(Role.CASHIER));

        // The cashier sells through /sales only; stock lots, prices and suppliers stay closed (ADR-031).
        mockMvc.perform(get("/api/v1/sales/sellable").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/sales").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/sales/summary?from=2026-11-01&to=2026-11-30").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/sales/{id}/cancel", UUID.randomUUID()).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"canceledDate\":\"2026-11-01\",\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/sales").header("Authorization", "Bearer " + accessToken(createUser(Role.ROASTING_OPERATOR))))
                .andExpect(status().isForbidden());
        for (String path : new String[]{"/api/v1/products", "/api/v1/bulk-prices", "/api/v1/purchases", "/api/v1/suppliers",
                "/api/v1/costing/sales/" + UUID.randomUUID(), "/api/v1/costing/purchases",
                "/api/v1/costing/products?from=2026-11-01&to=2026-11-30",
                "/api/v1/green-bean-lots", "/api/v1/roasting-batches", "/api/v1/processing-batches", "/api/v1/cherry-lots",
                "/api/v1/code-formats", "/api/v1/inventory/reconciliation"}) {
            mockMvc.perform(get(path).header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v1/products").header("Authorization", "Bearer " + accessToken(createUser(Role.OWNER))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldLetRoastingOperatorPackWithoutSeeingSalePrices() throws Exception {
        String roaster = accessToken(createUser(Role.ROASTING_OPERATOR));

        mockMvc.perform(get("/api/v1/packaging-runs").header("Authorization", "Bearer " + roaster)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/packaging-runs/products").header("Authorization", "Bearer " + roaster)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/products").header("Authorization", "Bearer " + roaster)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/bulk-prices").header("Authorization", "Bearer " + roaster)).andExpect(status().isForbidden());
        // Roasting operators record the roast but never see what it cost (ADR-033).
        mockMvc.perform(get("/api/v1/costing/entries?targetType=ROASTING_BATCH&targetId=" + UUID.randomUUID())
                .header("Authorization", "Bearer " + roaster)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/costing/purchases/{id}", UUID.randomUUID()).header("Authorization", "Bearer " + roaster))
                .andExpect(status().isForbidden());
        for (Role role : new Role[]{Role.CASHIER, Role.PROCESSING_OPERATOR}) {
            mockMvc.perform(get("/api/v1/packaging-runs").header("Authorization", "Bearer " + accessToken(createUser(role))))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void shouldKeepActuatorInternalsClosedEvenToTheOwner() throws Exception {
        String owner = accessToken(createUser(Role.OWNER));

        for (String path : new String[]{"/actuator/env", "/actuator/beans", "/actuator/heapdump", "/actuator/info", "/actuator/loggers"}) {
            int status = mockMvc.perform(get(path).header("Authorization", "Bearer " + owner)).andReturn().getResponse().getStatus();
            org.assertj.core.api.Assertions.assertThat(status).as(path).isIn(401, 403, 404);
        }
    }

    @Test
    void shouldSendHardeningHeadersOnApiResponses() throws Exception {
        mockMvc.perform(get("/api/v1/products").header("Authorization", "Bearer " + accessToken(createUser(Role.OWNER))))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void shouldLimitProcessingOperatorToProcessingAndCherryLots() throws Exception {
        String token = accessToken(createUser(Role.PROCESSING_OPERATOR));

        mockMvc.perform(get("/api/v1/processing-batches").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/processing-batches/methods").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/cherry-lots").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/purchases").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/roasting-batches").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        // Operators get generated codes without seeing or changing the formats.
        mockMvc.perform(get("/api/v1/code-formats").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/code-formats").header("Authorization", "Bearer " + accessToken(createUser(Role.OWNER))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectTamperedToken() throws Exception {
        String token = accessToken(createUser(Role.ROASTING_OPERATOR));
        // Swap the payload for one claiming OWNER while keeping the original signature.
        String[] parts = token.split("\\.");
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(java.util.Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                        .replace("ROASTING_OPERATOR", "OWNER").getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/v1/purchases").header("Authorization", "Bearer " + parts[0] + "." + forgedPayload + "." + parts[2]))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectTokenSignedWithAnotherKey() throws Exception {
        JwtEncoder foreign = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
                "another-secret-that-is-also-32-bytes-long".getBytes(StandardCharsets.UTF_8), "HmacSHA256")));

        mockMvc.perform(get("/api/v1/suppliers").header("Authorization", "Bearer " + sign(foreign, Instant.now().plusSeconds(600))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectExpiredToken() throws Exception {
        mockMvc.perform(get("/api/v1/suppliers").header("Authorization", "Bearer " + sign(jwtEncoder, Instant.now().minusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRotateRefreshTokenAndEndAllSessionsWhenAUsedOneIsReplayed() throws Exception {
        JsonNode first = login(createUser(Role.OWNER));

        JsonNode second = refresh(first.get("refreshToken").asString(), 200);

        refresh(first.get("refreshToken").asString(), 401);
        // The replay is treated as theft, so even the newest token stops working.
        refresh(second.get("refreshToken").asString(), 401);
    }

    @Test
    void shouldRevokeRefreshTokenOnLogout() throws Exception {
        JsonNode tokens = login(createUser(Role.OWNER));

        mockMvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + tokens.get("refreshToken").asString() + "\"}"))
                .andExpect(status().isNoContent());

        refresh(tokens.get("refreshToken").asString(), 401);
    }

    @Test
    void shouldThrottleRepeatedFailuresEvenWhenThePasswordIsFinallyRight() throws Exception {
        String username = createUser(Role.OWNER);
        String attacker = "203.0.113.50";

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(from(attacker, loginRequest(username, "guess-" + i))).andExpect(status().isUnauthorized());
        }

        mockMvc.perform(from(attacker, loginRequest(username, PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message").value("Too many failed login attempts; try again later"));
        // The real owner on another machine is not locked out by the attacker.
        mockMvc.perform(from("198.51.100.7", loginRequest(username, PASSWORD))).andExpect(status().isOk());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder from(
            String address, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) {
        return request.with(r -> {
            r.setRemoteAddr(address);
            return r;
        });
    }

    private String sign(JwtEncoder encoder, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("roastflow")
                .subject(UUID.randomUUID().toString())
                .issuedAt(expiresAt.minusSeconds(900))
                .expiresAt(expiresAt)
                .claim("roles", List.of("OWNER"))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private String createUser(Role role) {
        String username = "user-" + UUID.randomUUID().toString().substring(0, 8);
        userAccountRepository.save(new UserAccount(username, passwordEncoder.encode(PASSWORD), role));
        return username;
    }

    private String accessToken(String username) throws Exception {
        return login(username).get("accessToken").asString();
    }

    private JsonNode login(String username) throws Exception {
        MvcResult result = mockMvc.perform(loginRequest(username, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessTokenExpiresInSeconds").value(900))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode refresh(String refreshToken, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder loginRequest(String username, String password) {
        // These tests exercise the body transport; the cookie transport is covered by RefreshTokenCookieIntegrationTest.
        return post("/api/v1/auth/login").header("X-Refresh-Token-Transport", "body").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }
}
