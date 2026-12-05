import type {Entry} from '../types';

/**
 * Conteudo de demonstracao: filmes curtos de dominio publico / amostras
 * publicas de video. Serve para o cliente (e a loja) testar o player sem
 * nenhuma lista ou credencial.
 *
 * As fontes antigas (commondatastorage.googleapis.com) passaram a responder
 * 403 em 2026. As fontes abaixo foram testadas com Range (HTTP 206) e
 * aceitam reproducao direta. Ha mais de um servidor para o teste nao
 * depender de um unico site.
 */
function movie(
  id: string,
  name: string,
  url: string,
  plot: string,
): Entry {
  return {
    id,
    name,
    kind: 'VOD',
    categoryId: 'demo-filmes',
    category: 'Filmes de demonstracao',
    plot,
    url,
    ext: 'mp4',
  };
}

export const demoItems: Entry[] = [
  movie(
    'demo-bunny',
    'Big Buck Bunny',
    'https://media.w3.org/2010/05/bunny/movie.mp4',
    'Curta de animacao de dominio publico usado para testar reproducao.',
  ),
  movie(
    'demo-sintel',
    'Sintel',
    'https://media.w3.org/2010/05/sintel/trailer.mp4',
    'Curta de animacao de dominio publico usado para testar reproducao.',
  ),
  movie(
    'demo-bunny-trailer',
    'Big Buck Bunny (trailer)',
    'https://media.w3.org/2010/05/bunny/trailer.mp4',
    'Trailer de animacao de dominio publico.',
  ),
  movie(
    'demo-flower',
    'Flor (amostra MDN)',
    'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4',
    'Amostra publica de video em alta definicao.',
  ),
  movie(
    'demo-jellyfish',
    'Agua-viva (amostra 720p)',
    'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4',
    'Amostra publica de video em 720p.',
  ),
  movie(
    'demo-sintel-10s',
    'Sintel (amostra 720p)',
    'https://test-videos.co.uk/vids/sintel/mp4/h264/720/Sintel_720_10s_1MB.mp4',
    'Amostra publica de video em 720p.',
  ),
];

export const demoLive: Entry[] = [
  {
    id: 'demo-hls',
    name: 'Transmissao de teste (HLS)',
    kind: 'LIVE',
    categoryId: 'demo-ao-vivo',
    category: 'Ao vivo de demonstracao',
    url: 'https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8',
  },
  {
    id: 'demo-apple',
    name: 'Amostra ao vivo (Apple HLS)',
    kind: 'LIVE',
    categoryId: 'demo-ao-vivo',
    category: 'Ao vivo de demonstracao',
    url: 'https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8',
  },
];
