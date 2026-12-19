package com.homeinspection.inspections;

public record InspectionUtilities(
        UtilityState water,
        UtilityState gas,
        UtilityState electric
) {
    public static InspectionUtilities defaultOn() {
        return new InspectionUtilities(UtilityState.ON, UtilityState.ON, UtilityState.ON);
    }
}