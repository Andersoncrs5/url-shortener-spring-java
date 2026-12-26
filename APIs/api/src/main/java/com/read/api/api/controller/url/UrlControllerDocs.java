package com.read.api.api.controller.url;

import jakarta.validation.Valid;

import com.read.api.api.controller.base.DefaultApiResponses;
import com.read.api.api.controller.base.swagger.classes.ResponseHttpUrl;
import com.read.api.api.dto.ResponseHTTP;
import com.read.api.api.dto.url.UrlDTO;
import com.read.api.api.dto.url.UrlFilter;
import com.read.api.utils.validation.isId.IsId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;

@DefaultApiResponses
@Tag(name = "URL Management", description = "Endpoints for retrieving information and resolving shortened URLs")
public interface UrlControllerDocs {

    @GetMapping("/{id}")
    @Operation(
            summary = "Find URL by ID",
            description = "Retrieves metadata and target configurations for a specific shortened URL record."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "URL found successfully",
                    content = @Content(schema = @Schema(implementation = ResponseHttpUrl.class))),
            @ApiResponse(responseCode = "404", description = "URL resource not found",
                    content = @Content(schema = @Schema(implementation = ResponseHTTP.class))),
            @ApiResponse(responseCode = "429", description = "Too many requests",
                    content = @Content(schema = @Schema(implementation = ResponseHTTP.class)))
    })
    ResponseEntity<ResponseHTTP<UrlDTO>> findById(
            @Parameter(description = "Unique URL numerical database identifier", required = true, example = "1024", in = ParameterIn.PATH)
            @PathVariable @IsId Long id
    );

    @GetMapping
    @Operation(
            summary = "Find all URLs with filtering",
            description = "Retrieves a paginated collection of shortened URLs based on dynamic evaluation parameters."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Paginated matrix returned successfully"),
            @ApiResponse(responseCode = "429", description = "Too many requests",
                    content = @Content(schema = @Schema(implementation = ResponseHTTP.class)))
    })
    ResponseEntity<Page<UrlDTO>> findAllFilter(
            @ParameterObject @ModelAttribute UrlFilter filter,
            @ParameterObject @Valid @ModelAttribute UrlPageRequestDTO page
    );

}
