package com.flx.porto.roastflow;

import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PaginationIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    private static final List<String> LIST_ENDPOINTS = List.of(
            "/api/v1/suppliers", "/api/v1/farms", "/api/v1/coffee-varieties", "/api/v1/purchases",
            "/api/v1/cherry-lots", "/api/v1/processing-batches", "/api/v1/green-bean-lots",
            "/api/v1/roasting-batches", "/api/v1/users");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private SupplierRepository supplierRepository;
    @Autowired private FarmRepository farmRepository;
    @Autowired private CoffeeVarietyRepository coffeeVarietyRepository;
    @Autowired private PurchaseRepository purchaseRepository;

    private String bearer;

    @BeforeEach
    void logInAsOwner() throws Exception {
        String username = "owner-" + UUID.randomUUID().toString().substring(0, 8);
        userAccountRepository.save(new UserAccount(username, passwordEncoder.encode(PASSWORD), Role.OWNER));
        String body = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        bearer = "Bearer " + objectMapper.readTree(body).get("accessToken").asString();
    }

    // An unknown sort property only fails when the query runs, so every list is called against the real schema.
    @Test
    void shouldServeEveryListEndpointAsPageWithDefaults() throws Exception {
        for (String endpoint : LIST_ENDPOINTS) {
            mockMvc.perform(get(endpoint).header("Authorization", bearer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(20))
                    .andExpect(jsonPath("$.totalElements").isNumber())
                    .andExpect(jsonPath("$.totalPages").isNumber());
        }
    }

    @Test
    void shouldRejectOutOfRangePageParameters() throws Exception {
        expectBadRequest("/api/v1/suppliers?size=101", "size: Size must not exceed 100");
        expectBadRequest("/api/v1/suppliers?size=0", "size: Size must be at least 1");
        expectBadRequest("/api/v1/suppliers?page=-1", "page: Page must not be negative");
        mockMvc.perform(get("/api/v1/suppliers?size=abc").header("Authorization", bearer))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldWalkAllPagesWithoutDuplicatesInNewestPurchaseFirstOrder() throws Exception {
        for (int day = 1; day <= 5; day++) {
            createPurchase(LocalDate.of(2026, 7, day));
        }

        List<JsonNode> rows = new ArrayList<>();
        JsonNode page;
        int number = 0;
        do {
            page = readPage("/api/v1/purchases?size=2&page=" + number++);
            page.get("content").forEach(rows::add);
        } while (number < page.get("totalPages").asInt());

        Set<String> ids = new HashSet<>();
        rows.forEach(row -> ids.add(row.get("id").asString()));
        assertThat(ids).hasSize(rows.size()).hasSize(page.get("totalElements").asInt());
        List<LocalDate> dates = rows.stream().map(row -> LocalDate.parse(row.get("purchaseDate").asString())).toList();
        assertThat(dates).isSortedAccordingTo((a, b) -> b.compareTo(a));
    }

    private JsonNode readPage(String url) throws Exception {
        String body = mockMvc.perform(get(url).header("Authorization", bearer))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private void expectBadRequest(String url, String message) throws Exception {
        mockMvc.perform(get(url).header("Authorization", bearer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(message));
    }

    private void createPurchase(LocalDate purchaseDate) {
        String suffix = UUID.randomUUID().toString();
        purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Banjarnegara")),
                farmRepository.save(new Farm("Farm " + suffix, "Banjarnegara")),
                coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix)),
                purchaseDate, new BigDecimal("30000"), new BigDecimal("10.000")));
    }
}
