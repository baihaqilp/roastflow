package com.flx.porto.roastflow.sales.service.impl;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.roasting.common.RoastedCoffeeLotStatus;
import com.flx.porto.roastflow.roasting.model.dto.RoastedCoffeeLotSummary;
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.model.BulkPrice;
import com.flx.porto.roastflow.sales.model.dto.BulkPriceResponse;
import com.flx.porto.roastflow.sales.repository.BulkPriceRepository;
import com.flx.porto.roastflow.sales.service.BulkPriceService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class BulkPriceServiceImpl implements BulkPriceService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"));

    private final BulkPriceRepository bulkPriceRepository;
    private final GreenBeanLotService greenBeanLotService;
    private final RoastedCoffeeLotService roastedCoffeeLotService;

    public BulkPriceServiceImpl(
            BulkPriceRepository bulkPriceRepository,
            GreenBeanLotService greenBeanLotService,
            RoastedCoffeeLotService roastedCoffeeLotService
    ) {
        this.bulkPriceRepository = bulkPriceRepository;
        this.greenBeanLotService = greenBeanLotService;
        this.roastedCoffeeLotService = roastedCoffeeLotService;
    }

    @Override
    public BulkPriceResponse set(BulkLotType lotType, UUID lotId, BigDecimal pricePerKg) {
        ensureSellable(lotType, lotId);
        BulkPrice price = existing(lotType, lotId).orElse(null);
        if (price == null) {
            price = new BulkPrice(lotType, lotId, pricePerKg);
        } else {
            price.changePrice(pricePerKg);
        }
        return BulkPriceResponse.from(bulkPriceRepository.saveAndFlush(price));
    }

    @Override
    public void remove(BulkLotType lotType, UUID lotId) {
        BulkPrice price = existing(lotType, lotId)
                .orElseThrow(() -> new ResourceNotFoundException("No sale price for " + lotType + " lot " + lotId));
        bulkPriceRepository.delete(price);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BulkPriceResponse> findAll(PageQuery query) {
        return PageResponse.of(bulkPriceRepository.findAll(query.toPageable(LIST_ORDER)), BulkPriceResponse::from);
    }

    // Only stock the cashier may actually hand over gets a price: GOOD green bean (DEFECT goes through disposition) and roasted lots with stock left.
    private void ensureSellable(BulkLotType lotType, UUID lotId) {
        if (lotType == BulkLotType.GREEN_BEAN) {
            GreenBeanLotResponse lot = greenBeanLotService.findById(lotId);
            if (lot.grade() != GreenBeanGrade.GOOD) {
                throw new BusinessRuleViolationException("Only GOOD green bean lots can be sold; lot " + lot.lotCode() + " is " + lot.grade());
            }
            if (lot.status() != GreenBeanLotStatus.AVAILABLE) {
                throw new BusinessRuleViolationException("Green bean lot " + lot.lotCode() + " has no stock left");
            }
        } else {
            RoastedCoffeeLotSummary lot = roastedCoffeeLotService.findSummary(lotId);
            if (lot.status() != RoastedCoffeeLotStatus.AVAILABLE) {
                throw new BusinessRuleViolationException("Roasted coffee from " + lot.batchCode() + " has no stock left");
            }
        }
    }

    private Optional<BulkPrice> existing(BulkLotType lotType, UUID lotId) {
        return lotType == BulkLotType.GREEN_BEAN
                ? bulkPriceRepository.findByGreenBeanLotId(lotId)
                : bulkPriceRepository.findByRoastedCoffeeLotId(lotId);
    }
}
