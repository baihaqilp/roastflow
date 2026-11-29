package com.flx.porto.roastflow.codeformat.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Each test uses its own year, so the shared container's counters never leak between tests.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CodeFormatServiceIntegrationTest {

    @Autowired
    private CodeFormatService codeFormatService;

    @Autowired
    private CherryLotService cherryLotService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private CoffeeVarietyRepository coffeeVarietyRepository;

    @Autowired
    private PurchaseRepository purchaseRepository;

    @Test
    void shouldNumberCherryLotsPerPurchaseYearAndRestartInTheNextYear() {

        Purchase purchase2011 = purchase(LocalDate.of(2011, 3, 1), "30.000");
        Purchase purchase2012 = purchase(LocalDate.of(2012, 1, 2), "10.000");

        assertThat(createLot(purchase2011, null)).isEqualTo("CH-2011-0001");
        assertThat(createLot(purchase2011, "  ")).isEqualTo("CH-2011-0002");
        assertThat(createLot(purchase2012, null)).isEqualTo("CH-2012-0001");
    }

    @Test
    void shouldSkipACodeAlreadyTypedByHand() {

        Purchase purchase = purchase(LocalDate.of(2013, 5, 1), "30.000");

        assertThat(createLot(purchase, " CH-2013-0001 ")).isEqualTo("CH-2013-0001");
        assertThat(createLot(purchase, null)).isEqualTo("CH-2013-0002");
    }

    @Test
    void shouldGiveTheNumberBackWhenTheCreateFails() {

        Purchase purchase = purchase(LocalDate.of(2014, 5, 1), "10.000");

        assertThatThrownBy(() -> cherryLotService.create(new CreateCherryLotRequest(purchase.getId(), null, new BigDecimal("20.000"))))
                .isInstanceOf(BusinessRuleViolationException.class);

        assertThat(createLot(purchase, null)).isEqualTo("CH-2014-0001");
    }

    @Test
    void shouldNeverHandOutTheSameNumberToConcurrentTransactions() throws Exception {

        CountDownLatch start = new CountDownLatch(1);
        // Holding the transaction open after taking the number gives a non-atomic read-then-write the chance to repeat it.
        Callable<String> generate = () -> {
            start.await();
            return new TransactionTemplate(transactionManager).execute(status -> {
                String code = codeFormatService.generate(CodeType.CHERRY_LOT, LocalDate.of(2015, 6, 1), Map.of(), candidate -> false);
                sleepQuietly();
                return code;
            });
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = executor.submit(generate);
            Future<String> second = executor.submit(generate);
            start.countDown();

            assertThat(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder("CH-2015-0001", "CH-2015-0002");
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldGenerateWithAChangedFormatAndRejectAnInvalidOne() {

        String original = format(CodeType.CHERRY_LOT);
        try {
            codeFormatService.update(CodeType.CHERRY_LOT, "C{YY}{MM}/{SEQ:3}");
            assertThat(createLot(purchase(LocalDate.of(2016, 3, 9), "10.000"), null)).isEqualTo("C1603/001");

            assertThatThrownBy(() -> codeFormatService.update(CodeType.CHERRY_LOT, "CH-{SEQ:4}"))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("{YYYY}");
            assertThat(format(CodeType.CHERRY_LOT)).isEqualTo("C{YY}{MM}/{SEQ:3}");
        } finally {
            codeFormatService.update(CodeType.CHERRY_LOT, original);
        }
    }

    @Test
    void shouldPreviewAFormatWithoutUsingUpANumber() {

        String before = codeFormatService.preview(CodeType.PROCESSING_BATCH, "{METHOD}-{YYYY}-{SEQ:2}").nextExample();
        String again = codeFormatService.preview(CodeType.PROCESSING_BATCH, "{METHOD}-{YYYY}-{SEQ:2}").nextExample();

        assertThat(before).matches("NAT-\\d{4}-\\d{2,}").isEqualTo(again);
        assertThat(codeFormatService.findAll()).extracting(format -> format.codeType()).containsExactly(CodeType.values());
    }

    @Test
    void shouldOnlyGenerateInsideTheCallersTransaction() {

        assertThatThrownBy(() -> codeFormatService.generate(CodeType.CHERRY_LOT, LocalDate.of(2017, 1, 1), Map.of(), code -> false))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private String format(CodeType type) {
        return codeFormatService.findAll().stream().filter(format -> format.codeType() == type).findFirst().orElseThrow().pattern();
    }

    private String createLot(Purchase purchase, String lotCode) {
        return cherryLotService.create(new CreateCherryLotRequest(purchase.getId(), lotCode, new BigDecimal("5.000"))).lotCode();
    }

    private Purchase purchase(LocalDate date, String weightKg) {
        String suffix = UUID.randomUUID().toString();
        return purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Banjarnegara")),
                farmRepository.save(new Farm("Farm " + suffix, "Banjarnegara")),
                coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix)),
                date,
                new BigDecimal("30000"),
                new BigDecimal(weightKg)
        ));
    }

    private static void sleepQuietly() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
