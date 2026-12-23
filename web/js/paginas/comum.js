// Partes de página usadas em mais do que um sítio.
import { esc, formatarMedia, COMPETENCIAS, dataCurta } from "../util.js";
import { dados, eAdmin, estaAtivo, avisar, mensagemDeErro, mesmaPessoa, definicoes } from "../app.js";
import { mudarAcesso } from "../acoes.js";

let aGravar = 0;
let livreEm = 0;
const travado = () => aGravar > 0 || Date.now() < livreEm;
/** Os botões travados veem-se como desativados (.a-gravar no CSS). */
const mostrarTravados = () => document.body.classList.toggle("a-gravar", travado());

/** Executa uma escrita e mostra o resultado no fundo do ecrã, se ainda for a mesma pessoa. */
export async function executar(acao, sucesso) {
  const aindaEu = mesmaPessoa();
  aGravar++;
  mostrarTravados();
  try {
    await acao();
    if (sucesso && aindaEu()) avisar(sucesso);
  } catch (e) {
    console.warn(e);
    if (aindaEu()) avisar(mensagemDeErro(e));
  } finally {
    aGravar--;
    livreEm = Date.now() + 500;
    setTimeout(mostrarTravados, 520);
  }
}

const ACOES = ["aceitar", "recusar", "ok-resposta", "cancelar", "cancelar-exame", "corrigir", "resultado", "codigo", "tema", "acesso", "apagar", "apagar-codigo"]
  .map((a) => `[data-${a}]`).join();

/**
 * Enquanto se grava, e meio segundo depois, os botões das listas não respondem: a lista muda de sítio
 * e o segundo clique de um duplo clique caía no botão de outra pessoa.
 */
export function travarCliques(ev) {
  if (travado() && ev.target.closest(ACOES)) ev.stopPropagation();
}

/** Cancelar fecha sem validar. Enter marca, também com o foco numa lista (numa lista aberta só escolhe). */
export function ligarJanela(janela) {
  janela.querySelector("[data-fechar]").addEventListener("click", () => janela.close());
  janela.addEventListener("keydown", (ev) => {
    if (ev.key !== "Enter" || ev.target.tagName !== "SELECT") return;
    if (CSS.supports("selector(:open)") && ev.target.matches(":open")) return;
    ev.preventDefault();
    janela.querySelector("[value='marcar']")?.click();
  });
}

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
      await executar(() => mudarAcesso(b.dataset.acesso, ativo), ativo ? `${nome} pode voltar a entrar` : `Acesso de ${nome} desativado`);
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
  if (!estaAtivo(dados.users.find((u) => u.id === alunoId))) return { texto: "Sem acesso", tipo: "aviso" };
  const exames = dados.exames.filter((e) => e.alunoId === alunoId);
  const praticos = exames.filter((e) => e.tipo !== "codigo");
  if (praticos.some((e) => e.resultado === "APROVADO")) return { texto: "Aprovado no exame", tipo: "forte" };
  if (exames.some((e) => !e.resultado && e.inicio <= Date.now())) return { texto: "Falta o resultado", tipo: "aviso" };
  const marcado = praticos.find((e) => !e.resultado);
  if (marcado) return { texto: `Exame a ${dataCurta(marcado.inicio)}`, tipo: "principal" };
  const codigo = exames.find((e) => e.tipo === "codigo" && !e.resultado);
  if (codigo) return { texto: `Código a ${dataCurta(codigo.inicio)}`, tipo: "principal" };
  if (!resumo) return { texto: "Sem aulas", tipo: "neutro" };
  if (resumo.pronto) return { texto: "Pronto para exame", tipo: "forte" };
  if (Date.now() - resumo.ultimaAula > diasParado * 86_400_000) return { texto: "Parado", tipo: "aviso" };
  return { texto: `${resumo.competenciasProntas}/12 competências`, tipo: "neutro" };
}
