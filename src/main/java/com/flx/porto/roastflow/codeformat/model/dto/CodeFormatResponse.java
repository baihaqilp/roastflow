package com.flx.porto.roastflow.codeformat.model.dto;

import com.flx.porto.roastflow.codeformat.common.CodeType;

import java.time.OffsetDateTime;

// nextExample shows what the next generated code would look like today; reading it never uses up a number.
public record CodeFormatResponse(CodeType codeType, String pattern, String nextExample, OffsetDateTime updatedAt) {
}
