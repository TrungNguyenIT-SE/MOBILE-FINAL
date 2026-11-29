package com.tnbank.mobile.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TransactionPage {
    private final List<AccountTransaction> items;
    private final String nextCursor;

    public TransactionPage(List<AccountTransaction> items, String nextCursor) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        this.nextCursor = nextCursor == null ? "" : nextCursor;
    }

    public List<AccountTransaction> getItems() { return items; }
    public String getNextCursor() { return nextCursor; }
}
