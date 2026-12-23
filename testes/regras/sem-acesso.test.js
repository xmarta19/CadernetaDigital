import { describe, test } from "node:test";
import { convite, permitido, preparar, recusado } from "./dados.js";

const { entrar, semSessao } = preparar("sem-acesso");

// Cria o perfil e apaga o convite no mesmo lote, como no primeiro login com Google.
function usarConvite(db, uid, email, role) {
  const { nome, instrutorId } = convite("aluno");
  const lote = db.batch();
  lote.set(db.doc(`users/${uid}`), { nome, role, email, instrutorId });
  lote.delete(db.doc(`convites/${email}`));
  return lote.commit();
}

describe("Sem sessão, sem perfil ou com a conta desativada", () => {
  test("Sem sessão: não lê nenhum dado da escola", async () => {
    const db = semSessao();
    for (const c of ["users/diogo", "lessons/aulaDiogo", "teoricas/ruiFutura", "exames/futuro", "escola/definicoes", "nomes/diogo"]) {
      await recusado(db.doc(c).get());
    }
  });
  test("Conta sem perfil: não lê os dados da escola nem cria um perfil sem convite", async () => {
    const db = entrar("estranho", "estranho@escola.test");
    await recusado(db.doc("escola/definicoes").get());
    await recusado(db.doc("lessons/aulaDiogo").get());
    await recusado(db.doc("users/estranho").set({ nome: "Estranho", role: "admin", email: "estranho@escola.test" }));
  });
  test("Convite de aluno: entra como aluno, mas não como admin", async () => {
    const db = entrar("nova", "nova@escola.test");
    await recusado(usarConvite(db, "nova", "nova@escola.test", "admin"));
    await permitido(usarConvite(db, "nova", "nova@escola.test", "aluno"));
  });
  test("Convite: não serve a quem não verificou o email", async () => {
    await recusado(usarConvite(entrar("nova", "nova@escola.test", false), "nova", "nova@escola.test", "aluno"));
  });
  test("Código de ativação: só o lê quem entrou com o email certo", async () => {
    await recusado(entrar("estranho", "estranho@escola.test").doc("ativacoes/ABCD2345").get());
    await permitido(entrar("codigo", "codigo@escola.test").doc("ativacoes/ABCD2345").get());
  });
  test("Conta desativada: lê o próprio perfil e mais nada", async () => {
    const db = entrar("tiago");
    await permitido(db.doc("users/tiago").get());
    await recusado(db.doc("lessons/aulaTiago").get());
    await recusado(db.doc("escola/definicoes").get());
    await recusado(db.doc("users/tiago").update({ ativo: true }));
  });
});
