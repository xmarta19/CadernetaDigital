// Página dos instrutores: ocupação da semana, aulas registadas, médias e alunos. Sem notas individuais.
import { dados, alunos, instrutores, eAdmin, estaAtivo, definicoes, ocupados } from "../app.js";
import { esc, inicioDaSemana, maisDias, formatarMedia, COMPETENCIAS, iniciais, blocosPorSemana } from "../util.js";
import { mediasDasEstatisticas, estadoDoAluno, botaoAcesso, ligarBotoesAcesso } from "./comum.js";

export function paginaInstrutores(raiz) {
  // Blocos de 1 hora por semana, segundo o horário da escola.
  const BLOCOS_SEMANA = blocosPorSemana(definicoes().horario);
  const MIN_AULAS = definicoes().minAulas;
  const segunda = inicioDaSemana(new Date()).getTime();
  const domingo = maisDias(new Date(segunda), 7).getTime();
  const resumos = new Map(dados.resumos.map((r) => [r.id, r]));

  raiz.innerHTML = `
    <div class="cabecalho"><div><h1>Instrutores</h1></div></div>
    ${instrutores().length === 0 ? `<p class="nota">Ainda não há instrutores.</p>` : ""}
    <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(min(360px, 100%), 1fr)); gap: 20px">
      ${instrutores().map((i) => {
        const est = dados.estatisticas.find((e) => e.id === i.id);
        const medias = mediasDasEstatisticas(est ? [est] : []);
        const validas = Object.values(medias).filter((m) => m !== null);
        const mediaGeral = validas.length ? validas.reduce((s, m) => s + m, 0) / validas.length : null;
        const marcadas = [...ocupados(i.id)].filter((inicio) => inicio >= segunda && inicio < domingo).length;
        const ocupacao = Math.round((marcadas / BLOCOS_SEMANA) * 100);
        const seus = alunos().filter((a) => a.instrutorId === i.id);
        const fracas = COMPETENCIAS.filter((c) => medias[c.id] !== null).sort((a, b) => medias[a.id] - medias[b.id]).slice(0, 2);
        return `<section class="cartao ${estaAtivo(i) ? "" : "desativado"}" style="display: flex; flex-direction: column; gap: 16px">
          <div style="display: flex; align-items: center; gap: 12px">
            <span class="avatar" style="width: 48px; height: 48px">${esc(iniciais(i.nome))}</span>
            <div style="flex: 1; min-width: 0"><h2>${esc(i.nome)}</h2><span class="nota">${seus.length} ${seus.length === 1 ? "aluno" : "alunos"}${estaAtivo(i) ? "" : " - sem acesso"}</span></div>
            ${botaoAcesso(i)}
          </div>
          <div>
            <div style="display: flex; justify-content: space-between; font-size: 13px; margin-bottom: 6px">
              <span class="nota">Ocupação da semana</span><strong>${marcadas} de ${BLOCOS_SEMANA} blocos (${ocupacao}%)</strong>
            </div>
            <div class="barra"><div class="valor" style="width: ${Math.min(ocupacao, 100)}%"></div></div>
          </div>
          <div class="grelha-numeros" style="grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px">
            <div class="numero"><span>Aulas registadas</span><strong style="font-size: 22px">${esc(est?.aulas ?? 0)}</strong></div>
            <div class="numero"><span>Média dos alunos</span><strong style="font-size: 22px">${formatarMedia(mediaGeral)}</strong></div>
            <div class="numero" style="grid-column: 1 / -1"><span>Mais fracas</span><small>${fracas.map((c) => `${esc(c.nome)} ${formatarMedia(medias[c.id])}`).join(" · ") || "-"}</small></div>
          </div>
          <div style="display: flex; flex-direction: column; gap: 6px">
            ${seus.map((a) => {
              const r = resumos.get(a.id);
              const e = estadoDoAluno(r, a.id);
              const nome = eAdmin() ? `<a href="#aluno/${esc(a.id)}">${esc(a.nome)}</a>` : esc(a.nome);
              return `<div style="display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 12px; border: 1px solid var(--contorno); border-radius: 12px">
                <span style="min-width: 0; overflow-wrap: anywhere">${nome}</span>
                <span style="display: flex; gap: 10px; align-items: center; flex-shrink: 0"><span class="nota">${esc(r?.aulas ?? 0)} / ${MIN_AULAS}</span><span class="chip ${e.tipo}">${esc(e.texto)}</span></span>
              </div>`;
            }).join("")}
          </div>
        </section>`;
      }).join("")}
    </div>`;
  ligarBotoesAcesso(raiz);
}
