package com.flx.porto.roastflow.codeformat.model;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import jakarta.persistence.*;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.OffsetDateTime;
import java.util.UUID;

// One row per code type, seeded by V19; the owner only changes the pattern.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "code_formats")
public class CodeFormat {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "code_type", length = 30)
    private CodeType codeType;

    @Column(nullable = false, length = CodePattern.MAX_PATTERN_LENGTH)
    private String pattern;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @LastModifiedBy
    @Column(name = "updated_by")
    private UUID updatedBy;

    protected CodeFormat() {
    }

    public CodePattern parsedPattern() {
        return CodePattern.parse(pattern, codeType);
    }

    public void changePattern(String newPattern) {
        this.pattern = CodePattern.parse(newPattern, codeType).source();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public CodeType getCodeType() {
        return codeType;
    }

    public String getPattern() {
        return pattern;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }
}
