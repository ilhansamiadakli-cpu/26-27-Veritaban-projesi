package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.request.RezervasyonOlusturRequest;
import com.otel.dto.response.RezervasyonDto;
import com.otel.security.AppPrincipal;
import com.otel.service.RezervasyonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rezervasyonlar")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Rezervasyonlar", description = "Misafir rezervasyon oluşturma, listeleme ve iptal işlemleri")
public class RezervasyonController {

    private final RezervasyonService rezervasyonService;

    public RezervasyonController(RezervasyonService rezervasyonService) {
        this.rezervasyonService = rezervasyonService;
    }

    @PostMapping
    @PreAuthorize("hasRole('MISAFIR')")
    @Operation(summary = "Yeni rezervasyon oluştur")
    public ResponseEntity<RezervasyonDto> create(
            @Valid @RequestBody RezervasyonOlusturRequest req,
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(rezervasyonService.create(req, principal));
    }

    @GetMapping("/benim")
    @PreAuthorize("hasRole('MISAFIR')")
    @Operation(summary = "Aktif misafirin rezervasyonlarını listele")
    public ResponseEntity<List<RezervasyonDto>> listMine(
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.ok(rezervasyonService.listMine(principal));
    }

    @PutMapping("/{id}/iptal")
    @PreAuthorize("hasAnyRole('MISAFIR','RESEPSIYON','YONETICI')")
    @Operation(summary = "Rezervasyonu iptal et")
    public ResponseEntity<RezervasyonDto> cancel(
            @PathVariable Integer id,
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.ok(rezervasyonService.cancel(id, principal));
    }
}
