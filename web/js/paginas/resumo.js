// Resumo da escola: o que há para fazer, os números da semana e as médias por competência (sem notas individuais).
import {
  dados, alunos, instrutores, gruposDePedidos, estaAtivo, definicoes, nomeDe, examesPorRegistar, praticos, codigos, numTeoricas,
  codigoAprovado,
} from "../app.js";
import { esc, inicioDaSemana, maisDias, dataCurta, formatarMedia, COMPETENCIAS, DIA_MS } from "../util.js";
import { barrasCompetencias, mediasDasEstatisticas } from "./comum.js";

export function paginaResumo(raiz) {
  // Quem não tem acesso não conta para as tarefas nem para os números.
  const listaAlunos = alunos().filter(estaAtivo);
  const resumos = new Map(dados.resumos.map((r) => [r.id, r]));
  const segunda = inicioDaSemana(new Date()).getTime();
  const domingo = maisDias(new Date(segunda), 7).getTime();
  const daSemana = dados.marcacoes.filter((m) => m.inicio >= segunda && m.inicio < domingo && !m.exameId
    && (m.estado === "MARCADA" || m.estado === "REALIZADA"));
  const prontos = listaAlunos.filter((a) => resumos.get(a.id)?.pronto
    && !praticos().some((e) => e.alunoId === a.id && e.resultado === "APROVADO"));
  const pedidos = gruposDePedidos().map((g) => g[0]);
  const medias = mediasDasEstatisticas(dados.estatisticas);
  const agora = Date.now();

  // O que há para fazer, cada item leva à página onde se resolve.
  const tarefas = [];
  if (pedidos.length) {
    tarefas.push(["#calendario", `Responder a ${pedidos.length} ${pedidos.length === 1 ? "pedido" : "pedidos"} de aula`,
      `O mais próximo é ${dataCurta(pedidos[0].inicio)}.`]);
  }
  for (const e of examesPorRegistar()) {
    const qual = e.tipo === "codigo" ? "código" : "exame";
    tarefas.push(["#exames", `Registar o resultado do ${qual} de ${nomeDe(e.alunoId)}`, `Foi a ${dataCurta(e.inicio)}.`]);
  }
  const minTeoricas = definicoes().minTeoricas;
  const ultimo = (lista) => lista.reduce((u, e) => (!u || e.inicio > u.inicio ? e : u), null);
  for (const a of listaAlunos) {
    const exames = praticos().filter((e) => e.alunoId === a.id);
    if (exames.some((e) => e.resultado === "APROVADO")) continue;
    if (!codigoAprovado(a.id)) {
      const doAluno = codigos().filter((e) => e.alunoId === a.id);
      const reprovado = ultimo(doAluno);
      const marcado = doAluno.some((e) => !e.resultado);
      if (!marcado && reprovado) {
        tarefas.push(["#exames", `Marcar nova tentativa do código a ${a.nome}`, `Reprovou a ${dataCurta(reprovado.inicio)}.`]);
      } else if (!marcado && numTeoricas(a.id) >= minTeoricas) {
        tarefas.push(["#exames", `Marcar código a ${a.nome}`, `Já tem as ${minTeoricas} teóricas.`]);
      }
    } else if (!exames.some((e) => !e.resultado)) {
      const reprovado = ultimo(exames);
      if (reprovado) {
        tarefas.push(["#exames", `Marcar nova tentativa do exame a ${a.nome}`, `Reprovou a ${dataCurta(reprovado.inicio)}.`]);
      } else if (resumos.get(a.id)?.pronto) {
        tarefas.push(["#exames", `Marcar exame a ${a.nome}`, "Está pronto para exame."]);
      }
    }
    const r = resumos.get(a.id);
    const temProxima = dados.marcacoes.some((m) => m.alunoId === a.id && m.inicio > agora && m.estado !== "REALIZADA" && m.estado !== "PROPOSTA");
    if (r && agora - r.ultimaAula > 14 * DIA_MS && !temProxima) {
      const dias = Math.floor((agora - r.ultimaAula) / DIA_MS);
      tarefas.push(["#calendario", `Marcar aula a ${a.nome}`, `Sem aulas há ${dias} dias e sem marcações futuras.`]);
    }
  }
  // Teóricas: as das últimas 2 semanas que acabaram há mais de 12 horas sem presenças (por instrutor)
  // e a próxima semana vazia.
  const semPresencas = new Map();
  for (const t of dados.teoricas) {
    const fim = t.inicio + t.blocos * 3_600_000;
    if (fim <= agora - DIA_MS / 2 && fim > agora - 14 * DIA_MS && !t.presencas?.length) {
      semPresencas.set(t.instrutorId, [...(semPresencas.get(t.instrutorId) ?? []), t]);
    }
  }
  for (const [instrutorId, lista] of semPresencas) {
    const n = lista.length;
    const antiga = lista.reduce((x, t) => (t.inicio < x.inicio ? t : x));
    tarefas.push(["#teoricas", `Pedir a ${nomeDe(instrutorId)} as presenças de ${n === 1 ? "1 teórica" : `${n} teóricas`}`,
      n === 1 ? `Foi a ${dataCurta(antiga.inicio)}.` : `A mais antiga foi a ${dataCurta(antiga.inicio)}.`]);
  }
  const fimProxima = maisDias(new Date(domingo), 7).getTime();
  const proxima = (t) => t.inicio >= domingo && t.inicio < fimProxima;
  if (dados.teoricas.length && !dados.teoricas.some(proxima)) {
    tarefas.push(["#teoricas", "Marcar as teóricas da próxima semana", `Ainda não há nenhuma a partir de ${dataCurta(domingo)}.`]);
  }
  const mediaMinima = definicoes().mediaMinima;
  const fraca = COMPETENCIAS.filter((c) => medias[c.id] !== null && medias[c.id] < mediaMinima)
    .sort((x, y) => medias[x.id] - medias[y.id])[0];

  raiz.innerHTML = `
    <div class="cabecalho">
      <div><h1>Resumo da escola</h1><p class="sub">Semana de ${dataCurta(segunda)} a ${dataCurta(maisDias(new Date(domingo), -1).getTime())}</p></div>
    </div>

    <section class="cartao">
      <h2>Para fazer</h2>
      ${tarefas.length === 0 ? `<p class="nota">Nada pendente.</p>` : `
      <ul class="tarefas">
        ${tarefas.map(([link, titulo, nota]) => `<li><a href="${link}"><span><strong>${esc(titulo)}</strong><small>${esc(nota)}</small></span><span aria-hidden="true">›</span></a></li>`).join("")}
      </ul>`}
    </section>

    <section class="cartao">
      <h2>Esta semana</h2>
      <dl class="numeros-semana">
        <div><dt>${daSemana.length === 1 ? "aula marcada" : "aulas marcadas"}</dt><dd>${daSemana.length}</dd></div>
        <div><dt>alunos com ${instrutores().filter(estaAtivo).length} ${instrutores().filter(estaAtivo).length === 1 ? "instrutor" : "instrutores"}</dt><dd>${listaAlunos.length}</dd></div>
        <div><dt>${prontos.length === 1 ? "pronto" : "prontos"} para exame</dt><dd>${prontos.length}</dd></div>
      </dl>
    </section>

    <section class="cartao">
      <h2>Média por competência na escola</h2>
      <p class="nota" style="margin: -6px 0 14px">${fraca
        ? `A mais fraca é ${esc(fraca.nome)} (${formatarMedia(medias[fraca.id])}).`
        : `Todas as competências avaliadas estão com média de ${formatarMedia(mediaMinima)} ou mais.`}</p>
      ${barrasCompetencias(medias)}
    </section>`;
}
