package com.flx.porto.roastflow.sales.service.impl;

import com.flx.porto.roastflow.sales.model.BusinessProfile;
import com.flx.porto.roastflow.sales.model.dto.BusinessProfileResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateBusinessProfileRequest;
import com.flx.porto.roastflow.sales.repository.BusinessProfileRepository;
import com.flx.porto.roastflow.sales.service.BusinessProfileService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BusinessProfileServiceImpl implements BusinessProfileService {

    private final BusinessProfileRepository businessProfileRepository;

    public BusinessProfileServiceImpl(BusinessProfileRepository businessProfileRepository) {
        this.businessProfileRepository = businessProfileRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public BusinessProfileResponse get() {
        return businessProfileRepository.findById(BusinessProfile.SINGLE_ROW_ID)
                .map(BusinessProfileResponse::from)
                .orElseGet(BusinessProfileResponse::empty);
    }

    @Override
    public BusinessProfileResponse update(UpdateBusinessProfileRequest request) {
        BusinessProfile profile = businessProfileRepository.findById(BusinessProfile.SINGLE_ROW_ID)
                .orElseGet(() -> new BusinessProfile(request.businessName()));
        profile.update(request.businessName(), request.address(), request.phone(), request.email(), request.bankName(),
                request.bankAccountNumber(), request.bankAccountHolder(), request.invoiceNotes());
        return BusinessProfileResponse.from(businessProfileRepository.saveAndFlush(profile));
    }
}
