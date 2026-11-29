package com.flx.porto.roastflow.procurement.service.impl;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.repository.CherryLotRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CherryLotServiceImplTest {

    @Mock
    private CherryLotRepository cherryLotRepository;

    @Mock
    private PurchaseRepository purchaseRepository;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private CodeFormatService codeFormatService;

    @InjectMocks
    private CherryLotServiceImpl cherryLotService;

    private Purchase purchase;

    @BeforeEach
    void setUp() {
        Supplier supplier = new Supplier(
                "Pak Budi",
                "081234567890",
                "Banjarnegara, Jawa Tengah"
        );

        Farm farm = new Farm(
                "Kebun Budi",
                "Banjarnegara"
        );

        CoffeeVariety variety = new CoffeeVariety("Arabica");

        purchase = new Purchase(
                supplier,
                farm,
                variety,
                LocalDate.of(2026, 10, 1),
                new BigDecimal("35000"),
                new BigDecimal("50.000")
        );
    }

    @Test
    void shouldCreateCherryLotSuccessfully() {

        UUID purchaseId = UUID.randomUUID();

        CreateCherryLotRequest request =
                new CreateCherryLotRequest(
                        purchaseId,
                        "CH-2026-001",
                        new BigDecimal("20.000")
                );

        when(cherryLotRepository.existsByLotCodeIgnoreCase("CH-2026-001"))
                .thenReturn(false);

        when(purchaseRepository.findByIdForUpdate(purchaseId))
                .thenReturn(java.util.Optional.of(purchase));

        when(cherryLotRepository.sumInitialWeightKgByPurchaseId(any()))
                .thenReturn(BigDecimal.ZERO);

        when(cherryLotRepository.save(any(CherryLot.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CherryLotResponse response =
                cherryLotService.create(request);

        assertThat(response.lotCode())
                .isEqualTo("CH-2026-001");

        assertThat(response.initialWeightKg())
                .isEqualByComparingTo("20.000");

        assertThat(response.remainingWeightKg())
                .isEqualByComparingTo("20.000");

        assertThat(response.status())
                .isEqualTo(CherryLotStatus.AVAILABLE);
        verifyNoInteractions(codeFormatService);

        verify(cherryLotRepository).save(any(CherryLot.class));
        verify(purchaseRepository, never()).findById(any());
    }

    @Test
    void shouldRecordInventoryInEntryWhenCherryLotIsCreated() {

        UUID purchaseId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        Purchase persistedPurchase = spy(purchase);
        doReturn(purchaseId).when(persistedPurchase).getId();

        when(cherryLotRepository.existsByLotCodeIgnoreCase("CH-2026-001"))
                .thenReturn(false);
        when(purchaseRepository.findByIdForUpdate(purchaseId))
                .thenReturn(java.util.Optional.of(persistedPurchase));
        when(cherryLotRepository.sumInitialWeightKgByPurchaseId(purchaseId))
                .thenReturn(BigDecimal.ZERO);
        when(cherryLotRepository.save(any(CherryLot.class)))
                .thenAnswer(invocation -> {
                    CherryLot persistedLot = spy(invocation.getArgument(0, CherryLot.class));
                    doReturn(lotId).when(persistedLot).getId();
                    return persistedLot;
                });

        cherryLotService.create(new CreateCherryLotRequest(purchaseId, "CH-2026-001", new BigDecimal("20.000")));

        verify(inventoryService).record(
                eq(lotId),
                eq(InventoryLotType.CHERRY),
                eq(InventoryTransactionType.IN),
                argThat(quantity -> quantity.compareTo(new BigDecimal("20.000")) == 0),
                eq("PURCHASE"),
                eq(purchaseId)
        );
        verifyNoMoreInteractions(inventoryService);
    }

    @Test
    void shouldRejectDuplicateLotCode() {

        UUID purchaseId = UUID.randomUUID();

        CreateCherryLotRequest request =
                new CreateCherryLotRequest(
                        purchaseId,
                        "CH-2026-001",
                        new BigDecimal("20.000")
                );

        when(cherryLotRepository.existsByLotCodeIgnoreCase("CH-2026-001"))
                .thenReturn(true);

        assertThatThrownBy(() ->
                cherryLotService.create(request)
        )
                .isInstanceOf(DuplicateResourceException.class);

        verify(purchaseRepository, never()).findById(any());
        verify(cherryLotRepository, never()).save(any());
        verifyNoInteractions(inventoryService);
    }

    @Test
    void shouldRejectWhenPurchaseDoesNotExist() {

        UUID purchaseId = UUID.randomUUID();

        CreateCherryLotRequest request =
                new CreateCherryLotRequest(
                        purchaseId,
                        "CH-2026-001",
                        new BigDecimal("20.000")
                );

        when(cherryLotRepository.existsByLotCodeIgnoreCase("CH-2026-001"))
                .thenReturn(false);

        when(purchaseRepository.findByIdForUpdate(purchaseId))
                .thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() ->
                cherryLotService.create(request)
        )
                .isInstanceOf(ResourceNotFoundException.class);

        verify(cherryLotRepository, never()).save(any());
        verifyNoInteractions(inventoryService);
    }

    @Test
    void shouldRejectWeightGreaterThanPurchaseWeight() {

        UUID purchaseId = UUID.randomUUID();

        CreateCherryLotRequest request =
                new CreateCherryLotRequest(
                        purchaseId,
                        "CH-2026-001",
                        new BigDecimal("60.000")
                );

        when(cherryLotRepository.existsByLotCodeIgnoreCase("CH-2026-001"))
                .thenReturn(false);

        when(purchaseRepository.findByIdForUpdate(purchaseId))
                .thenReturn(java.util.Optional.of(purchase));

        when(cherryLotRepository.sumInitialWeightKgByPurchaseId(any()))
                .thenReturn(BigDecimal.ZERO);

        assertThatThrownBy(() ->
                cherryLotService.create(request)
        )
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Lot weight 60 kg exceeds unallocated purchase weight 50 kg");

        verify(cherryLotRepository, never()).save(any());
        verifyNoInteractions(inventoryService);
    }

    @Test
    void shouldRejectLotWhenExistingLotsLeaveTooLittlePurchaseWeight() {

        UUID purchaseId = UUID.randomUUID();

        when(cherryLotRepository.existsByLotCodeIgnoreCase("CH-2026-002"))
                .thenReturn(false);
        when(purchaseRepository.findByIdForUpdate(purchaseId))
                .thenReturn(java.util.Optional.of(purchase));
        when(cherryLotRepository.sumInitialWeightKgByPurchaseId(any()))
                .thenReturn(new BigDecimal("30.000"));

        assertThatThrownBy(() -> cherryLotService.create(
                new CreateCherryLotRequest(purchaseId, "CH-2026-002", new BigDecimal("25.000"))
        ))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Lot weight 25 kg exceeds unallocated purchase weight 20 kg");

        verify(cherryLotRepository, never()).save(any());
        verifyNoInteractions(inventoryService);
    }

    @Test
    void shouldFindAllCherryLots() {

        UUID lotId = UUID.randomUUID();

        CherryLot lot = new CherryLot(
                purchase,
                "CH-2026-001",
                new BigDecimal("20.000")
        );

        when(cherryLotRepository.findAllFiltered(isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(lot)));

        List<CherryLotResponse> result =
                cherryLotService.findAll(PageQuery.firstPage()).content();

        assertThat(result)
                .hasSize(1);

        assertThat(result.getFirst().lotCode())
                .isEqualTo("CH-2026-001");
    }

    @Test
    void shouldFindCherryLotById() {

        UUID lotId = UUID.randomUUID();

        CherryLot lot = new CherryLot(
                purchase,
                "CH-2026-001",
                new BigDecimal("20.000")
        );

        when(cherryLotRepository.findById(lotId))
                .thenReturn(java.util.Optional.of(lot));

        CherryLotResponse response =
                cherryLotService.findById(lotId);

        assertThat(response.lotCode())
                .isEqualTo("CH-2026-001");
    }

    @Test
    void shouldThrowWhenCherryLotDoesNotExist() {

        UUID lotId = UUID.randomUUID();

        when(cherryLotRepository.findById(lotId))
                .thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() ->
                cherryLotService.findById(lotId)
        )
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldDecreaseRemainingWeightWhenConsumedForProcessing() {

        UUID lotId = UUID.randomUUID();
        CherryLot lot = new CherryLot(purchase, "CH-2026-010", new BigDecimal("20.000"));

        when(cherryLotRepository.findByIdForUpdate(lotId))
                .thenReturn(java.util.Optional.of(lot));
        when(cherryLotRepository.save(lot))
                .thenReturn(lot);

        CherryLot consumed = cherryLotService.consumeForProcessing(lotId, new BigDecimal("7.500"), LocalDate.of(2026, 10, 5));

        assertThat(consumed.getRemainingWeightKg()).isEqualByComparingTo("12.500");
        verify(cherryLotRepository).findByIdForUpdate(lotId);
        verify(cherryLotRepository).save(lot);
    }

    @Test
    void shouldAllowConsumingTheEntireRemainingWeight() {

        UUID lotId = UUID.randomUUID();
        CherryLot lot = new CherryLot(purchase, "CH-2026-011", new BigDecimal("20.000"));

        when(cherryLotRepository.findByIdForUpdate(lotId))
                .thenReturn(java.util.Optional.of(lot));
        when(cherryLotRepository.save(lot))
                .thenReturn(lot);

        CherryLot consumed = cherryLotService.consumeForProcessing(lotId, new BigDecimal("20.000"), LocalDate.of(2026, 10, 5));

        assertThat(consumed.getRemainingWeightKg()).isEqualByComparingTo("0");
    }

    @Test
    void shouldRejectConsumingMoreThanRemainingWeight() {

        UUID lotId = UUID.randomUUID();
        CherryLot lot = new CherryLot(purchase, "CH-2026-012", new BigDecimal("20.000"));

        when(cherryLotRepository.findByIdForUpdate(lotId))
                .thenReturn(java.util.Optional.of(lot));

        assertThatThrownBy(() ->
                cherryLotService.consumeForProcessing(lotId, new BigDecimal("20.001"), LocalDate.of(2026, 10, 5))
        )
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Input weight exceeds remaining cherry lot weight");

        assertThat(lot.getRemainingWeightKg()).isEqualByComparingTo("20.000");
        verify(cherryLotRepository, never()).save(any());
    }

    @Test
    void shouldRejectProcessingThatStartsBeforePurchaseDate() {

        UUID lotId = UUID.randomUUID();
        CherryLot lot = new CherryLot(purchase, "CH-2026-014", new BigDecimal("20.000"));

        when(cherryLotRepository.findByIdForUpdate(lotId))
                .thenReturn(java.util.Optional.of(lot));

        assertThatThrownBy(() ->
                cherryLotService.consumeForProcessing(lotId, new BigDecimal("5.000"), LocalDate.of(2026, 9, 30))
        )
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Processing cannot start before the cherry purchase date");

        assertThat(lot.getRemainingWeightKg()).isEqualByComparingTo("20.000");
        verify(cherryLotRepository, never()).save(any());
    }

    @Test
    void shouldAllowProcessingOnThePurchaseDate() {

        UUID lotId = UUID.randomUUID();
        CherryLot lot = new CherryLot(purchase, "CH-2026-015", new BigDecimal("20.000"));

        when(cherryLotRepository.findByIdForUpdate(lotId))
                .thenReturn(java.util.Optional.of(lot));
        when(cherryLotRepository.save(lot))
                .thenReturn(lot);

        CherryLot consumed = cherryLotService.consumeForProcessing(lotId, new BigDecimal("5.000"), LocalDate.of(2026, 10, 1));

        assertThat(consumed.getRemainingWeightKg()).isEqualByComparingTo("15.000");
    }

    @Test
    void shouldThrowWhenConsumingMissingCherryLot() {

        UUID lotId = UUID.randomUUID();

        when(cherryLotRepository.findByIdForUpdate(lotId))
                .thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() ->
                cherryLotService.consumeForProcessing(lotId, new BigDecimal("1.000"), LocalDate.of(2026, 10, 5))
        )
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Cherry lot not found: " + lotId);

        verify(cherryLotRepository, never()).save(any());
    }
}
