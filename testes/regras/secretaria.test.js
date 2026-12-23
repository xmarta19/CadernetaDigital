import { describe, test } from "node:test";
import {
  FUTURO, HORA, LIVRE, PEDIDO, PROPOSTA, aceitarProposta, aula, cancelarExame, cancelarTeorica, convite, definicoes, exameCodigo, marcacao, marcar,
  marcarExame, marcarTeorica, permitido, preparar, recusado, registar, teorica,
} from "./dados.js";

const { entrar } = preparar("secretaria");
const secretaria = () => entrar("sofia");
const resultado = { resultado: "APROVADO", erradas: 2, resultadoEm: 1, resultadoPor: "sofia" };

describe("Secretaria", () => {
  test("Lê os alunos, os resumos e as marcações", async () => {
    for (const c of ["users", "resumos", "marcacoes", "convites"]) await permitido(secretaria().collection(c).get());
  });
  test("Não lê as notas das aulas", async () => {
    await recusado(secretaria().doc("lessons/aulaDiogo").get());
    await recusado(secretaria().collection("lessons").get());
  });
  test("Não regista aulas nem altera notas", async () => {
    await recusado(registar(secretaria(), aula("nova", "diogo", "sofia")));
    await recusado(secretaria().doc("lessons/aulaDiogo").update({ avaliacoes: { 1: 5 } }));
  });
  test("Convida alunos e instrutores, mas não secretarias nem admins", async () => {
    for (const p of ["secretaria", "admin"]) {
      await recusado(secretaria().doc(`convites/${p}@nova.test`).set(convite(p, "sofia")));
    }
    for (const p of ["aluno", "instrutor"]) {
      await permitido(secretaria().doc(`convites/${p}@nova.test`).set(convite(p, "sofia")));
    }
  });
  test("Não apaga o convite de um admin", async () => {
    await recusado(secretaria().doc("convites/admin@escola.test").delete());
    await permitido(secretaria().doc("convites/nova@escola.test").delete());
  });
  test("Não vê nem apaga o código de ativação de um admin", async () => {
    const codigos = secretaria().collection("ativacoes");
    await recusado(codigos.doc("ADMN2345").get());
    await recusado(codigos.get());
    await recusado(codigos.doc("ADMN2345").delete());
    await permitido(codigos.where("role", "in", ["aluno", "instrutor"]).get());
    await permitido(codigos.doc("ABCD2345").delete());
  });
  test("Não muda quem está pronto para exame", async () => {
    await recusado(secretaria().doc("resumos/ines").update({ pronto: true }));
  });
  test("Desativa um aluno, mas não um admin nem a si própria", async () => {
    await recusado(secretaria().doc("users/marco").update({ ativo: false }));
    await recusado(secretaria().doc("users/sofia").update({ ativo: false }));
    await permitido(secretaria().doc("users/diogo").update({ ativo: false }));
  });
  test("Não muda o perfil de ninguém, nem o seu", async () => {
    await recusado(secretaria().doc("users/sofia").update({ role: "admin", ativo: true }));
    await recusado(secretaria().doc("users/diogo").update({ role: "instrutor", ativo: true }));
  });
  test("Marca e aceita pedidos, mas não aceita uma proposta pelo aluno", async () => {
    await recusado(aceitarProposta(secretaria(), PROPOSTA));
    await permitido(secretaria().doc(`marcacoes/${PEDIDO}`).update({ estado: "MARCADA" }));
    await permitido(marcar(secretaria(), marcacao("diogo", "rui", LIVRE, "MARCADA", "sofia")));
  });
  test("Só marca aulas à hora certa, para não se sobreporem", async () => {
    await recusado(marcar(secretaria(), marcacao("diogo", "rui", LIVRE + HORA / 2, "MARCADA", "sofia")));
  });
  test("Marca exames e só regista o resultado depois da hora", async () => {
    await permitido(secretaria().doc(`exames/codigo_diogo_${LIVRE}`).set(exameCodigo("diogo", LIVRE, "sofia")));
    await recusado(secretaria().doc("exames/futuro").update(resultado));
    await permitido(secretaria().doc("exames/passado").update(resultado));
    // Corrigir um resultado errado.
    await permitido(secretaria().doc("exames/passado").update({ ...resultado, resultado: "REPROVADO", erradas: 5 }));
  });
  test("Marca um exame prático só com os blocos ligados a ele", async () => {
    for (const solto of [0, 1, 2]) await recusado(marcarExame(secretaria(), LIVRE, 3, solto));
    await permitido(marcarExame(secretaria(), LIVRE, 3));
  });
  test("Marca uma teórica só nos blocos dela", async () => {
    await recusado(secretaria().doc(`teoricas/${PEDIDO}`).set(teorica("rui", FUTURO)));
    for (const solto of [0, 1, 2]) await recusado(marcarTeorica(secretaria(), LIVRE, 3, solto));
    await permitido(marcarTeorica(secretaria(), LIVRE, 3));
  });
  test("Cancela um exame ou uma teórica e liberta todos os blocos", async () => {
    for (const [marcarBlocos, cancelarBlocos] of [[marcarExame, cancelarExame], [marcarTeorica, cancelarTeorica]]) {
      await permitido(marcarBlocos(secretaria(), LIVRE, 3));
      for (const solto of [0, 1, 2]) await recusado(cancelarBlocos(secretaria(), LIVRE, 3, solto));
      await permitido(cancelarBlocos(secretaria(), LIVRE, 3));
    }
  });
  test("Não aprova um exame de código com mais de 3 erradas", async () => {
    await recusado(secretaria().doc("exames/passado").update({ ...resultado, erradas: 4 }));
  });
  test("Não muda as regras da escola", async () => {
    await permitido(secretaria().doc("escola/definicoes").get());
    await recusado(secretaria().doc("escola/definicoes").set(definicoes("sofia")));
  });
});
