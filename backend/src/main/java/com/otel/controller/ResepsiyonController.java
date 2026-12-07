package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.response.BugunHareketDto;
import com.otel.dto.response.EkHizmetDto;
import com.otel.dto.response.OdaDurumDto;
import com.otel.service.ResepsiyonService;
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
@RequestMapping("/api")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Resepsiyon", description = "Günlük giriş/çıkış hareketleri, oda durum panosu ve ek hizmet listesi")
public class ResepsiyonController {

    private final ResepsiyonService resepsiyonService;

    public ResepsiyonController(ResepsiyonService resepsiyonService) {
        this.resepsiyonService = resepsiyonService;
    }

    @GetMapping("/resepsiyon/bugun")
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Bugün giriş ve çıkış yapacak misafirleri listele (v_bugun_giris_cikis)")
    public ResponseEntity<List<BugunHareketDto>> bugun() {
        return ResponseEntity.ok(resepsiyonService.listBugunHareketler());
    }

    @GetMapping("/odalar/durum")
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Oda durum panosunu getir (v_oda_durum)")
    public ResponseEntity<List<OdaDurumDto>> odaDurumlari() {
        return ResponseEntity.ok(resepsiyonService.listOdaDurumlari());
    }

    @GetMapping("/ek-hizmetler")
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Tüm ek hizmetleri listele")
    public ResponseEntity<List<EkHizmetDto>> ekHizmetler() {
        return ResponseEntity.ok(resepsiyonService.listEkHizmetler());
    }
}
