import { apiClient } from './client';
import type {
  AylikRaporDto,
  EkHizmetDto,
  EkHizmetRequest,
  IslemLogDto,
  OdaDto,
  OdaDurumGuncelleRequest,
  OdaRequest,
  OdaTipiDto,
  OdaTipiRequest,
  PersonelDto,
  PersonelRequest,
  SezonFiyatiDto,
  SezonFiyatiRequest,
} from './types';

export interface IslemLogParams {
  tablo?: string;
  limit?: number;
}

export const yoneticiApi = {
  // D1: Oda Tipleri
  async getOdaTipleri(): Promise<OdaTipiDto[]> {
    const { data } = await apiClient.get<OdaTipiDto[]>('/api/admin/oda-tipleri');
    return data;
  },

  async createOdaTipi(payload: OdaTipiRequest): Promise<OdaTipiDto> {
    const { data } = await apiClient.post<OdaTipiDto>('/api/admin/oda-tipleri', payload);
    return data;
  },

  async updateOdaTipi(id: number, payload: OdaTipiRequest): Promise<OdaTipiDto> {
    const { data } = await apiClient.put<OdaTipiDto>(`/api/admin/oda-tipleri/${id}`, payload);
    return data;
  },

  async deleteOdaTipi(id: number): Promise<void> {
    await apiClient.delete(`/api/admin/oda-tipleri/${id}`);
  },

  // D2 & D3: Odalar & Oda Durumu
  async getOdalar(): Promise<OdaDto[]> {
    const { data } = await apiClient.get<OdaDto[]>('/api/admin/odalar');
    return data;
  },

  async createOda(payload: OdaRequest): Promise<OdaDto> {
    const { data } = await apiClient.post<OdaDto>('/api/admin/odalar', payload);
    return data;
  },

  async updateOda(id: number, payload: OdaRequest): Promise<OdaDto> {
    const { data } = await apiClient.put<OdaDto>(`/api/admin/odalar/${id}`, payload);
    return data;
  },

  async updateOdaDurum(id: number, payload: OdaDurumGuncelleRequest): Promise<OdaDto> {
    const { data } = await apiClient.patch<OdaDto>(`/api/admin/odalar/${id}/durum`, payload);
    return data;
  },

  async deleteOda(id: number): Promise<void> {
    await apiClient.delete(`/api/admin/odalar/${id}`);
  },

  // D4: Sezon Fiyatları
  async getSezonFiyatlari(): Promise<SezonFiyatiDto[]> {
    const { data } = await apiClient.get<SezonFiyatiDto[]>('/api/admin/sezon-fiyatlari');
    return data;
  },

  async createSezonFiyati(payload: SezonFiyatiRequest): Promise<SezonFiyatiDto> {
    const { data } = await apiClient.post<SezonFiyatiDto>('/api/admin/sezon-fiyatlari', payload);
    return data;
  },

  async updateSezonFiyati(id: number, payload: SezonFiyatiRequest): Promise<SezonFiyatiDto> {
    const { data } = await apiClient.put<SezonFiyatiDto>(
      `/api/admin/sezon-fiyatlari/${id}`,
      payload,
    );
    return data;
  },

  async deleteSezonFiyati(id: number): Promise<void> {
    await apiClient.delete(`/api/admin/sezon-fiyatlari/${id}`);
  },

  // D5: Ek Hizmetler
  async getEkHizmetler(): Promise<EkHizmetDto[]> {
    const { data } = await apiClient.get<EkHizmetDto[]>('/api/admin/ek-hizmetler');
    return data;
  },

  async createEkHizmet(payload: EkHizmetRequest): Promise<EkHizmetDto> {
    const { data } = await apiClient.post<EkHizmetDto>('/api/admin/ek-hizmetler', payload);
    return data;
  },

  async updateEkHizmet(id: number, payload: EkHizmetRequest): Promise<EkHizmetDto> {
    const { data } = await apiClient.put<EkHizmetDto>(`/api/admin/ek-hizmetler/${id}`, payload);
    return data;
  },

  async deleteEkHizmet(id: number): Promise<void> {
    await apiClient.delete(`/api/admin/ek-hizmetler/${id}`);
  },

  // D6: Personel
  async getPersonel(): Promise<PersonelDto[]> {
    const { data } = await apiClient.get<PersonelDto[]>('/api/admin/personel');
    return data;
  },

  async createPersonel(payload: PersonelRequest): Promise<PersonelDto> {
    const { data } = await apiClient.post<PersonelDto>('/api/admin/personel', payload);
    return data;
  },

  async updatePersonel(id: number, payload: PersonelRequest): Promise<PersonelDto> {
    const { data } = await apiClient.put<PersonelDto>(`/api/admin/personel/${id}`, payload);
    return data;
  },

  async deletePersonel(id: number): Promise<void> {
    await apiClient.delete(`/api/admin/personel/${id}`);
  },

  // D7: Aylık Rapor
  async getAylikRapor(yil: number): Promise<AylikRaporDto[]> {
    const { data } = await apiClient.get<AylikRaporDto[]>('/api/admin/raporlar/aylik', {
      params: { yil },
    });
    return data;
  },

  // D8: İşlem Logları
  async getIslemLoglari(params?: IslemLogParams): Promise<IslemLogDto[]> {
    const { data } = await apiClient.get<IslemLogDto[]>('/api/admin/islem-loglari', {
      params: {
        ...(params?.tablo ? { tablo: params.tablo } : {}),
        ...(params?.limit !== undefined ? { limit: params.limit } : {}),
      },
    });
    return data;
  },
};
