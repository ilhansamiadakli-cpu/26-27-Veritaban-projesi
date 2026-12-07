package com.otel.controller.admin;

import com.otel.config.OpenApiConfig;
import com.otel.dto.request.OdaTipiRequest;
import com.otel.dto.response.OdaTipiDto;
import com.otel.service.admin.OdaTipiService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/oda-tipleri")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Yönetici — Oda Tipleri", description = "Oda tipi CRUD işlemleri")
public class AdminOdaTipiController {

    private final OdaTipiService odaTipiService;

    public AdminOdaTipiController(OdaTipiService odaTipiService) {
        this.odaTipiService = odaTipiService;
    }

    @GetMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Tüm oda tiplerini listele")
    public ResponseEntity<List<OdaTipiDto>> list() {
        return ResponseEntity.ok(odaTipiService.list());
    }

    @PostMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Yeni oda tipi oluştur")
    public ResponseEntity<OdaTipiDto> create(@Valid @RequestBody OdaTipiRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(odaTipiService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Oda tipini güncelle")
    public ResponseEntity<OdaTipiDto> update(
            @PathVariable Integer id,
            @Valid @RequestBody OdaTipiRequest req) {
        return ResponseEntity.ok(odaTipiService.update(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Oda tipini sil")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        odaTipiService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
