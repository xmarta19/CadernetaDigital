// Ficha completa de um aluno, com as notas. Só o admin a vê (as regras só deixam o admin ler as aulas).
import { db, collection, query, where, getDocsFromServer } from "../firebase.js";
import { dados, nomeDe, eAdmin, desenhar, mensagemDeErro, definicoes } from "../app.js";
import { esc, avaliarProntidao, dataCurta, dataEHora, formatarMedia, COMPETENCIAS, iniciais } from "../util.js";
import { barrasCompetencias } from "./comum.js";

export function paginaAluno(raiz, alunoId, estado) {
  const aluno = dados.users.find((u) => u.id === alunoId);
  if (!eAdmin()) {
    raiz.innerHTML = `<h1>Ficha do aluno</h1><p class="erro">Só o admin pode ver as notas de cada aluno.</p>`;
    return;
  }
  if (!aluno) {
    raiz.innerHTML = `<h1>Ficha do aluno</h1><p class="nota">Aluno não encontrado. <a href="#alunos">Voltar aos alunos</a></p>`;
    return;
  }

  // As aulas são lidas uma vez por aluno (não ficam em tempo real para não ler notas sem necessidade).
  if (estado.alunoId !== alunoId) {
    estado.alunoId = alunoId;
    estado.aulas = null;
    estado.erro = null;
    getDocsFromServer(query(collection(db, "lessons"), where("alunoId", "==", alunoId)))
      // Se entretanto se abriu outro aluno, estas aulas já não são para mostrar.
      .then((snap) => { if (estado.alunoId === alunoId) estado.aulas = snap.docs.map((d) => d.data()); })
      .catch((e) => { console.warn(e); if (estado.alunoId === alunoId) estado.erro = mensagemDeErro(e); })
      .finally(desenhar);
  }

  const cabecalho = `
    <p class="nota"><a href="#alunos">Alunos</a> / ${esc(aluno.nome)}</p>
    <div class="cabecalho">
      <span class="avatar" style="width: 56px; height: 56px; font-size: 18px">${esc(iniciais(aluno.nome))}</span>
      <div><h1>${esc(aluno.nome)}</h1><p class="sub">Instrutor ${esc(nomeDe(aluno.instrutorId))}</p></div>
    </div>`;

  if (estado.erro) { raiz.innerHTML = cabecalho + `<p class="erro">${esc(estado.erro)}</p>`; return; }
  if (!estado.aulas) { raiz.innerHTML = cabecalho + `<p class="nota">A carregar as aulas...</p>`; return; }

  const p = avaliarProntidao(estado.aulas, definicoes());
  const medias = Object.fromEntries(p.competencias.map((c) => [c.competencia.id, c.media]));
  const mediasValidas = p.competencias.map((c) => c.media).filter((m) => m !== null);
  const mediaGeral = mediasValidas.length ? mediasValidas.reduce((s, m) => s + m, 0) / mediasValidas.length : null;
  const ultima = [...estado.aulas].sort((a, b) => b.data - a.data)[0];
  const marcacoes = dados.marcacoes
    .filter((m) => m.alunoId === alunoId && m.inicio > Date.now())
    .sort((a, b) => a.inicio - b.inicio);

  raiz.innerHTML = cabecalho + `
    <div class="grelha-numeros">
      ${numero("Aulas feitas", `${p.aulasFeitas} / ${p.minAulas}`)}
      ${numero("Média geral", formatarMedia(mediaGeral))}
      ${numero("Competências prontas", `${p.competencias.filter((c) => c.cumpre).length} / 12`)}
      ${numero("Última aula", ultima ? dataCurta(ultima.data) : "-")}
    </div>

    <div class="lado-a-lado">
      <div class="principal" style="display: flex; flex-direction: column; gap: 20px">
        <section class="cartao" style="background: ${p.pronto ? "var(--verde-claro)" : "var(--laranja-claro)"}; border: 0">
          <h2>${p.pronto ? "Pronto para exame" : "Ainda não está pronto para exame"}</h2>
          ${p.faltas.length ? `<ul>${p.faltas.map((f) => `<li>${esc(f)}</li>`).join("")}</ul>` : ""}
        </section>
        <section class="cartao">
          <h2>Média por competência</h2>
          ${barrasCompetencias(medias)}
        </section>
      </div>
      <div class="lateral" style="display: flex; flex-direction: column; gap: 20px">
        <section class="cartao">
          <h2>Próximas marcações</h2>
          ${marcacoes.length === 0 ? `<p class="nota">Sem marcações.</p>` : marcacoes.map((m) => `
            <p style="display: flex; justify-content: space-between; gap: 8px">
              <span>${esc(dataEHora(m.inicio))}</span>
              <span class="chip ${m.estado === "PEDIDA" || m.estado === "PROPOSTA" ? "aviso" : "principal"}">${m.exameId ? "Exame" : { PEDIDA: "Pedida", PROPOSTA: "Proposta" }[m.estado] ?? "Marcada"}</span>
            </p>`).join("")}
        </section>
        <section class="cartao">
          <h2>Últimas aulas</h2>
          ${[...estado.aulas].sort((a, b) => b.data - a.data).slice(0, 5).map((a) => `
            <div style="padding: 8px 0; border-bottom: 1px solid var(--contorno)">
              <p style="margin: 0; display: flex; justify-content: space-between"><strong>${esc(dataCurta(a.data))}</strong><span class="nota">${esc(a.duracaoMin)} min</span></p>
              ${a.observacoes ? `<p style="margin: 4px 0 0" class="nota">${esc(a.observacoes)}</p>` : ""}
              <p style="margin: 6px 0 0; display: flex; flex-wrap: wrap; gap: 4px">
                ${Object.entries(a.avaliacoes ?? {}).map(([id, n]) =>
                  `<span class="chip neutro">${esc(COMPETENCIAS.find((c) => String(c.id) === id)?.nome ?? id)} ${esc(n)}</span>`).join("")}
              </p>
            </div>`).join("") || `<p class="nota">Ainda sem aulas.</p>`}
        </section>
      </div>
    </div>`;
}

function numero(rotulo, valor) {
  return `<div class="cartao numero"><span>${esc(rotulo)}</span><strong>${esc(valor)}</strong></div>`;
}
