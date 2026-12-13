package com.flx.porto.roastflow.sales.service.impl;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.sales.model.BusinessProfile;
import com.flx.porto.roastflow.sales.model.dto.BusinessProfileResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateBusinessProfileRequest;
import com.flx.porto.roastflow.sales.repository.BusinessProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BusinessProfileServiceImplTest {

    @Mock private BusinessProfileRepository businessProfileRepository;
    @InjectMocks private BusinessProfileServiceImpl service;

    @Test
    void shouldReturnAnEmptyProfileBeforeTheOwnerFillsIt() {
        when(businessProfileRepository.findById(BusinessProfile.SINGLE_ROW_ID)).thenReturn(Optional.empty());

        assertThat(service.get()).isEqualTo(BusinessProfileResponse.empty());
    }

    @Test
    void shouldCreateTheSingleRowOnFirstSaveAndTrimOptionalFields() {
        when(businessProfileRepository.findById(BusinessProfile.SINGLE_ROW_ID)).thenReturn(Optional.empty());
        when(businessProfileRepository.saveAndFlush(any(BusinessProfile.class))).thenAnswer(call -> call.getArgument(0));

        BusinessProfileResponse saved = service.update(new UpdateBusinessProfileRequest(" Rehas Kopi ", " ", null, null, "BCA",
                " 0013 ", null, null));

        assertThat(saved.businessName()).isEqualTo("Rehas Kopi");
        assertThat(saved.address()).isNull();
        assertThat(saved.bankAccountNumber()).isEqualTo("0013");
    }

    @Test
    void shouldRefuseABlankBusinessName() {
        BusinessProfile profile = new BusinessProfile("Rehas Kopi");

        assertThatThrownBy(() -> profile.update(" ", null, null, null, null, null, null, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Business name is required");
        assertThat(profile.getId()).isEqualTo(BusinessProfile.SINGLE_ROW_ID);
    }
}
