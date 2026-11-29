package com.flx.porto.roastflow.codeformat.model.dto;

import com.flx.porto.roastflow.codeformat.model.CodePattern;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateCodeFormatRequest(
        @NotBlank(message = "Code format is required")
        @Size(max = CodePattern.MAX_PATTERN_LENGTH, message = "Code format must not exceed 100 characters")
        String pattern
) {
}
