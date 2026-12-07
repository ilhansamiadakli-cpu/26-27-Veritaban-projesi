import { apiClient } from './client';
import type {
  FiyatDto,
  GecmisKonaklamaDto,
  MusaitOdaDto,
  OdaTipiDto,
  RezervasyonDto,
  RezervasyonOlusturRequest,
} from './types';

export interface MusaitOdaParams {
  giris: string;
  cikis: string;
  odaTipiId?: number;
  kisi?: number;
}

export const misafirApi = {
  async getOdaTipleri(): Promise<OdaTipiDto[]> {
    const { data } = await apiClient.get<OdaTipiDto[]>('/api/oda-tipleri');
    return data;
  },

  async getMusaitOdalar(params: MusaitOdaParams): Promise<MusaitOdaDto[]> {
    const { data } = await apiClient.get<MusaitOdaDto[]>('/api/odalar/musait', {
      params: {
        giris: params.giris,
        cikis: params.cikis,
        ...(params.odaTipiId !== undefined ? { odaTipiId: params.odaTipiId } : {}),
        ...(params.kisi !== undefined ? { kisi: params.kisi } : {}),
      },
    });
    return data;
  },

  async getOdaFiyat(odaId: number, giris: string, cikis: string): Promise<FiyatDto> {
    const { data } = await apiClient.get<FiyatDto>(`/api/odalar/${odaId}/fiyat`, {
      params: { giris, cikis },
    });
    return data;
  },

  async createRezervasyon(payload: RezervasyonOlusturRequest): Promise<RezervasyonDto> {
    const { data } = await apiClient.post<RezervasyonDto>('/api/rezervasyonlar', payload);
    return data;
  },

  async getBenimRezervasyonlarim(): Promise<RezervasyonDto[]> {
    const { data } = await apiClient.get<RezervasyonDto[]>('/api/rezervasyonlar/benim');
    return data;
  },

  async cancelRezervasyon(id: number): Promise<RezervasyonDto> {
    const { data } = await apiClient.put<RezervasyonDto>(`/api/rezervasyonlar/${id}/iptal`);
    return data;
  },

  async getGecmisKonaklamalar(): Promise<GecmisKonaklamaDto[]> {
    const { data } = await apiClient.get<GecmisKonaklamaDto[]>('/api/konaklamalar/gecmis');
    return data;
  },
};
