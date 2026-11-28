package com.flx.porto.roastflow.greenbean.model;

import com.flx.porto.roastflow.greenbean.common.DispositionType;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// Created only through GreenBeanLot.dispose.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "green_bean_dispositions")
public class GreenBeanDisposition {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "green_bean_lot_id", nullable = false)
    private GreenBeanLot lot;

    @Enumerated(EnumType.STRING)
    @Column(name = "disposition_type", nullable = false, length = 20)
    private DispositionType dispositionType;

    @Column(name = "disposition_date", nullable = false)
    private LocalDate dispositionDate;

    @Column(name = "weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal weightKg;

    @Column(length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected GreenBeanDisposition() {
    }

    GreenBeanDisposition(GreenBeanLot lot, DispositionType dispositionType, LocalDate dispositionDate,
                         BigDecimal weightKg, String notes) {
        this.lot = lot;
        this.dispositionType = dispositionType;
        this.dispositionDate = dispositionDate;
        this.weightKg = weightKg;
        this.notes = notes;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public GreenBeanLot getLot() {
        return lot;
    }

    public DispositionType getDispositionType() {
        return dispositionType;
    }

    public LocalDate getDispositionDate() {
        return dispositionDate;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public String getNotes() {
        return notes;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
