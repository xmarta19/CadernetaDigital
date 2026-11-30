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

/** Cria um convite. O ID do documento é o email em minúsculas. */
export function convidar(email, nome, role, instrutorId) {
  const dadosConvite = { nome, role, criadoPor: dados.eu.uid, criadoEm: Date.now() };
  if (role === "aluno") dadosConvite.instrutorId = instrutorId;
  return setDoc(doc(db, "convites", email.trim().toLowerCase()), dadosConvite);
}

export function apagarConvite(email) {
  return deleteDoc(doc(db, "convites", email));
}
