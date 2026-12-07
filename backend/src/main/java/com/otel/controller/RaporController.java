package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.response.AylikRaporDto;
import com.otel.service.RaporService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/raporlar")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Yönetici — Raporlar", description = "Aylık doluluk ve gelir raporları")
public class RaporController {

    private final RaporService raporService;

    public RaporController(RaporService raporService) {
        this.raporService = raporService;
    }

    @GetMapping("/aylik")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Yıla göre 12 aylık doluluk ve gelir raporu (sp_aylik_rapor)")
    public ResponseEntity<List<AylikRaporDto>> aylikRapor(
            @RequestParam(required = false) Integer yil) {
        return ResponseEntity.ok(raporService.getAylikRapor(yil));
    }
}
