package com.flx.porto.roastflow.sales.controller;

import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.model.dto.BulkPriceResponse;
import com.flx.porto.roastflow.sales.model.dto.ProductResponse;
import com.flx.porto.roastflow.sales.service.BulkPriceService;
import com.flx.porto.roastflow.sales.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ProductController.class, BulkPriceController.class})
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private BulkPriceService bulkPriceService;

    @Test
    void shouldCreateAProductWithItsLocation() throws Exception {

        UUID id = UUID.randomUUID();
        when(productService.create(any())).thenReturn(
                new ProductResponse(id, "Natural 250 g", 250, Grind.BEAN, new BigDecimal("85000"), true, OffsetDateTime.now()));

        mockMvc.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Natural 250 g\",\"netWeightG\":250,\"grind\":\"BEAN\",\"price\":85000}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/products/" + id))
                .andExpect(jsonPath("$.grind").value("BEAN"));
    }

    @Test
    void shouldRejectAProductWithoutWeightOrWithFractionalCents() throws Exception {

        mockMvc.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Natural\",\"grind\":\"BEAN\",\"price\":85000}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Natural\",\"netWeightG\":250,\"grind\":\"BEAN\",\"price\":85000.123}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/products/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":0,\"active\":true}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void shouldSetAndRemoveABulkPrice() throws Exception {

        UUID lotId = UUID.randomUUID();
        when(bulkPriceService.set(eq(BulkLotType.GREEN_BEAN), eq(lotId), any()))
                .thenReturn(new BulkPriceResponse(BulkLotType.GREEN_BEAN, lotId, new BigDecimal("150000"), OffsetDateTime.now()));

        mockMvc.perform(put("/api/v1/bulk-prices/GREEN_BEAN/{lotId}", lotId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pricePerKg\":150000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricePerKg").value(150000));
        mockMvc.perform(delete("/api/v1/bulk-prices/ROASTED_COFFEE/{lotId}", lotId))
                .andExpect(status().isNoContent());

        verify(bulkPriceService).set(eq(BulkLotType.GREEN_BEAN), eq(lotId), argThat(price -> price.compareTo(new BigDecimal("150000")) == 0));
        verify(bulkPriceService).remove(BulkLotType.ROASTED_COFFEE, lotId);
    }

    @Test
    void shouldRejectAnUnknownLotType() throws Exception {

        mockMvc.perform(put("/api/v1/bulk-prices/CHERRY/{lotId}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pricePerKg\":1000}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(bulkPriceService);
    }
}
