// Escritas no Firestore feitas pelo painel. As regras do Firestore validam tudo de novo no servidor.
import { db, doc, runTransaction, updateDoc, writeBatch, setDoc, deleteDoc } from "./firebase.js";
import { dados } from "./app.js";
export { grupoSeguido } from "./util.js";

const idMarcacao = (instrutorId, inicio) => `${instrutorId}_${inicio}`;

const HORA_MS = 3_600_000;

/**
 * Marca uma aula, ou [quantas] aulas seguidas (ficam logo MARCADAS). Numa transação:
 * se algum dos blocos já estiver ocupado, não marca nenhum.
 */
export async function marcar(alunoId, instrutorId, inicio, quantas = 1) {
  const inicios = Array.from({ length: quantas }, (_, k) => inicio + k * HORA_MS);
  const agora = Date.now();
  await runTransaction(db, async (t) => {
    for (const i of inicios) {
      if ((await t.get(doc(db, "ocupacao", idMarcacao(instrutorId, i)))).exists()) throw new Error("ocupado");
    }
    for (const i of inicios) {
      const id = idMarcacao(instrutorId, i);
      t.set(doc(db, "marcacoes", id), {
        alunoId, instrutorId, inicio: i, duracaoMin: 60, estado: "MARCADA",
        criadaPor: dados.eu.uid, criadoEm: agora,
      });
      t.set(doc(db, "ocupacao", id), { instrutorId, inicio: i });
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
      if ((await t.get(doc(db, "ocupacao", idMarcacao(instrutorId, i)))).exists()) throw new Error("ocupado");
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

/** Recusa pedidos ou cancela marcações: apaga-as e liberta os blocos (aulas seguidas saem juntas). */
export function apagarMarcacao(ids) {
  const b = writeBatch(db);
  for (const id of [ids].flat()) {
    b.delete(doc(db, "marcacoes", id));
    b.delete(doc(db, "ocupacao", id));
  }
  return b.commit();
}


/** Guarda as definições da escola (só o admin; as regras do Firestore validam os limites). */
export function guardarDefinicoes(d) {
  return setDoc(doc(db, "escola", "definicoes"), { ...d, alteradoPor: dados.eu.uid, alteradoEm: Date.now() });
}

/** Desativa (false) ou reativa (true) o acesso de uma pessoa. Os dados dela ficam guardados. */
export function mudarAcesso(uid, ativo) {
  return updateDoc(doc(db, "users", uid), { ativo });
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
