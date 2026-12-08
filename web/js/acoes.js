// Escritas no Firestore feitas pelo painel. As regras do Firestore validam tudo de novo no servidor.
import { db, doc, collection, runTransaction, updateDoc, writeBatch, setDoc, deleteDoc } from "./firebase.js";
import { dados, definicoes } from "./app.js";
import { MAX_ERRADAS, ocupacaoLivre } from "./util.js";
export { grupoSeguido } from "./util.js";

const idMarcacao = (instrutorId, inicio) => `${instrutorId}_${inicio}`;

const HORA_MS = 3_600_000;

/**
 * Marca uma aula, ou [quantas] aulas seguidas. Com [proposta], o aluno tem de aceitar na app
 * até ao prazo da escola (ou até à aula, se for antes). Numa transação: se algum dos blocos
 * já estiver ocupado, não marca nenhum.
 */
export async function marcar(alunoId, instrutorId, inicio, quantas = 1, proposta = false) {
  const inicios = Array.from({ length: quantas }, (_, k) => inicio + k * HORA_MS);
  const agora = Date.now();
  const expiraEm = Math.min(inicio, agora + definicoes().prazoProposta * HORA_MS);
  await runTransaction(db, async (t) => {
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
  await runTransaction(db, async (t) => {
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
  const b = writeBatch(db);
  b.delete(doc(db, "exames", exame.id));
  for (let k = 0; k < exame.blocos; k++) {
    const id = idMarcacao(exame.instrutorId, exame.inicio + k * HORA_MS);
    b.delete(doc(db, "marcacoes", id));
    b.delete(doc(db, "ocupacao", id));
  }
  return b.commit();
}

/** Marca um exame de código. Não ocupa a agenda de nenhum instrutor. */
export function marcarExameCodigo(alunoId, inicio) {
  return setDoc(doc(db, "exames", `codigo_${alunoId}_${inicio}`), {
    alunoId, tipo: "codigo", inicio, criadoPor: dados.eu.uid, criadoEm: Date.now(),
  });
}

/** Cancela um exame de código sem resultado. */
export function cancelarExameCodigo(exame) {
  return deleteDoc(doc(db, "exames", exame.id));
}

/** Regista as respostas erradas do código. O resultado sai daí (as regras confirmam). */
export function registarCodigo(exameId, erradas) {
  return updateDoc(doc(db, "exames", exameId), {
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
  await runTransaction(db, async (t) => {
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
  const b = writeBatch(db);
  b.delete(doc(db, "teoricas", teorica.id));
  for (let k = 0; k < teorica.blocos; k++) b.delete(doc(db, "ocupacao", idMarcacao(teorica.instrutorId, teorica.inicio + k * HORA_MS)));
  return b.commit();
}

/** Muda o tema de uma teórica. */
export function mudarTema(teoricaId, tema) {
  return updateDoc(doc(db, "teoricas", teoricaId), { tema });
}

/** Regista o resultado de um exame: "APROVADO" ou "REPROVADO". */
export function registarResultado(exameId, resultado) {
  return updateDoc(doc(db, "exames", exameId), { resultado, resultadoEm: Date.now(), resultadoPor: dados.eu.uid });
}

/** Aceita pedidos de um aluno (aulas seguidas são aceites juntas). */
export function aceitar(ids) {
  const b = writeBatch(db);
  for (const id of [ids].flat()) b.update(doc(db, "marcacoes", id), { estado: "MARCADA" });
  return b.commit();
}

/**
 * Recusa pedidos ou cancela marcações: apaga-as e liberta os blocos (aulas seguidas saem juntas).
 * Com [avisar], o aluno fica com um aviso do que saiu da agenda.
 */
export function apagarMarcacao(ids, avisar = false) {
  const b = writeBatch(db);
  const lista = [ids].flat();
  const primeira = dados.marcacoes.find((m) => m.id === lista[0]);
  const tipo = { PEDIDA: "PEDIDO_RECUSADO", PROPOSTA: "PROPOSTA_CANCELADA", MARCADA: "AULA_CANCELADA" }[primeira?.estado];
  if (avisar && tipo && !primeira.exameId) {
    b.set(doc(collection(db, "avisos")), {
      tipo, alunoId: primeira.alunoId, instrutorId: primeira.instrutorId, inicio: primeira.inicio,
      quantas: lista.length, criadoPor: dados.eu.uid, criadoEm: Date.now(),
    });
  }
  for (const id of lista) {
    b.delete(doc(db, "marcacoes", id));
    b.delete(doc(db, "ocupacao", id));
  }
  return b.commit();
}

/** Fecha um aviso (Ok). */
export function apagarAviso(id) {
  return deleteDoc(doc(db, "avisos", id));
}


/** Guarda as definições da escola (só o admin; as regras do Firestore validam os limites). */
export function guardarDefinicoes(d) {
  return setDoc(doc(db, "escola", "definicoes"), { ...d, alteradoPor: dados.eu.uid, alteradoEm: Date.now() });
}

/** Desativa (false) ou reativa (true) o acesso de uma pessoa. Os dados dela ficam guardados. */
export function mudarAcesso(uid, ativo) {
  const u = dados.users.find((x) => x.id === uid);
  const b = writeBatch(db);
  b.update(doc(db, "users", uid), { ativo });
  if (u?.role === "aluno") b.set(doc(db, "nomes", uid), { nome: u.nome, ativo });
  return b.commit();
}

/** Cria ou corrige nomes/{uid} dos alunos que não estão iguais ao perfil. */
export async function sincronizarNomes(alunos) {
  const atuais = new Map(dados.nomes.map((n) => [n.id, n]));
  const mudar = alunos.filter((a) => {
    const n = atuais.get(a.id);
    return !n || n.nome !== a.nome || (n.ativo ?? true) !== (a.ativo !== false);
  });
  for (let i = 0; i < mudar.length; i += 400) {
    const b = writeBatch(db);
    for (const a of mudar.slice(i, i + 400)) b.set(doc(db, "nomes", a.id), { nome: a.nome, ativo: a.ativo !== false });
    await b.commit();
  }
}

/** Cria um convite. O ID do documento é o email em minúsculas. */
export function convidar(email, nome, role, instrutorId) {
  const dadosConvite = { nome, role, criadoPor: dados.eu.uid, criadoEm: Date.now() };
  if (role === "aluno") dadosConvite.instrutorId = instrutorId;
  return setDoc(doc(db, "convites", email.trim().toLowerCase()), dadosConvite);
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

/**
 * Cria um código de ativação para quem entra com email e password.
 * Na app, a pessoa escreve o email, este código e escolhe a sua password.
 * Devolve o código.
 */
export async function criarAtivacao(email, nome, role, instrutorId) {
  const codigo = novoCodigo();
  const dadosAtivacao = { email, nome, role, criadoPor: dados.eu.uid, criadoEm: Date.now() };
  if (role === "aluno") dadosAtivacao.instrutorId = instrutorId;
  await setDoc(doc(db, "ativacoes", codigo), dadosAtivacao);
  return codigo;
}

export function apagarAtivacao(codigo) {
  return deleteDoc(doc(db, "ativacoes", codigo));
}

export function apagarConvite(email) {
  return deleteDoc(doc(db, "convites", email));
}
