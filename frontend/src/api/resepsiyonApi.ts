import { apiClient } from './client';
import type {
  BugunHareketDto,
  CheckinDto,
  CheckinRequest,
  CheckoutDto,
  CheckoutRequest,
  EkHizmetDto,
  HesapDto,
  KonaklamaHizmetDto,
  KonaklamaHizmetEkleRequest,
  OdaDurumDto,
  PersonelDto,
  PersonelGorev,
  RezervasyonDto,
  RezervasyonDurumu,
  TemizlikKaydiDto,
  TemizlikKaydiOlusturRequest,
} from './types';

export interface RezervasyonFilterParams {
  durum?: RezervasyonDurumu;
  tarih?: string;
}

export const resepsiyonApi = {
  async getBugunHareketler(): Promise<BugunHareketDto[]> {
    const { data } = await apiClient.get<BugunHareketDto[]>('/api/resepsiyon/bugun');
    return data;
  },

  async getRezervasyonlar(params?: RezervasyonFilterParams): Promise<RezervasyonDto[]> {
    const { data } = await apiClient.get<RezervasyonDto[]>('/api/rezervasyonlar', {
      params: {
        ...(params?.durum ? { durum: params.durum } : {}),
        ...(params?.tarih ? { tarih: params.tarih } : {}),
      },
    });
    return data;
  },

  async getRezervasyon(id: number): Promise<RezervasyonDto> {
    const { data } = await apiClient.get<RezervasyonDto>(`/api/rezervasyonlar/${id}`);
    return data;
  },

  async onaylaRezervasyon(id: number): Promise<RezervasyonDto> {
    const { data } = await apiClient.put<RezervasyonDto>(`/api/rezervasyonlar/${id}/onayla`);
    return data;
  },

  async iptalRezervasyon(id: number): Promise<RezervasyonDto> {
    const { data } = await apiClient.put<RezervasyonDto>(`/api/rezervasyonlar/${id}/iptal`);
    return data;
  },

  async checkin(payload: CheckinRequest): Promise<CheckinDto> {
    const { data } = await apiClient.post<CheckinDto>('/api/konaklamalar/checkin', payload);
    return data;
  },

  async getKonaklamaHizmetleri(konaklamaId: number): Promise<KonaklamaHizmetDto[]> {
    const { data } = await apiClient.get<KonaklamaHizmetDto[]>(
      `/api/konaklamalar/${konaklamaId}/hizmetler`,
    );
    return data;
  },

  async addKonaklamaHizmet(
    konaklamaId: number,
    payload: KonaklamaHizmetEkleRequest,
  ): Promise<KonaklamaHizmetDto> {
    const { data } = await apiClient.post<KonaklamaHizmetDto>(
      `/api/konaklamalar/${konaklamaId}/hizmetler`,
      payload,
    );
    return data;
  },

  async getKonaklamaHesap(konaklamaId: number): Promise<HesapDto> {
    const { data } = await apiClient.get<HesapDto>(`/api/konaklamalar/${konaklamaId}/hesap`);
    return data;
  },

  async checkout(konaklamaId: number, payload: CheckoutRequest): Promise<CheckoutDto> {
    const { data } = await apiClient.post<CheckoutDto>(
      `/api/konaklamalar/${konaklamaId}/checkout`,
      payload,
    );
    return data;
  },

  async getOdaDurumlari(): Promise<OdaDurumDto[]> {
    const { data } = await apiClient.get<OdaDurumDto[]>('/api/odalar/durum');
    return data;
  },

  async createTemizlikKaydi(payload: TemizlikKaydiOlusturRequest): Promise<TemizlikKaydiDto> {
    const { data } = await apiClient.post<TemizlikKaydiDto>('/api/temizlik', payload);
    return data;
  },

  async getPersonel(gorev?: PersonelGorev): Promise<PersonelDto[]> {
    const { data } = await apiClient.get<PersonelDto[]>('/api/personel', {
      params: gorev ? { gorev } : undefined,
    });
    return data;
  },

  async getEkHizmetler(): Promise<EkHizmetDto[]> {
    const { data } = await apiClient.get<EkHizmetDto[]>('/api/ek-hizmetler');
    return data;
  },
};
