// Escola de teste, criada de novo no emulador antes de cada teste. Nunca toca no Firebase real.
import { readFileSync } from "node:fs";
import { after, before, beforeEach } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { setLogLevel } from "firebase/firestore";

// As recusas são esperadas, não é preciso escrevê-las no terminal.
setLogLevel("silent");

export const HORA = 3600000;
const agora = Date.now();
export const FUTURO = Math.ceil(agora / HORA) * HORA + 48 * HORA;
export const PASSADO = FUTURO - 96 * HORA;

export const permitido = assertSucceeds;
export const recusado = assertFails;

const PESSOAS = {
  diogo: { nome: "Diogo", role: "aluno", email: "diogo@escola.test", instrutorId: "rui" },
  ines: { nome: "Inês", role: "aluno", email: "ines@escola.test", instrutorId: "ana" },
  rui: { nome: "Rui", role: "instrutor", email: "rui@escola.test" },
  ana: { nome: "Ana", role: "instrutor", email: "ana@escola.test" },
  sofia: { nome: "Sofia", role: "secretaria", email: "sofia@escola.test" },
  marco: { nome: "Marco", role: "admin", email: "marco@escola.test" },
  tiago: { nome: "Tiago", role: "aluno", email: "tiago@escola.test", instrutorId: "rui", ativo: false },
};

export const definicoes = (quem, mudar = {}) => ({
  nome: "Escola de teste", minAulas: 30, minAvaliacoes: 3, mediaMinima: 4,
  horario: { 1: [9, 19], 2: [9, 19] }, duracaoAula: 60, maxSeguidas: 2,
  alteradoPor: quem, alteradoEm: agora, ...mudar,
});

export const aula = (id, alunoId, instrutorId, mudar = {}) => ({
  id, alunoId, instrutorId, data: PASSADO, duracaoMin: 60, avaliacoes: { 1: 4, 2: 3 },
  observacoes: "", criadoEm: agora, ...mudar,
});

export const marcacao = (alunoId, instrutorId, inicio, estado, criadaPor) => ({
  alunoId, instrutorId, inicio, duracaoMin: 60, estado, criadaPor, criadoEm: agora,
  ...(estado === "PROPOSTA" ? { expiraEm: agora + 24 * HORA } : {}),
});

export const convite = (role, criadoPor) => ({
  nome: "Pessoa Nova", role, criadoPor, criadoEm: agora, ...(role === "aluno" ? { instrutorId: "rui" } : {}),
});

export const exameCodigo = (alunoId, inicio, criadoPor) => ({ alunoId, tipo: "codigo", inicio, criadoPor, criadoEm: agora });

export const teorica = (instrutorId, inicio, blocos = 1) => ({
  instrutorId, inicio, blocos, tema: "Prioridades", presencas: [], criadoPor: "sofia", criadoEm: agora,
});

export const aviso = (tipo, inicio, criadoPor, quantas = 1) => ({
  tipo, alunoId: "diogo", instrutorId: "rui", inicio, quantas, criadoPor, criadoEm: agora,
});

// Marcar grava sempre a marcação e a ocupação do bloco ao mesmo tempo, como a app faz.
export function marcar(db, m) {
  const id = `${m.instrutorId}_${m.inicio}`;
  const lote = db.batch();
  lote.set(db.doc(`marcacoes/${id}`), m);
  lote.set(db.doc(`ocupacao/${id}`), {
    instrutorId: m.instrutorId, inicio: m.inicio, ...(m.expiraEm ? { expiraEm: m.expiraEm } : {}),
  });
  return lote.commit();
}

// Cancelar apaga a marcação e liberta o bloco. Com aviso, a outra pessoa fica a saber.
// O ID do aviso leva o criadoEm da marcação, para cada marcação só dar um.
export function cancelar(db, ids, aviso, avisoIds = [`${ids[0]}_${agora}`]) {
  const lote = db.batch();
  if (aviso) for (const id of avisoIds) lote.set(db.doc(`avisos/${id}`), aviso);
  for (const id of ids) {
    lote.delete(db.doc(`marcacoes/${id}`));
    lote.delete(db.doc(`ocupacao/${id}`));
  }
  return lote.commit();
}

// Registar uma aula grava também o resumo do aluno e as estatísticas do instrutor.
// Se veio da agenda, fecha também as marcações. Com [sem], falta um dos dois.
export function registar(db, a, { resumo = {}, estatisticas = {}, marcacoes = [], sem } = {}) {
  const soma = {}, contagem = {};
  for (const [k, nota] of Object.entries(a.avaliacoes)) { soma[k] = nota; contagem[k] = 1; }
  const lote = db.batch();
  lote.set(db.doc(`lessons/${a.id}`), a);
  if (sem !== "resumos") lote.set(db.doc(`resumos/${a.alunoId}`), {
    instrutorId: a.instrutorId, aulas: 1, ultimaAula: a.data, ultimaAulaId: a.id,
    pronto: false, competenciasProntas: 0, ...resumo,
  });
  if (sem !== "estatisticas") lote.set(db.doc(`estatisticas/${a.instrutorId}`), { aulas: 1, soma, contagem, ultimaAulaId: a.id, ...estatisticas });
  for (const id of marcacoes) lote.update(db.doc(`marcacoes/${id}`), { estado: "REALIZADA", lessonId: a.id });
  return lote.commit();
}

// Um exame prático ou uma teórica ocupam blocos seguidos da agenda do instrutor.
// [solto] é o número de um bloco que fica por ligar (0 é o primeiro).
export function marcarExame(db, inicio, blocos, solto) {
  const lote = db.batch();
  lote.set(db.doc(`exames/rui_${inicio}`), {
    alunoId: "diogo", instrutorId: "rui", tipo: "pratico", inicio, blocos, criadoPor: "sofia", criadoEm: agora,
  });
  for (let i = inicio; i < inicio + blocos * HORA; i += HORA) {
    const m = marcacao("diogo", "rui", i, "MARCADA", "sofia");
    const ligado = i !== inicio + solto * HORA;
    lote.set(db.doc(`marcacoes/rui_${i}`), ligado ? { ...m, exameId: `rui_${inicio}` } : m);
    lote.set(db.doc(`ocupacao/rui_${i}`), { instrutorId: "rui", inicio: i });
  }
  return lote.commit();
}

export function marcarTeorica(db, inicio, blocos, solto) {
  const id = `rui_${inicio}`;
  const lote = db.batch();
  lote.set(db.doc(`teoricas/${id}`), teorica("rui", inicio, blocos));
  for (let i = inicio; i < inicio + blocos * HORA; i += HORA) {
    if (i !== inicio + solto * HORA) lote.set(db.doc(`ocupacao/rui_${i}`), { instrutorId: "rui", inicio: i, teoricaId: id });
  }
  return lote.commit();
}

// Cancelar o exame ou a teórica liberta também os blocos. [solto] é um bloco que fica ocupado.
export function cancelarExame(db, inicio, blocos, solto) {
  const lote = db.batch();
  lote.delete(db.doc(`exames/rui_${inicio}`));
  for (let i = inicio; i < inicio + blocos * HORA; i += HORA) {
    if (i === inicio + solto * HORA) continue;
    lote.delete(db.doc(`marcacoes/rui_${i}`));
    lote.delete(db.doc(`ocupacao/rui_${i}`));
  }
  return lote.commit();
}

export function cancelarTeorica(db, inicio, blocos, solto) {
  const lote = db.batch();
  lote.delete(db.doc(`teoricas/rui_${inicio}`));
  for (let i = inicio; i < inicio + blocos * HORA; i += HORA) {
    if (i !== inicio + solto * HORA) lote.delete(db.doc(`ocupacao/rui_${i}`));
  }
  return lote.commit();
}

// Aceitar uma proposta: a marcação passa a MARCADA e o bloco deixa de ter prazo.
export function aceitarProposta(db, id) {
  const { expiraEm, ...m } = marcacao("diogo", "rui", FUTURO + HORA, "PROPOSTA", "rui");
  const lote = db.batch();
  lote.set(db.doc(`marcacoes/${id}`), { ...m, estado: "MARCADA" });
  lote.set(db.doc(`ocupacao/${id}`), { instrutorId: "rui", inicio: FUTURO + HORA });
  return lote.commit();
}

export const PEDIDO = `rui_${FUTURO}`;
export const PROPOSTA = `rui_${FUTURO + HORA}`;
export const MARCADA = `rui_${FUTURO + 2 * HORA}`;
export const CADUCADA = `rui_${FUTURO + 3 * HORA}`;
export const SEM_OCUPACAO = `rui_${FUTURO + 4 * HORA}`;
export const POR_REGISTAR = `rui_${PASSADO + HORA}`;
export const LIVRE = FUTURO + 5 * HORA;

async function criarEscola(db) {
  const lote = db.batch();
  const por = (caminho, dados) => lote.set(db.doc(caminho), dados);
  for (const [uid, p] of Object.entries(PESSOAS)) {
    por(`users/${uid}`, p);
    if (p.role === "aluno") por(`nomes/${uid}`, { nome: p.nome });
  }
  por("escola/definicoes", definicoes("marco"));
  por("lessons/aulaDiogo", aula("aulaDiogo", "diogo", "rui"));
  por("lessons/aulaInes", aula("aulaInes", "ines", "ana"));
  por("lessons/aulaTiago", aula("aulaTiago", "tiago", "rui"));
  por("resumos/ines", { instrutorId: "ana", aulas: 1, ultimaAula: PASSADO, ultimaAulaId: "aulaInes", pronto: false, competenciasProntas: 0 });
  for (const m of [
    marcacao("diogo", "rui", FUTURO, "PEDIDA", "diogo"),
    marcacao("diogo", "rui", FUTURO + HORA, "PROPOSTA", "rui"),
    marcacao("diogo", "rui", FUTURO + 2 * HORA, "MARCADA", "rui"),
    { ...marcacao("diogo", "rui", FUTURO + 3 * HORA, "PROPOSTA", "rui"), expiraEm: agora - HORA },
    marcacao("diogo", "rui", PASSADO + HORA, "MARCADA", "rui"),
    marcacao("ines", "ana", FUTURO, "MARCADA", "ana"),
  ]) {
    const id = `${m.instrutorId}_${m.inicio}`;
    por(`marcacoes/${id}`, m);
    por(`ocupacao/${id}`, { instrutorId: m.instrutorId, inicio: m.inicio, ...(m.expiraEm ? { expiraEm: m.expiraEm } : {}) });
  }
  por(`marcacoes/${SEM_OCUPACAO}`, marcacao("diogo", "rui", FUTURO + 4 * HORA, "PEDIDA", "diogo"));
  por("teoricas/ruiPassada", teorica("rui", PASSADO));
  por("teoricas/ruiFutura", teorica("rui", LIVRE + 3 * HORA));
  por("teoricas/anaPassada", teorica("ana", PASSADO));
  por("exames/passado", exameCodigo("diogo", PASSADO, "sofia"));
  por("exames/futuro", exameCodigo("diogo", FUTURO, "sofia"));
  por("convites/nova@escola.test", convite("aluno", "sofia"));
  por("convites/admin@escola.test", convite("admin", "marco"));
  por("ativacoes/ABCD2345", { email: "codigo@escola.test", ...convite("aluno", "sofia") });
  por("ativacoes/ADMN2345", { email: "chefe@escola.test", ...convite("admin", "marco") });
  await lote.commit();
}

// Prepara o emulador para um ficheiro de testes. Cada ficheiro usa um projeto só seu.
export function preparar(nome) {
  let ambiente;
  before(async () => {
    ambiente = await initializeTestEnvironment({
      projectId: `demo-${nome}`,
      firestore: { rules: readFileSync(new URL("../../firestore.rules", import.meta.url), "utf8") },
    });
  });
  beforeEach(async () => {
    await ambiente.clearFirestore();
    await ambiente.withSecurityRulesDisabled((c) => criarEscola(c.firestore()));
  });
  after(() => ambiente.cleanup());

  return {
    entrar: (uid, email = PESSOAS[uid]?.email, verificado = true) =>
      ambiente.authenticatedContext(uid, { email, email_verified: verificado }).firestore(),
    semSessao: () => ambiente.unauthenticatedContext().firestore(),
  };
}
