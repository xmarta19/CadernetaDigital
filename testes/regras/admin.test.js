import { describe, test } from "node:test";
import { PROPOSTA, aceitarProposta, aula, convite, definicoes, permitido, preparar, recusado, registar } from "./dados.js";

const { entrar } = preparar("admin");
const admin = () => entrar("marco");

describe("Admin", () => {
  test("Lê as notas das aulas", async () => {
    await permitido(admin().collection("lessons").get());
  });
  test("Não regista, altera nem apaga aulas", async () => {
    await recusado(registar(admin(), aula("nova", "diogo", "marco")));
    await recusado(admin().doc("lessons/aulaDiogo").update({ avaliacoes: { 1: 5 } }));
    await recusado(admin().doc("lessons/aulaDiogo").delete());
  });
  test("Convida qualquer perfil", async () => {
    for (const p of ["aluno", "instrutor", "secretaria", "admin"]) {
      await permitido(admin().doc(`convites/${p}@nova.test`).set(convite(p, "marco")));
    }
  });
  test("Não cria um perfil que não existe na escola", async () => {
    await recusado(admin().doc("convites/dono@nova.test").set(convite("dono", "marco")));
  });
  test("Muda as regras da escola, mas só com valores dentro dos limites", async () => {
    for (const errado of [{ minAulas: 0 }, { mediaMinima: 6 }, { duracaoAula: 10 }, { horario: { 1: [19, 9] } }]) {
      await recusado(admin().doc("escola/definicoes").set(definicoes("marco", errado)));
    }
    await permitido(admin().doc("escola/definicoes").set(definicoes("marco", { minAulas: 28 })));
  });
  test("Atualiza quem está pronto para exame, sem mexer no resto do resumo", async () => {
    const resumo = admin().doc("resumos/ines");
    await permitido(resumo.update({ pronto: true, competenciasProntas: 12 }));
    for (const errado of [{ competenciasProntas: 13 }, { pronto: "sim" }, { aulas: 30 }, { instrutorId: "rui" }]) {
      await recusado(resumo.update(errado));
    }
  });
  test("Lê e cancela qualquer código de ativação", async () => {
    await permitido(admin().collection("ativacoes").get());
    await permitido(admin().doc("ativacoes/ADMN2345").delete());
  });
  test("Desativa a secretaria, mas não a si próprio", async () => {
    await recusado(admin().doc("users/marco").update({ ativo: false }));
    await permitido(admin().doc("users/sofia").update({ ativo: false }));
  });
  test("Não muda o perfil de uma conta que já existe", async () => {
    await recusado(admin().doc("users/diogo").update({ role: "admin", ativo: true }));
  });
  test("Não aceita uma proposta pelo aluno", async () => {
    await recusado(aceitarProposta(admin(), PROPOSTA));
  });
  test("Não escreve em coleções que não existem nas regras", async () => {
    await recusado(admin().doc("outra/doc").set({ a: 1 }));
  });
});
