package com.flx.porto.roastflow.procurement.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.procurement.model.dto.CreateSupplierRequest;
import com.flx.porto.roastflow.procurement.model.dto.SupplierResponse;
import com.flx.porto.roastflow.procurement.service.SupplierService;


import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;


import org.springframework.http.MediaType;

import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SupplierController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class SupplierControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SupplierService supplierService;



    @SafeVarargs
    private static <T> PageResponse<T> page(T... items) {
        return new PageResponse<>(List.of(items), 0, 20, items.length, 1);
    }

    @Test
    void shouldCreateSupplierSuccessfully() throws Exception {

        CreateSupplierRequest request =
                new CreateSupplierRequest(
                        "Pak Budi",
                        "081234567890",
                        "Banjarnegara, Jawa Tengah"
                );

        UUID supplierId = UUID.randomUUID();

        SupplierResponse response =
                new SupplierResponse(
                        supplierId,
                        "Pak Budi",
                        "081234567890",
                        "Banjarnegara, Jawa Tengah",
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                );

        when(supplierService.create(any(CreateSupplierRequest.class)))
                .thenReturn(response);

        mockMvc.perform(
                        post("/api/v1/suppliers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/suppliers/" + supplierId))
                .andExpect(jsonPath("$.id").value(supplierId.toString()))
                .andExpect(jsonPath("$.name").value("Pak Budi"))
                .andExpect(jsonPath("$.phone").value("081234567890"))
                .andExpect(jsonPath("$.address")
                        .value("Banjarnegara, Jawa Tengah"));
    }


    @Test
    void shouldReturnBadRequestWhenSupplierNameIsBlank()
            throws Exception {

        CreateSupplierRequest request =
                new CreateSupplierRequest(
                        "",
                        "081234567890",
                        "Banjarnegara"
                );

        mockMvc.perform(
                        post("/api/v1/suppliers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error")
                        .value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("name: Supplier name is required"))
                .andExpect(jsonPath("$.path")
                        .value("/api/v1/suppliers"));
    }


    @Test
    void shouldReturnConflictWhenSupplierAlreadyExists()
            throws Exception {

        CreateSupplierRequest request =
                new CreateSupplierRequest(
                        "Pak Budi",
                        "081234567890",
                        "Banjarnegara"
                );

        when(supplierService.create(any(CreateSupplierRequest.class)))
                .thenThrow(
                        new DuplicateResourceException(
                                "Supplier already exists: Pak Budi"
                        )
                );

        mockMvc.perform(
                        post("/api/v1/suppliers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error")
                        .value("Conflict"))
                .andExpect(jsonPath("$.message")
                        .value("Supplier already exists: Pak Budi"))
                .andExpect(jsonPath("$.path")
                        .value("/api/v1/suppliers"));
    }


    @Test
    void shouldFindSupplierById() throws Exception {

        UUID supplierId = UUID.randomUUID();

        SupplierResponse response =
                new SupplierResponse(
                        supplierId,
                        "Pak Budi",
                        "081234567890",
                        "Banjarnegara",
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                );

        when(supplierService.findById(supplierId))
                .thenReturn(response);

        mockMvc.perform(
                        get("/api/v1/suppliers/{id}", supplierId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(supplierId.toString()))
                .andExpect(jsonPath("$.name")
                        .value("Pak Budi"))
                .andExpect(jsonPath("$.phone")
                        .value("081234567890"))
                .andExpect(jsonPath("$.address")
                        .value("Banjarnegara"));
    }


    @Test
    void shouldReturnNotFoundWhenSupplierDoesNotExist()
            throws Exception {

        UUID supplierId = UUID.randomUUID();

        when(supplierService.findById(supplierId))
                .thenThrow(
                        new ResourceNotFoundException(
                                "Supplier not found: " + supplierId
                        )
                );

        mockMvc.perform(
                        get("/api/v1/suppliers/{id}", supplierId)
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error")
                        .value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Supplier not found: " + supplierId))
                .andExpect(jsonPath("$.path")
                        .value("/api/v1/suppliers/" + supplierId));
    }


    @Test
    void shouldFindAllSuppliers() throws Exception {

        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();

        SupplierResponse supplier1 =
                new SupplierResponse(
                        id1,
                        "Pak Budi",
                        "081234567890",
                        "Banjarnegara",
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                );

        SupplierResponse supplier2 =
                new SupplierResponse(
                        id2,
                        "Pak Joko",
                        "082234567890",
                        "Wonosobo",
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                );

        when(supplierService.findAll(any(PageQuery.class), isNull()))
                .thenReturn(page(supplier1, supplier2));

        mockMvc.perform(
                        get("/api/v1/suppliers")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                        .andExpect(jsonPath("$.content[0].name")
                                .value("Pak Budi"))
                        .andExpect(jsonPath("$.content[1].name")
                                .value("Pak Joko"));
    }

    @Test
    void shouldPassNameSearchToService() throws Exception {
        mockMvc.perform(get("/api/v1/suppliers").param("q", "budi"));

        verify(supplierService).findAll(any(PageQuery.class), eq("budi"));
    }

    @Test
    void shouldReturnBadRequestWhenPhoneIsLongerThanColumnLength() throws Exception {

        CreateSupplierRequest request = new CreateSupplierRequest("Pak Budi", "0".repeat(31), "Banjarnegara");

        mockMvc.perform(
                        post("/api/v1/suppliers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("phone: Phone must not exceed 30 characters"));

        verifyNoInteractions(supplierService);
    }

    @Test
    void shouldReturnBadRequestWhenAddressIsLongerThan500Characters() throws Exception {

        CreateSupplierRequest request = new CreateSupplierRequest("Pak Budi", "081234567890", "a".repeat(501));

        mockMvc.perform(
                        post("/api/v1/suppliers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("address: Address must not exceed 500 characters"));

        verifyNoInteractions(supplierService);
    }

    @Test
    void shouldCreateSupplierWhenAddressIsExactly500Characters() throws Exception {

        String address = "a".repeat(500);
        CreateSupplierRequest request = new CreateSupplierRequest("Pak Budi", "0".repeat(30), address);

        when(supplierService.create(any(CreateSupplierRequest.class)))
                .thenReturn(new SupplierResponse(
                        UUID.randomUUID(),
                        "Pak Budi",
                        "0".repeat(30),
                        address,
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                ));

        mockMvc.perform(
                        post("/api/v1/suppliers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.address").value(address));
    }
}
