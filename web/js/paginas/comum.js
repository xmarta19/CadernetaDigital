// Partes de página usadas em mais do que um sítio.
import { esc, formatarMedia, MEDIA_MINIMA, COMPETENCIAS } from "../util.js";

/** Barras horizontais com a média de cada competência e a linha do mínimo 4. medias: { [id]: número | null } */
export function barrasCompetencias(medias) {
  return `<div class="barras">
    ${COMPETENCIAS.map((c) => {
      const m = medias[c.id];
      const abaixo = m !== null && m !== undefined && m < MEDIA_MINIMA;
      const largura = m ? (m / 5) * 100 : 0;
      return `<div class="barra-linha" role="img" aria-label="${esc(c.nome)}: ${m ? "média " + formatarMedia(m) : "sem avaliações"}">
        <div class="topo"><span>${esc(c.nome)}</span><span class="${abaixo ? "abaixo" : ""}">${formatarMedia(m)}</span></div>
        <div class="barra">
          <div class="valor ${abaixo ? "abaixo" : ""}" style="width: ${largura}%"></div>
          <div class="minimo"></div>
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
export function estadoDoAluno(resumo, diasParado = 14) {
  if (!resumo) return { texto: "Sem aulas", tipo: "neutro" };
  if (resumo.pronto) return { texto: "Pronto para exame", tipo: "forte" };
  if (Date.now() - resumo.ultimaAula > diasParado * 86_400_000) return { texto: "Parado", tipo: "aviso" };
  return { texto: `${resumo.competenciasProntas}/12 competências`, tipo: "neutro" };
}
