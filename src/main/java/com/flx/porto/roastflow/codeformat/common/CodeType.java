package com.flx.porto.roastflow.codeformat.common;

import java.util.Set;

// Sorted lots number per parent lot, so their codes need {PARENT}; every other type numbers per year and needs the year.
public enum CodeType {

    CHERRY_LOT(false, Set.of()),
    PROCESSING_BATCH(false, Set.of("METHOD")),
    GREEN_BEAN_LOT(false, Set.of("METHOD")),
    SORTED_GOOD(true, Set.of("PARENT")),
    SORTED_DEFECT(true, Set.of("PARENT")),
    ROASTING_BATCH(false, Set.of()),
    PACKAGING_RUN(false, Set.of()),
    SALE(false, Set.of());

    private final boolean numberedPerParent;
    private final Set<String> extraTokens;

    CodeType(boolean numberedPerParent, Set<String> extraTokens) {
        this.numberedPerParent = numberedPerParent;
        this.extraTokens = extraTokens;
    }

    public boolean isNumberedPerParent() {
        return numberedPerParent;
    }

    public Set<String> extraTokens() {
        return extraTokens;
    }
}
