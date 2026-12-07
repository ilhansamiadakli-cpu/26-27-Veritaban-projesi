package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.response.IslemLogDto;
import com.otel.service.LogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/islem-loglari")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Yönetici — İşlem Logları", description = "Veritabanı denetim kayıtları")
public class LogController {

    private final LogService logService;

    public LogController(LogService logService) {
        this.logService = logService;
    }

    @GetMapping
    @PreAuthorize("hasRole('YONETICI')")
    @Operation(summary = "Denetim loglarını listele")
    public ResponseEntity<List<IslemLogDto>> list(
            @RequestParam(required = false) String tablo,
            @RequestParam(defaultValue = "100") Integer limit) {
        return ResponseEntity.ok(logService.listLogs(tablo, limit));
    }
}
