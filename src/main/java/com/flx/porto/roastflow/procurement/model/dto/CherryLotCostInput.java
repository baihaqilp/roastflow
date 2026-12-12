package com.flx.porto.roastflow.procurement.model.dto;

import com.flx.porto.roastflow.procurement.model.CherryLot;

import java.util.UUID;

public record CherryLotCostInput(UUID cherryLotId, String lotCode, UUID purchaseId) {

    public static CherryLotCostInput from(CherryLot lot) {
        return new CherryLotCostInput(lot.getId(), lot.getLotCode(), lot.getPurchase().getId());
    }
}
