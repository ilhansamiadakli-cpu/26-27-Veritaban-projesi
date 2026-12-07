package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.response.OdaTipiDto;
import com.otel.service.MusaitlikService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/oda-tipleri")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Oda Tipleri", description = "Oda tipi listesi")
public class OdaTipiController {

    private final MusaitlikService musaitlikService;

    public OdaTipiController(MusaitlikService musaitlikService) {
        this.musaitlikService = musaitlikService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MISAFIR','RESEPSIYON','YONETICI')")
    @Operation(summary = "Tüm oda tiplerini listele")
    public ResponseEntity<List<OdaTipiDto>> list() {
        return ResponseEntity.ok(musaitlikService.listOdaTipleri());
    }
}
