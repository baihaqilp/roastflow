package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SaleTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 1);

    private static Sale saleOf(String... kgAtPrice) {
        Sale sale = Sale.walkIn("INV-1", DAY);
        for (String line : kgAtPrice) {
            String[] parts = line.split("@");
            sale.addLine(SaleLineType.ROASTED_BULK, UUID.randomUUID(), "Roasted", new BigDecimal(parts[0]), new BigDecimal(parts[1]));
        }
        return sale;
    }

    @Test
    void shouldRoundEachLineHalfUpToCentsAndAddThemUp() {

        Sale sale = saleOf("0.333@320000.55", "1@85000");
        sale.price(null, null);

        // 0.333 x 320000.55 = 106560.18315 -> 106560.18
        assertThat(sale.getLines().getFirst().getLineAmount()).isEqualByComparingTo("106560.18");
        assertThat(sale.getSubtotal()).isEqualByComparingTo("191560.18");
        assertThat(sale.getTotal()).isEqualByComparingTo("191560.18");
        assertThat(sale.getDiscount()).isEqualByComparingTo("0");
    }

    @Test
    void shouldAllowADiscountUpToTheSubtotalOnlyWithAReason() {

        Sale sale = saleOf("1@85000");

        assertThatThrownBy(() -> sale.price(new BigDecimal("5000"), "  ")).hasMessage("A discount needs a reason");
        assertThatThrownBy(() -> sale.price(new BigDecimal("85000.01"), "Langganan")).isInstanceOf(BusinessRuleViolationException.class);

        sale.price(new BigDecimal("5000"), " Langganan ");
        assertThat(sale.getTotal()).isEqualByComparingTo("80000");
        assertThat(sale.getDiscountReason()).isEqualTo("Langganan");
    }

    @Test
    void shouldGiveChangeForCashAndRefuseTooLittle() {

        Sale sale = saleOf("1@85000");
        sale.price(null, null);

        assertThatThrownBy(() -> sale.pay(PaymentMethod.CASH, new BigDecimal("84999.99"))).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> sale.pay(PaymentMethod.CASH, null)).isInstanceOf(BusinessRuleViolationException.class);

        sale.pay(PaymentMethod.CASH, new BigDecimal("100000"));
        assertThat(sale.getChangeDue()).isEqualByComparingTo("15000");
        assertThat(sale.getStatus()).isEqualTo(SaleStatus.COMPLETED);
    }

    @Test
    void shouldRecordNoCashForQrisEvenIfSent() {

        Sale sale = saleOf("1@85000");
        sale.price(null, null);

        sale.pay(PaymentMethod.QRIS, new BigDecimal("100000"));

        assertThat(sale.getCashReceived()).isNull();
        assertThat(sale.getChangeDue()).isNull();
    }

    @Test
    void shouldCancelOnceAndNotBeforeTheSaleDate() {

        Sale sale = saleOf("1@85000");
        sale.price(null, null);
        sale.pay(PaymentMethod.TRANSFER, null);

        assertThatThrownBy(() -> sale.cancel(DAY.minusDays(1), "Salah input", null)).isInstanceOf(BusinessRuleViolationException.class);
        sale.cancel(DAY, " Salah input ", null);
        assertThat(sale.getStatus()).isEqualTo(SaleStatus.CANCELED);
        assertThat(sale.getCancellationReason()).isEqualTo("Salah input");
        assertThatThrownBy(() -> sale.cancel(DAY, "Lagi", null)).isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void shouldNotPriceASaleWithoutLines() {

        assertThatThrownBy(() -> Sale.walkIn("INV-2", DAY).price(null, null)).hasMessage("A sale needs at least one line");
    }

    private static Sale orderOf(String kg, String price) {
        Sale order = Sale.order("INV-3", DAY, " Bu Rina ", "0812 3456 789", "  ");
        order.addLine(SaleLineType.ROASTED_BULK, UUID.randomUUID(), "Roasted", new BigDecimal(kg), new BigDecimal(price));
        return order;
    }

    @Test
    void shouldAddShippingToAnOrderAndWaitForPayment() {

        Sale order = orderOf("1", "85000");
        order.price(null, null, new BigDecimal("15000"));

        assertThat(order.getTotal()).isEqualByComparingTo("100000");
        assertThat(order.getStatus()).isEqualTo(SaleStatus.RESERVED);
        assertThat(order.getCustomerName()).isEqualTo("Bu Rina");
        assertThat(order.getCustomerAddress()).isNull();
        assertThatThrownBy(() -> orderOf("1", "85000").price(null, null, new BigDecimal("-1"))).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldMoveAnOrderFromReservedToPaidToCompletedOnly() {

        Sale order = orderOf("1", "85000");
        order.price(null, null, null);

        assertThatThrownBy(order::complete).isInstanceOf(InvalidStateTransitionException.class);
        order.pay(PaymentMethod.TRANSFER, null);
        assertThat(order.getStatus()).isEqualTo(SaleStatus.PAID);
        assertThatThrownBy(() -> order.pay(PaymentMethod.CASH, new BigDecimal("100000"))).isInstanceOf(InvalidStateTransitionException.class);
        order.complete();
        assertThat(order.getStatus()).isEqualTo(SaleStatus.COMPLETED);
        assertThatThrownBy(order::complete).isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void shouldKeepInvoiceTermsOnAnOrderWithADueDateNotBeforeTheOrderDate() {

        Sale order = orderOf("1", "85000");
        order.invoiceTerms(DAY.plusDays(7), "  PO-77 ");

        assertThat(order.getDueDate()).isEqualTo(DAY.plusDays(7));
        assertThat(order.getPurchaseOrderRef()).isEqualTo("PO-77");

        order.invoiceTerms(DAY, " ");
        assertThat(order.getDueDate()).isEqualTo(DAY);
        assertThat(order.getPurchaseOrderRef()).isNull();

        order.invoiceTerms(null, null);
        assertThat(order.getDueDate()).isNull();

        assertThatThrownBy(() -> order.invoiceTerms(DAY.minusDays(1), null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Due date cannot be before the order date " + DAY);
        assertThatThrownBy(() -> Sale.walkIn("INV-5", DAY).invoiceTerms(DAY, null)).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldRequireAnOrderCustomerAndNeverCompleteAWalkIn() {

        assertThatThrownBy(() -> Sale.order("INV-4", DAY, " ", "0812", null)).hasMessage("Customer name is required for an order");
        assertThatThrownBy(() -> Sale.order("INV-4", DAY, "Bu Rina", null, null)).hasMessage("Customer phone is required for an order");

        Sale walkIn = saleOf("1@85000");
        walkIn.price(null, null);
        walkIn.pay(PaymentMethod.QRIS, null);
        assertThatThrownBy(walkIn::complete).isInstanceOf(InvalidStateTransitionException.class);
    }
}
