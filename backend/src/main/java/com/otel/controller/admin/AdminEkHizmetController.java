package com.otel.controller.admin;

import com.otel.config.OpenApiConfig;
import com.otel.dto.request.EkHizmetRequest;
import com.otel.dto.response.EkHizmetDto;
import com.otel.service.admin.EkHizmetService;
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
@RequestMapping("/api/admin/ek-hizmetler")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Yönetici — Ek Hizmetler", description = "Ek hizmet CRUD işlemleri")
public class AdminEkHizmetController {

    private final EkHizmetService ekHizmetService;

    public AdminEkHizmetController(EkHizmetService ekHizmetService) {
        this.ekHizmetService = ekHizmetService;
    }

    @GetMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Tüm ek hizmetleri listele")
    public ResponseEntity<List<EkHizmetDto>> list() {
        return ResponseEntity.ok(ekHizmetService.list());
    }

    @PostMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Yeni ek hizmet oluştur")
    public ResponseEntity<EkHizmetDto> create(@Valid @RequestBody EkHizmetRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ekHizmetService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Ek hizmeti güncelle")
    public ResponseEntity<EkHizmetDto> update(
            @PathVariable Integer id,
            @Valid @RequestBody EkHizmetRequest req) {
        return ResponseEntity.ok(ekHizmetService.update(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Ek hizmeti sil")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        ekHizmetService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
