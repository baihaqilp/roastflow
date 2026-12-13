package com.flx.porto.roastflow.sales.service;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BusinessProfileIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void shouldKeepOneProfileRowThatTheOwnerReplacesAndTheCashierOnlyReads() throws Exception {
        UserAccount owner = createUser(Role.OWNER);
        String ownerToken = accessToken(owner);
        String cashierToken = accessToken(createUser(Role.CASHIER));

        mockMvc.perform(put("/api/v1/business-profile").header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"businessName":" Rehas Kopi ","address":"Wanayasa, Banjarnegara","phone":"0822-1234-5678",
                                 "email":"kopi@example.com","bankName":"Blu by BCA Digital","bankAccountNumber":"0013 1646 0622",
                                 "bankAccountHolder":"Pemilik","invoiceNotes":"Klaim timbangan maksimal 3 hari"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessName").value("Rehas Kopi"));
        mockMvc.perform(put("/api/v1/business-profile").header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessName\":\"Rehas Kopi\",\"bankName\":\"BRI\",\"bankAccountNumber\":\"1234\",\"email\":\"\",\"address\":\" \"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/business-profile").header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessName").value("Rehas Kopi"))
                .andExpect(jsonPath("$.bankName").value("BRI"))
                .andExpect(jsonPath("$.address").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM business_profile", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT updated_by FROM business_profile", UUID.class)).isEqualTo(owner.getId());

        mockMvc.perform(put("/api/v1/business-profile").header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"businessName\":\"Bukan pemilik\"}"))
                .andExpect(status().isForbidden());
        for (Role role : new Role[]{Role.PROCESSING_OPERATOR, Role.ROASTING_OPERATOR}) {
            mockMvc.perform(get("/api/v1/business-profile").header("Authorization", "Bearer " + accessToken(createUser(role))))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void shouldRejectAProfileWithoutANameOrWithABadEmail() throws Exception {
        String ownerToken = accessToken(createUser(Role.OWNER));

        for (String body : new String[]{"{\"businessName\":\" \"}", "{\"businessName\":\"Rehas\",\"email\":\"bukan-email\"}",
                "{\"businessName\":\"Rehas\",\"phone\":\"call me\"}"}) {
            mockMvc.perform(put("/api/v1/business-profile").header("Authorization", "Bearer " + ownerToken)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    private UserAccount createUser(Role role) {
        String username = "user-" + UUID.randomUUID().toString().substring(0, 8);
        return userAccountRepository.save(new UserAccount(username, passwordEncoder.encode(PASSWORD), role));
    }

    private String accessToken(UserAccount user) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login").header("X-Refresh-Token-Transport", "body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user.getUsername() + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asString();
    }
}
