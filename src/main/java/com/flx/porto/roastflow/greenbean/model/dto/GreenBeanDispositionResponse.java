package com.flx.porto.roastflow.greenbean.model.dto;

import com.flx.porto.roastflow.greenbean.common.DispositionType;
import com.flx.porto.roastflow.greenbean.model.GreenBeanDisposition;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record GreenBeanDispositionResponse(
        UUID id,
        UUID greenBeanLotId,
        DispositionType dispositionType,
        LocalDate dispositionDate,
        BigDecimal weightKg,
        BigDecimal lotRemainingWeightKg,
        String notes
) {

    public static GreenBeanDispositionResponse from(GreenBeanDisposition disposition) {
        return new GreenBeanDispositionResponse(
                disposition.getId(),
                disposition.getLot().getId(),
                disposition.getDispositionType(),
                disposition.getDispositionDate(),
                disposition.getWeightKg(),
                disposition.getLot().getRemainingWeightKg(),
                disposition.getNotes()
        );
    }
}
