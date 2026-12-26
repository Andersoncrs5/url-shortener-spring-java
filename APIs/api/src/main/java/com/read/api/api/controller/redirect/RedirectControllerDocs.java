package com.read.api.api.controller.redirect;

import com.read.api.api.dto.ResponseHTTP;
import org.springframework.http.ResponseEntity;
import com.read.api.api.controller.base.DefaultApiResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@DefaultApiResponses
@Tag(name = "Redirect", description = "Public endpoint that opens a short link")
public interface RedirectControllerDocs {

    @GetMapping({"/{shortCode:[A-Za-z0-9_-]{1,20}}", "/v1/url/r/{shortCode}"})
    @Operation(
            summary = "Open a short link",
            description = "Checks the link and its access rules on every visit and answers 302 with the target in Location."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "302", description = "Target in the Location header"),
            @ApiResponse(responseCode = "401", description = "Password or authentication required"),
            @ApiResponse(responseCode = "403", description = "Blocked by an access rule"),
            @ApiResponse(responseCode = "404", description = "Short code not found"),
            @ApiResponse(responseCode = "410", description = "Disabled, expired or out of clicks"),
            @ApiResponse(responseCode = "429", description = "Too many requests")
    })
    ResponseEntity<ResponseHTTP<Void>> open(
            @PathVariable String shortCode,
            @RequestHeader(value = "User-Agent", required = false) String userAgent,
            @RequestHeader(value = "X-Url-Password", required = false) String password,
            @Parameter(hidden = true) HttpServletRequest request
    );
}
