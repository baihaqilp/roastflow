package com.flx.porto.roastflow.sales.service.impl;

import com.flx.porto.roastflow.sales.model.dto.SoldLineCostInput;
import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.roasting.common.RoastedCoffeeLotStatus;
import com.flx.porto.roastflow.roasting.model.dto.RoastedCoffeeLotSummary;
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleChannel;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.BulkPrice;
import com.flx.porto.roastflow.sales.model.PackagingRun;
import com.flx.porto.roastflow.sales.model.Product;
import com.flx.porto.roastflow.sales.model.Sale;
import com.flx.porto.roastflow.sales.model.SaleLine;
import com.flx.porto.roastflow.sales.model.SaleLineAllocation;
import com.flx.porto.roastflow.sales.model.dto.CancelSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateOrderRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.PaySaleRequest;
import com.flx.porto.roastflow.sales.model.dto.SaleLineRequest;
import com.flx.porto.roastflow.sales.model.dto.SaleListItemResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleSummaryResponse;
import com.flx.porto.roastflow.sales.model.dto.SellableResponse;
import com.flx.porto.roastflow.sales.repository.BulkPriceRepository;
import com.flx.porto.roastflow.sales.repository.PackagingRunRepository;
import com.flx.porto.roastflow.sales.repository.ProductRepository;
import com.flx.porto.roastflow.sales.repository.SaleLineRepository;
import com.flx.porto.roastflow.sales.repository.SaleRepository;
import com.flx.porto.roastflow.sales.service.SaleService;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class SaleServiceImpl implements SaleService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("saleDate"), Sort.Order.desc("createdAt"), Sort.Order.asc("id"));
    private static final long MAX_SUMMARY_DAYS = 366;

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final PackagingRunRepository packagingRunRepository;
    private final BulkPriceRepository bulkPriceRepository;
    private final RoastedCoffeeLotService roastedCoffeeLotService;
    private final GreenBeanLotService greenBeanLotService;
    private final InventoryService inventoryService;
    private final CodeFormatService codeFormatService;
    private final AuditorAware<UUID> auditorAware;
    private final SaleLineRepository saleLineRepository;

    public SaleServiceImpl(
            SaleRepository saleRepository,
            ProductRepository productRepository,
            PackagingRunRepository packagingRunRepository,
            BulkPriceRepository bulkPriceRepository,
            RoastedCoffeeLotService roastedCoffeeLotService,
            GreenBeanLotService greenBeanLotService,
            InventoryService inventoryService,
            CodeFormatService codeFormatService,
            AuditorAware<UUID> auditorAware,
            SaleLineRepository saleLineRepository
    ) {
        this.saleLineRepository = saleLineRepository;
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.packagingRunRepository = packagingRunRepository;
        this.bulkPriceRepository = bulkPriceRepository;
        this.roastedCoffeeLotService = roastedCoffeeLotService;
        this.greenBeanLotService = greenBeanLotService;
        this.inventoryService = inventoryService;
        this.codeFormatService = codeFormatService;
        this.auditorAware = auditorAware;
    }

    private record Allocation(InventoryLotType lotType, UUID lotId, String lotCode, Integer pcs, BigDecimal quantityKg) {
    }

    private record PricedLine(String description, BigDecimal unitPrice, List<Allocation> allocations) {
    }

    // Every line, the stock it takes and its OUT_SALE entries commit or roll back together.
    @Override
    public SaleResponse create(CreateSaleRequest request) {
        Sale sale = Sale.walkIn(saleCode(request.saleDate()), request.saleDate());
        addLines(sale, request.lines());
        sale.price(request.discount(), request.discountReason());
        sale.pay(request.paymentMethod(), request.cashReceived());
        return record(sale);
    }

    // The stock leaves when the order is taken, so the same pieces cannot be promised to a walk-in customer.
    @Override
    public SaleResponse createOrder(CreateOrderRequest request) {
        Sale sale = Sale.order(saleCode(request.saleDate()), request.saleDate(), request.customerName(), request.customerPhone(),
                request.customerAddress());
        sale.invoiceTerms(request.dueDate(), request.purchaseOrderRef());
        addLines(sale, request.lines());
        sale.price(request.discount(), request.discountReason(), request.shippingFee());
        return record(sale);
    }

    @Override
    public SaleResponse pay(UUID id, PaySaleRequest request) {
        Sale sale = lockSale(id);
        sale.pay(request.paymentMethod(), request.cashReceived());
        return SaleResponse.from(sale);
    }

    @Override
    public SaleResponse complete(UUID id) {
        Sale sale = lockSale(id);
        sale.complete();
        return SaleResponse.from(sale);
    }

    private Sale lockSale(UUID id) {
        return saleRepository.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Sale not found: " + id));
    }

    private String saleCode(LocalDate saleDate) {
        return codeFormatService.generate(CodeType.SALE, saleDate, Map.of(), saleRepository::existsByCodeIgnoreCase);
    }

    private SaleResponse record(Sale sale) {
        Sale saved = saleRepository.save(sale);
        allocations(saved).forEach(a -> inventoryService.record(a.getLotId(), a.getLotType(), InventoryTransactionType.OUT_SALE,
                a.getQuantityKg(), "SALE", saved.getId()));
        return SaleResponse.from(saved);
    }

    private void addLines(Sale sale, List<SaleLineRequest> lines) {
        Map<Integer, PricedLine> priced = takeStock(lines, sale.getSaleDate());
        for (int i = 0; i < lines.size(); i++) {
            PricedLine line = priced.get(i);
            SaleLine saleLine = sale.addLine(lines.get(i).lineType(), lines.get(i).sourceId(), line.description(),
                    lines.get(i).quantity(), line.unitPrice());
            line.allocations().forEach(a -> saleLine.allocate(a.lotType(), a.lotId(), a.lotCode(), a.pcs(), a.quantityKg()));
        }
    }

    // Locks in a fixed order (packed products by id, then roasted lots, then green bean lots) so concurrent sales cannot deadlock.
    private Map<Integer, PricedLine> takeStock(List<SaleLineRequest> lines, LocalDate saleDate) {
        Map<Integer, PricedLine> priced = new HashMap<>();
        Map<UUID, List<Integer>> packaged = new TreeMap<>();
        Map<UUID, List<Integer>> roasted = new TreeMap<>();
        Map<UUID, List<Integer>> green = new TreeMap<>();
        for (int i = 0; i < lines.size(); i++) {
            Map<UUID, List<Integer>> group = switch (lines.get(i).lineType()) {
                case PACKAGED -> packaged;
                case ROASTED_BULK -> roasted;
                case GREEN_BEAN_BULK -> green;
            };
            group.computeIfAbsent(lines.get(i).sourceId(), id -> new ArrayList<>()).add(i);
        }

        packaged.forEach((productId, indexes) -> takePackaged(productId, indexes, lines, saleDate, priced));
        roasted.forEach((lotId, indexes) -> {
            BigDecimal price = bulkPrice(BulkLotType.ROASTED_COFFEE, lotId);
            for (int i : indexes) {
                RoastedCoffeeLotSummary lot = roastedCoffeeLotService.consumeForSale(lotId, lines.get(i).quantity(), saleDate);
                priced.put(i, new PricedLine("Roasted " + lot.batchCode(), price,
                        List.of(new Allocation(InventoryLotType.ROASTED_COFFEE, lotId, lot.batchCode(), null, lines.get(i).quantity()))));
            }
        });
        green.forEach((lotId, indexes) -> {
            BigDecimal price = bulkPrice(BulkLotType.GREEN_BEAN, lotId);
            for (int i : indexes) {
                GreenBeanLotResponse lot = greenBeanLotService.consumeForSale(lotId, lines.get(i).quantity(), saleDate);
                priced.put(i, new PricedLine((lot.grade() == GreenBeanGrade.DEFECT ? "Green bean reject " : "Green bean ") + lot.lotCode(), price,
                        List.of(new Allocation(InventoryLotType.GREEN_BEAN, lotId, lot.lotCode(), null, lines.get(i).quantity()))));
            }
        });
        return priced;
    }

    private void takePackaged(UUID productId, List<Integer> indexes, List<SaleLineRequest> lines, LocalDate saleDate,
                              Map<Integer, PricedLine> priced) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (!product.isActive()) {
            throw new BusinessRuleViolationException(product.getName() + " is not on sale");
        }
        // Pieces packed after the sale date did not exist yet on that day.
        List<PackagingRun> runs = packagingRunRepository.lockAvailableByProduct(productId).stream()
                .filter(run -> !run.getPackedDate().isAfter(saleDate))
                .toList();
        long available = runs.stream().mapToLong(PackagingRun::getRemainingPcs).sum();
        long wanted = 0;
        for (int i : indexes) {
            wanted += wholePieces(lines.get(i).quantity(), product);
        }
        if (wanted > available) {
            throw new BusinessRuleViolationException("Only " + available + " pcs of " + product.getName() + " left, " + wanted + " requested");
        }
        int run = 0;
        for (int i : indexes) {
            int pending = wholePieces(lines.get(i).quantity(), product);
            List<Allocation> allocations = new ArrayList<>();
            while (pending > 0) {
                PackagingRun source = runs.get(run);
                int taken = Math.min(pending, source.getRemainingPcs());
                if (taken > 0) {
                    source.take(taken);
                    allocations.add(new Allocation(InventoryLotType.PACKAGED_COFFEE, source.getId(), source.getCode(), taken,
                            PackagingRun.packedWeightOf(product, taken)));
                    pending -= taken;
                }
                if (source.getRemainingPcs() == 0) {
                    run++;
                }
            }
            priced.put(i, new PricedLine(product.getName(), product.getPrice(), allocations));
        }
    }

    private static int wholePieces(BigDecimal quantity, Product product) {
        if (quantity.stripTrailingZeros().scale() > 0) {
            throw new BusinessRuleViolationException(product.getName() + " is sold in whole pieces");
        }
        return quantity.intValueExact();
    }

    private BigDecimal bulkPrice(BulkLotType lotType, UUID lotId) {
        return (lotType == BulkLotType.GREEN_BEAN ? bulkPriceRepository.findByGreenBeanLotId(lotId) : bulkPriceRepository.findByRoastedCoffeeLotId(lotId))
                .map(BulkPrice::getPricePerKg)
                .orElseThrow(() -> new BusinessRuleViolationException("This lot has no sale price per kg; the owner sets it in Produk & harga"));
    }

    // Stock goes back to exactly where it came from; the ledger gains IN entries instead of losing the OUT_SALE ones.
    @Override
    public SaleResponse cancel(UUID id, CancelSaleRequest request) {
        Sale sale = lockSale(id);
        sale.cancel(request.canceledDate(), request.reason(), auditorAware.getCurrentAuditor().orElse(null));

        Map<UUID, List<SaleLineAllocation>> packagedByProduct = new TreeMap<>();
        List<SaleLineAllocation> loose = new ArrayList<>();
        for (SaleLine line : sale.getLines()) {
            for (SaleLineAllocation allocation : line.getAllocations()) {
                if (allocation.getLotType() == InventoryLotType.PACKAGED_COFFEE) {
                    packagedByProduct.computeIfAbsent(line.getSourceId(), product -> new ArrayList<>()).add(allocation);
                } else {
                    loose.add(allocation);
                }
            }
        }
        packagedByProduct.values().forEach(allocations -> {
            Map<UUID, Integer> pcsByRun = allocations.stream()
                    .collect(Collectors.groupingBy(SaleLineAllocation::getLotId, Collectors.summingInt(SaleLineAllocation::getPcs)));
            packagingRunRepository.lockByIds(pcsByRun.keySet()).forEach(run -> run.giveBack(pcsByRun.get(run.getId())));
        });
        loose.sort(Comparator.comparing((SaleLineAllocation a) -> a.getLotType() == InventoryLotType.GREEN_BEAN)
                .thenComparing(SaleLineAllocation::getLotId));
        for (SaleLineAllocation allocation : loose) {
            if (allocation.getLotType() == InventoryLotType.ROASTED_COFFEE) {
                roastedCoffeeLotService.returnFromSale(allocation.getLotId(), allocation.getQuantityKg());
            } else {
                greenBeanLotService.returnFromSale(allocation.getLotId(), allocation.getQuantityKg());
            }
        }

        allocations(sale).forEach(a -> inventoryService.record(a.getLotId(), a.getLotType(), InventoryTransactionType.IN,
                a.getQuantityKg(), "SALE_CANCELLATION", sale.getId()));
        return SaleResponse.from(sale);
    }

    private static List<SaleLineAllocation> allocations(Sale sale) {
        return sale.getLines().stream().flatMap(line -> line.getAllocations().stream()).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SaleResponse findById(UUID id) {
        return SaleResponse.from(saleRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Sale not found: " + id)));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SaleListItemResponse> findAll(PageQuery query, LocalDate date, SaleChannel channel, SaleStatus status) {
        var pageable = query.toPageable(LIST_ORDER);
        return PageResponse.of(date == null
                        ? saleRepository.findFiltered(channel, status, pageable)
                        : saleRepository.findFilteredOn(date, channel, status, pageable),
                SaleListItemResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public SellableResponse findSellable() {
        Map<UUID, Long> pcsByProduct = packagingRunRepository.sumAvailablePcsByProduct().stream()
                .collect(Collectors.toMap(PackagingRunRepository.AvailablePcs::getProductId, PackagingRunRepository.AvailablePcs::getPcs));
        List<SellableResponse.SellableProduct> products = productRepository.findByActiveTrueOrderByNameAscIdAsc().stream()
                .filter(product -> pcsByProduct.getOrDefault(product.getId(), 0L) > 0)
                .map(product -> new SellableResponse.SellableProduct(product.getId(), product.getName(), product.getNetWeightG(),
                        product.getGrind(), product.getPrice(), pcsByProduct.get(product.getId())))
                .toList();

        List<BulkPrice> prices = bulkPriceRepository.findAll();
        Map<UUID, BigDecimal> roastedPrices = pricesOf(prices, BulkLotType.ROASTED_COFFEE);
        Map<UUID, BigDecimal> greenPrices = pricesOf(prices, BulkLotType.GREEN_BEAN);
        List<SellableResponse.SellableLot> lots = new ArrayList<>();
        roastedCoffeeLotService.findSummaries(roastedPrices.keySet()).stream()
                .filter(lot -> lot.status() == RoastedCoffeeLotStatus.AVAILABLE)
                .forEach(lot -> lots.add(new SellableResponse.SellableLot(BulkLotType.ROASTED_COFFEE, lot.id(), lot.batchCode(),
                        null, roastedPrices.get(lot.id()), lot.remainingWeightKg())));
        greenBeanLotService.findByIds(greenPrices.keySet()).stream()
                .filter(lot -> lot.grade() != GreenBeanGrade.UNSORTED && lot.status() == GreenBeanLotStatus.AVAILABLE)
                .forEach(lot -> lots.add(new SellableResponse.SellableLot(BulkLotType.GREEN_BEAN, lot.id(), lot.lotCode(),
                        lot.grade(), greenPrices.get(lot.id()), lot.remainingWeightKg())));
        lots.sort(Comparator.comparing(SellableResponse.SellableLot::lotType).thenComparing(SellableResponse.SellableLot::lotCode));
        return new SellableResponse(products, lots);
    }

    private static Map<UUID, BigDecimal> pricesOf(List<BulkPrice> prices, BulkLotType lotType) {
        return prices.stream().filter(price -> price.getLotType() == lotType)
                .collect(Collectors.toMap(BulkPrice::getLotId, BulkPrice::getPricePerKg));
    }

    @Override
    @Transactional(readOnly = true)
    public SaleSummaryResponse summarize(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BusinessRuleViolationException("The end date cannot be before the start date");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_SUMMARY_DAYS) {
            throw new BusinessRuleViolationException("A summary covers at most " + MAX_SUMMARY_DAYS + " days");
        }
        Map<LocalDate, List<SaleRepository.DailyTotal>> byDay = saleRepository.sumPaidByDayAndMethod(from, to).stream()
                .collect(Collectors.groupingBy(SaleRepository.DailyTotal::getSaleDate, TreeMap::new, Collectors.toList()));
        List<SaleSummaryResponse.SaleDay> days = byDay.entrySet().stream().map(day -> {
            Map<PaymentMethod, BigDecimal> byMethod = new EnumMap<>(PaymentMethod.class);
            day.getValue().forEach(row -> byMethod.put(row.getPaymentMethod(), row.getTotal()));
            return new SaleSummaryResponse.SaleDay(day.getKey(),
                    day.getValue().stream().mapToLong(SaleRepository.DailyTotal::getSaleCount).sum(),
                    day.getValue().stream().map(SaleRepository.DailyTotal::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add),
                    byMethod);
        }).toList();
        return new SaleSummaryResponse(from, to, days.stream().mapToLong(SaleSummaryResponse.SaleDay::saleCount).sum(),
                days.stream().map(SaleSummaryResponse.SaleDay::total).reduce(BigDecimal.ZERO, BigDecimal::add), days);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SoldLineCostInput> findSoldLines(UUID saleId) {
        if (!saleRepository.existsById(saleId)) {
            throw new ResourceNotFoundException("Sale not found: " + saleId);
        }
        return soldLines(saleLineRepository.findWithAllocationsBySaleId(saleId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SoldLineCostInput> findKeptSoldLines(LocalDate from, LocalDate to) {
        return soldLines(saleLineRepository.findKeptWithAllocationsBetween(from, to));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SoldLineCostInput> findAllKeptSoldLines() {
        return soldLines(saleLineRepository.findAllKeptWithAllocations());
    }

    private static List<SoldLineCostInput> soldLines(List<SaleLine> lines) {
        return lines.stream()
                .sorted(Comparator.comparing((SaleLine line) -> line.getSale().getSaleDate())
                        .thenComparing(line -> line.getSale().getCode()).thenComparing(SaleLine::getLineNo))
                .map(SoldLineCostInput::from)
                .toList();
    }
}
