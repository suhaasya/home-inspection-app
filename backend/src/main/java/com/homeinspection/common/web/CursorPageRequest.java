package com.homeinspection.common.web;

import com.homeinspection.common.error.ApiException;

public record CursorPageRequest(
        int limit,
        String startingAfter,
        String endingBefore
) {
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 100;

    public static CursorPageRequest of(Integer limit, String startingAfter, String endingBefore) {
        int resolvedLimit = limit == null ? DEFAULT_LIMIT : limit;
        if (resolvedLimit < 1 || resolvedLimit > MAX_LIMIT) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "limit must be between 1 and " + MAX_LIMIT + ".",
                    "limit"
            );
        }
        String cleanAfter = normalize(startingAfter);
        String cleanBefore = normalize(endingBefore);
        if (cleanAfter != null && cleanBefore != null) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "Cannot specify both starting_after and ending_before.",
                    "starting_after"
            );
        }
        return new CursorPageRequest(resolvedLimit, cleanAfter, cleanBefore);
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
