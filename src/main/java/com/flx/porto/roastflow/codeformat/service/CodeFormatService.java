package com.flx.porto.roastflow.codeformat.service;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.model.dto.CodeFormatPreviewResponse;
import com.flx.porto.roastflow.codeformat.model.dto.CodeFormatResponse;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public interface CodeFormatService {

    /**
     * Next code for a lot or batch created in the caller's transaction, so a failed create gives its number back.
     * {@code values} fills {METHOD} or {PARENT}; codes for which {@code isTaken} is true (typed by hand) are skipped.
     */
    String generate(CodeType type, LocalDate eventDate, Map<String, String> values, Predicate<String> isTaken);

    List<CodeFormatResponse> findAll();

    CodeFormatResponse update(CodeType type, String pattern);

    CodeFormatPreviewResponse preview(CodeType type, String pattern);
}
