package com.example.furikomi.service;

import java.io.Serializable;
import java.util.List;

/** ページングの結果。page は 0 始まり。 */
public record Page<T>(List<T> items, long total, int page, int size) implements Serializable {

    public int totalPages() {
        return total == 0 ? 1 : (int) ((total + size - 1) / size);
    }

    public boolean hasPrevious() {
        return page > 0;
    }

    public boolean hasNext() {
        return page + 1 < totalPages();
    }
}
