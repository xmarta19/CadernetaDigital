import { describe, test } from "node:test";
import {
  CADUCADA, FUTURO, HORA, LIVRE, MARCADA, PEDIDO, PROPOSTA, aceitarProposta, aula, aviso, cancelar, convite, definicoes, exameCodigo,
  marcacao, marcar, marcarTeorica, permitido, preparar, recusado,
} from "./dados.js";

const { entrar } = preparar("aluno");
const aluno = () => entrar("diogo");

describe("Aluno", () => {
  test("Lê o seu perfil, as suas aulas e as suas marcações", async () => {
    await permitido(aluno().doc("users/diogo").get());
    await permitido(aluno().collection("lessons").where("alunoId", "==", "diogo").get());
    await permitido(aluno().collection("marcacoes").where("alunoId", "==", "diogo").get());
  });
  test("Não lê o perfil, as notas, o resumo nem as marcações de outro aluno", async () => {
    await recusado(aluno().doc("users/ines").get());
    await recusado(aluno().doc("lessons/aulaInes").get());
    await recusado(aluno().doc("resumos/ines").get());
    await recusado(aluno().doc(`marcacoes/ana_${FUTURO}`).get());
  });
  test("Não lê as listas de alunos, de aulas nem de convites", async () => {
    for (const c of ["users", "nomes", "lessons", "convites", "ativacoes"]) await recusado(aluno().collection(c).get());
  });
  test("Não muda o próprio perfil para admin", async () => {
    await recusado(aluno().doc("users/diogo").update({ role: "admin", ativo: true }));
  });
  test("Não cria nem altera notas", async () => {
    await recusado(aluno().doc("lessons/nova").set(aula("nova", "diogo", "diogo")));
    await recusado(aluno().doc("lessons/aulaDiogo").update({ avaliacoes: { 1: 5 } }));
  });
  test("Pede uma aula ao seu instrutor, mas não a marca sozinho", async () => {
    await recusado(marcar(aluno(), marcacao("diogo", "rui", LIVRE, "MARCADA", "diogo")));
    await permitido(marcar(aluno(), marcacao("diogo", "rui", LIVRE, "PEDIDA", "diogo")));
  });
  test("Não pede aulas a outro instrutor nem em nome de outro aluno", async () => {
    await recusado(marcar(aluno(), marcacao("diogo", "ana", LIVRE, "PEDIDA", "diogo")));
    await recusado(marcar(aluno(), marcacao("ines", "ana", LIVRE, "PEDIDA", "diogo")));
  });
  test("Aceita uma proposta, mas não o seu próprio pedido", async () => {
    await recusado(aluno().doc(`marcacoes/${PEDIDO}`).update({ estado: "MARCADA" }));
    await permitido(aceitarProposta(aluno(), PROPOSTA));
  });
  test("Retira um pedido seu, mas não cancela uma aula já marcada", async () => {
    await recusado(cancelar(aluno(), [MARCADA]));
    await permitido(cancelar(aluno(), [PEDIDO]));
  });
  test("Não deixa a hora do instrutor ocupada ao retirar um pedido", async () => {
    await recusado(aluno().doc(`marcacoes/${PEDIDO}`).delete());
  });
  test("Ao aceitar uma proposta, a hora deixa de ter prazo", async () => {
    const { expiraEm, ...m } = marcacao("diogo", "rui", FUTURO + HORA, "PROPOSTA", "rui");
    await recusado(aluno().doc(`marcacoes/${PROPOSTA}`).set({ ...m, estado: "MARCADA" }));
  });
  test("Não pede uma aula com a aula já ligada", async () => {
    const pedido = marcacao("diogo", "rui", LIVRE, "PEDIDA", "diogo");
    for (const lessonId of ["aulaDiogo", 123]) await recusado(marcar(aluno(), { ...pedido, lessonId }));
  });
  test("Não pede uma aula por cima de uma teórica", async () => {
    await permitido(marcarTeorica(entrar("sofia"), LIVRE, 1));
    await recusado(aluno().doc(`marcacoes/rui_${LIVRE}`).set(marcacao("diogo", "rui", LIVRE, "PEDIDA", "diogo")));
  });
  test("Pede a hora de uma proposta caducada, que deixa de estar livre", async () => {
    const pedido = marcacao("diogo", "rui", FUTURO + 3 * HORA, "PEDIDA", "diogo");
    await recusado(aluno().doc(`marcacoes/${CADUCADA}`).set(pedido));
    await permitido(marcar(aluno(), pedido));
  });
  test("Só pede aulas até 2 anos à frente", async () => {
    const ano = 365 * 24 * HORA;
    await recusado(marcar(aluno(), marcacao("diogo", "rui", FUTURO + 2 * ano, "PEDIDA", "diogo")));
    await permitido(marcar(aluno(), marcacao("diogo", "rui", FUTURO + ano, "PEDIDA", "diogo")));
  });
  test("Recusa uma proposta com um só aviso", async () => {
    const recusa = aviso("PROPOSTA_RECUSADA", FUTURO + HORA, "diogo");
    await recusado(cancelar(aluno(), [PROPOSTA], recusa, ["outro"]));
    await recusado(cancelar(aluno(), [PROPOSTA], recusa, [`${PROPOSTA}_${recusa.criadoEm}`, "outro"]));
    await permitido(cancelar(aluno(), [PROPOSTA], recusa));
  });
  test("Não marca exames, não convida pessoas e não muda as regras da escola", async () => {
    await recusado(aluno().doc(`exames/codigo_diogo_${LIVRE}`).set(exameCodigo("diogo", LIVRE, "diogo")));
    await recusado(aluno().doc("convites/outra@escola.test").set(convite("aluno", "diogo")));
    await recusado(aluno().doc("escola/definicoes").set(definicoes("diogo", { minAulas: 1 })));
  });
});
