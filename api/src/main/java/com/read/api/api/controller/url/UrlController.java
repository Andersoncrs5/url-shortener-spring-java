package com.read.api.api.controller.url;

import java.util.Locale;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.net.URISyntaxException;
import java.net.URI;
import org.springframework.web.util.UriUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.CacheControl;
import com.read.api.utils.http.UserAgentParser;
import com.read.api.utils.http.ClientIpResolver;
import com.read.api.infrastructure.config.security.AccessGuard;
import com.read.api.domain.service.GeoIpService;
import com.read.api.domain.model.UrlAnalyticsModel;
import com.read.api.domain.model.GeoLocationModel;
import com.read.api.application.usecase.interfaces.urlAnalytics.FindUrlAnalyticsUseCase;
import com.read.api.api.dto.url.UrlAnalyticsDTO;
import com.read.api.api.controller.base.RestApiController;
import com.read.api.api.dto.ResponseHTTP;
import com.read.api.api.dto.url.AccessContextDTO;
import com.read.api.api.dto.url.UrlDTO;
import com.read.api.api.dto.url.UrlFilter;
import com.read.api.application.usecase.interfaces.url.FindAllUrlUseCase;
import com.read.api.application.usecase.interfaces.url.FindUrlByIdUseCase;
import com.read.api.application.usecase.interfaces.url.FindUrlByShortCodeUseCase;
import com.read.api.domain.model.UrlModel;
import com.read.api.utils.annotation.ratelimit.RateLimited;
import com.read.api.utils.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

@RestApiController("v1/url")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlController implements UrlControllerDocs {

    UrlMapperController mapper;
    FindAllUrlUseCase findAll;
    FindUrlByShortCodeUseCase findByShortCode;
    FindUrlByIdUseCase findById;
    FindUrlAnalyticsUseCase findAnalytics;
    ClientIpResolver clientIpResolver;
    GeoIpService geoIpService;
    AccessGuard accessGuard;

    @Override
    @RateLimited("read-strong")
    public ResponseEntity<ResponseHTTP<UrlDTO>> findById(Long id) {
        Result<UrlModel> result = findById.execute(id);

        if (result.isSuccess() && !accessGuard.canRead(result.getValue().getUserId())) {
            result = Result.failure("Url not found", 404);
        }

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHTTP.error(result.getMessage()));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHTTP.success(
                                mapper.toDTO(result.getValue()),
                                "Url found"
                        )
                );
    }

    @Override
    @RateLimited("read-low")
    public ResponseEntity<Page<UrlDTO>> findAllFilter(
            UrlFilter filter,
            UrlPageRequestDTO page
    ) {
        if (!accessGuard.isAdmin()) filter.setUserId(accessGuard.requireUserId());

        Page<UrlModel> result = findAll.execute(filter, page.toPageable());

        var items = result.map(mapper::toDTO);

        return ResponseEntity.ok(items);
    }

    @Override
    @RateLimited("read-strong")
    public ResponseEntity<ResponseHTTP<Void>> redirectShortCode(
            String shortCode,
            String userAgent,
            String password,
            String referrer,
            HttpServletRequest request
    ) {
        String ip = clientIpResolver.resolve(request);
        GeoLocationModel location = geoIpService.locate(ip);

        AccessContextDTO accessContext = new AccessContextDTO(
                Optional.ofNullable(ip),
                location.countryCode(),
                location.region(),
                location.continent(),
                Optional.ofNullable(UserAgentParser.parseOperatingSystem(userAgent)),
                Optional.ofNullable(UserAgentParser.parseBrowser(userAgent)),
                Optional.ofNullable(UserAgentParser.parseDevice(userAgent)),
                parseReferrer(referrer),
                Optional.of(accessGuard.currentUserId().isPresent()),
                accessGuard.currentUserId(),
                Optional.of(accessGuard.isAdmin()),
                Optional.ofNullable(password)
        );

        Result<UrlModel> result = findByShortCode.execute(shortCode, accessContext);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .cacheControl(CacheControl.noStore())
                    .body(ResponseHTTP.error(result.getMessage()));
        }

        return ResponseEntity.status(result.getStatusCode())
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.LOCATION, toLocation(result.getValue().getOriginalUrl()))
                .build();
    }

    @Override
    @RateLimited("read-low")
    public ResponseEntity<ResponseHTTP<UrlAnalyticsDTO>> findAnalytics(
            Long id,
            Instant from,
            Instant to
    ) {
        if (!accessGuard.canReadUrl(id)) {
            return ResponseEntity
                    .status(HttpStatus.NOT_FOUND)
                    .body(ResponseHTTP.error("Url not found"));
        }

        Result<UrlAnalyticsModel> result = findAnalytics.execute(id, from, to);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHTTP.error(result.getMessage()));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHTTP.success(
                                mapper.toDTO(result.getValue()),
                                "Analytics found"
                        )
                );
    }

    /**
     * Only the host is kept, the path of the referrer can have personal data.
     */
    private Optional<String> parseReferrer(String referrer) {
        if (referrer == null || referrer.isBlank()) return Optional.empty();

        try {
            return Optional.ofNullable(new URI(referrer.trim()).getHost())
                    .map(host -> host.toLowerCase(Locale.ROOT));
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }

    /**
     * Header values only accept ASCII. What is already encoded in the url is not touched.
     */
    private String toLocation(String url) {
        StringBuilder location = new StringBuilder();

        url.codePoints().forEach(codePoint -> {
            if (codePoint > ' ' && codePoint < 127) {
                location.appendCodePoint(codePoint);
            } else {
                location.append(UriUtils.encode(Character.toString(codePoint), StandardCharsets.UTF_8));
            }
        });

        return location.toString();
    }
}
