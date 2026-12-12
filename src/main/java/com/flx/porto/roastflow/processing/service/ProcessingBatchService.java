package com.flx.porto.roastflow.processing.service;

import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchCostInput;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CancelProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.model.dto.ProcessingStepResponse;
import com.flx.porto.roastflow.processing.model.dto.RecordProcessingStepRequest;

import java.time.LocalDate;
import java.util.List;
import java.util.Collection;
import java.util.UUID;

public interface ProcessingBatchService {

    ProcessingBatchResponse create(CreateProcessingBatchRequest request);

    PageResponse<ProcessingBatchResponse> findAll(PageQuery query);

    ProcessingBatchResponse findById(UUID id);

    ProcessingBatchResponse startProcessing(UUID id);

    ProcessingBatchResponse startDrying(UUID id, LocalDate dryingStartDate);

    ProcessingBatchResponse complete(
            UUID id,
            CompleteProcessingBatchRequest request
    );

    ProcessingStepResponse recordStep(UUID id, RecordProcessingStepRequest request);

    List<ProcessingStepResponse> findSteps(UUID id);

    ProcessingBatchResponse cancel(UUID id, CancelProcessingBatchRequest request);

    List<ProcessingBatchResponse> findByCherryLotIds(Collection<UUID> cherryLotIds);

    List<ProcessingBatchCostInput> findCostInputs();
}
