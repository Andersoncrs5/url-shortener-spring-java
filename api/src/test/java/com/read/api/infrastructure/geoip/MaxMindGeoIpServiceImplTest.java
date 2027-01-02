package com.read.api.infrastructure.geoip;

import com.maxmind.geoip2.DatabaseProvider;
import com.maxmind.geoip2.model.CityResponse;
import com.maxmind.geoip2.record.Continent;
import com.maxmind.geoip2.record.Country;
import com.maxmind.geoip2.record.Subdivision;
import com.read.api.domain.enums.ContinentEnum;
import com.read.api.domain.model.GeoLocationModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaxMindGeoIpServiceImplTest {

    @Mock
    private DatabaseProvider database;

    @Test
    void should_return_country_region_and_continent() throws Exception {
        CityResponse response = new CityResponse(
                null,
                new Continent(List.of(), "SA", 1L, Map.of()),
                new Country(List.of(), null, 1L, false, "BR", Map.of()),
                null, null, null, null, null,
                List.of(new Subdivision(List.of(), null, 1L, "PI", Map.of())),
                null
        );
        when(database.tryCity(InetAddress.ofLiteral("200.1.1.1"))).thenReturn(Optional.of(response));

        GeoLocationModel location = new MaxMindGeoIpServiceImpl(database).locate("200.1.1.1");

        assertThat(location.countryCode()).contains("BR");
        assertThat(location.region()).contains("PI");
        assertThat(location.continent()).contains(ContinentEnum.SOUTH_AMERICA);
    }

    @Test
    void should_be_unknown_when_it_is_not_possible_to_locate() throws Exception {
        when(database.tryCity(any())).thenReturn(Optional.empty()).thenThrow(new IOException("corrupted"));
        MaxMindGeoIpServiceImpl service = new MaxMindGeoIpServiceImpl(database);

        assertThat(service.locate("127.0.0.1")).isEqualTo(GeoLocationModel.unknown());
        assertThat(service.locate("127.0.0.1")).isEqualTo(GeoLocationModel.unknown());
        assertThat(service.locate("not an ip")).isEqualTo(GeoLocationModel.unknown());
        assertThat(new MaxMindGeoIpServiceImpl(null).locate("8.8.8.8")).isEqualTo(GeoLocationModel.unknown());
    }
}
