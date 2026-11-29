package com.flx.porto.roastflow.codeformat.model;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A parsed code format such as {@code CH-{YYYY}-{SEQ:4}}; parsing rejects anything that could produce clashing codes. */
public final class CodePattern {

    public static final int MAX_CODE_LENGTH = 50;
    public static final int MAX_PATTERN_LENGTH = 100;

    private static final Pattern TOKEN = Pattern.compile("\\{([A-Z]+)(?::(\\d+))?}");
    private static final Pattern LITERAL = Pattern.compile("[A-Za-z0-9_./-]*");
    private static final Set<String> DATE_TOKENS = Set.of("YYYY", "YY", "MM", "DD");
    private static final int MAX_SEQUENCE_WIDTH = 6;

    private sealed interface Part permits Literal, Token {
    }

    private record Literal(String text) implements Part {
    }

    private record Token(String name, int width) implements Part {
    }

    private final String source;
    private final List<Part> parts;

    private CodePattern(String source, List<Part> parts) {
        this.source = source;
        this.parts = parts;
    }

    public static CodePattern parse(String pattern, CodeType type) {
        if (pattern == null || pattern.isBlank()) {
            throw new BusinessRuleViolationException("Code format is required");
        }
        if (pattern.length() > MAX_PATTERN_LENGTH) {
            throw new BusinessRuleViolationException("Code format must not exceed " + MAX_PATTERN_LENGTH + " characters");
        }
        List<Part> parts = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(pattern);
        int position = 0;
        while (matcher.find()) {
            addLiteral(parts, pattern.substring(position, matcher.start()));
            parts.add(token(matcher.group(1), matcher.group(2), type));
            position = matcher.end();
        }
        addLiteral(parts, pattern.substring(position));

        List<String> names = parts.stream().filter(Token.class::isInstance).map(part -> ((Token) part).name()).toList();
        if (names.stream().filter("SEQ"::equals).count() != 1) {
            throw new BusinessRuleViolationException("Code format must contain {SEQ} exactly once");
        }
        if (type.isNumberedPerParent()) {
            if (!names.contains("PARENT")) {
                throw new BusinessRuleViolationException("Sorted lot code format must contain {PARENT}");
            }
        } else if (!names.contains("YYYY") && !names.contains("YY")) {
            // The number restarts every year, so without the year two lots would get the same code.
            throw new BusinessRuleViolationException("Code format must contain {YYYY} or {YY}");
        }
        return new CodePattern(pattern, List.copyOf(parts));
    }

    private static void addLiteral(List<Part> parts, String text) {
        if (text.isEmpty()) {
            return;
        }
        if (!LITERAL.matcher(text).matches()) {
            throw new BusinessRuleViolationException(
                    "Code format may only contain letters, digits, - _ / . and the listed {TOKENS}: '" + text + "'");
        }
        parts.add(new Literal(text));
    }

    private static Token token(String name, String width, CodeType type) {
        boolean known = DATE_TOKENS.contains(name) || "SEQ".equals(name) || type.extraTokens().contains(name);
        if (!known) {
            throw new BusinessRuleViolationException("Unknown token {" + name + "} for " + type);
        }
        if (width == null) {
            return new Token(name, 1);
        }
        if (!"SEQ".equals(name)) {
            throw new BusinessRuleViolationException("Only {SEQ} takes a width");
        }
        int parsed = Integer.parseInt(width);
        if (parsed < 1 || parsed > MAX_SEQUENCE_WIDTH) {
            throw new BusinessRuleViolationException("{SEQ} width must be between 1 and " + MAX_SEQUENCE_WIDTH);
        }
        return new Token(name, parsed);
    }

    public String render(LocalDate date, int sequence, Map<String, String> values) {
        StringBuilder code = new StringBuilder();
        for (Part part : parts) {
            switch (part) {
                case Literal literal -> code.append(literal.text());
                case Token token -> code.append(value(token, date, sequence, values));
            }
        }
        if (code.length() > MAX_CODE_LENGTH) {
            throw new BusinessRuleViolationException(
                    "Generated code '" + code + "' exceeds " + MAX_CODE_LENGTH + " characters; shorten the code format");
        }
        return code.toString();
    }

    private static String value(Token token, LocalDate date, int sequence, Map<String, String> values) {
        return switch (token.name()) {
            case "YYYY" -> String.format("%04d", date.getYear());
            case "YY" -> String.format("%02d", date.getYear() % 100);
            case "MM" -> String.format("%02d", date.getMonthValue());
            case "DD" -> String.format("%02d", date.getDayOfMonth());
            case "SEQ" -> String.format("%0" + token.width() + "d", sequence);
            default -> {
                String value = values.get(token.name());
                if (value == null) {
                    throw new IllegalStateException("No value supplied for {" + token.name() + "}");
                }
                yield value;
            }
        };
    }

    public String source() {
        return source;
    }
}
