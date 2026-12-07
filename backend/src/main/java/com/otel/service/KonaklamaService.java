package com.otel.service;

import com.otel.dao.ViewDao;
import com.otel.dto.response.GecmisKonaklamaDto;
import com.otel.security.AppPrincipal;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KonaklamaService {

    private final ViewDao viewDao;

    public KonaklamaService(ViewDao viewDao) {
        this.viewDao = viewDao;
    }

    @Transactional(readOnly = true)
    public List<GecmisKonaklamaDto> listGuestHistory(AppPrincipal principal) {
        if (principal.misafirId() == null) {
            throw new AccessDeniedException("Misafir hesabı gerekli.");
        }
        return viewDao.findMisafirGecmisByMisafirId(principal.misafirId());
    }
}
