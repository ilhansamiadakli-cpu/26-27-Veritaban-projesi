package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.response.GecmisKonaklamaDto;
import com.otel.security.AppPrincipal;
import com.otel.service.KonaklamaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/konaklamalar")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Konaklamalar", description = "Konaklama geçmişi ve işlemleri")
public class KonaklamaController {

    private final KonaklamaService konaklamaService;

    public KonaklamaController(KonaklamaService konaklamaService) {
        this.konaklamaService = konaklamaService;
    }

    @GetMapping("/gecmis")
    @PreAuthorize("hasRole('MISAFIR')")
    @Operation(summary = "Aktif misafirin geçmiş konaklamalarını listele")
    public ResponseEntity<List<GecmisKonaklamaDto>> listGuestHistory(
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.ok(konaklamaService.listGuestHistory(principal));
    }
}
