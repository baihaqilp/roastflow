package com.flx.porto.roastflow.security;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Browser flow (ADR-029): the refresh token lives only in an HttpOnly cookie and is never readable from a response body.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RefreshTokenCookieIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String COOKIE = "roastflow_refresh";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void shouldSetHardenedCookieAndKeepTokenOutOfBodyOnBrowserLogin() throws Exception {
        MvcResult login = login();

        String setCookie = login.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).startsWith(COOKIE + "=")
                .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/v1/auth")
                .containsPattern("Max-Age=12095\\d\\d");
        assertThat(body(login, "accessToken")).isNotBlank();
        assertThat(body(login, "refreshToken")).isNull();
        assertThat(body(login, "refreshTokenExpiresAt")).isNull();
    }

    @Test
    void shouldRotateCookieOnRefreshAndNeverPutTokenInBody() throws Exception {
        Cookie first = cookieOf(login());

        MvcResult refreshed = mockMvc.perform(sameOrigin(post("/api/v1/auth/refresh").cookie(first)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        Cookie second = cookieOf(refreshed);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        mockMvc.perform(get("/api/v1/suppliers").header("Authorization", "Bearer " + body(refreshed, "accessToken")))
                .andExpect(status().isOk());
    }

    @Test
    void shouldEndAllSessionsWhenAnOldCookieIsReplayed() throws Exception {
        Cookie first = cookieOf(login());
        Cookie second = cookieOf(mockMvc.perform(sameOrigin(post("/api/v1/auth/refresh").cookie(first))).andReturn());

        mockMvc.perform(sameOrigin(post("/api/v1/auth/refresh").cookie(first))).andExpect(status().isUnauthorized());
        mockMvc.perform(sameOrigin(post("/api/v1/auth/refresh").cookie(second))).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRevokeAndClearCookieOnLogout() throws Exception {
        Cookie cookie = cookieOf(login());

        MvcResult logout = mockMvc.perform(sameOrigin(post("/api/v1/auth/logout").cookie(cookie)))
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(logout.getResponse().getHeader(HttpHeaders.SET_COOKIE)).startsWith(COOKIE + "=;").contains("Max-Age=0");
        mockMvc.perform(sameOrigin(post("/api/v1/auth/refresh").cookie(cookie))).andExpect(status().isUnauthorized());
    }

    // "same-site" is rejected too: on a LAN host, a page on another port is the same site but not the same origin.
    @Test
    void shouldRejectCookieFromAnotherOriginWithoutRotatingIt() throws Exception {
        Cookie cookie = cookieOf(login());

        for (String fetchSite : new String[] {"cross-site", "same-site"}) {
            mockMvc.perform(post("/api/v1/auth/refresh").cookie(cookie).header("Sec-Fetch-Site", fetchSite))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("Refresh cookie accepted only from the same origin"));
            mockMvc.perform(post("/api/v1/auth/logout").cookie(cookie).header("Sec-Fetch-Site", fetchSite))
                    .andExpect(status().isForbidden());
        }

        mockMvc.perform(sameOrigin(post("/api/v1/auth/refresh").cookie(cookie))).andExpect(status().isOk());
    }

    // A page script can send the header but cannot read the cookie, so the cookie must decide the transport.
    @Test
    void shouldIgnoreBodyTransportHeaderWhenRefreshingWithCookie() throws Exception {
        Cookie cookie = cookieOf(login());

        mockMvc.perform(sameOrigin(post("/api/v1/auth/refresh").cookie(cookie).header("X-Refresh-Token-Transport", "body")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().exists(HttpHeaders.SET_COOKIE));
    }

    @Test
    void shouldRejectRefreshWithoutCookieOrBody() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Refresh token required"));
    }

    @Test
    void shouldNotGrantCrossOriginAccess() throws Exception {
        String bearer = "Bearer " + body(login(), "accessToken");

        mockMvc.perform(get("/api/v1/suppliers").header("Authorization", bearer).header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        mockMvc.perform(options("/api/v1/suppliers")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private MvcResult login() throws Exception {
        String username = "owner-" + UUID.randomUUID().toString().substring(0, 8);
        userAccountRepository.save(new UserAccount(username, passwordEncoder.encode(PASSWORD), Role.OWNER));
        return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
    }

    private static MockHttpServletRequestBuilder sameOrigin(MockHttpServletRequestBuilder request) {
        return request.header("Sec-Fetch-Site", "same-origin");
    }

    private static Cookie cookieOf(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie(COOKIE);
        assertThat(cookie).as("Set-Cookie " + COOKIE).isNotNull();
        return new Cookie(COOKIE, cookie.getValue());
    }

    private String body(MvcResult result, String field) throws Exception {
        var node = objectMapper.readTree(result.getResponse().getContentAsString()).get(field);
        return node == null || node.isNull() ? null : node.asString();
    }
}
