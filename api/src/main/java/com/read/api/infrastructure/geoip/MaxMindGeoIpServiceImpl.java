package com.read.api.infrastructure.geoip;

import com.maxmind.geoip2.DatabaseProvider;
import com.maxmind.geoip2.model.CityResponse;
import com.read.api.domain.enums.ContinentEnum;
import com.read.api.domain.model.GeoLocationModel;
import com.read.api.domain.service.GeoIpService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

import java.net.InetAddress;
import java.util.Optional;

@Slf4j
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MaxMindGeoIpServiceImpl implements GeoIpService {

    DatabaseProvider database;

    @Override
    public GeoLocationModel locate(String ip) {
        if (database == null || ip == null) return GeoLocationModel.unknown();

        try {
            return database.tryCity(InetAddress.ofLiteral(ip))
                    .map(this::toModel)
                    .orElseGet(GeoLocationModel::unknown);
        } catch (Exception e) {
            log.warn("It was not possible to locate the ip: {}", e.getMessage());

            return GeoLocationModel.unknown();
        }
    }

    private GeoLocationModel toModel(CityResponse city) {
        return new GeoLocationModel(
                Optional.ofNullable(city.country().isoCode()),
                Optional.ofNullable(city.mostSpecificSubdivision().isoCode()),
                Optional.ofNullable(toContinent(city.continent().code()))
        );
    }

    private ContinentEnum toContinent(String code) {
        return switch (code) {
            case "AF" -> ContinentEnum.AFRICA;
            case "AN" -> ContinentEnum.ANTARCTICA;
            case "AS" -> ContinentEnum.ASIA;
            case "EU" -> ContinentEnum.EUROPE;
            case "NA" -> ContinentEnum.NORTH_AMERICA;
            case "SA" -> ContinentEnum.SOUTH_AMERICA;
            case "OC" -> ContinentEnum.OCEANIA;
            case null, default -> null;
        };
    }
}
