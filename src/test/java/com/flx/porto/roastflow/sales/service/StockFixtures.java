package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.roasting.common.RoastLevel;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import org.springframework.boot.test.context.TestComponent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// Real stock built through the owning modules' services, so sales tests start from lots the domain would allow.
@TestComponent
public class StockFixtures {

    public static final LocalDate SORTED = LocalDate.of(2026, 10, 15);
    public static final LocalDate ROASTED = LocalDate.of(2026, 10, 20);

    private final GreenBeanLotService greenBeanLotService;
    private final RoastingBatchService roastingBatchService;
    private final SupplierRepository supplierRepository;
    private final FarmRepository farmRepository;
    private final CoffeeVarietyRepository coffeeVarietyRepository;
    private final PurchaseRepository purchaseRepository;

    public StockFixtures(GreenBeanLotService greenBeanLotService, RoastingBatchService roastingBatchService,
                         SupplierRepository supplierRepository, FarmRepository farmRepository,
                         CoffeeVarietyRepository coffeeVarietyRepository, PurchaseRepository purchaseRepository) {
        this.greenBeanLotService = greenBeanLotService;
        this.roastingBatchService = roastingBatchService;
        this.supplierRepository = supplierRepository;
        this.farmRepository = farmRepository;
        this.coffeeVarietyRepository = coffeeVarietyRepository;
        this.purchaseRepository = purchaseRepository;
    }

    public GreenBeanLotResponse unsortedLot(String weightKg) {
        String suffix = UUID.randomUUID().toString();
        Purchase purchase = purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Medan")),
                farmRepository.save(new Farm("Farm " + suffix, "Aceh Tengah")),
                coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix)),
                LocalDate.of(2026, 9, 25),
                new BigDecimal("120000"),
                new BigDecimal(weightKg),
                PurchaseCommodity.GREEN_BEAN
        ));
        return greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchase.getId(), null, new BigDecimal(weightKg), ProcessingMethod.NATURAL, LocalDate.of(2026, 9, 20)));
    }

    public GreenBeanSortingResponse sorted(String goodKg, String defectKg) {
        BigDecimal good = new BigDecimal(goodKg);
        BigDecimal defect = new BigDecimal(defectKg);
        GreenBeanLotResponse source = unsortedLot(good.add(defect).toPlainString());
        return greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(SORTED, good.add(defect), good, defect, null, null, null));
    }

    public RoastingBatchResponse roasted(String inputKg, String outputKg) {
        UUID goodLotId = sorted(inputKg, "0").goodLotId();
        return roastingBatchService.create(new CreateRoastingBatchRequest(null, goodLotId, ROASTED,
                new BigDecimal(inputKg), new BigDecimal(outputKg), RoastLevel.MEDIUM, null));
    }
}
