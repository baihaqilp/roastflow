package com.flx.porto.roastflow.greenbean.service.impl;

import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.procurement.model.CherryLot;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GreenBeanLotServiceImplTest {

    @Mock
    private GreenBeanLotRepository greenBeanLotRepository;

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
        batch.startDrying(LocalDate.of(2026, 8, 10));
        batch.complete(LocalDate.of(2026, 9, 1), new BigDecimal("4.000"));

        return batch;
    }

    @Test
    void shouldFindAllGreenBeanLots() {

        when(greenBeanLotRepository.findAll()).thenReturn(List.of(
                createLot("PB-2026-001", "GB-2026-0001"),
                createLot("PB-2026-002", "GB-2026-0002")
        ));

        List<GreenBeanLotResponse> result = greenBeanLotService.findAll();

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
}
