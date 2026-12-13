package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.sales.model.dto.BusinessProfileResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateBusinessProfileRequest;

public interface BusinessProfileService {

    BusinessProfileResponse get();

    BusinessProfileResponse update(UpdateBusinessProfileRequest request);
}
