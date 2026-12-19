package com.homeinspection.common.web;

public record DeletedResponse(
        String id,
        String object,
        boolean deleted
) {
    public static DeletedResponse of(String id, String object) {
        return new DeletedResponse(id, object, true);
    }
}
