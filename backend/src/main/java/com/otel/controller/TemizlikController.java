package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.request.TemizlikKaydiOlusturRequest;
import com.otel.dto.response.TemizlikKaydiDto;
import com.otel.service.TemizlikService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/temizlik")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Temizlik", description = "Oda temizlik kaydı ekleme işlemleri")
public class TemizlikController {

    private final TemizlikService temizlikService;

    public TemizlikController(TemizlikService temizlikService) {
        this.temizlikService = temizlikService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Oda temizlik kaydı oluştur")
    public ResponseEntity<TemizlikKaydiDto> create(@Valid @RequestBody TemizlikKaydiOlusturRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(temizlikService.create(req));
    }
}
