package com.read.api.infrastructure.geoip;

import com.maxmind.db.CHMCache;
import com.maxmind.geoip2.DatabaseReader;
import com.read.api.domain.service.GeoIpService;
import com.read.api.infrastructure.properties.GeoIpProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;
import java.io.IOException;

@Slf4j
@Configuration
public class GeoIpConfig {

    @Bean
    public GeoIpService geoIpService(GeoIpProperties properties) throws IOException {
        String path = properties.getDatabasePath();

        if (path == null || path.isBlank() || !new File(path).isFile()) {
            log.warn("GeoIP database not found in '{}'. Country, region and continent will be unknown", path);

            return new MaxMindGeoIpServiceImpl(null);
        }

        return new MaxMindGeoIpServiceImpl(
                new DatabaseReader.Builder(new File(path))
                        .withCache(new CHMCache())
                        .build()
        );
    }
}
