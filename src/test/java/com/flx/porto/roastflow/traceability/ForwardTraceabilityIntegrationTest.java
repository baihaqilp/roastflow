package com.flx.porto.roastflow.traceability;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.greenbean.common.DispositionType;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.DisposeGreenBeanRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.RecordProcessingStepRequest;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreateCoffeeVarietyRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreateFarmRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreatePurchaseRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreateSupplierRequest;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseResponse;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import com.flx.porto.roastflow.procurement.service.CoffeeVarietyService;
import com.flx.porto.roastflow.procurement.service.FarmService;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import com.flx.porto.roastflow.procurement.service.SupplierService;
import com.flx.porto.roastflow.roasting.common.RoastLevel;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import com.flx.porto.roastflow.traceability.model.dto.FarmForwardTraceResponse;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.GreenBeanLotNode;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.ProcessingBatchNode;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.SortingNode;
import com.flx.porto.roastflow.traceability.service.ForwardTraceabilityService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ForwardTraceabilityIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired private ForwardTraceabilityService forwardTraceabilityService;
    @Autowired private SupplierService supplierService;
    @Autowired private FarmService farmService;
    @Autowired private CoffeeVarietyService coffeeVarietyService;
    @Autowired private PurchaseService purchaseService;
    @Autowired private CherryLotService cherryLotService;
    @Autowired private ProcessingBatchService processingBatchService;
    @Autowired private GreenBeanLotService greenBeanLotService;
    @Autowired private RoastingBatchService roastingBatchService;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String run;
    private UUID supplierId;
    private UUID varietyId;
    private UUID farmId;
    private UUID cherryPurchaseId;
    private UUID directPurchaseId;
    private UUID openBatchId;
    private GreenBeanSortingResponse cherrySorting;
    private GreenBeanSortingResponse directSorting;

    // Farm with two purchases: cherry processed, sorted, roasted twice, DEFECT sold, plus an unfinished batch;
    // and a direct green bean purchase roasted once. A purchase of another farm must not appear.
    @BeforeEach
    void buildChains() {
        run = UUID.randomUUID().toString().substring(0, 8);
        supplierId = supplierService.create(new CreateSupplierRequest("Pak Budi " + run, "0812", "Banjarnegara")).id();
        varietyId = coffeeVarietyService.create(new CreateCoffeeVarietyRequest("Sigarar Utang " + run)).id();
        farmId = farmService.create(new CreateFarmRequest("Kebun Budi " + run, "Banjarnegara")).id();

        cherryPurchaseId = purchase(farmId, LocalDate.of(2026, 9, 1), "30.000", null).id();
        CherryLotResponse cherryLot = cherryLotService.create(new CreateCherryLotRequest(cherryPurchaseId, "CH-" + run, new BigDecimal("30.000")));
        UUID batchId = processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLot.id(), "PB-" + run, ProcessingMethod.NATURAL, new BigDecimal("25.000"), LocalDate.of(2026, 9, 1))).id();
        processingBatchService.startProcessing(batchId);
        processingBatchService.recordStep(batchId, new RecordProcessingStepRequest(
                ProcessingStepType.SORTING, LocalDate.of(2026, 9, 1), null, new BigDecimal("23.500"), null));
        processingBatchService.startDrying(batchId, LocalDate.of(2026, 9, 2));
        processingBatchService.complete(batchId, new CompleteProcessingBatchRequest(
                new BigDecimal("5.000"), LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 27), "GB-" + run));
        UUID greenBeanLotId = greenBeanLotService.findAll(new PageQuery(0, 100)).content().stream()
                .filter(lot -> batchId.equals(lot.processingBatchId())).findFirst().orElseThrow().id();
        openBatchId = processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLot.id(), "PB2-" + run, ProcessingMethod.WASHED, new BigDecimal("5.000"), LocalDate.of(2026, 9, 3))).id();
        cherrySorting = greenBeanLotService.sort(greenBeanLotId, new SortGreenBeanLotRequest(LocalDate.of(2026, 10, 12),
                new BigDecimal("5.000"), new BigDecimal("4.200"), new BigDecimal("0.600"), "G-" + run, "D-" + run, null));
        roast(cherrySorting.goodLotId(), "RB1-", "1.250", "1.010");
        roast(cherrySorting.goodLotId(), "RB2-", "1.000", "0.800");
        greenBeanLotService.dispose(cherrySorting.defectLotId(), new DisposeGreenBeanRequest(
                DispositionType.SOLD, LocalDate.of(2026, 10, 13), new BigDecimal("0.600"), null));

        directPurchaseId = purchase(farmId, LocalDate.of(2026, 9, 20), "10.000", PurchaseCommodity.GREEN_BEAN).id();
        UUID directLotId = greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                directPurchaseId, "GBD-" + run, new BigDecimal("10.000"), ProcessingMethod.WASHED, LocalDate.of(2026, 9, 18))).id();
        directSorting = greenBeanLotService.sort(directLotId, new SortGreenBeanLotRequest(LocalDate.of(2026, 10, 12),
                new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, "GD-" + run, null, null));
        roast(directSorting.goodLotId(), "RB3-", "2.000", "1.700");

        UUID otherFarm = farmService.create(new CreateFarmRequest("Kebun Lain " + run, "Dieng")).id();
        purchase(otherFarm, LocalDate.of(2026, 9, 5), "5.000", null);
    }

    @Test
    void shouldTraceCherryPurchaseDownToEveryRoastAndDisposition() {
        PurchaseForwardTraceResponse trace = forwardTraceabilityService.tracePurchase(cherryPurchaseId);

        assertThat(trace.purchase().supplierName()).isEqualTo("Pak Budi " + run);
        assertThat(trace.greenBeanLots()).isEmpty();
        assertThat(trace.cherryLots()).singleElement().satisfies(cherry ->
                assertThat(cherry.processingBatches()).extracting(ProcessingBatchNode::batchCode).containsExactly("PB-" + run, "PB2-" + run));
        ProcessingBatchNode open = trace.cherryLots().getFirst().processingBatches().get(1);
        assertThat(open.id()).isEqualTo(openBatchId);
        assertThat(open.status()).isEqualTo(ProcessingStatus.PLANNED);
        assertThat(open.greenBeanLot()).isNull();

        GreenBeanLotNode greenBean = trace.cherryLots().getFirst().processingBatches().getFirst().greenBeanLot();
        assertThat(greenBean.grade()).isEqualTo(GreenBeanGrade.UNSORTED);
        SortingNode sorting = greenBean.sortings().getFirst();
        assertThat(sorting.unaccountedWeightKg()).isEqualByComparingTo("0.200");
        assertThat(sorting.goodLot().roastingBatches()).extracting(roast -> roast.batchCode())
                .containsExactly("RB1-" + run, "RB2-" + run);
        assertThat(sorting.defectLot().dispositions()).singleElement()
                .satisfies(disposition -> assertThat(disposition.dispositionType()).isEqualTo(DispositionType.SOLD));

        assertThat(trace.summary().greenBeanIntoStockKg()).isEqualByComparingTo("5.000");
        assertThat(trace.summary().roastingBatchCount()).isEqualTo(2);
        assertThat(trace.summary().roastedOutputKg()).isEqualByComparingTo("1.810");
    }

    @Test
    void shouldTraceDirectGreenBeanPurchaseWithoutCherryLots() {
        PurchaseForwardTraceResponse trace = forwardTraceabilityService.tracePurchase(directPurchaseId);

        assertThat(trace.cherryLots()).isEmpty();
        assertThat(trace.greenBeanLots()).singleElement().satisfies(lot ->
                assertThat(lot.sortings().getFirst().goodLot().id()).isEqualTo(directSorting.goodLotId()));
        assertThat(trace.summary().roastingBatchCodes()).containsExactly("RB3-" + run);
    }

    @Test
    void shouldTraceOnlyTheFarmsOwnPurchasesWithCombinedTotals() {
        FarmForwardTraceResponse trace = forwardTraceabilityService.traceFarm(farmId);

        assertThat(trace.purchases()).extracting(purchase -> purchase.purchase().id())
                .containsExactly(cherryPurchaseId, directPurchaseId);
        assertThat(trace.summary().greenBeanIntoStockKg()).isEqualByComparingTo("15.000");
        assertThat(trace.summary().roastingBatchCount()).isEqualTo(3);
        assertThat(trace.summary().roastedOutputKg()).isEqualByComparingTo("3.510");
    }

    // Statement count must not grow with the number of roasts in the tree (no per-node queries).
    @Test
    void shouldNotRunExtraQueriesPerNode() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            forwardTraceabilityService.traceFarm(farmId);
            long before = statistics.getPrepareStatementCount();
            roast(cherrySorting.goodLotId(), "RB4-", "0.500", "0.400");
            roast(directSorting.goodLotId(), "RB5-", "0.500", "0.400");
            statistics.clear();
            FarmForwardTraceResponse after = forwardTraceabilityService.traceFarm(farmId);

            assertThat(after.summary().roastingBatchCount()).isEqualTo(5);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(before);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void shouldReturnEmptyTreeWithZeroTotalsForFarmWithoutPurchases() {
        UUID newFarm = farmService.create(new CreateFarmRequest("Kebun Baru " + run, "Wonosobo")).id();

        FarmForwardTraceResponse trace = forwardTraceabilityService.traceFarm(newFarm);

        assertThat(trace.purchases()).isEmpty();
        assertThat(trace.summary().greenBeanIntoStockKg()).isEqualByComparingTo("0");
        assertThat(trace.summary().roastingBatchCount()).isZero();
        assertThat(trace.summary().roastingBatchCodes()).isEmpty();
    }

    @Test
    void shouldReturn404ForUnknownPurchaseOrFarm() {
        assertThatThrownBy(() -> forwardTraceabilityService.tracePurchase(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> forwardTraceabilityService.traceFarm(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // Purchases carry supplier and price data, so only the owner may follow them forward.
    @Test
    void shouldServeTraceToOwnerOnly() throws Exception {
        mockMvc.perform(get("/api/v1/traceability/farms/{id}", farmId).header("Authorization", bearer(Role.OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmName").value("Kebun Budi " + run))
                .andExpect(jsonPath("$.purchases.length()").value(2))
                .andExpect(jsonPath("$.summary.roastingBatchCount").value(3));
        mockMvc.perform(get("/api/v1/traceability/purchases/{id}", cherryPurchaseId).header("Authorization", bearer(Role.ROASTING_OPERATOR)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/traceability/purchases/{id}", UUID.randomUUID()).header("Authorization", bearer(Role.OWNER)))
                .andExpect(status().isNotFound());
    }

    private PurchaseResponse purchase(UUID farm, LocalDate date, String weightKg, PurchaseCommodity commodity) {
        return purchaseService.create(new CreatePurchaseRequest(supplierId, farm, varietyId, date,
                new BigDecimal("35000"), new BigDecimal(weightKg), commodity));
    }

    private void roast(UUID goodLotId, String prefix, String inputKg, String outputKg) {
        roastingBatchService.create(new CreateRoastingBatchRequest(prefix + run, goodLotId, LocalDate.of(2026, 10, 14),
                new BigDecimal(inputKg), new BigDecimal(outputKg), RoastLevel.MEDIUM, null));
    }

    private String bearer(Role role) throws Exception {
        String username = role.name().toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 8);
        userAccountRepository.save(new UserAccount(username, passwordEncoder.encode(PASSWORD), role));
        String body = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asString();
    }
}
