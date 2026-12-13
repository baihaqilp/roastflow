package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import jakarta.persistence.*;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.OffsetDateTime;
import java.util.UUID;

// The seller printed on every invoice; one row, enforced by CHECK (id = 1).
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "business_profile")
public class BusinessProfile {

    public static final short SINGLE_ROW_ID = 1;

    @Id
    private Short id;

    @Column(name = "business_name", nullable = false, length = 100)
    private String businessName;

    @Column(length = 500)
    private String address;

    @Column(length = 30)
    private String phone;

    @Column(length = 100)
    private String email;

    @Column(name = "bank_name", length = 100)
    private String bankName;

    @Column(name = "bank_account_number", length = 50)
    private String bankAccountNumber;

    @Column(name = "bank_account_holder", length = 100)
    private String bankAccountHolder;

    @Column(name = "invoice_notes", length = 1000)
    private String invoiceNotes;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @LastModifiedBy
    @Column(name = "updated_by")
    private UUID updatedBy;

    protected BusinessProfile() {
    }

    public BusinessProfile(String businessName) {
        this.id = SINGLE_ROW_ID;
        this.businessName = requiredName(businessName);
    }

    public void update(String newBusinessName, String newAddress, String newPhone, String newEmail, String newBankName,
                       String newBankAccountNumber, String newBankAccountHolder, String newInvoiceNotes) {
        businessName = requiredName(newBusinessName);
        address = optional(newAddress);
        phone = optional(newPhone);
        email = optional(newEmail);
        bankName = optional(newBankName);
        bankAccountNumber = optional(newBankAccountNumber);
        bankAccountHolder = optional(newBankAccountHolder);
        invoiceNotes = optional(newInvoiceNotes);
    }

    private static String requiredName(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleViolationException("Business name is required");
        }
        return value.trim();
    }

    private static String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @PrePersist
    @PreUpdate
    protected void touch() {
        updatedAt = OffsetDateTime.now();
    }

    public Short getId() {
        return id;
    }

    public String getBusinessName() {
        return businessName;
    }

    public String getAddress() {
        return address;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getBankName() {
        return bankName;
    }

    public String getBankAccountNumber() {
        return bankAccountNumber;
    }

    public String getBankAccountHolder() {
        return bankAccountHolder;
    }

    public String getInvoiceNotes() {
        return invoiceNotes;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }
}
