package com.flx.porto.roastflow.greenbean.controller;

import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GreenBeanLotController.class)
@Import(GlobalExceptionHandler.class)
class GreenBeanLotControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GreenBeanLotService greenBeanLotService;

    private GreenBeanLotResponse response(UUID id, String lotCode) {
        return new GreenBeanLotResponse(
                id,
                UUID.randomUUID(),
                lotCode,
                new BigDecimal("4.000"),
                new BigDecimal("4.000"),
                LocalDate.of(2026, 9, 3),
                LocalDate.of(2026, 9, 17),
                GreenBeanLotStatus.AVAILABLE,
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );
    }

    @Test
    void shouldFindAllGreenBeanLots() throws Exception {

        when(greenBeanLotService.findAll()).thenReturn(List.of(
                response(UUID.randomUUID(), "GB-2026-0001"),
                response(UUID.randomUUID(), "GB-2026-0002")
        ));

        mockMvc.perform(get("/api/v1/green-bean-lots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].lotCode").value("GB-2026-0001"))
                .andExpect(jsonPath("$[1].lotCode").value("GB-2026-0002"));
    }

    @Test
    void shouldFindGreenBeanLotById() throws Exception {

        UUID id = UUID.randomUUID();

        when(greenBeanLotService.findById(id)).thenReturn(response(id, "GB-2026-0001"));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.lotCode").value("GB-2026-0001"))
                .andExpect(jsonPath("$.initialWeightKg").value(4.000))
                .andExpect(jsonPath("$.hullingDate").value("2026-09-03"))
                .andExpect(jsonPath("$.restingEndDate").value("2026-09-17"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void shouldReturn404WhenGreenBeanLotDoesNotExist() throws Exception {

        UUID id = UUID.randomUUID();

        when(greenBeanLotService.findById(id))
                .thenThrow(new ResourceNotFoundException("Green bean lot not found: " + id));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Green bean lot not found: " + id));
    }
}
