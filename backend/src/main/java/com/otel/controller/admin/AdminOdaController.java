package com.otel.controller.admin;

import com.otel.config.OpenApiConfig;
import com.otel.dto.request.OdaDurumGuncelleRequest;
import com.otel.dto.request.OdaRequest;
import com.otel.dto.response.OdaDto;
import com.otel.service.admin.OdaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/odalar")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Yönetici — Odalar", description = "Oda CRUD ve BOS↔BAKIMDA durum geçişleri")
public class AdminOdaController {

    private final OdaService odaService;

    public AdminOdaController(OdaService odaService) {
        this.odaService = odaService;
    }

    @GetMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Tüm odaları listele")
    public ResponseEntity<List<OdaDto>> list() {
        return ResponseEntity.ok(odaService.list());
    }

    @PostMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Yeni oda oluştur")
    public ResponseEntity<OdaDto> create(@Valid @RequestBody OdaRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(odaService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Oda bilgilerini güncelle (durum değişmez)")
    public ResponseEntity<OdaDto> update(
            @PathVariable Integer id,
            @Valid @RequestBody OdaRequest req) {
        return ResponseEntity.ok(odaService.update(id, req));
    }

    @PatchMapping("/{id}/durum")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Oda durumunu BOS↔BAKIMDA arasında değiştir")
    public ResponseEntity<OdaDto> updateDurum(
            @PathVariable Integer id,
            @Valid @RequestBody OdaDurumGuncelleRequest req) {
        return ResponseEntity.ok(odaService.updateDurum(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Odayı sil")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        odaService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
