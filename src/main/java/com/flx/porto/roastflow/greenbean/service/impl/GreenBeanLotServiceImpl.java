package com.flx.porto.roastflow.greenbean.service.impl;

import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class GreenBeanLotServiceImpl implements GreenBeanLotService {

    private final GreenBeanLotRepository greenBeanLotRepository;

    public GreenBeanLotServiceImpl(GreenBeanLotRepository greenBeanLotRepository) {
        this.greenBeanLotRepository = greenBeanLotRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<GreenBeanLotResponse> findAll() {
        return greenBeanLotRepository.findAll()
                .stream()
                .map(GreenBeanLotResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GreenBeanLotResponse findById(UUID id) {
        GreenBeanLot lot = greenBeanLotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Green bean lot not found: " + id
                ));

        return GreenBeanLotResponse.from(lot);
    }
}
