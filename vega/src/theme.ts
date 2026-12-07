import {Dimensions} from 'react-native';

/**
 * Layout de referencia: 1920x1080 (mesmo desenho do app LG webOS).
 *
 * O Vega desenha o conteudo em 960x540 dp (1080p a 2x). Por isso a escala
 * correta nos aparelhos Vega e 0,5. O piso antigo de 0,85 aumentava tudo em
 * 70% e fazia paineis e cartoes estourarem a tela. A escala agora e exata.
 */
const window = Dimensions.get('window');

export const screenWidth = window.width;
export const screenHeight = window.height;

// Usa a menor das duas razoes para nao estourar nem na largura nem na altura.
const ratio = Math.min(screenWidth / 1920, screenHeight / 1080);
export const scale = Math.max(0.3, Math.min(2, ratio));

/** Converte medida do desenho (1920x1080) para a TV atual. */
export const s = (px: number): number => Math.round(px * scale);

/**
 * Fonte proporcional, exatamente na mesma razao do desenho. O piso antigo de
 * 9dp inflava as fontes pequenas (11 a 17 do desenho) em ate 64% e era o que
 * fazia rotulos e legendas passarem das bordas dos paineis.
 */
export const f = (px: number): number => Math.max(1, Math.round(px * scale));

/** Paleta unica: identidade visual do app LG, portada para a Vega. */
export const colors = {
  bg: '#0B0F0C',
  bgSoft: '#121A14',
  panel: '#121A14',
  panelSoft: '#1B261E',
  line: '#2E4A36',
  text: '#E6F2E9',
  textSoft: '#A8C2B0',
  textDim: '#6F8A77',
  accent: '#00E676',
  accentSoft: '#1B7F66',
  focus: '#FFFFFF',
  focusRing: '#00E676',
  danger: '#FF6B6B',
  gold: '#FFC857',
};

export const space = {
  xs: s(6),
  sm: s(10),
  md: s(16),
  lg: s(24),
  xl: s(36),
  xxl: s(56),
};

export const radius = {
  sm: s(8),
  md: s(14),
  lg: s(20),
  pill: 999,
};
