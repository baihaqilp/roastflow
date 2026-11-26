package com.flx.porto.roastflow.greenbean.service.impl;

import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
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

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public GreenBeanLot createFromProcessingBatch(
            ProcessingBatch completedBatch,
            String lotCode,
            LocalDate hullingDate
    ) {

        if (greenBeanLotRepository.existsByLotCodeIgnoreCase(lotCode)) {
            throw new DuplicateResourceException(
                    "Green bean lot already exists: " + lotCode
            );
        }

        return greenBeanLotRepository.save(
                new GreenBeanLot(completedBatch, lotCode, hullingDate)
        );
    }
}
