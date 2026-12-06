package com.otel.service;

import com.otel.dao.AuthDao;
import com.otel.dto.request.LoginRequest;
import com.otel.dto.request.RegisterRequest;
import com.otel.dto.response.AuthResponse;
import com.otel.dto.response.KullaniciDto;
import com.otel.entity.enums.KimlikTuru;
import com.otel.entity.enums.Rol;
import com.otel.exception.AlanHatasi;
import com.otel.exception.BusinessException;
import com.otel.exception.ErrorCode;
import com.otel.exception.FieldValidationException;
import com.otel.security.AppPrincipal;
import com.otel.security.JwtService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Pattern TC_PATTERN = Pattern.compile("^[1-9][0-9]{10}$");
    private static final Pattern PASAPORT_PATTERN = Pattern.compile("^[A-Z0-9]{6,20}$");

    private final AuthDao authDao;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthService(
            AuthDao authDao,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            Clock clock) {
        this.authDao = authDao;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String kullaniciAdi = req.kullaniciAdi().trim().toLowerCase(Locale.ROOT);
        String eposta = req.eposta().trim().toLowerCase(Locale.ROOT);
        String kimlikNo = req.kimlikNo().trim().toUpperCase(Locale.ROOT);
        String ad = req.ad().trim();
        String soyad = req.soyad().trim();

        validateRegisterRules(req.kimlikTuru(), kimlikNo, req.dogumTarihi());

        Integer misafirId = authDao.insertMisafir(
                ad, soyad, req.kimlikTuru(), kimlikNo, req.telefon().trim(), eposta, req.dogumTarihi());
        String sifreHash = passwordEncoder.encode(req.sifre());
        Integer kullaniciId = authDao.insertMisafirKullanici(kullaniciAdi, sifreHash, misafirId);

        String adSoyad = ad + " " + soyad;
        AppPrincipal principal = new AppPrincipal(kullaniciId, kullaniciAdi, Rol.MISAFIR, misafirId, null, adSoyad);
        return buildAuthResponse(principal);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String kullaniciAdi = req.kullaniciAdi().trim().toLowerCase(Locale.ROOT);
        AuthDao.AuthUserRecord user = authDao.findByKullaniciAdi(kullaniciAdi).orElse(null);

        if (user == null || !passwordEncoder.matches(req.sifre(), user.sifreHash())) {
            log.warn("event=AUTH_LOGIN_FAILED kullaniciAdi={}", kullaniciAdi);
            throw new BusinessException(ErrorCode.ERR_KIMLIK);
        }

        log.info("event=AUTH_LOGIN_OK kullaniciAdi={} rol={}", user.kullaniciAdi(), user.rol().name());
        AppPrincipal principal = new AppPrincipal(
                user.id(),
                user.kullaniciAdi(),
                user.rol(),
                user.misafirId(),
                user.personelId(),
                user.adSoyad()
        );
        return buildAuthResponse(principal);
    }

    public KullaniciDto me(AppPrincipal principal) {
        return toKullaniciDto(principal);
    }

    private void validateRegisterRules(KimlikTuru kimlikTuru, String kimlikNo, LocalDate dogumTarihi) {
        List<AlanHatasi> errors = new ArrayList<>();
        if (kimlikTuru == KimlikTuru.TC && !TC_PATTERN.matcher(kimlikNo).matches()) {
            errors.add(new AlanHatasi("kimlikNo", "T.C. kimlik numarası 0 ile başlamayan 11 rakam olmalıdır."));
        } else if (kimlikTuru == KimlikTuru.PASAPORT && !PASAPORT_PATTERN.matcher(kimlikNo).matches()) {
            errors.add(new AlanHatasi("kimlikNo", "Pasaport numarası 6-20 büyük harf/rakam olmalıdır."));
        }

        LocalDate today = LocalDate.now(clock);
        if (Period.between(dogumTarihi, today).getYears() < 18) {
            errors.add(new AlanHatasi("dogumTarihi", "Misafir en az 18 yaşında olmalıdır."));
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
    }

    private AuthResponse buildAuthResponse(AppPrincipal principal) {
        JwtService.JwtToken jwtToken = jwtService.generateToken(principal);
        return new AuthResponse(
                jwtToken.token(),
                "Bearer",
                jwtToken.bitisZamani(),
                toKullaniciDto(principal)
        );
    }

    private static KullaniciDto toKullaniciDto(AppPrincipal principal) {
        return new KullaniciDto(
                principal.id(),
                principal.kullaniciAdi(),
                principal.rol(),
                principal.misafirId(),
                principal.personelId(),
                principal.adSoyad()
        );
    }
}
