// Funções de apoio do painel: competências, regra "pronto para exame", horário e formatação.
// A regra é a mesma da app Android (ExamReadiness.kt), reescrita em JavaScript.

export const COMPETENCIAS = [
  [1, "Verificações antes de arrancar"],
  [2, "Arranque e paragem"],
  [3, "Mudanças de velocidade"],
  [4, "Posição na via e direção"],
  [5, "Cruzamentos e prioridades"],
  [6, "Rotundas"],
  [7, "Sinalização e semáforos"],
  [8, "Mudança de direção e de faixa"],
  [9, "Arranque em subida"],
  [10, "Estacionamento"],
  [11, "Marcha-atrás"],
  [12, "Condução em via rápida"],
].map(([id, nome]) => ({ id, nome }));

export const MIN_AULAS = 30;
export const MIN_AVALIACOES = 2;
export const ULTIMAS_AVALIACOES = 3;
export const MEDIA_MINIMA = 4;

/** Regra "pronto para exame" (igual à da app). aulas: [{ data, avaliacoes: { "6": 4 } }] */
export function avaliarProntidao(aulas, minAulas = MIN_AULAS) {
  const ordenadas = [...aulas].sort((a, b) => a.data - b.data || (a.criadoEm ?? 0) - (b.criadoEm ?? 0));
  const competencias = COMPETENCIAS.map((c) => {
    const notas = ordenadas
      .map((a) => a.avaliacoes?.[String(c.id)])
      .filter((n) => Number.isInteger(n) && n >= 1 && n <= 5);
    const ultimas = notas.slice(-ULTIMAS_AVALIACOES);
    const media = ultimas.length ? ultimas.reduce((s, n) => s + n, 0) / ultimas.length : null;
    const cumpre = notas.length >= MIN_AVALIACOES && media !== null && media >= MEDIA_MINIMA;
    return { competencia: c, avaliacoes: notas.length, media, cumpre, notas };
  });

  const faltas = [];
  const emFalta = Math.max(0, minAulas - aulas.length);
  if (emFalta === 1) faltas.push("Falta 1 aula");
  if (emFalta > 1) faltas.push(`Faltam ${emFalta} aulas`);
  for (const e of competencias) {
    if (e.avaliacoes === 0) faltas.push(`${e.competencia.nome}: ainda não avaliada`);
    else if (e.avaliacoes < MIN_AVALIACOES) faltas.push(`${e.competencia.nome}: avaliada ${e.avaliacoes} vez (mínimo ${MIN_AVALIACOES})`);
    else if (!e.cumpre) faltas.push(`${e.competencia.nome}: média ${formatarMedia(e.media)}`);
  }
  return { pronto: faltas.length === 0, aulasFeitas: aulas.length, minAulas, competencias, faltas };
}

/** 3.666 -> "3,7" */
export function formatarMedia(media) {
  if (media === null || media === undefined) return "-";
  const decimas = Math.round(media * 10);
  return `${Math.floor(decimas / 10)},${decimas % 10}`;
}

// Horário da escola (igual ao da app): seg a sex 9h-19h, sábado 9h-13h, blocos de 1 hora.
export function horasDoDia(data) {
  const d = data.getDay(); // 0 = domingo
  if (d === 0) return [];
  if (d === 6) return [9, 10, 11, 12];
  return [9, 10, 11, 12, 13, 14, 15, 16, 17, 18];
}

/** Início do bloco em epoch millis, na hora de Portugal (o browser da escola está em Portugal). */
export function inicioDoBloco(data, hora) {
  const d = new Date(data);
  d.setHours(hora, 0, 0, 0);
  return d.getTime();
}

/** Segunda-feira da semana de [data], às 00:00. */
export function inicioDaSemana(data) {
  const d = new Date(data);
  d.setHours(0, 0, 0, 0);
  const dia = (d.getDay() + 6) % 7; // 0 = segunda
  d.setDate(d.getDate() - dia);
  return d;
}

export function maisDias(data, n) {
  const d = new Date(data);
  d.setDate(d.getDate() + n);
  return d;
}

const DIAS = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];
const MESES = ["jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"];

/** "Seg, 30 nov" */
export function dataCurta(ms) {
  const d = new Date(ms);
  return `${DIAS[d.getDay()]}, ${d.getDate()} ${MESES[d.getMonth()]}`;
}

/** "Seg, 30 nov, 10:00" */
export function dataEHora(ms) {
  const d = new Date(ms);
  return `${dataCurta(ms)}, ${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
}

export function nomeDia(data) {
  return DIAS[data.getDay()];
}

export function diaEMes(data) {
  return `${data.getDate()} ${MESES[data.getMonth()]}`;
}

/** Texto seguro para pôr no HTML (evita que nomes ou observações sejam interpretados como código). */
export function esc(texto) {
  return String(texto ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}

export function iniciais(nome) {
  const partes = String(nome ?? "").trim().split(/\s+/).filter(Boolean);
  if (!partes.length) return "?";
  return (partes[0][0] + (partes.length > 1 ? partes[partes.length - 1][0] : "")).toUpperCase();
}

export const DIA_MS = 86_400_000;
