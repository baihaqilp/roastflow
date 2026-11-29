package com.flx.porto.roastflow.greenbean.service.impl;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.argThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GreenBeanLotServiceImplTest {

    @Mock
    private GreenBeanLotRepository greenBeanLotRepository;

    @Mock
    private PurchaseService purchaseService;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private CodeFormatService codeFormatService;

    @InjectMocks
    private GreenBeanLotServiceImpl greenBeanLotService;

    private GreenBeanLot createLot(String batchCode, String lotCode) {
        return new GreenBeanLot(completedBatch(batchCode), lotCode, LocalDate.of(2026, 9, 3));
    }

    private ProcessingBatch completedBatch(String batchCode) {

        ProcessingBatch batch = new ProcessingBatch(
                mock(CherryLot.class),
                batchCode,
                ProcessingMethod.HONEY,
                new BigDecimal("20.000"),
                LocalDate.of(2026, 8, 1)
        );
        batch.startProcessing();
        batch.getProcessingMethod().stepsBeforeDrying()
                .forEach(step -> batch.recordStep(step, batch.getStartDate(), null, null, null));
        batch.startDrying(LocalDate.of(2026, 8, 10));
        batch.complete(LocalDate.of(2026, 9, 1), new BigDecimal("4.000"));

        return batch;
    }

    @Test
    void shouldFindAllGreenBeanLots() {

        when(greenBeanLotRepository.findAllFiltered(isNull(), isNull(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(
                createLot("PB-2026-001", "GB-2026-0001"),
                createLot("PB-2026-002", "GB-2026-0002")
        )));

        List<GreenBeanLotResponse> result = greenBeanLotService.findAll(PageQuery.firstPage()).content();

        assertThat(result)
                .extracting(GreenBeanLotResponse::lotCode)
                .containsExactly("GB-2026-0001", "GB-2026-0002");
    }

    @Test
    void shouldFindGreenBeanLotById() {

        UUID id = UUID.randomUUID();

        when(greenBeanLotRepository.findById(id))
                .thenReturn(Optional.of(createLot("PB-2026-003", "GB-2026-0003")));

        GreenBeanLotResponse response = greenBeanLotService.findById(id);

        assertThat(response.lotCode()).isEqualTo("GB-2026-0003");
        assertThat(response.initialWeightKg()).isEqualByComparingTo("4.000");
        assertThat(response.remainingWeightKg()).isEqualByComparingTo("4.000");
        assertThat(response.hullingDate()).isEqualTo(LocalDate.of(2026, 9, 3));
        assertThat(response.restingEndDate()).isEqualTo(LocalDate.of(2026, 9, 17));
        assertThat(response.status()).isEqualTo(GreenBeanLotStatus.AVAILABLE);
    }

    @Test
    void shouldThrowWhenGreenBeanLotDoesNotExist() {

        UUID id = UUID.randomUUID();

        when(greenBeanLotRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> greenBeanLotService.findById(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Green bean lot not found: " + id);
    }

    @Test
    void shouldCreateLotFromCompletedProcessingBatch() {

        ProcessingBatch batch = completedBatch("PB-2026-010");

        when(greenBeanLotRepository.existsByLotCodeIgnoreCase("GB-2026-0010"))
                .thenReturn(false);
        when(greenBeanLotRepository.save(any(GreenBeanLot.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GreenBeanLot lot = greenBeanLotService.createFromProcessingBatch(
                batch, "GB-2026-0010", LocalDate.of(2026, 9, 3));

        assertThat(lot.getProcessingBatch()).isSameAs(batch);
        assertThat(lot.getLotCode()).isEqualTo("GB-2026-0010");
        assertThat(lot.getInitialWeightKg()).isEqualByComparingTo("4.000");
        assertThat(lot.getRemainingWeightKg()).isEqualByComparingTo("4.000");
        assertThat(lot.getHullingDate()).isEqualTo(LocalDate.of(2026, 9, 3));
        assertThat(lot.getStatus()).isEqualTo(GreenBeanLotStatus.AVAILABLE);
    }

    @Test
    void shouldGenerateTheLotCodeFromTheHullingDateAndBatchMethodWhenNoneIsTyped() {

        ProcessingBatch batch = completedBatch("PB-2026-012");
        when(codeFormatService.generate(eq(CodeType.GREEN_BEAN_LOT), eq(LocalDate.of(2026, 9, 3)),
                eq(java.util.Map.of("METHOD", "HON")), any())).thenReturn("GB-2026-0003");
        when(greenBeanLotRepository.save(any(GreenBeanLot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GreenBeanLot lot = greenBeanLotService.createFromProcessingBatch(batch, null, LocalDate.of(2026, 9, 3));

        assertThat(lot.getLotCode()).isEqualTo("GB-2026-0003");
        verify(greenBeanLotRepository, never()).existsByLotCodeIgnoreCase(any());
    }

    @Test
    void shouldGenerateAPurchasedLotCodeFromThePurchaseDate() {

        UUID purchaseId = UUID.randomUUID();
        Purchase purchase = greenBeanPurchase(purchaseId);
        when(purchaseService.lockGreenBeanPurchaseForAllocation(purchaseId)).thenReturn(purchase);
        when(greenBeanLotRepository.sumInitialWeightKgByPurchaseId(purchaseId)).thenReturn(BigDecimal.ZERO);
        when(codeFormatService.generate(eq(CodeType.GREEN_BEAN_LOT), eq(LocalDate.of(2026, 10, 10)),
                eq(java.util.Map.of("METHOD", "WAS")), any())).thenReturn("GB-2026-0004");
        when(greenBeanLotRepository.save(any(GreenBeanLot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GreenBeanLotResponse response = greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchaseId, "", new BigDecimal("5.000"), ProcessingMethod.WASHED, null));

        assertThat(response.lotCode()).isEqualTo("GB-2026-0004");
    }

    @Test
    void shouldRejectCreatingLotWithDuplicateLotCode() {

        ProcessingBatch batch = completedBatch("PB-2026-011");

        when(greenBeanLotRepository.existsByLotCodeIgnoreCase("GB-2026-0011"))
                .thenReturn(true);

        assertThatThrownBy(() -> greenBeanLotService.createFromProcessingBatch(
                batch, "GB-2026-0011", LocalDate.of(2026, 9, 3)))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Green bean lot already exists: GB-2026-0011");

        verify(greenBeanLotRepository, never()).save(any());
    }

    private Purchase greenBeanPurchase(UUID purchaseId) {
        Purchase purchase = spy(new Purchase(
                new Supplier("Importir Kopi", "081234567890", "Medan"),
                new Farm("Kebun Gayo", "Aceh Tengah"),
                new CoffeeVariety("Gayo 1"),
                LocalDate.of(2026, 10, 10),
                new BigDecimal("120000"),
                new BigDecimal("30.000"),
                PurchaseCommodity.GREEN_BEAN
        ));
        doReturn(purchaseId).when(purchase).getId();
        return purchase;
    }

    @Test
    void shouldCreatePurchasedLotAndRecordInventoryIn() {

        UUID purchaseId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotRepository.existsByLotCodeIgnoreCase("GB-BUY-001")).thenReturn(false);
        Purchase purchase = greenBeanPurchase(purchaseId);
        when(purchaseService.lockGreenBeanPurchaseForAllocation(purchaseId)).thenReturn(purchase);
        when(greenBeanLotRepository.sumInitialWeightKgByPurchaseId(purchaseId)).thenReturn(new BigDecimal("10.000"));
        when(greenBeanLotRepository.save(any(GreenBeanLot.class))).thenAnswer(invocation -> {
            GreenBeanLot persisted = spy(invocation.getArgument(0, GreenBeanLot.class));
            doReturn(lotId).when(persisted).getId();
            return persisted;
        });

        GreenBeanLotResponse response = greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchaseId, "GB-BUY-001", new BigDecimal("20.000"), ProcessingMethod.WASHED, null));

        assertThat(response.purchaseId()).isEqualTo(purchaseId);
        assertThat(response.processingBatchId()).isNull();
        assertThat(response.restingEndDate()).isEqualTo(LocalDate.of(2026, 10, 24));
        verify(inventoryService).record(
                eq(lotId),
                eq(InventoryLotType.GREEN_BEAN),
                eq(InventoryTransactionType.IN),
                argThat(quantity -> quantity.compareTo(new BigDecimal("20.000")) == 0),
                eq("PURCHASE"),
                eq(purchaseId)
        );
    }

    @Test
    void shouldRejectPurchasedLotBeyondUnallocatedPurchaseWeight() {

        UUID purchaseId = UUID.randomUUID();
        when(greenBeanLotRepository.existsByLotCodeIgnoreCase("GB-BUY-002")).thenReturn(false);
        Purchase purchase = greenBeanPurchase(purchaseId);
        when(purchaseService.lockGreenBeanPurchaseForAllocation(purchaseId)).thenReturn(purchase);
        when(greenBeanLotRepository.sumInitialWeightKgByPurchaseId(purchaseId)).thenReturn(new BigDecimal("25.000"));

        assertThatThrownBy(() -> greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchaseId, "GB-BUY-002", new BigDecimal("6.000"), ProcessingMethod.NATURAL, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Lot weight 6 kg exceeds unallocated purchase weight 5 kg");

        verify(greenBeanLotRepository, never()).save(any());
        verifyNoInteractions(inventoryService);
    }

    @Test
    void shouldRejectDuplicatePurchasedLotCodeBeforeLockingPurchase() {

        when(greenBeanLotRepository.existsByLotCodeIgnoreCase("GB-BUY-003")).thenReturn(true);

        assertThatThrownBy(() -> greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                UUID.randomUUID(), "GB-BUY-003", new BigDecimal("6.000"), ProcessingMethod.NATURAL, null)))
                .isInstanceOf(DuplicateResourceException.class);

        verifyNoInteractions(purchaseService, inventoryService);
    }
}
