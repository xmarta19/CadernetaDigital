// Escritas no Firestore feitas pelo painel. As regras do Firestore validam tudo de novo no servidor.
import { db, doc, collection, getDocsFromServer, runTransaction } from "./firebase.js";
import { dados, definicoes, mesmaPessoa, SEM_NOME } from "./app.js";
import { MAX_ERRADAS, ocupacaoLivre, avaliarProntidao } from "./util.js";
export { grupoSeguido } from "./util.js";

const idMarcacao = (instrutorId, inicio) => `${instrutorId}_${inicio}`;

const HORA_MS = 3_600_000;
const LIMITE_MS = 15_000;

/** Espera por [promessa] no máximo 15 segundos. Depois lança "demorou" e chama [desistir]. */
function comLimite(promessa, desistir) {
  let relogio;
  const limite = new Promise((_, falhar) => {
    relogio = setTimeout(() => { desistir?.(); falhar(new Error("demorou")); }, LIMITE_MS);
  });
  return Promise.race([promessa, limite]).finally(() => clearTimeout(relogio));
}

/**
 * Todas as escritas passam por aqui. Numa transação, sem rede falha em poucos segundos;
 * as escritas normais ficavam em fila, pareciam feitas e perdiam-se ao recarregar.
 * Se a rede ficar pendurada, desiste: o que ainda não foi enviado já não segue.
 */
export function gravar(escrever) {
  const aindaEu = mesmaPessoa();
  let desistiu = false;
  const continuar = () => { if (desistiu || !aindaEu()) throw new Error("demorou"); };
  const tentar = () => runTransaction(db, async (t) => {
    continuar();
    const r = await escrever(t);
    continuar();
    return r;
  }, { maxAttempts: 3 });
  // Se um bloco foi ocupado a meio, as regras recusam. À segunda, a leitura já diz o que mudou.
  const feita = tentar().catch((e) => {
    if (e?.code !== "permission-denied") throw e;
    return tentar();
  });
  return comLimite(feita, () => { desistiu = true; });
}

/** Marcações com estes ids, como se veem no painel (as propostas caducadas também). Se faltar alguma, já mudou. */
function vistasDe(ids) {
  const vistas = ids.map((id) => [...dados.marcacoes, ...dados.semResposta].find((m) => m.id === id));
  if (vistas.includes(undefined)) throw new Error("mudou");
  return vistas;
}

/** Confere que as marcações ainda são as que se veem no painel. */
async function conferir(t, vistas) {
  for (const m of vistas) {
    const atual = (await t.get(doc(db, "marcacoes", m.id))).data();
    if (atual?.estado !== m.estado || atual.criadoEm !== m.criadoEm) throw new Error("mudou");
  }
}

/** Lê o exame ou a teórica que se vai cancelar: já pode ter sido cancelado, ou ter resultado ou presenças. */
async function conferirPorCancelar(t, ref, visto) {
  const atual = (await t.get(ref)).data();
  if (!atual || atual.criadoEm !== visto.criadoEm || atual.resultado || atual.presencas?.length) throw new Error("mudou");
}

/** Muda um documento que ainda está como se vê no painel. */
function mudar(ref, visto, campos) {
  return gravar(async (t) => {
    const atual = (await t.get(ref)).data();
    if (!atual || atual.criadoEm !== visto.criadoEm || atual.resultadoEm !== visto.resultadoEm) throw new Error("mudou");
    t.update(ref, campos);
  });
}

function aindaNaoPassou(inicio) {
  if (inicio <= Date.now()) throw new Error("passou");
}

/**
 * Marca uma aula, ou [quantas] aulas seguidas. Com [proposta], o aluno tem de aceitar na app
 * até ao prazo da escola (ou até à aula, se for antes). Numa transação: se algum dos blocos
 * já estiver ocupado, não marca nenhum.
 */
export async function marcar(alunoId, instrutorId, inicio, quantas = 1, proposta = false) {
  const inicios = Array.from({ length: quantas }, (_, k) => inicio + k * HORA_MS);
  const agora = Date.now();
  const expiraEm = Math.min(inicio, agora + definicoes().prazoProposta * HORA_MS);
  aindaNaoPassou(inicio);
  await gravar(async (t) => {
    for (const i of inicios) {
      if (!ocupacaoLivre(await t.get(doc(db, "ocupacao", idMarcacao(instrutorId, i))), agora)) throw new Error("ocupado");
    }
    for (const i of inicios) {
      const id = idMarcacao(instrutorId, i);
      t.set(doc(db, "marcacoes", id), {
        alunoId, instrutorId, inicio: i, duracaoMin: 60, estado: proposta ? "PROPOSTA" : "MARCADA",
        criadaPor: dados.eu.uid, criadoEm: agora, ...(proposta ? { expiraEm } : {}),
      });
      t.set(doc(db, "ocupacao", id), { instrutorId, inicio: i, ...(proposta ? { expiraEm } : {}) });
    }
  });
}

/**
 * Marca um exame prático: o exame e os [blocos] da agenda do instrutor que ele ocupa, numa transação.
 * Se algum bloco já estiver ocupado, não marca nada.
 */
export async function marcarExame(alunoId, instrutorId, inicio, blocos) {
  const exameId = idMarcacao(instrutorId, inicio);
  const inicios = Array.from({ length: blocos }, (_, k) => inicio + k * HORA_MS);
  const agora = Date.now();
  aindaNaoPassou(inicio);
  await gravar(async (t) => {
    for (const i of inicios) {
      if (!ocupacaoLivre(await t.get(doc(db, "ocupacao", idMarcacao(instrutorId, i))))) throw new Error("ocupado");
    }
    t.set(doc(db, "exames", exameId), {
      alunoId, instrutorId, tipo: "pratico", inicio, blocos, criadoPor: dados.eu.uid, criadoEm: agora,
    });
    for (const i of inicios) {
      const id = idMarcacao(instrutorId, i);
      t.set(doc(db, "marcacoes", id), {
        alunoId, instrutorId, inicio: i, duracaoMin: 60, estado: "MARCADA",
        criadaPor: dados.eu.uid, criadoEm: agora, exameId,
      });
      t.set(doc(db, "ocupacao", id), { instrutorId, inicio: i });
    }
  });
}

/** Cancela um exame sem resultado e liberta os blocos que ocupava. */
export function cancelarExame(exame) {
  const ref = doc(db, "exames", exame.id);
  return gravar(async (t) => {
    await conferirPorCancelar(t, ref, exame);
    t.delete(ref);
    for (let k = 0; k < exame.blocos; k++) {
      const id = idMarcacao(exame.instrutorId, exame.inicio + k * HORA_MS);
      t.delete(doc(db, "marcacoes", id));
      t.delete(doc(db, "ocupacao", id));
    }
  });
}

/** Marca um exame de código. Não ocupa a agenda de nenhum instrutor. */
export function marcarExameCodigo(alunoId, inicio) {
  return gravar((t) => t.set(doc(db, "exames", `codigo_${alunoId}_${inicio}`), {
    alunoId, tipo: "codigo", inicio, criadoPor: dados.eu.uid, criadoEm: Date.now(),
  }));
}

/** Cancela um exame de código sem resultado. */
export function cancelarExameCodigo(exame) {
  const ref = doc(db, "exames", exame.id);
  return gravar(async (t) => {
    await conferirPorCancelar(t, ref, exame);
    t.delete(ref);
  });
}

/** Regista ou corrige as respostas erradas do código. O resultado sai daí (as regras confirmam). */
export function registarCodigo(exame, erradas) {
  return mudar(doc(db, "exames", exame.id), exame, {
    erradas, resultado: erradas <= MAX_ERRADAS ? "APROVADO" : "REPROVADO", resultadoEm: Date.now(), resultadoPor: dados.eu.uid,
  });
}

/**
 * Marca uma aula teórica: a teórica e os [blocos] da agenda do instrutor que ela ocupa, numa transação.
 * Se algum bloco já estiver ocupado, lança "ocupado" e não marca nada.
 */
export async function marcarTeorica(instrutorId, inicio, blocos, tema) {
  const teoricaId = idMarcacao(instrutorId, inicio);
  const inicios = Array.from({ length: blocos }, (_, k) => inicio + k * HORA_MS);
  aindaNaoPassou(inicio);
  await gravar(async (t) => {
    const caducadas = [];
    for (const i of inicios) {
      const snap = await t.get(doc(db, "ocupacao", idMarcacao(instrutorId, i)));
      if (!ocupacaoLivre(snap)) throw new Error("ocupado");
      if (snap.exists()) caducadas.push(snap.id);
    }
    t.set(doc(db, "teoricas", teoricaId), {
      instrutorId, inicio, blocos, tema, presencas: [], criadoPor: dados.eu.uid, criadoEm: Date.now(),
    });
    // A proposta caducada que estava no bloco sai, para não ficar esquecida.
    for (const id of caducadas) t.delete(doc(db, "marcacoes", id));
    for (const i of inicios) t.set(doc(db, "ocupacao", idMarcacao(instrutorId, i)), { instrutorId, inicio: i, teoricaId });
  });
}

/** Cancela uma teórica sem presenças e liberta os blocos. */
export function cancelarTeorica(teorica) {
  const ref = doc(db, "teoricas", teorica.id);
  return gravar(async (t) => {
    await conferirPorCancelar(t, ref, teorica);
    t.delete(ref);
    for (let k = 0; k < teorica.blocos; k++) t.delete(doc(db, "ocupacao", idMarcacao(teorica.instrutorId, teorica.inicio + k * HORA_MS)));
  });
}

/** Muda o tema de uma teórica. */
export function mudarTema(teorica, tema) {
  return mudar(doc(db, "teoricas", teorica.id), teorica, { tema });
}

/** Regista ou corrige o resultado de um exame prático: "APROVADO" ou "REPROVADO". */
export function registarResultado(exame, resultado) {
  return mudar(doc(db, "exames", exame.id), exame, { resultado, resultadoEm: Date.now(), resultadoPor: dados.eu.uid });
}

/** Aceita pedidos de um aluno (aulas seguidas são aceites juntas). */
export async function aceitar(ids) {
  const lista = [ids].flat();
  const vistas = vistasDe(lista);
  return gravar(async (t) => {
    await conferir(t, vistas);
    for (const id of lista) t.update(doc(db, "marcacoes", id), { estado: "MARCADA" });
  });
}

/**
 * Recusa pedidos ou cancela marcações: apaga-as e liberta os blocos (aulas seguidas saem juntas).
 * Com [avisar], o aluno fica com um aviso do que saiu da agenda.
 */
export async function apagarMarcacao(ids, avisar = false) {
  const lista = [ids].flat();
  const vistas = vistasDe(lista);
  const primeira = vistas[0];
  const tipo = { PEDIDA: "PEDIDO_RECUSADO", PROPOSTA: "PROPOSTA_CANCELADA", MARCADA: "AULA_CANCELADA" }[primeira.estado];
  return gravar(async (t) => {
    await conferir(t, vistas);
    if (avisar && tipo && !primeira.exameId) {
      // O ID leva o criadoEm da marcação: as regras só aceitam um aviso por marcação.
      t.set(doc(db, "avisos", `${primeira.id}_${primeira.criadoEm}`), {
        tipo, alunoId: primeira.alunoId, instrutorId: primeira.instrutorId, inicio: primeira.inicio,
        quantas: lista.length, criadoPor: dados.eu.uid, criadoEm: Date.now(),
      });
    }
    for (const id of lista) {
      t.delete(doc(db, "marcacoes", id));
      t.delete(doc(db, "ocupacao", id));
    }
  });
}

/** Fecha um aviso (Ok). */
export function apagarAviso(id) {
  return gravar((t) => t.delete(doc(db, "avisos", id)));
}

/** Horas das gravações feitas nesta janela: uma que demorou pode ter ficado feita na mesma. */
const definicoesMinhas = new Set();

/**
 * Guarda as definições da escola (só o admin; as regras do Firestore validam os limites) e devolve o que gravou.
 * [base] é o alteradoEm das definições que a pessoa viu: se já forem outras, lança "mudou". Com null, grava por cima.
 */
export async function guardarDefinicoes(d, base) {
  const ref = doc(db, "escola", "definicoes");
  const novas = { ...d, alteradoPor: dados.eu.uid, alteradoEm: Date.now() };
  definicoesMinhas.add(novas.alteradoEm);
  await gravar(async (t) => {
    const atual = (await t.get(ref)).data()?.alteradoEm ?? 0;
    if (base !== null && atual !== base && !definicoesMinhas.has(atual)) throw new Error("mudou");
    t.set(ref, novas);
  });
  return novas;
}

/** Atualiza os resumos, para as listas mostrarem logo quem está pronto com as regras novas. */
export async function atualizarProntos(regras) {
  const resumos = dados.resumos;
  const aulas = new Map();
  for (const a of (await comLimite(getDocsFromServer(collection(db, "lessons")))).docs.map((x) => x.data())) {
    aulas.set(a.alunoId, [...(aulas.get(a.alunoId) ?? []), a]);
  }
  for (const r of resumos) {
    const p = avaliarProntidao(aulas.get(r.id) ?? [], regras);
    const competenciasProntas = p.competencias.filter((c) => c.cumpre).length;
    if (p.pronto === r.pronto && competenciasProntas === r.competenciasProntas) continue;
    const ref = doc(db, "resumos", r.id);
    await gravar(async (t) => {
      // Se entretanto entrou uma aula nova, o resumo dela já foi feito com as regras novas.
      const atual = await t.get(ref);
      if (atual.data()?.ultimaAulaId === r.ultimaAulaId) t.update(ref, { pronto: p.pronto, competenciasProntas });
    });
  }
}

/** Desativa (false) ou reativa (true) o acesso de uma pessoa. Os dados dela ficam guardados. */
export function mudarAcesso(uid, ativo) {
  const u = dados.users.find((x) => x.id === uid);
  return gravar((t) => {
    t.update(doc(db, "users", uid), { ativo });
    if (u?.role === "aluno" && u.nome !== SEM_NOME) t.set(doc(db, "nomes", uid), { nome: u.nome, ativo });
  });
}

/** Cria ou corrige nomes/{uid} dos alunos que não estão iguais ao perfil. */
export async function sincronizarNomes(alunos) {
  const atuais = new Map(dados.nomes.map((n) => [n.id, n]));
  const mudar = alunos.filter((a) => {
    const n = atuais.get(a.id);
    return a.nome !== SEM_NOME && (!n || n.nome !== a.nome || (n.ativo ?? true) !== (a.ativo !== false));
  });
  // As regras leem o perfil de cada aluno, e cada lote só pode ler 20 documentos.
  for (let i = 0; i < mudar.length; i += 10) {
    await gravar((t) => {
      for (const a of mudar.slice(i, i + 10)) t.set(doc(db, "nomes", a.id), { nome: a.nome, ativo: a.ativo !== false });
    });
  }
}

/** Cria um convite. O ID do documento é o email em minúsculas. */
export function convidar(email, nome, role, instrutorId) {
  const dadosConvite = { nome, role, criadoPor: dados.eu.uid, criadoEm: Date.now() };
  if (role === "aluno") dadosConvite.instrutorId = instrutorId;
  const ref = doc(db, "convites", email.trim().toLowerCase());
  return gravar(async (t) => {
    const atual = (await t.get(ref)).data();
    if (!atual) t.set(ref, dadosConvite);
    // Já ficou feito numa tentativa anterior que demorou.
    else if (["nome", "role", "instrutorId"].some((c) => atual[c] !== dadosConvite[c])) throw new Error("mudou");
  });
}

// Sem 0, O, 1 e I, para não se confundirem ao ditar o código.
const LETRAS_CODIGO = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

/** Código de ativação aleatório com 8 caracteres (32 elevado a 8, mais de um bilião de hipóteses). */
function novoCodigo() {
  const bytes = crypto.getRandomValues(new Uint8Array(8));
  return Array.from(bytes, (b) => LETRAS_CODIGO[b % LETRAS_CODIGO.length]).join("");
}

/** "ABCD2345" -> "ABCD-2345", mais fácil de ler e de ditar. */
export const mostrarCodigo = (codigo) => `${codigo.slice(0, 4)}-${codigo.slice(4)}`;

/** Códigos de tentativas que falharam ou demoraram, por email: ao repetir usa-se o mesmo, para não ficarem dois. */
const porConfirmar = new Map();

/**
 * Cria um código de ativação para quem entra com email e password.
 * Na app, a pessoa escreve o email, este código e escolhe a sua password.
 * Devolve o código.
 */
export async function criarAtivacao(email, nome, role, instrutorId) {
  const repetido = porConfirmar.has(email);
  const codigo = porConfirmar.get(email) ?? novoCodigo();
  porConfirmar.set(email, codigo);
  const ref = doc(db, "ativacoes", codigo);
  const dadosAtivacao = { email, nome, role, criadoPor: dados.eu.uid, criadoEm: Date.now() };
  if (role === "aluno") dadosAtivacao.instrutorId = instrutorId;
  try {
    await gravar((t) => t.set(ref, dadosAtivacao));
  } catch (e) {
    // As regras recusam gravar por cima: se o código existe, a tentativa anterior ficou feita.
    const feito = repetido && e?.code === "permission-denied" && (await gravar((t) => t.get(ref))).exists();
    if (!feito) throw e;
  }
  porConfirmar.delete(email);
  return codigo;
}

export function apagarAtivacao(codigo) {
  return gravar((t) => t.delete(doc(db, "ativacoes", codigo)));
}

export function apagarConvite(email) {
  return gravar((t) => t.delete(doc(db, "convites", email)));
}
