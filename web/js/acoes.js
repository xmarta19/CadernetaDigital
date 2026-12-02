// Escritas no Firestore feitas pelo painel. As regras do Firestore validam tudo de novo no servidor.
import { db, doc, runTransaction, updateDoc, writeBatch, setDoc, deleteDoc } from "./firebase.js";
import { dados } from "./app.js";

const idMarcacao = (instrutorId, inicio) => `${instrutorId}_${inicio}`;

/** Marca uma aula (fica logo MARCADA). Usa uma transação para não ocupar um bloco já ocupado. */
export async function marcar(alunoId, instrutorId, inicio) {
  const id = idMarcacao(instrutorId, inicio);
  const refMarcacao = doc(db, "marcacoes", id);
  const refOcupacao = doc(db, "ocupacao", id);
  await runTransaction(db, async (t) => {
    if ((await t.get(refOcupacao)).exists()) throw new Error("ocupado");
    t.set(refMarcacao, {
      alunoId, instrutorId, inicio, duracaoMin: 60, estado: "MARCADA",
      criadaPor: dados.eu.uid, criadoEm: Date.now(),
    });
    t.set(refOcupacao, { instrutorId, inicio });
  });
}

/** Aceita um pedido de um aluno. */
export function aceitar(marcacaoId) {
  return updateDoc(doc(db, "marcacoes", marcacaoId), { estado: "MARCADA" });
}

/** Recusa um pedido ou cancela uma marcação: apaga-a e liberta o bloco. */
export function apagarMarcacao(marcacaoId) {
  const b = writeBatch(db);
  b.delete(doc(db, "marcacoes", marcacaoId));
  b.delete(doc(db, "ocupacao", marcacaoId));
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
