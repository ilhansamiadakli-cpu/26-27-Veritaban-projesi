package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.request.CheckinRequest;
import com.otel.dto.request.CheckoutRequest;
import com.otel.dto.request.KonaklamaHizmetEkleRequest;
import com.otel.dto.response.CheckinDto;
import com.otel.dto.response.CheckoutDto;
import com.otel.dto.response.GecmisKonaklamaDto;
import com.otel.dto.response.HesapDto;
import com.otel.dto.response.KonaklamaHizmetDto;
import com.otel.security.AppPrincipal;
import com.otel.service.KonaklamaService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/konaklamalar")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Konaklamalar", description = "Konaklama geçmişi, check-in, ek hizmetler, hesap ve check-out işlemleri")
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

    @PostMapping("/checkin")
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Check-in yap (sp_checkin)")
    public ResponseEntity<CheckinDto> checkin(
            @Valid @RequestBody CheckinRequest req,
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(konaklamaService.checkin(req, principal));
    }

    @GetMapping("/{id}/hizmetler")
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Konaklamaya eklenen hizmetleri listele")
    public ResponseEntity<List<KonaklamaHizmetDto>> listServices(@PathVariable Integer id) {
        return ResponseEntity.ok(konaklamaService.listServices(id));
    }

    @PostMapping("/{id}/hizmetler")
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Açık konaklamaya ek hizmet ekle")
    public ResponseEntity<KonaklamaHizmetDto> addService(
            @PathVariable Integer id,
            @Valid @RequestBody KonaklamaHizmetEkleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(konaklamaService.addService(id, req));
    }

    @GetMapping("/{id}/hesap")
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Konaklama tutar özetini getir (sp_konaklama_tutar)")
    public ResponseEntity<HesapDto> getAccount(@PathVariable Integer id) {
        return ResponseEntity.ok(konaklamaService.getAccount(id));
    }

    @PostMapping("/{id}/checkout")
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Check-out ve ödeme al (sp_checkout transaction)")
    public ResponseEntity<CheckoutDto> checkout(
            @PathVariable Integer id,
            @Valid @RequestBody CheckoutRequest req,
            @AuthenticationPrincipal AppPrincipal principal) {
        return ResponseEntity.ok(konaklamaService.checkout(id, req, principal));
    }
}
