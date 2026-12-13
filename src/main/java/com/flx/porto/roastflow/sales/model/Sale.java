package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleChannel;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Amounts are always computed here from the lines; a client never sends a total (ADR-031).
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "sales")
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(nullable = false, length = 50, updatable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private SaleChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SaleStatus status;

    @Column(name = "sale_date", nullable = false, updatable = false)
    private LocalDate saleDate;

    @Column(name = "customer_name", length = 100)
    private String customerName;

    @Column(name = "customer_phone", length = 30)
    private String customerPhone;

    @Column(name = "customer_address", length = 500)
    private String customerAddress;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal discount = BigDecimal.ZERO;

    @Column(name = "discount_reason", length = 200)
    private String discountReason;

    @Column(name = "shipping_fee", nullable = false, precision = 15, scale = 2)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 20)
    private PaymentMethod paymentMethod;

    @Column(name = "cash_received", precision = 15, scale = 2)
    private BigDecimal cashReceived;

    @Column(name = "change_due", precision = 15, scale = 2)
    private BigDecimal changeDue;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "purchase_order_ref", length = 100)
    private String purchaseOrderRef;

    @Column(name = "canceled_date")
    private LocalDate canceledDate;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "canceled_by")
    private UUID canceledBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL)
    @OrderBy("lineNo")
    private List<SaleLine> lines = new ArrayList<>();

    protected Sale() {
    }

    private Sale(String code, SaleChannel channel, LocalDate saleDate) {
        this.code = code;
        this.channel = channel;
        this.saleDate = saleDate;
        this.status = SaleStatus.RESERVED;
    }

    public static Sale walkIn(String code, LocalDate saleDate) {
        return new Sale(code, SaleChannel.WALK_IN, saleDate);
    }

    // An online or WhatsApp order: stock is taken now so it cannot be sold twice; payment follows (ADR-031).
    public static Sale order(String code, LocalDate saleDate, String customerName, String customerPhone, String customerAddress) {
        Sale sale = new Sale(code, SaleChannel.ORDER, saleDate);
        sale.customerName = required(customerName, "Customer name");
        sale.customerPhone = required(customerPhone, "Customer phone");
        sale.customerAddress = customerAddress == null || customerAddress.isBlank() ? null : customerAddress.trim();
        return sale;
    }

    // Printed on the invoice a buyer asks for before paying; both are optional.
    public void invoiceTerms(LocalDate newDueDate, String newPurchaseOrderRef) {
        if (channel != SaleChannel.ORDER) {
            throw new BusinessRuleViolationException("Only an order has invoice terms; a walk-in sale is paid on the spot");
        }
        if (newDueDate != null && newDueDate.isBefore(saleDate)) {
            throw new BusinessRuleViolationException("Due date cannot be before the order date " + saleDate);
        }
        dueDate = newDueDate;
        purchaseOrderRef = newPurchaseOrderRef == null || newPurchaseOrderRef.isBlank() ? null : newPurchaseOrderRef.trim();
    }

    private static String required(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleViolationException(label + " is required for an order");
        }
        return value.trim();
    }

    public SaleLine addLine(SaleLineType lineType, UUID sourceId, String description, BigDecimal quantity, BigDecimal unitPrice) {
        SaleLine line = new SaleLine(this, lines.size() + 1, lineType, sourceId, description, quantity, unitPrice);
        lines.add(line);
        return line;
    }

    public void price(BigDecimal newDiscount, String newDiscountReason) {
        price(newDiscount, newDiscountReason, null);
    }

    // Shipping is charged on top and moves no stock.
    public void price(BigDecimal newDiscount, String newDiscountReason, BigDecimal newShippingFee) {
        shippingFee = newShippingFee == null ? BigDecimal.ZERO : newShippingFee;
        if (shippingFee.signum() < 0) {
            throw new BusinessRuleViolationException("Shipping fee cannot be negative");
        }
        if (lines.isEmpty()) {
            throw new BusinessRuleViolationException("A sale needs at least one line");
        }
        subtotal = lines.stream().map(SaleLine::getLineAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        discount = newDiscount == null ? BigDecimal.ZERO : newDiscount;
        if (discount.signum() < 0 || discount.compareTo(subtotal) > 0) {
            throw new BusinessRuleViolationException("Discount must be between 0 and the subtotal " + subtotal.toPlainString());
        }
        String reason = newDiscountReason == null ? "" : newDiscountReason.trim();
        // A cashier may lower the price only with a reason the owner can read later.
        if (discount.signum() > 0 && reason.isEmpty()) {
            throw new BusinessRuleViolationException("A discount needs a reason");
        }
        discountReason = discount.signum() > 0 ? reason : null;
        total = subtotal.subtract(discount).add(shippingFee);
    }

    public void pay(PaymentMethod method, BigDecimal received) {
        if (status != SaleStatus.RESERVED) {
            throw new InvalidStateTransitionException("Sale " + code + " is " + status + "; only an unpaid order can be paid");
        }
        if (method == null) {
            throw new BusinessRuleViolationException("Payment method is required");
        }
        if (method == PaymentMethod.CASH) {
            if (received == null || received.compareTo(total) < 0) {
                throw new BusinessRuleViolationException("Cash received must cover the total " + total.toPlainString());
            }
            cashReceived = received;
            changeDue = received.subtract(total);
        } else {
            cashReceived = null;
            changeDue = null;
        }
        paymentMethod = method;
        status = channel == SaleChannel.WALK_IN ? SaleStatus.COMPLETED : SaleStatus.PAID;
    }

    public void complete() {
        if (channel != SaleChannel.ORDER || status != SaleStatus.PAID) {
            throw new InvalidStateTransitionException("Sale " + code + " is " + status + "; only a paid order can be completed");
        }
        status = SaleStatus.COMPLETED;
    }

    public void cancel(LocalDate date, String reason, UUID actor) {
        if (status == SaleStatus.CANCELED) {
            throw new InvalidStateTransitionException("Sale " + code + " is already canceled");
        }
        if (date.isBefore(saleDate)) {
            throw new BusinessRuleViolationException("Cancellation date cannot be before the sale date " + saleDate);
        }
        status = SaleStatus.CANCELED;
        canceledDate = date;
        cancellationReason = reason.trim();
        canceledBy = actor;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public String getCode() {
        return code;
    }

    public SaleChannel getChannel() {
        return channel;
    }

    public SaleStatus getStatus() {
        return status;
    }

    public LocalDate getSaleDate() {
        return saleDate;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public String getCustomerAddress() {
        return customerAddress;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public String getDiscountReason() {
        return discountReason;
    }

    public BigDecimal getShippingFee() {
        return shippingFee;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public BigDecimal getCashReceived() {
        return cashReceived;
    }

    public BigDecimal getChangeDue() {
        return changeDue;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public String getPurchaseOrderRef() {
        return purchaseOrderRef;
    }

    public LocalDate getCanceledDate() {
        return canceledDate;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public UUID getCanceledBy() {
        return canceledBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public List<SaleLine> getLines() {
        return lines;
    }
}
