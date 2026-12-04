// Partes de página usadas em mais do que um sítio.
import { esc, formatarMedia, COMPETENCIAS, dataCurta } from "../util.js";
import { dados, eAdmin, estaAtivo, avisar, mensagemDeErro, definicoes } from "../app.js";
import { mudarAcesso } from "../acoes.js";

/** Botão para desativar ou reativar o acesso de uma pessoa (a secretaria só mexe em alunos e instrutores). */
export function botaoAcesso(u) {
  if (!eAdmin() && u.role !== "aluno" && u.role !== "instrutor") return "";
  return estaAtivo(u)
    ? `<button class="botao discreto pequeno" data-acesso="${esc(u.id)}" data-ativo="false" data-nome="${esc(u.nome)}" title="Desativar o acesso de ${esc(u.nome)}">Desativar</button>`
    : `<button class="botao secundario pequeno" data-acesso="${esc(u.id)}" data-ativo="true" data-nome="${esc(u.nome)}">Reativar</button>`;
}

/** Liga os botões de acesso de uma página. Pede confirmação antes de desativar. */
export function ligarBotoesAcesso(raiz) {
  raiz.querySelectorAll("[data-acesso]").forEach((b) =>
    b.addEventListener("click", async () => {
      const ativo = b.dataset.ativo === "true";
      const nome = b.dataset.nome;
      if (!ativo && !confirm(`Desativar o acesso de ${nome}? Deixa de conseguir entrar, mas os dados ficam guardados e podes reativar.`)) return;
      try {
        await mudarAcesso(b.dataset.acesso, ativo);
        avisar(ativo ? `${nome} pode voltar a entrar` : `Acesso de ${nome} desativado`);
      } catch (e) {
        console.warn(e);
        avisar(mensagemDeErro(e));
      }
    }));
}

/** Barras horizontais com a média de cada competência e a linha da média mínima. medias: { [id]: número | null } */
export function barrasCompetencias(medias) {
  const MEDIA_MINIMA = definicoes().mediaMinima;
  return `<div class="barras">
    ${COMPETENCIAS.map((c) => {
      const m = medias[c.id];
      const abaixo = m !== null && m !== undefined && m < MEDIA_MINIMA;
      const largura = m ? (m / 5) * 100 : 0;
      return `<div class="barra-linha" role="img" aria-label="${esc(c.nome)}: ${m ? "média " + formatarMedia(m) : "sem avaliações"}">
        <div class="topo"><span>${esc(c.nome)}</span><span class="${abaixo ? "abaixo" : ""}">${formatarMedia(m)}</span></div>
        <div class="barra">
          <div class="valor ${abaixo ? "abaixo" : ""}" style="width: ${largura}%"></div>
          <div class="minimo" style="left: ${(MEDIA_MINIMA / 5) * 100}%"></div>
        </div>
      </div>`;
    }).join("")}
  </div>`;
}

/** Médias por competência a partir das somas e contagens das estatísticas (de um ou vários instrutores). */
export function mediasDasEstatisticas(lista) {
  const medias = {};
  for (const c of COMPETENCIAS) {
    const k = String(c.id);
    const soma = lista.reduce((s, e) => s + (e.soma?.[k] ?? 0), 0);
    const n = lista.reduce((s, e) => s + (e.contagem?.[k] ?? 0), 0);
    medias[c.id] = n ? soma / n : null;
  }
  return medias;
}

/** Estado do aluno a partir do resumo (sem notas). */
export function estadoDoAluno(resumo, alunoId, diasParado = 14) {
  const exames = dados.exames.filter((e) => e.alunoId === alunoId);
  const praticos = exames.filter((e) => e.tipo !== "codigo");
  if (praticos.some((e) => e.resultado === "APROVADO")) return { texto: "Aprovado no exame", tipo: "forte" };
  const marcado = praticos.find((e) => !e.resultado);
  if (marcado) return { texto: `Exame a ${dataCurta(marcado.inicio)}`, tipo: "principal" };
  const codigo = exames.find((e) => e.tipo === "codigo" && !e.resultado);
  if (codigo) return { texto: `Código a ${dataCurta(codigo.inicio)}`, tipo: "principal" };
  if (!resumo) return { texto: "Sem aulas", tipo: "neutro" };
  if (resumo.pronto) return { texto: "Pronto para exame", tipo: "forte" };
  if (Date.now() - resumo.ultimaAula > diasParado * 86_400_000) return { texto: "Parado", tipo: "aviso" };
  return { texto: `${resumo.competenciasProntas}/12 competências`, tipo: "neutro" };
}
