package com.flx.porto.roastflow.security;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.procurement.model.dto.CreateSupplierRequest;
import com.flx.porto.roastflow.procurement.service.SupplierService;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuditIntegrationTest {

    private static final String PASSWORD = "audit-password-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private SupplierService supplierService;

    @Test
    void shouldAttributeEveryRowAndTransitionToTheUserWhoDidIt() throws Exception {
        String run = UUID.randomUUID().toString().substring(0, 8);
        UserAccount owner = user(Role.OWNER);
        UserAccount operator = user(Role.PROCESSING_OPERATOR);
        String ownerToken = token(owner);
        String operatorToken = token(operator);

        UUID supplierId = id(postAs(ownerToken, "/api/v1/suppliers", Map.of("name", "Pak Audit " + run, "phone", "0812", "address", "Banjarnegara")));
        UUID farmId = id(postAs(ownerToken, "/api/v1/farms", Map.of("name", "Kebun Audit " + run, "origin", "Banjarnegara")));
        UUID varietyId = id(postAs(ownerToken, "/api/v1/coffee-varieties", Map.of("name", "Variety " + run)));
        UUID purchaseId = id(postAs(ownerToken, "/api/v1/purchases", Map.of("supplierId", supplierId, "farmId", farmId,
                "varietyId", varietyId, "purchaseDate", "2026-10-01", "pricePerKg", 35000, "totalWeightKg", 30)));
        UUID cherryLotId = id(postAs(ownerToken, "/api/v1/cherry-lots", Map.of("purchaseId", purchaseId,
                "lotCode", "CH-AUD-" + run, "initialWeightKg", 30)));

        UUID batchId = id(postAs(operatorToken, "/api/v1/processing-batches", Map.of("cherryLotId", cherryLotId,
                "batchCode", "PB-AUD-" + run, "processingMethod", "NATURAL", "inputWeightKg", 20, "startDate", "2026-10-02")));
        postAs(operatorToken, "/api/v1/processing-batches/" + batchId + "/start", Map.of());
        postAs(operatorToken, "/api/v1/processing-batches/" + batchId + "/steps", Map.of("stepType", "SORTING", "startDate", "2026-10-02"));
        postAs(operatorToken, "/api/v1/processing-batches/" + batchId + "/start-drying", Map.of("dryingStartDate", "2026-10-03"));

        UUID canceledId = id(postAs(operatorToken, "/api/v1/processing-batches", Map.of("cherryLotId", cherryLotId,
                "batchCode", "PB-AUD-X-" + run, "processingMethod", "NATURAL", "inputWeightKg", 5, "startDate", "2026-10-04")));
        postAs(ownerToken, "/api/v1/processing-batches/" + canceledId + "/cancel", Map.of("canceledDate", "2026-10-03", "reason", "Duplicate entry"));

        assertThat(createdBy("suppliers", supplierId)).isEqualTo(owner.getId());
        assertThat(createdBy("purchases", purchaseId)).isEqualTo(owner.getId());
        assertThat(createdBy("cherry_lots", cherryLotId)).isEqualTo(owner.getId());
        assertThat(createdBy("processing_batches", batchId)).isEqualTo(operator.getId());

        Map<String, Object> batch = jdbcTemplate.queryForMap(
                "select started_by, drying_started_by, completed_by from processing_batches where id = ?", batchId);
        assertThat(batch.get("started_by")).isEqualTo(operator.getId());
        assertThat(batch.get("drying_started_by")).isEqualTo(operator.getId());
        assertThat(batch.get("completed_by")).isNull();
        assertThat(jdbcTemplate.queryForObject("select canceled_by from processing_batches where id = ?", UUID.class, canceledId))
                .isEqualTo(owner.getId());
        assertThat(jdbcTemplate.queryForObject("select created_by from processing_steps where processing_batch_id = ?", UUID.class, batchId))
                .isEqualTo(operator.getId());

        // Stock movements carry the actor too: owner brought cherry in, operator took it out, owner put the canceled part back.
        assertThat(jdbcTemplate.queryForList(
                "select transaction_type, created_by from inventory_transactions where lot_id = ? order by created_at", cherryLotId))
                .extracting(row -> row.get("transaction_type") + ":" + row.get("created_by"))
                .containsExactly(
                        "IN:" + owner.getId(),
                        "OUT_PROCESSING:" + operator.getId(),
                        "OUT_PROCESSING:" + operator.getId(),
                        "IN:" + owner.getId());
    }

    @Test
    void shouldLeaveWorkWithoutALoggedInUserUnattributed() {
        UUID supplierId = supplierService.create(new CreateSupplierRequest("System " + UUID.randomUUID(), null, null)).id();

        assertThat(createdBy("suppliers", supplierId)).isNull();
    }

    private UUID createdBy(String table, UUID id) {
        return jdbcTemplate.queryForObject("select created_by from " + table + " where id = ?", UUID.class, id);
    }

    private JsonNode postAs(String token, String path, Map<String, Object> body) throws Exception {
        String response = mockMvc.perform(post(path).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response);
    }

    private static UUID id(JsonNode node) {
        return UUID.fromString(node.get("id").asString());
    }

    private UserAccount user(Role role) {
        return userAccountRepository.save(new UserAccount(
                "audit-" + UUID.randomUUID().toString().substring(0, 8), passwordEncoder.encode(PASSWORD), role));
    }

    private String token(UserAccount user) throws Exception {
        String response = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", user.getUsername(), "password", PASSWORD)))
                        .with(request -> {
                            request.setRemoteAddr("10.20.0." + (Math.abs(user.getUsername().hashCode()) % 250));
                            return request;
                        }))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asString();
    }
}
