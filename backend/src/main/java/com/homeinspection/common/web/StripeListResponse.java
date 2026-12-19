package com.homeinspection.common.web;

import java.util.List;

public record StripeListResponse<T>(
        String object,
        String url,
        boolean hasMore,
        List<T> data
) {
    public static <T> StripeListResponse<T> of(String url, boolean hasMore, List<T> data) {
        return new StripeListResponse<>("list", url, hasMore, data);
    }
}
