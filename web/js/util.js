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

export const ULTIMAS_AVALIACOES = 3;

/**
 * Definições da escola por omissão (iguais às da app). O admin muda-as na página Escola.
 * horario: dia da semana (1 = segunda ... 7 = domingo) -> [abre, fecha]. Um dia que falta está fechado.
 */
export const DEFINICOES_PADRAO = Object.freeze({
  nome: "",
  minAulas: 30,
  minAvaliacoes: 2,
  mediaMinima: 4,
  horario: { 1: [9, 19], 2: [9, 19], 3: [9, 19], 4: [9, 19], 5: [9, 19], 6: [9, 13] },
  duracaoAula: 60, // minutos de uma aula
  minTeoricas: 28, // aulas teóricas para ir ao exame de código
  teoricasPorHora: false, // uma teórica de 2 horas conta como 1 aula (false) ou 2 (true)
  maxSeguidas: 3, // até 3 aulas seguidas, que contam como 3 aulas
  prazoProposta: 24, // horas que o aluno tem para responder a uma proposta
});

/** Proposta a que o aluno não respondeu a tempo: deixa de contar e o bloco fica livre. */
export const caducou = (m, agora = Date.now()) => m.estado === "PROPOSTA" && (m.expiraEm ?? 0) <= agora;

/** Um bloco está livre se não tem ocupação, ou se a ocupação é de uma proposta caducada. */
export const ocupacaoLivre = (snap, agora = Date.now()) => !snap.exists() || (snap.data().expiraEm ?? Infinity) <= agora;

/** Regra "pronto para exame" (igual à da app). aulas: [{ data, avaliacoes: { "6": 4 } }] */
export function avaliarProntidao(aulas, definicoes = DEFINICOES_PADRAO) {
  const { minAulas, minAvaliacoes, mediaMinima } = definicoes;
  const ordenadas = [...aulas].sort((a, b) => a.data - b.data || (a.criadoEm ?? 0) - (b.criadoEm ?? 0));
  const competencias = COMPETENCIAS.map((c) => {
    const notas = ordenadas
      .map((a) => a.avaliacoes?.[String(c.id)])
      .filter((n) => Number.isInteger(n) && n >= 1 && n <= 5);
    const ultimas = notas.slice(-ULTIMAS_AVALIACOES);
    const media = ultimas.length ? ultimas.reduce((s, n) => s + n, 0) / ultimas.length : null;
    const cumpre = notas.length >= minAvaliacoes && media !== null && media >= mediaMinima;
    return { competencia: c, avaliacoes: notas.length, media, cumpre, notas };
  });

  const faltas = [];
  // Aulas seguidas contam todas: um registo de 2 aulas conta 2.
  const feitas = aulas.reduce((s, a) => s + (a.numeroAulas ?? 1), 0);
  const emFalta = Math.max(0, minAulas - feitas);
  if (emFalta === 1) faltas.push("Falta 1 aula");
  if (emFalta > 1) faltas.push(`Faltam ${emFalta} aulas`);
  for (const e of competencias) {
    if (e.avaliacoes === 0) faltas.push(`${e.competencia.nome}: ainda não avaliada`);
    else if (e.avaliacoes < minAvaliacoes) faltas.push(`${e.competencia.nome}: avaliada ${e.avaliacoes} ${e.avaliacoes === 1 ? "vez" : "vezes"} (mínimo ${minAvaliacoes})`);
    else if (!e.cumpre) faltas.push(`${e.competencia.nome}: média ${formatarMedia(e.media)}`);
  }
  return { pronto: faltas.length === 0, aulasFeitas: feitas, minAulas, competencias, faltas };
}

/** 3.666 -> "3,7" */
export function formatarMedia(media) {
  if (media === null || media === undefined) return "-";
  const decimas = Math.round(media * 10);
  return `${Math.floor(decimas / 10)},${decimas % 10}`;
}

/** Horas de início dos blocos de 1 hora de um dia, segundo o horário da escola. */
export function horasDoDia(data, horario = DEFINICOES_PADRAO.horario) {
  const dia = data.getDay() === 0 ? 7 : data.getDay(); // 1 = segunda ... 7 = domingo
  const h = horario[dia];
  if (!h) return [];
  return Array.from({ length: h[1] - h[0] }, (_, i) => h[0] + i);
}

/** Todas as horas em que a escola abre em algum dia (para as linhas do calendário). */
export function horasDaSemana(horario = DEFINICOES_PADRAO.horario) {
  const dias = Object.values(horario);
  if (dias.length === 0) return [];
  const abre = Math.min(...dias.map((h) => h[0]));
  const fecha = Math.max(...dias.map((h) => h[1]));
  return Array.from({ length: fecha - abre }, (_, i) => abre + i);
}

/** Blocos de 1 hora numa semana (54 no horário por omissão). */
export function blocosPorSemana(horario = DEFINICOES_PADRAO.horario) {
  return Object.values(horario).reduce((s, h) => s + (h[1] - h[0]), 0);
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

/** Data de um campo de data (AAAA-MM-DD) na hora local. */
export function lerDia(valor) {
  const [a, m, d] = valor.split("-").map(Number);
  return new Date(a, m - 1, d);
}

/** Date -> "AAAA-MM-DD", para os campos de data. */
export function dataIso(d) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

export function maisDias(data, n) {
  const d = new Date(data);
  d.setDate(d.getDate() + n);
  return d;
}

const DIAS = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];
const MESES = ["jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"];

/** "Seg, 30 nov", com o ano quando não é o atual */
export function dataCurta(ms) {
  const d = new Date(ms);
  return `${DIAS[d.getDay()]}, ${diaEMes(d)}`;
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
  const ano = data.getFullYear() === new Date().getFullYear() ? "" : ` ${data.getFullYear()}`;
  return `${data.getDate()} ${MESES[data.getMonth()]}${ano}`;
}

/** Último dia em que se pode marcar: as regras aceitam até 2 anos à frente. */
export const ultimoDia = () => dataIso(maisDias(new Date(), 729));

/** "José" e "jose" ficam iguais, para procurar sem acentos. */
export const semAcentos = (texto) => String(texto ?? "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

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

/** No exame de código (30 perguntas), passa quem tem até 3 respostas erradas. */
export const MAX_ERRADAS = 3;

/**
 * Aulas seguidas: as marcações do mesmo aluno, instrutor e estado em blocos encostados a [m],
 * por ordem (a própria [m] incluída). Propostas só com o mesmo prazo. Mais de 3 seguidas dividem-se em
 * grupos de 3, o limite das regras. Igual ao grupoSeguido da app.
 */
export function grupoSeguido(m, todas) {
  const porInicio = new Map(todas
    .filter((x) => x.alunoId === m.alunoId && x.instrutorId === m.instrutorId && x.estado === m.estado
      && (x.exameId ?? null) === (m.exameId ?? null) && (x.expiraEm ?? null) === (m.expiraEm ?? null))
    .map((x) => [x.inicio, x]));
  let primeiro = m.inicio;
  while (porInicio.has(primeiro - 3_600_000)) primeiro -= 3_600_000;
  const grupo = [];
  for (let i = primeiro; porInicio.has(i); i += 3_600_000) grupo.push(porInicio.get(i));
  const k = Math.floor(grupo.findIndex((x) => x.inicio === m.inicio) / 3) * 3;
  return grupo.slice(k, k + 3);
}
