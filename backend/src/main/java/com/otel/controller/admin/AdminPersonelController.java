package com.otel.controller.admin;

import com.otel.config.OpenApiConfig;
import com.otel.dto.request.PersonelRequest;
import com.otel.dto.response.PersonelDto;
import com.otel.service.admin.PersonelService;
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
@RequestMapping("/api/admin/personel")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Yönetici — Personel", description = "Personel ve isteğe bağlı hesap CRUD işlemleri")
public class AdminPersonelController {

    private final PersonelService personelService;

    public AdminPersonelController(PersonelService personelService) {
        this.personelService = personelService;
    }

    @GetMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Tüm personelleri listele")
    public ResponseEntity<List<PersonelDto>> list() {
        return ResponseEntity.ok(personelService.list());
    }

    @PostMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Yeni personel (ve isteğe bağlı hesap) oluştur")
    public ResponseEntity<PersonelDto> create(@Valid @RequestBody PersonelRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(personelService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Personel bilgilerini güncelle (hesap alanı yok sayılır)")
    public ResponseEntity<PersonelDto> update(
            @PathVariable Integer id,
            @Valid @RequestBody PersonelRequest req) {
        return ResponseEntity.ok(personelService.update(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Personeli (ve varsa kullanıcı hesabını) sil")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        personelService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
