// SPEC.md §5.2 Enum Union Tipleri
export type OdaDurumu = 'BOS' | 'DOLU' | 'TEMIZLIKTE' | 'BAKIMDA';
export type RezervasyonDurumu = 'BEKLEMEDE' | 'ONAYLI' | 'IPTAL' | 'TAMAMLANDI';
export type KullaniciRol = 'MISAFIR' | 'RESEPSIYON' | 'YONETICI';
export type PersonelGorev = 'RESEPSIYON' | 'KAT_GOREVLISI' | 'YONETICI';
export type OdemeTuru = 'NAKIT' | 'KART';
export type TemizlikDurumu = 'TAMAMLANDI' | 'BAKIM_GEREKLI';
export type KimlikTuru = 'TC' | 'PASAPORT';
export type LogIslem = 'INSERT' | 'UPDATE' | 'DELETE';
export type BugunHareketTuru = 'GIRIS' | 'CIKIS';
export type BugunIslemDurumu = 'BEKLIYOR' | 'TAMAMLANDI';

// Java enum adlarıyla birebir uyumlu takma adlar (SPEC.md §5.2)
export type OdaDurum = OdaDurumu;
export type RezervasyonDurum = RezervasyonDurumu;
export type Rol = KullaniciRol;
export type Gorev = PersonelGorev;
export type TemizlikDurum = TemizlikDurumu;

// SPEC.md §6.4 Tek Hata Formatı
export interface AlanHatasi {
  alan: string;
  mesaj: string;
}

export interface ApiError {
  timestamp: string;
  status: number;
  kod: string;
  mesaj: string;
  detay: string | null;
  path: string;
  alanHatalari: AlanHatasi[];
}

// SPEC.md §6.6-A Kimlik
export interface RegisterRequest {
  kullaniciAdi: string;
  sifre: string;
  ad: string;
  soyad: string;
  kimlikTuru: KimlikTuru;
  kimlikNo: string;
  telefon: string;
  eposta: string;
  dogumTarihi: string;
}

export interface LoginRequest {
  kullaniciAdi: string;
  sifre: string;
}

export interface KullaniciDto {
  id: number;
  kullaniciAdi: string;
  rol: KullaniciRol;
  misafirId: number | null;
  personelId: number | null;
  adSoyad: string;
}

export interface AuthResponse {
  token: string;
  tokenTipi: string;
  bitisZamani: string;
  kullanici: KullaniciDto;
}

// SPEC.md §6.6-B Misafir Akışı
export interface OdaTipiDto {
  id: number;
  tipAdi: string;
  kapasite: number;
  aciklama: string | null;
  temelFiyat: number;
}

export interface MusaitOdaDto {
  odaId: number;
  odaNo: string;
  kat: number;
  odaTipiId: number;
  tipAdi: string;
  kapasite: number;
  geceSayisi: number;
  toplamTutar: number;
}

export interface FiyatDto {
  odaId: number;
  giris: string;
  cikis: string;
  geceSayisi: number;
  toplamTutar: number;
}

export interface RezervasyonOlusturRequest {
  odaId: number;
  girisTarihi: string;
  cikisTarihi: string;
  kisiSayisi: number;
}

export interface RezervasyonDto {
  id: number;
  misafirId: number;
  misafirAdSoyad: string;
  misafirEposta: string;
  odaId: number;
  odaNo: string;
  tipAdi: string;
  girisTarihi: string;
  cikisTarihi: string;
  geceSayisi: number;
  kisiSayisi: number;
  durum: RezervasyonDurumu;
  olusturmaZamani: string;
  odaTutari: number;
  konaklamaId: number | null;
}

export interface GecmisKonaklamaDto {
  konaklamaId: number;
  rezervasyonId: number;
  odaNo: string;
  tipAdi: string;
  girisTarihi: string;
  cikisTarihi: string;
  girisZamani: string;
  cikisZamani: string;
  odaTutari: number;
  hizmetTutari: number;
  odenenTutar: number;
}

// SPEC.md §6.6-C Resepsiyon Akışı
export interface BugunHareketDto {
  hareket: BugunHareketTuru;
  rezervasyonId: number;
  konaklamaId: number | null;
  misafirId: number;
  misafirAdSoyad: string;
  telefon: string;
  odaId: number;
  odaNo: string;
  girisTarihi: string;
  cikisTarihi: string;
  kisiSayisi: number;
  rezervasyonDurumu: RezervasyonDurumu;
  islemDurumu: BugunIslemDurumu;
}

export interface CheckinRequest {
  rezervasyonId: number;
}

export interface CheckinDto {
  konaklamaId: number;
  rezervasyonId: number;
  odaNo: string;
}

export interface KonaklamaHizmetEkleRequest {
  ekHizmetId: number;
  adet: number;
}

export interface KonaklamaHizmetDto {
  id: number;
  konaklamaId: number;
  ekHizmetId: number;
  hizmetAdi: string;
  adet: number;
  birimFiyat: number;
  tutar: number;
  tarih: string;
}

export interface HesapDto {
  konaklamaId: number;
  odaTutari: number;
  hizmetTutari: number;
  toplam: number;
  odenen: number;
  kalan: number;
}

export interface CheckoutRequest {
  tutar: number;
  odemeTuru: OdemeTuru;
}

export interface CheckoutDto {
  konaklamaId: number;
  odemeId: number;
  tutar: number;
  odemeTuru: OdemeTuru;
  odaDurumu: OdaDurumu;
}

export interface OdaDurumDto {
  odaId: number;
  odaNo: string;
  kat: number;
  tipAdi: string;
  durum: OdaDurumu;
  sonTemizlikTarihi: string | null;
  aktifKonaklamaId: number | null;
  aktifMisafir: string | null;
  planlananCikis: string | null;
}

export interface TemizlikKaydiOlusturRequest {
  odaId: number;
  personelId: number;
  durum: TemizlikDurumu;
}

export interface TemizlikKaydiDto {
  id: number;
  odaId: number;
  odaDurum: OdaDurumu;
}

export interface PersonelDto {
  id: number;
  ad: string;
  soyad: string;
  gorev: PersonelGorev;
  iseGirisTarihi: string;
  kullaniciAdi: string | null;
}

export interface EkHizmetDto {
  id: number;
  hizmetAdi: string;
  birimFiyat: number;
}

// SPEC.md §6.6-D Yönetici
export interface OdaTipiRequest {
  tipAdi: string;
  kapasite: number;
  aciklama: string | null;
  temelFiyat: number;
}

export interface OdaRequest {
  odaNo: string;
  kat: number;
  odaTipiId: number;
}

export interface OdaDto {
  id: number;
  odaNo: string;
  kat: number;
  odaTipiId: number;
  tipAdi: string;
  durum: OdaDurumu;
}

export interface OdaDurumGuncelleRequest {
  durum: Extract<OdaDurumu, 'BOS' | 'BAKIMDA'>;
}

export interface SezonFiyatiRequest {
  odaTipiId: number;
  sezonAdi: string;
  baslangicTarihi: string;
  bitisTarihi: string;
  gecelikFiyat: number;
}

export interface SezonFiyatiDto {
  id: number;
  odaTipiId: number;
  tipAdi: string;
  sezonAdi: string;
  baslangicTarihi: string;
  bitisTarihi: string;
  gecelikFiyat: number;
}

export interface EkHizmetRequest {
  hizmetAdi: string;
  birimFiyat: number;
}

export interface PersonelHesapRequest {
  kullaniciAdi: string;
  sifre: string;
  rol: Extract<KullaniciRol, 'RESEPSIYON' | 'YONETICI'>;
}

export interface PersonelRequest {
  ad: string;
  soyad: string;
  gorev: PersonelGorev;
  iseGirisTarihi: string;
  hesap?: PersonelHesapRequest | null;
}

export interface AylikRaporDto {
  ay: number;
  gunSayisi: number;
  kapasiteGece: number;
  doluGece: number;
  dolulukOrani: number;
  odemeAdedi: number;
  gelir: number;
}

export interface IslemLogDto {
  id: number;
  tabloAdi: string;
  islem: LogIslem;
  kayitId: number;
  eskiDeger: Record<string, unknown> | null;
  yeniDeger: Record<string, unknown> | null;
  dbKullanici: string;
  islemZamani: string;
}
