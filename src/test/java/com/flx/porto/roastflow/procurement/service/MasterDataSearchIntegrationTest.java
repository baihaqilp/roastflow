package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CoffeeVarietyResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCoffeeVarietyRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreateFarmRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreateSupplierRequest;
import com.flx.porto.roastflow.procurement.model.dto.FarmResponse;
import com.flx.porto.roastflow.procurement.model.dto.SupplierResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// The purchase form searches these lists as the owner types, so matching must ignore case and treat % and _ literally.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MasterDataSearchIntegrationTest {

    private static final PageQuery PAGE = new PageQuery(0, 100);

    @Autowired private SupplierService supplierService;
    @Autowired private FarmService farmService;
    @Autowired private CoffeeVarietyService coffeeVarietyService;

    private final String run = UUID.randomUUID().toString().substring(0, 8);

    @Test
    void shouldFindSuppliersByNameIgnoringCase() {
        SupplierResponse budi = supplierService.create(new CreateSupplierRequest("Pak Budi " + run, null, null));
        SupplierResponse sari = supplierService.create(new CreateSupplierRequest("Bu Sari " + run, null, null));

        assertThat(supplierService.findAll(PAGE, "  BUDI " + run.toUpperCase() + " ").content())
                .extracting(SupplierResponse::id).containsExactly(budi.id());
        assertThat(supplierService.findAll(PAGE, "").content()).extracting(SupplierResponse::id).contains(budi.id(), sari.id());
    }

    @Test
    void shouldMatchPercentAndUnderscoreLiterally() {
        SupplierResponse percent = supplierService.create(new CreateSupplierRequest("Diskon 50% " + run, null, null));
        SupplierResponse underscore = supplierService.create(new CreateSupplierRequest("Kode_A " + run, null, null));
        supplierService.create(new CreateSupplierRequest("Kode-B " + run, null, null));

        assertThat(supplierService.findAll(PAGE, "50% " + run).content()).extracting(SupplierResponse::id).containsExactly(percent.id());
        assertThat(supplierService.findAll(PAGE, "%" + run).content()).isEmpty();
        assertThat(supplierService.findAll(PAGE, "Kode_").content()).extracting(SupplierResponse::id).containsExactly(underscore.id());
    }

    @Test
    void shouldFindFarmsAndVarietiesByName() {
        FarmResponse farm = farmService.create(new CreateFarmRequest("Kebun Dieng " + run, "Wonosobo"));
        CoffeeVarietyResponse variety = coffeeVarietyService.create(new CreateCoffeeVarietyRequest("Lini S " + run));

        assertThat(farmService.findAll(PAGE, "dieng " + run).content()).extracting(FarmResponse::id).containsExactly(farm.id());
        assertThat(coffeeVarietyService.findAll(PAGE, "lini s " + run).content()).extracting(CoffeeVarietyResponse::id).containsExactly(variety.id());
    }
}
