package com.flx.porto.roastflow.greenbean.service;

import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;

import java.util.List;
import java.util.UUID;

public interface GreenBeanLotService {

    List<GreenBeanLotResponse> findAll();

    GreenBeanLotResponse findById(UUID id);
}
