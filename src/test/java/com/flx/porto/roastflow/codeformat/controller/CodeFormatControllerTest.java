package com.flx.porto.roastflow.codeformat.controller;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.model.dto.CodeFormatPreviewResponse;
import com.flx.porto.roastflow.codeformat.model.dto.CodeFormatResponse;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CodeFormatController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class CodeFormatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CodeFormatService codeFormatService;

    @Test
    void shouldListFormatsWithTheNextExample() throws Exception {

        when(codeFormatService.findAll()).thenReturn(List.of(
                new CodeFormatResponse(CodeType.CHERRY_LOT, "CH-{YYYY}-{SEQ:4}", "CH-2026-0001", OffsetDateTime.now())));

        mockMvc.perform(get("/api/v1/code-formats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codeType").value("CHERRY_LOT"))
                .andExpect(jsonPath("$[0].nextExample").value("CH-2026-0001"));
    }

    @Test
    void shouldSaveAFormat() throws Exception {

        when(codeFormatService.update(CodeType.ROASTING_BATCH, "R{YY}-{SEQ:3}"))
                .thenReturn(new CodeFormatResponse(CodeType.ROASTING_BATCH, "R{YY}-{SEQ:3}", "R26-001", OffsetDateTime.now()));

        mockMvc.perform(put("/api/v1/code-formats/ROASTING_BATCH")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pattern\":\"R{YY}-{SEQ:3}\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextExample").value("R26-001"));
    }

    @Test
    void shouldReturn422ForAFormatThatBreaksTheRules() throws Exception {

        when(codeFormatService.update(eq(CodeType.CHERRY_LOT), any()))
                .thenThrow(new BusinessRuleViolationException("Code format must contain {YYYY} or {YY}"));

        mockMvc.perform(put("/api/v1/code-formats/CHERRY_LOT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pattern\":\"CH-{SEQ}\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Code format must contain {YYYY} or {YY}"));
    }

    @Test
    void shouldPreviewWithoutSaving() throws Exception {

        when(codeFormatService.preview(CodeType.SORTED_GOOD, "{PARENT}/G{SEQ}"))
                .thenReturn(new CodeFormatPreviewResponse("{PARENT}/G{SEQ}", "GB-2026-0001/G1"));

        mockMvc.perform(post("/api/v1/code-formats/SORTED_GOOD/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pattern\":\"{PARENT}/G{SEQ}\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextExample").value("GB-2026-0001/G1"));
    }

    @Test
    void shouldRejectAnUnknownTypeAndABlankFormat() throws Exception {

        mockMvc.perform(put("/api/v1/code-formats/NOT_A_TYPE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pattern\":\"X-{YYYY}-{SEQ}\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/code-formats/CHERRY_LOT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pattern\":\" \"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(codeFormatService);
    }
}
