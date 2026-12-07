import {REQUEST_HEADERS, fetchTimed, lastFetchError} from './media';
import type {Category, Entry, Kind, SourceConfig} from '../types';

/** Motivo curto para o cliente entender o que falhou. */
function networkReason(): string {
  const reason = lastFetchError();
  if (!reason) {
    return 'sem resposta do servidor';
  }
  if (/abort|timeout/i.test(reason)) {
    return 'tempo esgotado';
  }
  return reason;
}

/** Aceita host puro, URL com barra no fim ou com /player_api.php. */
export function normalizeBase(raw: string): string {
  let base = String(raw || '').trim();
  if (!base) {
    return '';
  }
  if (!/^https?:\/\//i.test(base)) {
    base = 'http://' + base;
  }
  base = base.split('?')[0].split('#')[0].replace(/\/+$/, '');
  const suffixes = ['/player_api.php', '/get.php', '/panel_api.php', '/xmltv.php'];
  const lower = base.toLowerCase();
  for (const suffix of suffixes) {
    if (lower.endsWith(suffix)) {
      base = base.slice(0, base.length - suffix.length);
      break;
    }
  }
  return base.replace(/\/+$/, '');
}

/**
 * Base que realmente respondeu, por servidor. Igual ao Fire OS: quando o
 * link vem em https mas o servidor so aceita http, a base corrigida passa a
 * valer para categorias, pastas, episodios e para as URLs de video.
 */
const workingBases = new Map<string, string>();

function baseFor(source: SourceConfig): string {
  const base = normalizeBase(source.baseUrl || '');
  return workingBases.get(base) || base;
}

function toHttp(url: string): string {
  return url.replace(/^https:/i, 'http:');
}

function apiUrl(source: SourceConfig, params: Record<string, string>): string {
  const base = baseFor(source);
  const query = [
    'username=' + encodeURIComponent(source.username || ''),
    'password=' + encodeURIComponent(source.password || ''),
  ];
  for (const key of Object.keys(params)) {
    query.push(encodeURIComponent(key) + '=' + encodeURIComponent(params[key]));
  }
  return base + '/player_api.php?' + query.join('&');
}

/**
 * Busca JSON com tempo limite generoso (listas grandes demoram) e queda para
 * http quando o certificado https do servidor falha. A base que funcionou
 * fica memorizada e e usada nas proximas chamadas.
 */
async function getJSON<T>(url: string, source: SourceConfig): Promise<T> {
  let response = await fetchTimed(url, {headers: REQUEST_HEADERS}, 30000);
  if (!response || !response.ok) {
    if (/^https:/i.test(url)) {
      const fallback = await fetchTimed(
        toHttp(url),
        {headers: REQUEST_HEADERS},
        30000,
      );
      if (fallback && fallback.ok) {
        response = fallback;
        const base = normalizeBase(source.baseUrl || '');
        if (base) {
          workingBases.set(base, toHttp(base));
        }
      }
    }
  }
  if (!response || !response.ok) {
    throw new Error(
      response ? 'HTTP ' + response.status : 'Rede: ' + networkReason(),
    );
  }
  try {
    return (await response.json()) as T;
  } catch {
    throw new Error('Resposta invalida do servidor');
  }
}

/** Aceita array puro ou objetos com a lista em "categories"/"items"/"data". */
function parseList<T>(data: unknown): T[] {
  if (Array.isArray(data)) {
    return data as T[];
  }
  if (data && typeof data === 'object') {
    const object = data as Record<string, unknown>;
    for (const key of ['categories', 'items', 'data']) {
      if (Array.isArray(object[key])) {
        return object[key] as T[];
      }
    }
    for (const value of Object.values(object)) {
      if (Array.isArray(value)) {
        return value as T[];
      }
    }
  }
  return [];
}

function cleanId(value: unknown): string {
  const id = value == null ? '' : String(value).trim();
  return id === 'undefined' || id === 'null' ? '' : id;
}

type RawCategory = {
  category_id?: string | number;
  category_name?: string;
};

type RawStream = {
  stream_id?: string | number;
  series_id?: string | number;
  name?: string;
  title?: string;
  stream_icon?: string;
  cover?: string;
  category_id?: string | number;
  rating?: string | number;
  container_extension?: string;
  year?: string | number;
  num?: string | number;
};

const ACTIONS: Record<Kind, {categories: string; items: string}> = {
  LIVE: {
    categories: 'get_live_categories',
    items: 'get_live_streams',
  },
  VOD: {
    categories: 'get_vod_categories',
    items: 'get_vod_streams',
  },
  SERIES: {
    categories: 'get_series_categories',
    items: 'get_series',
  },
};

function toEntry(raw: RawStream, kind: Kind, categoryName?: string): Entry | null {
  const id = cleanId(
    kind === 'SERIES' ? raw.series_id ?? raw.stream_id : raw.stream_id ?? raw.series_id,
  );
  if (!id) {
    return null;
  }
  const ratingValue = Number(raw.rating);
  const yearValue = Number(raw.year);
  return {
    id,
    name: String(raw.name || raw.title || 'Sem nome'),
    kind,
    logo: String(raw.stream_icon || raw.cover || ''),
    categoryId: raw.category_id != null ? String(raw.category_id) : undefined,
    category: categoryName,
    rating: Number.isFinite(ratingValue) ? ratingValue : undefined,
    year: Number.isFinite(yearValue) && yearValue > 0 ? yearValue : undefined,
    ext: raw.container_extension ? String(raw.container_extension) : undefined,
  };
}

export async function categories(
  source: SourceConfig,
  kind: Kind,
): Promise<Category[]> {
  const data = await getJSON<unknown>(
    apiUrl(source, {action: ACTIONS[kind].categories}),
    source,
  );
  const list = parseList<RawCategory>(data);
  const out: Category[] = [];
  for (const raw of list) {
    const id = cleanId(raw.category_id);
    if (!id) {
      continue;
    }
    out.push({id, name: String(raw.category_name || 'Sem nome')});
  }
  return out;
}

export async function items(
  source: SourceConfig,
  kind: Kind,
  categoryId: string,
): Promise<Entry[]> {
  const params: Record<string, string> = {action: ACTIONS[kind].items};
  if (categoryId) {
    params.category_id = categoryId;
  }
  const data = await getJSON<unknown>(apiUrl(source, params), source);
  const list = parseList<RawStream>(data);
  const out: Entry[] = [];
  for (const raw of list) {
    const entry = toEntry(raw, kind);
    if (entry) {
      out.push(entry);
    }
  }
  return out;
}

/** Todos os itens da aba, usado pela busca global e por Favoritos. */
export async function allItems(
  source: SourceConfig,
  kind: Kind,
): Promise<Entry[]> {
  return items(source, kind, '');
}

export function playUrl(source: SourceConfig, entry: Entry): string {
  if (entry.url) {
    return entry.url;
  }
  const base = baseFor(source);
  const user = encodeURIComponent(source.username || '');
  const pass = encodeURIComponent(source.password || '');
  if (!base || !user || !pass) {
    return '';
  }
  const id = encodeURIComponent(entry.id);
  if (entry.kind === 'LIVE') {
    // HLS e o formato que o player da Vega reproduz com mais estabilidade.
    return base + '/live/' + user + '/' + pass + '/' + id + '.m3u8';
  }
  const ext = entry.ext || 'mp4';
  if (entry.kind === 'SERIES') {
    // Uma serie inteira nao tem URL direta: so o episodio (seriesId) tem.
    if (!entry.seriesId) {
      return '';
    }
    return base + '/series/' + user + '/' + pass + '/' + id + '.' + ext;
  }
  return base + '/movie/' + user + '/' + pass + '/' + id + '.' + ext;
}

type RawEpisode = {
  id?: string | number;
  episode_num?: string | number;
  title?: string;
  container_extension?: string;
  season?: string | number;
  info?: {
    name?: string;
    plot?: string;
    movie_image?: string;
    duration_secs?: string | number;
  };
};

type RawSeriesInfo = {
  episodes?: Record<string, RawEpisode[]> | RawEpisode[];
  info?: {name?: string; plot?: string; cover?: string};
};

/**
 * Episodios de uma serie, achatados em uma lista unica e ordenados por
 * temporada/numero. Aceita o formato novo (objeto por temporada) e o antigo
 * (array unico), como o cliente do Fire OS.
 */
export async function seriesEpisodes(
  source: SourceConfig,
  series: Entry,
): Promise<Entry[]> {
  const data = await getJSON<RawSeriesInfo>(
    apiUrl(source, {action: 'get_series_info', series_id: series.id}),
    source,
  );
  const rawEpisodes = data?.episodes;
  const flat: Array<{season: number; number: number; entry: Entry}> = [];

  const addEpisodes = (list: RawEpisode[], seasonFromKey?: number) => {
    for (const episode of list || []) {
      const id = cleanId(episode.id);
      if (!id) {
        continue;
      }
      const season = Number(episode.season ?? seasonFromKey ?? 1);
      const number = Number(episode.episode_num ?? 0);
      const title =
        String(episode.info?.name || '').trim() ||
        String(episode.title || '').trim() ||
        'Episodio ' + (number || '?');
      flat.push({
        season: Number.isFinite(season) && season > 0 ? season : 1,
        number: Number.isFinite(number) && number > 0 ? number : 0,
        entry: {
          id,
          name: number > 0 ? number + '. ' + title : title,
          kind: 'SERIES',
          logo: episode.info?.movie_image || series.logo,
          plot: episode.info?.plot || '',
          ext: episode.container_extension || 'mp4',
          categoryId: series.id,
          category: 'Temporada ' + (Number.isFinite(season) && season > 0 ? season : 1),
          seriesId: series.id,
        },
      });
    }
  };

  if (Array.isArray(rawEpisodes)) {
    addEpisodes(rawEpisodes);
  } else if (rawEpisodes && typeof rawEpisodes === 'object') {
    for (const key of Object.keys(rawEpisodes)) {
      const season = Number(key);
      addEpisodes(
        rawEpisodes[key],
        Number.isFinite(season) && season > 0 ? season : undefined,
      );
    }
  }

  flat.sort((a, b) => a.season - b.season || a.number - b.number);
  return flat.map(item => item.entry);
}
