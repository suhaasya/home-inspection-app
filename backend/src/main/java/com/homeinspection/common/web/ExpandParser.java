package com.homeinspection.common.web;

import com.homeinspection.common.error.ApiException;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public final class ExpandParser {

    private ExpandParser() {
    }

    public static Set<String> parse(HttpServletRequest request, Set<String> allowedPaths) {
        Set<String> requested = new LinkedHashSet<>();
        collect(request.getParameterValues("expand[]"), requested);
        collect(request.getParameterValues("expand"), requested);

        if (requested.isEmpty()) {
            return Collections.emptySet();
        }

        for (String path : requested) {
            if (!allowedPaths.contains(path)) {
                throw ApiException.invalidRequest(
                        "expand_invalid",
                        "This property cannot be expanded: " + path + ".",
                        "expand"
                );
            }
        }
        return Collections.unmodifiableSet(requested);
    }

    private static void collect(String[] values, Set<String> target) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                target.add(value.trim());
            }
        }
    }
}
