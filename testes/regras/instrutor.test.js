import { describe, test } from "node:test";
import {
  FUTURO, HORA, LIVRE, MARCADA, PASSADO, PEDIDO, POR_REGISTAR, PROPOSTA, SEM_OCUPACAO, aceitarProposta, aula, aviso, cancelar, convite,
  definicoes, exameCodigo, marcacao, marcar, permitido, preparar, recusado, registar,
} from "./dados.js";

const { entrar } = preparar("instrutor");
const instrutor = () => entrar("rui");

describe("Instrutor", () => {
  test("Lê os seus alunos e as aulas que deu", async () => {
    await permitido(instrutor().collection("users").where("instrutorId", "==", "rui").get());
    await permitido(instrutor().collection("lessons").where("instrutorId", "==", "rui").get());
  });
  test("Não lê o perfil, as notas nem o resumo de alunos de outro instrutor", async () => {
    await recusado(instrutor().doc("users/ines").get());
    await recusado(instrutor().doc("lessons/aulaInes").get());
    await recusado(instrutor().doc("resumos/ines").get());
    await recusado(instrutor().doc(`marcacoes/ana_${FUTURO}`).get());
  });
  test("Regista uma aula de um aluno seu, mas não de um aluno de outro", async () => {
    await recusado(registar(instrutor(), aula("nova", "ines", "rui"), { resumo: { aulas: 2 } }));
    await permitido(registar(instrutor(), aula("nova", "diogo", "rui")));
  });
  test("Não regista notas fora de 1 a 5 nem aulas que ainda não começaram", async () => {
    await recusado(registar(instrutor(), aula("nova", "diogo", "rui", { avaliacoes: { 1: 6 } })));
    await recusado(registar(instrutor(), aula("nova", "diogo", "rui", { avaliacoes: { 1: 0 } })));
    await recusado(registar(instrutor(), aula("nova", "diogo", "rui", { data: FUTURO })));
  });
  test("Não dá nota a uma competência que não existe", async () => {
    const certas = { soma: { 1: 4 }, contagem: { 1: 1 } };
    await recusado(registar(instrutor(), aula("nova", "diogo", "rui", { avaliacoes: { 1: 4, 13: 5 } }), { estatisticas: certas }));
  });
  test("Não grava totais que não batem certo com a aula", async () => {
    const nova = aula("nova", "diogo", "rui");
    await recusado(registar(instrutor(), nova, { resumo: { aulas: 10 } }));
    await recusado(registar(instrutor(), nova, { estatisticas: { aulas: 10 } }));
    await recusado(registar(instrutor(), nova, { estatisticas: { soma: { 1: 5, 2: 5 } } }));
  });
  test("Não grava uma aula sem o resumo e as estatísticas", async () => {
    for (const sem of ["resumos", "estatisticas"]) {
      await recusado(registar(instrutor(), aula("nova", "diogo", "rui"), { sem }));
    }
  });
  test("Não grava lixo nas estatísticas nem uma última aula inventada", async () => {
    const nova = aula("nova", "diogo", "rui");
    await recusado(registar(instrutor(), nova, { estatisticas: { soma: { 1: 4, 2: 3, lixo: 1 } } }));
    await recusado(registar(instrutor(), nova, { estatisticas: { contagem: { 1: 1, 2: 1, lixo: 1 } } }));
    await recusado(registar(instrutor(), nova, { resumo: { ultimaAula: FUTURO } }));
  });
  test("Envia mais tarde uma aula antiga, e a última aula continua a ser a mais recente", async () => {
    await permitido(registar(instrutor(), aula("nova", "diogo", "rui")));
    const antiga = aula("antiga", "diogo", "rui", { data: PASSADO - 24 * HORA });
    const estatisticas = { aulas: 2, soma: { 1: 8, 2: 6 }, contagem: { 1: 2, 2: 2 } };
    await recusado(registar(instrutor(), antiga, { resumo: { aulas: 2 }, estatisticas }));
    await permitido(registar(instrutor(), antiga, { resumo: { aulas: 2, ultimaAula: PASSADO }, estatisticas }));
  });
  test("Não regista uma aula com a marcação errada nem de há mais de 2 anos", async () => {
    for (const errado of [{ marcacaoId: 123 }, { marcacaoId: "x".repeat(201) }, { data: PASSADO - 730 * 24 * HORA }]) {
      await recusado(registar(instrutor(), aula("nova", "diogo", "rui", errado)));
    }
    await permitido(registar(instrutor(), aula("nova", "diogo", "rui", { marcacaoId: null })));
  });
  test("Fecha uma marcação só com a aula nova dessa hora", async () => {
    const nova = aula("nova", "diogo", "rui", { data: PASSADO + HORA, marcacaoId: POR_REGISTAR });
    await recusado(instrutor().doc(`marcacoes/${MARCADA}`).update({ estado: "REALIZADA", lessonId: "aulaDiogo" }));
    await recusado(registar(instrutor(), nova, { marcacoes: [MARCADA] }));
    await recusado(registar(instrutor(), { ...nova, data: PASSADO + 2 * HORA }, { marcacoes: [POR_REGISTAR] }));
    await recusado(registar(instrutor(), { ...nova, alunoId: "tiago" }, { marcacoes: [POR_REGISTAR] }));
    await permitido(registar(instrutor(), nova, { marcacoes: [POR_REGISTAR] }));
  });
  test("Não fecha uma marcação com uma aula que já estava registada", async () => {
    await permitido(registar(instrutor(), aula("nova", "diogo", "rui", { data: PASSADO + HORA })));
    await recusado(instrutor().doc(`marcacoes/${POR_REGISTAR}`).update({ estado: "REALIZADA", lessonId: "nova" }));
  });
  test("Não altera nem apaga uma aula já registada", async () => {
    await recusado(instrutor().doc("lessons/aulaDiogo").update({ avaliacoes: { 1: 5 } }));
    await recusado(instrutor().doc("lessons/aulaDiogo").delete());
  });
  test("Marca para um aluno seu, mas não para um aluno de outro", async () => {
    await recusado(marcar(instrutor(), marcacao("ines", "rui", LIVRE, "MARCADA", "rui")));
    await permitido(marcar(instrutor(), marcacao("diogo", "rui", LIVRE, "MARCADA", "rui")));
  });
  test("Não marca por cima de um bloco ocupado", async () => {
    await recusado(marcar(instrutor(), marcacao("diogo", "rui", FUTURO, "MARCADA", "rui")));
  });
  test("Aceita um pedido, mas não aceita a proposta pelo aluno", async () => {
    await recusado(aceitarProposta(instrutor(), PROPOSTA));
    await permitido(instrutor().doc(`marcacoes/${PEDIDO}`).update({ estado: "MARCADA" }));
  });
  test("Cancela 3 aulas seguidas de uma vez e avisa o aluno", async () => {
    const inicios = [LIVRE, LIVRE + HORA, LIVRE + 2 * HORA];
    for (const i of inicios) await permitido(marcar(instrutor(), marcacao("diogo", "rui", i, "MARCADA", "rui")));
    await permitido(cancelar(instrutor(), inicios.map((i) => `rui_${i}`), aviso("AULA_CANCELADA", LIVRE, "rui", 3)));
  });
  test("Recusa a mesma hora duas vezes, mesmo com o primeiro aviso por fechar", async () => {
    const recusar = () => cancelar(instrutor(), [PEDIDO], aviso("PEDIDO_RECUSADO", FUTURO, "rui"));
    await permitido(recusar());
    await permitido(marcar(entrar("diogo"), marcacao("diogo", "rui", FUTURO, "PEDIDA", "diogo")));
    await permitido(recusar());
  });
  test("Não data um aviso de um ano absurdo", async () => {
    const errado = { ...aviso("PEDIDO_RECUSADO", FUTURO, "rui"), criadoEm: FUTURO + 800 * 24 * HORA };
    await recusado(cancelar(instrutor(), [PEDIDO], errado));
  });
  test("Recusa um pedido que ficou sem a ocupação", async () => {
    await permitido(cancelar(instrutor(), [SEM_OCUPACAO], aviso("PEDIDO_RECUSADO", FUTURO + 4 * HORA, "rui")));
  });
  test("Marca presenças só nas suas teóricas e só depois de começarem", async () => {
    await recusado(instrutor().doc("teoricas/anaPassada").update({ presencas: ["diogo"] }));
    await recusado(instrutor().doc("teoricas/ruiFutura").update({ presencas: ["diogo"] }));
    await permitido(instrutor().doc("teoricas/ruiPassada").update({ presencas: ["diogo"] }));
  });
  test("Não marca exames, não convida pessoas e não muda as regras da escola", async () => {
    await recusado(instrutor().doc(`exames/codigo_diogo_${LIVRE}`).set(exameCodigo("diogo", LIVRE, "rui")));
    await recusado(instrutor().doc("convites/outra@escola.test").set(convite("aluno", "rui")));
    await recusado(instrutor().doc("escola/definicoes").set(definicoes("rui")));
  });
});
