package com.read.api.domain.model;

import com.read.api.domain.enums.ContinentEnum;

import java.util.Optional;

public record GeoLocationModel(
        Optional<String> countryCode,
        Optional<String> region,
        Optional<ContinentEnum> continent
) {
    public static GeoLocationModel unknown() {
        return new GeoLocationModel(Optional.empty(), Optional.empty(), Optional.empty());
    }
}
