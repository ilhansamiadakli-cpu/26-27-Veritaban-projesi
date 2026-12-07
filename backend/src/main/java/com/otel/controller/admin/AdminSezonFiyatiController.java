package com.otel.controller.admin;

import com.otel.config.OpenApiConfig;
import com.otel.dto.request.SezonFiyatiRequest;
import com.otel.dto.response.SezonFiyatiDto;
import com.otel.service.admin.SezonFiyatiService;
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
@RequestMapping("/api/admin/sezon-fiyatlari")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Yönetici — Sezon Fiyatları", description = "Sezon fiyatı CRUD işlemleri")
public class AdminSezonFiyatiController {

    private final SezonFiyatiService sezonFiyatiService;

    public AdminSezonFiyatiController(SezonFiyatiService sezonFiyatiService) {
        this.sezonFiyatiService = sezonFiyatiService;
    }

    @GetMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Tüm sezon fiyatlarını listele")
    public ResponseEntity<List<SezonFiyatiDto>> list() {
        return ResponseEntity.ok(sezonFiyatiService.list());
    }

    @PostMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Yeni sezon fiyatı oluştur")
    public ResponseEntity<SezonFiyatiDto> create(@Valid @RequestBody SezonFiyatiRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sezonFiyatiService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Sezon fiyatını güncelle")
    public ResponseEntity<SezonFiyatiDto> update(
            @PathVariable Integer id,
            @Valid @RequestBody SezonFiyatiRequest req) {
        return ResponseEntity.ok(sezonFiyatiService.update(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Sezon fiyatını sil")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        sezonFiyatiService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
