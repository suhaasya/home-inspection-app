package com.homeinspection.common.web;

import java.util.List;

public record CursorListResponse<T>(
        String object,
        String url,
        boolean hasMore,
        List<T> data
) {
    public static <T> CursorListResponse<T> of(String url, boolean hasMore, List<T> data) {
        return new CursorListResponse<>("list", url, hasMore, data);
    }
}