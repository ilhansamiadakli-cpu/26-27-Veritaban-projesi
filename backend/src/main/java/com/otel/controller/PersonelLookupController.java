package com.otel.controller;

import com.otel.config.OpenApiConfig;
import com.otel.dto.response.PersonelDto;
import com.otel.entity.enums.Gorev;
import com.otel.service.ResepsiyonService;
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
@RequestMapping("/api/personel")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Personel", description = "Resepsiyon için personel listesi")
public class PersonelLookupController {

    private final ResepsiyonService resepsiyonService;

    public PersonelLookupController(ResepsiyonService resepsiyonService) {
        this.resepsiyonService = resepsiyonService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
    @Operation(summary = "Göreve göre personelleri listele")
    public ResponseEntity<List<PersonelDto>> list(
            @RequestParam(required = false) Gorev gorev) {
        return ResponseEntity.ok(resepsiyonService.listPersonel(gorev));
    }
}
