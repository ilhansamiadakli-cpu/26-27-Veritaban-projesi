package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.response.FiyatDto;
import com.otel.dto.response.MusaitOdaDto;
import com.otel.service.MusaitlikService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/odalar")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Müsaitlik", description = "Müsait oda arama ve fiyat hesaplama")
public class MusaitlikController {

    private final MusaitlikService musaitlikService;

    public MusaitlikController(MusaitlikService musaitlikService) {
        this.musaitlikService = musaitlikService;
    }

    @GetMapping("/musait")
    @PreAuthorize("hasAnyRole('MISAFIR','RESEPSIYON','YONETICI')")
    @Operation(summary = "Tarih aralığına göre müsait odaları listele")
    public ResponseEntity<List<MusaitOdaDto>> musaitOdalar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate giris,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate cikis,
            @RequestParam(required = false) Integer odaTipiId,
            @RequestParam(required = false) Integer kisi) {
        return ResponseEntity.ok(musaitlikService.findMusaitOdalar(giris, cikis, odaTipiId, kisi));
    }

    @GetMapping("/{odaId}/fiyat")
    @PreAuthorize("hasAnyRole('MISAFIR','RESEPSIYON','YONETICI')")
    @Operation(summary = "Seçilen oda ve tarih aralığı için toplam fiyat hesapla")
    public ResponseEntity<FiyatDto> fiyat(
            @PathVariable Integer odaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate giris,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate cikis) {
        return ResponseEntity.ok(musaitlikService.calculateFiyat(odaId, giris, cikis));
    }
}
