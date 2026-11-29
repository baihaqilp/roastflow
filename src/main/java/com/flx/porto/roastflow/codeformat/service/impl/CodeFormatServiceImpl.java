package com.flx.porto.roastflow.codeformat.service.impl;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.model.CodeFormat;
import com.flx.porto.roastflow.codeformat.model.CodePattern;
import com.flx.porto.roastflow.codeformat.model.dto.CodeFormatPreviewResponse;
import com.flx.porto.roastflow.codeformat.model.dto.CodeFormatResponse;
import com.flx.porto.roastflow.codeformat.repository.CodeCounterRepository;
import com.flx.porto.roastflow.codeformat.repository.CodeFormatRepository;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

@Service
@Transactional
public class CodeFormatServiceImpl implements CodeFormatService {

    // Bounds the skip over hand-typed codes; reaching it means the format and manual codes overlap on purpose.
    static final int MAX_ATTEMPTS = 100;

    // Stand-ins for the preview, since a real parent lot and method are only known when a lot is created.
    private static final Map<String, String> EXAMPLE_VALUES = Map.of("METHOD", "NAT", "PARENT", "GB-2026-0001");

    private final CodeFormatRepository codeFormatRepository;
    private final CodeCounterRepository codeCounterRepository;
    private final Clock clock;

    public CodeFormatServiceImpl(CodeFormatRepository codeFormatRepository, CodeCounterRepository codeCounterRepository, Clock clock) {
        this.codeFormatRepository = codeFormatRepository;
        this.codeCounterRepository = codeCounterRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public String generate(CodeType type, LocalDate eventDate, Map<String, String> values, Predicate<String> isTaken) {
        CodePattern pattern = format(type).parsedPattern();
        String scope = scopeKey(type, eventDate, values);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String code = pattern.render(eventDate, codeCounterRepository.next(type, scope), values);
            if (!isTaken.test(code)) {
                return code;
            }
        }
        throw new BusinessRuleViolationException(
                "No free " + type + " code after " + MAX_ATTEMPTS + " tries; enter the code by hand or change the code format");
    }

    @Override
    @Transactional(readOnly = true)
    public List<CodeFormatResponse> findAll() {
        return Arrays.stream(CodeType.values()).map(type -> toResponse(format(type))).toList();
    }

    @Override
    public CodeFormatResponse update(CodeType type, String pattern) {
        CodeFormat format = format(type);
        // Rendering the example also catches formats whose codes would exceed the column.
        example(type, CodePattern.parse(pattern, type));
        format.changePattern(pattern);
        return toResponse(codeFormatRepository.saveAndFlush(format));
    }

    @Override
    @Transactional(readOnly = true)
    public CodeFormatPreviewResponse preview(CodeType type, String pattern) {
        return new CodeFormatPreviewResponse(pattern, example(type, CodePattern.parse(pattern, type)));
    }

    private CodeFormat format(CodeType type) {
        return codeFormatRepository.findById(type)
                .orElseThrow(() -> new IllegalStateException("Code format row missing for " + type + "; V19 seeds every type"));
    }

    private CodeFormatResponse toResponse(CodeFormat format) {
        return new CodeFormatResponse(format.getCodeType(), format.getPattern(),
                example(format.getCodeType(), format.parsedPattern()), format.getUpdatedAt());
    }

    private String example(CodeType type, CodePattern pattern) {
        LocalDate today = LocalDate.now(clock);
        int next = type.isNumberedPerParent() ? 1 : codeCounterRepository.peekNext(type, scopeKey(type, today, EXAMPLE_VALUES));
        return pattern.render(today, next, EXAMPLE_VALUES);
    }

    private static String scopeKey(CodeType type, LocalDate eventDate, Map<String, String> values) {
        if (type.isNumberedPerParent()) {
            return values.get("PARENT");
        }
        return String.valueOf(eventDate.getYear());
    }
}
