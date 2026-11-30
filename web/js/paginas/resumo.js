// Resumo da escola: números principais, alertas e médias por competência (sem notas individuais).
import { dados, alunos, instrutores, pedidosPorResponder } from "../app.js";
import { esc, inicioDaSemana, maisDias, dataCurta, formatarMedia, COMPETENCIAS, DIA_MS } from "../util.js";
import { barrasCompetencias, mediasDasEstatisticas } from "./comum.js";

export function paginaResumo(raiz) {
  const listaAlunos = alunos();
  const resumos = new Map(dados.resumos.map((r) => [r.id, r]));
  const segunda = inicioDaSemana(new Date()).getTime();
  const domingo = maisDias(new Date(segunda), 7).getTime();
  const daSemana = dados.marcacoes.filter((m) => m.inicio >= segunda && m.inicio < domingo);
  const prontos = listaAlunos.filter((a) => resumos.get(a.id)?.pronto);
  const pedidos = pedidosPorResponder();
  const medias = mediasDasEstatisticas(dados.estatisticas);
  const totalAulas = dados.estatisticas.reduce((s, e) => s + (e.aulas ?? 0), 0);

  // Alertas
  const alertas = [];
  const agora = Date.now();
  for (const a of listaAlunos) {
    const r = resumos.get(a.id);
    const temProxima = dados.marcacoes.some((m) => m.alunoId === a.id && m.inicio > agora && m.estado !== "REALIZADA");
    if (r && agora - r.ultimaAula > 14 * DIA_MS && !temProxima) {
      const dias = Math.floor((agora - r.ultimaAula) / DIA_MS);
      alertas.push([`${a.nome} sem aulas há ${dias} dias`, `Última aula a ${dataCurta(r.ultimaAula)}. Sem marcações futuras.`]);
    }
  }
  const fracas = COMPETENCIAS.filter((c) => medias[c.id] !== null && medias[c.id] < 4)
    .sort((x, y) => medias[x.id] - medias[y.id]);
  if (fracas.length) {
    const c = fracas[0];
    alertas.push([`${c.nome} abaixo de 4 na escola`, `Média ${formatarMedia(medias[c.id])}. É a competência mais fraca.`]);
  }
  if (pedidos.length) {
    alertas.push([`${pedidos.length} ${pedidos.length === 1 ? "pedido" : "pedidos"} de aula por responder`, "Responde no Calendário."]);
  }

  raiz.innerHTML = `
    <div class="cabecalho">
      <div><h1>Resumo da escola</h1><p class="sub">Semana de ${dataCurta(segunda)} a ${dataCurta(domingo - DIA_MS)}</p></div>
    </div>

    <div class="grelha-numeros">
      ${numero("Alunos", listaAlunos.length, `${instrutores().length} instrutores`)}
      ${numero("Marcações na semana", daSemana.length, `${pedidos.length} pedidos por responder`)}
      ${numero("Prontos para exame", prontos.length, prontos.map((a) => a.nome).slice(0, 2).join(", ") || "Ainda nenhum")}
      ${numero("Aulas registadas", totalAulas, "Desde o início")}
    </div>

    <section class="cartao">
      <h2>Alertas</h2>
      ${alertas.length === 0 ? `<p class="nota">Sem alertas.</p>` : `<div style="display: flex; flex-direction: column; gap: 10px">
        ${alertas.map(([t, s]) => `<div class="alerta"><div><strong>${esc(t)}</strong><small>${esc(s)}</small></div></div>`).join("")}
      </div>`}
    </section>

    <section class="cartao">
      <h2>Média por competência na escola</h2>
      <p class="nota" style="margin: -6px 0 14px">O que os alunos mais precisam de treinar. Calculado sem ler as notas de cada aluno. A linha marca o mínimo 4.</p>
      ${barrasCompetencias(medias)}
    </section>`;
}

function numero(rotulo, valor, nota) {
  return `<div class="cartao numero"><span>${esc(rotulo)}</span><strong>${esc(valor)}</strong><small>${esc(nota)}</small></div>`;
}
