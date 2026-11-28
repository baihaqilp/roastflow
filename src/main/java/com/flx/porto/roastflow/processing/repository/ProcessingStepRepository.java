package com.flx.porto.roastflow.processing.repository;

import com.flx.porto.roastflow.processing.model.ProcessingStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProcessingStepRepository extends JpaRepository<ProcessingStep, UUID> {

    List<ProcessingStep> findByProcessingBatchIdOrderBySequenceNo(UUID processingBatchId);
}
