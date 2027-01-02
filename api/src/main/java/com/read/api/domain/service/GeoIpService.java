package com.read.api.domain.service;

import com.read.api.domain.model.GeoLocationModel;

public interface GeoIpService {
    GeoLocationModel locate(String ip);
}
