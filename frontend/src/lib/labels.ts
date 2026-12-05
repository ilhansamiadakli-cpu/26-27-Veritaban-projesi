import type {
  BugunHareketTuru,
  BugunIslemDurumu,
  KimlikTuru,
  KullaniciRol,
  LogIslem,
  OdaDurumu,
  OdemeTuru,
  PersonelGorev,
  RezervasyonDurumu,
  TemizlikDurumu,
} from '../api/types';

export const ODA_DURUM_LABELS: Record<OdaDurumu, string> = {
  BOS: 'Boş',
  DOLU: 'Dolu',
  TEMIZLIKTE: 'Temizlikte',
  BAKIMDA: 'Bakımda',
};

export const REZERVASYON_DURUM_LABELS: Record<RezervasyonDurumu, string> = {
  BEKLEMEDE: 'Beklemede',
  ONAYLI: 'Onaylı',
  IPTAL: 'İptal',
  TAMAMLANDI: 'Tamamlandı',
};

export const ROL_LABELS: Record<KullaniciRol, string> = {
  MISAFIR: 'Misafir',
  RESEPSIYON: 'Resepsiyon',
  YONETICI: 'Yönetici',
};

export const GOREV_LABELS: Record<PersonelGorev, string> = {
  RESEPSIYON: 'Resepsiyon',
  KAT_GOREVLISI: 'Kat Görevlisi',
  YONETICI: 'Yönetici',
};

export const ODEME_TURU_LABELS: Record<OdemeTuru, string> = {
  NAKIT: 'Nakit',
  KART: 'Kart',
};

export const TEMIZLIK_DURUM_LABELS: Record<TemizlikDurumu, string> = {
  TAMAMLANDI: 'Tamamlandı',
  BAKIM_GEREKLI: 'Bakım Gerekli',
};

export const KIMLIK_TURU_LABELS: Record<KimlikTuru, string> = {
  TC: 'T.C. Kimlik',
  PASAPORT: 'Pasaport',
};

export const LOG_ISLEM_LABELS: Record<LogIslem, string> = {
  INSERT: 'Ekleme',
  UPDATE: 'Güncelleme',
  DELETE: 'Silme',
};

export const HAREKET_LABELS: Record<BugunHareketTuru, string> = {
  GIRIS: 'Giriş',
  CIKIS: 'Çıkış',
};

export const ISLEM_DURUM_LABELS: Record<BugunIslemDurumu, string> = {
  BEKLIYOR: 'Bekliyor',
  TAMAMLANDI: 'Tamamlandı',
};
