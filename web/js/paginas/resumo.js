// Resumo da escola: o que há para fazer, os números da semana e as médias por competência (sem notas individuais).
import { dados, alunos, instrutores, pedidosPorResponder, estaAtivo } from "../app.js";
import { esc, inicioDaSemana, maisDias, dataCurta, formatarMedia, COMPETENCIAS, DIA_MS } from "../util.js";
import { barrasCompetencias, mediasDasEstatisticas } from "./comum.js";

export function paginaResumo(raiz) {
  // Quem não tem acesso não conta para as tarefas nem para os números.
  const listaAlunos = alunos().filter(estaAtivo);
  const resumos = new Map(dados.resumos.map((r) => [r.id, r]));
  const segunda = inicioDaSemana(new Date()).getTime();
  const domingo = maisDias(new Date(segunda), 7).getTime();
  const daSemana = dados.marcacoes.filter((m) => m.inicio >= segunda && m.inicio < domingo);
  const prontos = listaAlunos.filter((a) => resumos.get(a.id)?.pronto);
  const pedidos = pedidosPorResponder();
  const medias = mediasDasEstatisticas(dados.estatisticas);
  const agora = Date.now();

  // O que há para fazer, cada item leva à página onde se resolve.
  const tarefas = [];
  if (pedidos.length) {
    tarefas.push(["#calendario", `Responder a ${pedidos.length} ${pedidos.length === 1 ? "pedido" : "pedidos"} de aula`,
      `O mais próximo é ${dataCurta(pedidos[0].inicio)}.`]);
  }
  for (const a of listaAlunos) {
    const r = resumos.get(a.id);
    const temProxima = dados.marcacoes.some((m) => m.alunoId === a.id && m.inicio > agora && m.estado !== "REALIZADA");
    if (r && agora - r.ultimaAula > 14 * DIA_MS && !temProxima) {
      const dias = Math.floor((agora - r.ultimaAula) / DIA_MS);
      tarefas.push(["#calendario", `Marcar aula a ${a.nome}`, `Sem aulas há ${dias} dias e sem marcações futuras.`]);
    }
  }
  const fraca = COMPETENCIAS.filter((c) => medias[c.id] !== null && medias[c.id] < 4)
    .sort((x, y) => medias[x.id] - medias[y.id])[0];

  raiz.innerHTML = `
    <div class="cabecalho">
      <div><h1>Resumo da escola</h1><p class="sub">Semana de ${dataCurta(segunda)} a ${dataCurta(domingo - DIA_MS)}</p></div>
    </div>

    <section class="cartao">
      <h2>Para fazer</h2>
      ${tarefas.length === 0 ? `<p class="nota">Nada pendente. Os pedidos dos alunos e os alunos sem aulas aparecem aqui.</p>` : `
      <ul class="tarefas">
        ${tarefas.map(([link, titulo, nota]) => `<li><a href="${link}"><span><strong>${esc(titulo)}</strong><small>${esc(nota)}</small></span><span aria-hidden="true">›</span></a></li>`).join("")}
      </ul>`}
    </section>

    <section class="cartao">
      <h2>Esta semana</h2>
      <dl class="numeros-semana">
        <div><dt>aulas marcadas</dt><dd>${daSemana.length}</dd></div>
        <div><dt>alunos com ${instrutores().filter(estaAtivo).length} ${instrutores().filter(estaAtivo).length === 1 ? "instrutor" : "instrutores"}</dt><dd>${listaAlunos.length}</dd></div>
        <div><dt>${prontos.length === 1 ? "pronto" : "prontos"} para exame</dt><dd>${prontos.length}</dd></div>
      </dl>
    </section>

    <section class="cartao">
      <h2>Média por competência na escola</h2>
      <p class="nota" style="margin: -6px 0 14px">${fraca
        ? `A mais fraca é ${esc(fraca.nome)} (${formatarMedia(medias[fraca.id])}).`
        : "Todas as competências avaliadas estão com média de 4 ou mais."} Calculado sem ler as notas de cada aluno. A linha marca o mínimo 4.</p>
      ${barrasCompetencias(medias)}
    </section>`;
}
