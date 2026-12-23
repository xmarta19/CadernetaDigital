// Calendário: a semana de um instrutor, ou um dia com todos os instrutores lado a lado.
// Mostra os pedidos dos alunos e deixa marcar aulas nos blocos livres.
import { dados, instrutores, alunos, nomeDe, gruposDePedidos, respostas, desenhar, estaAtivo, definicoes, ocupados, semAcesso } from "../app.js";
import { marcar, aceitar, apagarMarcacao, apagarAviso, grupoSeguido } from "../acoes.js";
import { perguntarCancelar, avisarCodigo, SEM_INSTRUTOR } from "./exames.js";
import { executar, ligarJanela } from "./comum.js";
import { esc, lerDia, horasDoDia, horasDaSemana, inicioDoBloco, inicioDaSemana, maisDias, nomeDia, diaEMes, dataEHora, dataCurta, semAcentos, ultimoDia } from "../util.js";

const TODOS = "todos";
const DIA_MS = 86_400_000;

export function paginaCalendario(raiz, _parametro, estado) {
  // Um instrutor sem acesso continua a aparecer enquanto tiver aulas por dar, para se poderem cancelar.
  const listaInstrutores = instrutores().filter((i) => estaAtivo(i) || [...ocupados(i.id)].some((t) => t > Date.now()));
  // Por omissão vê-se tudo: o dia de hoje com todos os instrutores.
  if (!estado.instrutorId || (estado.instrutorId !== TODOS && !listaInstrutores.some((i) => i.id === estado.instrutorId))) {
    estado.instrutorId = TODOS;
  }
  const todos = estado.instrutorId === TODOS;
  const horario = definicoes().horario;
  const aberto = (d) => horasDoDia(d, horario).length > 0;
  const agora = Date.now();
  const pedidos = gruposDePedidos().map((g) => ({ m: g[0], n: g.length }));
  const listaRespostas = respostas();

  // Filtros
  estado.filtro ??= "tudo";
  estado.procura ??= "";
  estado.escondidos ??= [];
  estado.soComAulas ??= false;
  filtroAtual = { filtro: estado.filtro, procura: semAcentos(estado.procura.trim()) };

  // Semana (um instrutor) ou dia (todos os instrutores)
  estado.semana ??= 0;
  // Com o painel aberto de um dia para o outro, quem estava no dia de hoje passa para o novo.
  const diaDeHoje = proximoAberto(hojeMeiaNoite(), 1, aberto).getTime();
  if (estado.dia === undefined || estado.dia === estado.diaDeHoje) estado.dia = diaDeHoje;
  estado.diaDeHoje = diaDeHoje;
  const dia = new Date(estado.dia);
  const segunda = todos ? inicioDaSemana(dia) : maisDias(inicioDaSemana(new Date()), 7 * estado.semana);
  const idsAVer = todos ? listaInstrutores.map((i) => i.id) : [estado.instrutorId];
  // Um dia que a escola fechou depois de haver aulas marcadas continua à vista.
  const diasDaSemana = [0, 1, 2, 3, 4, 5, 6].map((n) => maisDias(segunda, n))
    .filter((d) => aberto(d) || horasOcupadas([d], idsAVer).length > 0);
  const eHoje = todos ? mesmoDia(dia, new Date()) : estado.semana === 0;
  const visiveis = listaInstrutores
    .filter((i) => !estado.escondidos.includes(i.id))
    .filter((i) => !estado.soComAulas || temAulas(i.id, dia));

  const subtitulo = todos
    ? `${dataCurta(dia.getTime())}${aberto(dia) ? "" : " - fechado"}`
    : `Semana de ${diaEMes(diasDaSemana[0] ?? segunda)} a ${diaEMes(diasDaSemana[diasDaSemana.length - 1] ?? segunda)}`;

  raiz.innerHTML = `
    <div class="cabecalho">
      <div>
        <h1>Calendário</h1>
        <p class="sub">${esc(subtitulo)}</p>
      </div>
      <div class="acoes">
        <label class="campo" style="flex-direction: row; align-items: center; gap: 8px">Instrutor
          <select id="instrutor">
            <option value="${TODOS}" ${todos ? "selected" : ""}>Todos</option>
            ${listaInstrutores.map((i) => `<option value="${esc(i.id)}" ${i.id === estado.instrutorId ? "selected" : ""}>${esc(i.nome)}</option>`).join("")}
          </select>
        </label>
        <label class="campo" style="flex-direction: row; align-items: center; gap: 8px">Ir para
          <input id="ir-para" type="date" min="2000-01-01" max="${ultimoDia()}" value="${dataIso(todos ? dia : segunda)}">
        </label>
        ${todos ? "" : `<button class="botao secundario pequeno" id="anterior" aria-label="Semana anterior">‹</button>`}
        <button class="botao secundario pequeno" id="hoje" ${eHoje ? "disabled" : ""}>${todos ? "Hoje" : "Esta semana"}</button>
        ${todos ? "" : `<button class="botao secundario pequeno" id="seguinte" aria-label="Semana seguinte">›</button>`}
      </div>
    </div>

    <div class="lado-a-lado">
      <section class="cartao principal" aria-label="${todos ? "Agenda do dia" : "Agenda da semana"}">
        ${todos ? faixaDias(diasDaSemana, dia, visiveis) : ""}
        ${barraFiltros(estado, todos, listaInstrutores)}
        <div class="legenda">
          <span><i style="background: var(--verde-claro); border: 1px solid #b9cfc0"></i>Marcada</span>
          <span><i style="background: var(--laranja-claro); border: 1px dashed var(--laranja-borda)"></i>Pedido por responder</span>
          <span><i style="background: #fff; border: 1px dashed var(--verde)"></i>À espera do aluno</span>
          <span><i style="background: var(--variante)"></i>Realizada</span>
          <span><i style="background: #fff; border: 1.5px solid var(--laranja)"></i>Exame prático</span>
          <span><i style="background: #fff; border: 1.5px solid var(--verde)"></i>Aula teórica</span>
          <span><i style="background: #fff; border: 1px solid var(--contorno)"></i>Livre</span>
          <span><i style="background: #f4f5f3"></i>Já passou</span>
          ${todos ? "" : `<span><i class="fechado"></i>Fechado</span>`}
        </div>
        ${listaInstrutores.length === 0 ? `<p class="nota">Ainda não há instrutores. Convida um na página Convites.</p>`
          : todos ? (visiveis.length ? grelhaDia(dia, visiveis, horario, agora) : `<p class="nota">Nenhum instrutor com estes filtros.</p>`)
            : grelhaSemana(diasDaSemana, estado.instrutorId, horario, agora)}
      </section>

      <div class="lateral coluna-lateral">
      <section class="cartao" aria-label="Pedidos dos alunos">
        <h2>Pedidos dos alunos ${pedidos.length ? `<span class="chip aviso">${pedidos.length}</span>` : ""}</h2>
        ${pedidos.length === 0 ? `<p class="nota">Não há pedidos por responder.</p>` : ""}
        <div style="display: flex; flex-direction: column; gap: 10px">
          ${pedidos.map(({ m, n }) => `
            <div class="pedido">
              <button class="ver-pedido" data-ver-pedido="${esc(m.id)}" title="Ver no calendário">
                <strong>${esc(nomeDe(m.alunoId))}</strong>
                <span class="nota">${esc(dataEHora(m.inicio))}${n > 1 ? `, ${n} aulas` : ""} - ${esc(nomeDe(m.instrutorId))}</span>
              </button>
              <div class="botoes">
                <button class="botao principal pequeno" data-aceitar="${esc(m.id)}">Aceitar</button>
                <button class="botao secundario pequeno" data-recusar="${esc(m.id)}">Recusar</button>
              </div>
            </div>`).join("")}
        </div>
      </section>
      ${listaRespostas.length === 0 ? "" : `
      <section class="cartao" aria-label="Por remarcar">
        <h2>Por remarcar</h2>
        <div style="display: flex; flex-direction: column; gap: 10px">
          ${listaRespostas.map((r) => `
            <div class="pedido">
              <div>
                <div class="linha-estado">
                  <strong>${esc(nomeDe(r.alunoId))}</strong>
                  <span class="chip ${r.recusou ? "aviso" : "neutro"}">${r.recusou ? "Recusou" : "Sem resposta"}</span>
                </div>
                <div class="nota">${esc(dataEHora(r.inicio))}${r.quantas > 1 ? `, ${r.quantas} aulas` : ""} - ${esc(nomeDe(r.instrutorId))}</div>
              </div>
              <div class="botoes">
                <button class="botao principal pequeno" data-propor="${esc(r.id)}">Propor outra</button>
                <button class="botao secundario pequeno" data-ok-resposta="${esc(r.id)}">Ok</button>
              </div>
            </div>`).join("")}
        </div>
      </section>`}
      </div>
    </div>`;

  raiz.querySelector("#instrutor").addEventListener("change", (e) => {
    estado.instrutorId = e.target.value;
    estado.aPropor = null;
    desenhar();
  });
  // Setas: de semana em semana (na faixa dos dias, ou no cabeçalho quando é um instrutor).
  const andar = (passo) => {
    if (todos) estado.dia = proximoAberto(maisDias(dia, 7 * passo), 1, aberto).getTime();
    else estado.semana += passo;
    desenhar();
  };
  raiz.querySelectorAll("#anterior, [data-semana='-1']").forEach((b) => b.addEventListener("click", () => andar(-1)));
  raiz.querySelectorAll("#seguinte, [data-semana='1']").forEach((b) => b.addEventListener("click", () => andar(1)));

  // Filtros
  raiz.querySelectorAll("[data-filtro]").forEach((b) =>
    b.addEventListener("click", () => { estado.filtro = b.dataset.filtro; desenhar(); }));
  raiz.querySelector("#procura")?.addEventListener("input", (e) => { estado.procura = e.target.value; desenhar(); });
  raiz.querySelectorAll("[data-mostrar]").forEach((c) =>
    c.addEventListener("change", () => {
      const id = c.dataset.mostrar;
      estado.escondidos = c.checked ? estado.escondidos.filter((x) => x !== id) : [...estado.escondidos, id];
      estado.abertoInstrutores = true;
      desenhar();
    }));
  raiz.querySelector(".escolher-instrutores")?.addEventListener("toggle", (e) => { estado.abertoInstrutores = e.target.open; });
  raiz.querySelector("#so-com-aulas")?.addEventListener("change", (e) => { estado.soComAulas = e.target.checked; desenhar(); });
  raiz.querySelector("#hoje").addEventListener("click", () => {
    if (todos) estado.dia = proximoAberto(hojeMeiaNoite(), 1, aberto).getTime();
    else estado.semana = 0;
    desenhar();
  });
  // Escolher qualquer dia (de qualquer mês) mostra esse dia, ou a semana desse dia.
  // Escrita no teclado, a data só conta no Enter ou ao sair do campo: a meio já é válida, mas é outra.
  const campoIr = raiz.querySelector("#ir-para");
  let aoParar;
  const irPara = () => {
    clearTimeout(aoParar);
    delete campoIr.dataset.aEscrever;
    if (campoIr.value && campoIr.validity.valid) {
      const escolhido = lerDia(campoIr.value);
      if (todos) estado.dia = escolhido.getTime();
      else estado.semana = Math.round((inicioDaSemana(escolhido) - inicioDaSemana(new Date())) / (7 * DIA_MS));
    }
    desenhar();
  };
  campoIr.addEventListener("pointerdown", () => { delete campoIr.dataset.aEscrever; });
  campoIr.addEventListener("keydown", (ev) => {
    if (ev.key === "Enter") irPara();
    else if (ev.key !== "Tab" && ev.key !== "Shift") {
      campoIr.dataset.aEscrever = "sim";
      // Uma data deixada a meio não segura a página: 10 segundos depois da última tecla, segue.
      clearTimeout(aoParar);
      aoParar = setTimeout(() => { if (campoIr.isConnected) irPara(); }, 10_000);
    }
  });
  campoIr.addEventListener("change", () => { if (!campoIr.dataset.aEscrever) irPara(); });
  campoIr.addEventListener("blur", () => { if (campoIr.dataset.aEscrever) setTimeout(irPara); });
  raiz.querySelectorAll("[data-dia]").forEach((b) =>
    b.addEventListener("click", () => { estado.dia = Number(b.dataset.dia); desenhar(); }));

  // Mostra o dia (ou a semana do instrutor) de uma aula, com o que for preciso à vista.
  const mostrarDia = (instrutorId, inicio, filtro) => {
    const d = new Date(inicio);
    d.setHours(0, 0, 0, 0);
    if (todos) {
      estado.dia = d.getTime();
      estado.escondidos = estado.escondidos.filter((id) => id !== instrutorId);
    } else {
      estado.instrutorId = instrutorId;
      estado.semana = Math.round((inicioDaSemana(d) - inicioDaSemana(new Date())) / (7 * DIA_MS));
    }
    if (filtro !== estado.filtro && estado.filtro !== "tudo") estado.filtro = "tudo";
    estado.procura = "";
  };

  // Clicar num pedido mostra o dia com o pedido em destaque.
  raiz.querySelectorAll("[data-ver-pedido]").forEach((b) =>
    b.addEventListener("click", () => {
      const m = dados.marcacoes.find((x) => x.id === b.dataset.verPedido);
      if (!m) return;
      mostrarDia(m.instrutorId, m.inicio, "pedidos");
      destaque = m.id;
      desenhar();
    }));

  // Outra ação qualquer esquece o aluno de "Propor outra". Andar pelos dias não.
  raiz.querySelectorAll("#hoje, [data-ver-pedido], [data-aceitar], [data-recusar], [data-ok-resposta], [data-cancelar], [data-cancelar-exame]")
    .forEach((b) => b.addEventListener("click", () => { estado.aPropor = null; }));

  // Propor outra hora: mostra os livres desse dia; o bloco escolhido já vem com o aluno e "O aluno confirma".
  raiz.querySelectorAll("[data-propor]").forEach((b) =>
    b.addEventListener("click", () => {
      const r = listaRespostas.find((x) => x.id === b.dataset.propor);
      if (!r) return;
      mostrarDia(r.instrutorId, r.inicio, "livres");
      estado.aPropor = r.alunoId;
      desenhar();
    }));
  raiz.querySelectorAll("[data-ok-resposta]").forEach((b) =>
    b.addEventListener("click", () => {
      const r = listaRespostas.find((x) => x.id === b.dataset.okResposta);
      if (r) executar(() => (r.recusou ? apagarAviso(r.id) : apagarMarcacao(r.ids)));
    }));
  // O destaque dura só este desenho.
  if (destaque) {
    raiz.querySelector(".bloco.destaque")?.scrollIntoView({ block: "center", inline: "nearest", behavior: "smooth" });
    destaque = null;
  }

  // Aulas seguidas: aceitar, recusar e cancelar tratam o grupo inteiro.
  const doGrupo = (id) => {
    const m = dados.marcacoes.find((x) => x.id === id);
    return m ? grupoSeguido(m, dados.marcacoes).map((x) => x.id) : [id];
  };
  raiz.querySelectorAll("[data-aceitar]").forEach((b) =>
    b.addEventListener("click", () => executar(() => aceitar(doGrupo(b.dataset.aceitar)), "Pedido aceite")));
  raiz.querySelectorAll("[data-recusar]").forEach((b) =>
    b.addEventListener("click", () => {
      if (confirm("Recusar este pedido?")) executar(() => apagarMarcacao(doGrupo(b.dataset.recusar), true), "Pedido recusado");
    }));
  raiz.querySelectorAll("[data-livre]").forEach((b) =>
    b.addEventListener("click", () => abrirNovaMarcacao(b.dataset.instrutor, Number(b.dataset.livre), estado)));
  raiz.querySelectorAll("[data-cancelar-exame]").forEach((b) =>
    b.addEventListener("click", () => perguntarCancelar(b.dataset.cancelarExame)));
  raiz.querySelectorAll("[data-cancelar]").forEach((b) =>
    b.addEventListener("click", () => {
      const m = dados.marcacoes.find((x) => x.id === b.dataset.cancelar);
      const grupo = m ? grupoSeguido(m, dados.marcacoes) : [];
      const proposta = m?.estado === "PROPOSTA";
      const texto = proposta ? "a proposta a" : grupo.length > 1 ? `as ${grupo.length} aulas seguidas de` : "a aula de";
      if (m && confirm(`Cancelar ${texto} ${nomeDe(m.alunoId)} (${dataEHora(grupo[0].inicio)})?`)) {
        executar(() => apagarMarcacao(grupo.map((x) => x.id), true), proposta ? "Proposta cancelada" : "Marcação cancelada");
      }
    }));
}

/** Marcações de um instrutor, por hora de início. */
function agendaDe(instrutorId) {
  return new Map(dados.marcacoes.filter((m) => m.instrutorId === instrutorId).map((m) => [m.inicio, m]));
}

/** Teórica do instrutor que ocupa o bloco que começa em [inicio], se houver. */
function teoricaNoBloco(instrutorId, inicio) {
  return dados.teoricas.find((t) => t.instrutorId === instrutorId && inicio >= t.inicio && inicio < t.inicio + t.blocos * 3_600_000);
}

/**
 * Horas com aulas ou teóricas destes instrutores nestes dias. Juntam-se às horas do horário,
 * para nada marcado desaparecer se o horário mudar depois.
 */
function horasOcupadas(dias, instrutorIds) {
  const ids = new Set(instrutorIds);
  const dentro = (inicio) => dias.some((d) => new Date(inicio).toDateString() === d.toDateString());
  const inicios = [
    ...dados.marcacoes.filter((m) => ids.has(m.instrutorId)).map((m) => m.inicio),
    ...dados.teoricas.filter((t) => ids.has(t.instrutorId))
      .flatMap((t) => Array.from({ length: t.blocos }, (_, k) => t.inicio + k * 3_600_000)),
  ];
  return inicios.filter(dentro).map((i) => new Date(i).getHours());
}

const juntarHoras = (a, b) => [...new Set([...a, ...b])].sort((x, y) => x - y);

/** Uma semana de um instrutor: uma coluna por dia aberto. */
function grelhaSemana(dias, instrutorId, horario, agora) {
  const agenda = agendaDe(instrutorId);
  return `
    <div class="tabela-caixa">
      <div class="semana" style="grid-template-columns: 56px repeat(${dias.length}, minmax(0, 1fr))">
        <span></span>
        ${dias.map((d) => `<div class="dia"><span>${nomeDia(d)}</span><strong>${d.getDate()}</strong></div>`).join("")}
        ${juntarHoras(horasDaSemana(horario), horasOcupadas(dias, [instrutorId])).map((h) => `
          <span class="hora">${String(h).padStart(2, "0")}:00</span>
          ${dias.map((d) => bloco(d, h, agenda, agora, instrutorId)).join("")}
        `).join("")}
      </div>
    </div>`;
}

/** Um dia com todos os instrutores: uma coluna por instrutor. */
function grelhaDia(dia, lista, horario, agora) {
  const horas = juntarHoras(horasDoDia(dia, horario), horasOcupadas([dia], lista.map((i) => i.id)));
  if (horas.length === 0) return `<p class="nota">A escola está fechada neste dia.</p>`;
  const agendas = new Map(lista.map((i) => [i.id, agendaDe(i.id)]));
  return `
    <div class="tabela-caixa">
      <div class="semana" style="grid-template-columns: 56px repeat(${lista.length}, minmax(140px, 1fr))">
        <span></span>
        ${lista.map((i) => `<div class="dia"><strong style="font-size: 14px">${esc(i.nome)}</strong></div>`).join("")}
        ${horas.map((h) => `
          <span class="hora">${String(h).padStart(2, "0")}:00</span>
          ${lista.map((i) => bloco(dia, h, agendas.get(i.id), agora, i.id)).join("")}
        `).join("")}
      </div>
    </div>`;
}

/** Os dias abertos da semana, a toda a largura, com setas e quantas aulas e pedidos tem cada dia. */
function faixaDias(dias, escolhido, visiveis) {
  const ids = new Set(visiveis.map((i) => i.id));
  const doDia = (d) => dados.marcacoes.filter((m) => ids.has(m.instrutorId) && mesmoDia(new Date(m.inicio), d));
  return `<div class="faixa-dias" style="grid-template-columns: 32px repeat(${dias.length}, minmax(0, 1fr)) 32px">
    <button class="seta" id="dias-antes" data-semana="-1" aria-label="Semana anterior">‹</button>
    ${dias.map((d) => {
      const sel = mesmoDia(d, escolhido);
      const ms = doDia(d);
      const marcadas = ms.filter((m) => m.estado === "MARCADA" || m.estado === "REALIZADA");
      const aulas = marcadas.filter((m) => !m.exameId).length;
      const exames = new Set(marcadas.map((m) => m.exameId).filter(Boolean)).size;
      const pedidos = ms.filter((m) => m.estado === "PEDIDA" && m.inicio > Date.now()).length;
      const resumo = pedidos ? `<em class="pedidos">${pedidos} ${pedidos === 1 ? "pedido" : "pedidos"}</em>`
        : !aulas && exames ? `<em>${exames} ${exames === 1 ? "exame" : "exames"}</em>`
          : `<em>${aulas} ${aulas === 1 ? "aula" : "aulas"}</em>`;
      return `<button id="dia-${d.getTime()}" aria-pressed="${sel}" class="${sel ? "escolhido" : ""}" data-dia="${d.getTime()}">
        <span>${nomeDia(d)}</span><strong>${d.getDate()}</strong>${resumo}</button>`;
    }).join("")}
    <button class="seta" id="dias-depois" data-semana="1" aria-label="Semana seguinte">›</button>
  </div>`;
}

/** Filtros: o que mostrar, procurar um aluno e, na vista de todos, que instrutores aparecem. */
function barraFiltros(estado, todos, lista) {
  const opcoes = [["tudo", "Tudo"], ["marcadas", "Marcadas"], ["pedidos", "Pedidos"], ["livres", "Livres"]];
  const mostrados = lista.filter((i) => !estado.escondidos.includes(i.id)).length;
  return `<div class="filtros">
    <div class="opcoes" role="group" aria-label="Mostrar">
      ${opcoes.map(([v, t]) => `<button id="filtro-${v}" class="${estado.filtro === v ? "escolhido" : ""}" aria-pressed="${estado.filtro === v}" data-filtro="${v}">${t}</button>`).join("")}
    </div>
    <input id="procura" type="search" placeholder="Procurar aluno" value="${esc(estado.procura)}" aria-label="Procurar aluno">
    ${todos ? `
    <details class="escolher-instrutores" ${estado.abertoInstrutores ? "open" : ""}>
      <summary>Instrutores: ${mostrados} de ${lista.length}</summary>
      <div>${lista.map((i) => `<label><input type="checkbox" id="mostrar-${esc(i.id)}" data-mostrar="${esc(i.id)}" ${estado.escondidos.includes(i.id) ? "" : "checked"}> ${esc(i.nome)}</label>`).join("")}</div>
    </details>
    <label class="so-com-aulas"><input type="checkbox" id="so-com-aulas" ${estado.soComAulas ? "checked" : ""}> Esconder quem não tem aulas</label>` : ""}
  </div>`;
}

/** O instrutor tem alguma marcação, pedido ou teórica nesse dia. */
function temAulas(instrutorId, dia) {
  return [...dados.marcacoes, ...dados.teoricas].some((m) => m.instrutorId === instrutorId && mesmoDia(new Date(m.inicio), dia));
}

/** Filtros em uso no desenho atual (usados por bloco()). */
let filtroAtual = { filtro: "tudo", procura: "" };

/** Pedido aberto a partir da lista, para o mostrar em destaque. */
let destaque = null;

/** Um bloco fica esbatido quando não corresponde aos filtros. */
function apagado(tipo, nome) {
  const { filtro, procura } = filtroAtual;
  if (procura && !(nome && semAcentos(nome).includes(procura))) return true;
  if (filtro === "marcadas") return !(tipo === "marcada" || tipo === "realizada" || tipo === "proposta");
  if (filtro === "pedidos") return tipo !== "pedida";
  if (filtro === "livres") return tipo !== "livre";
  return false;
}

function bloco(dia, hora, agenda, agora, instrutorId) {
  const inicio = inicioDoBloco(dia, hora);
  // O que já está marcado mostra-se sempre, mesmo numa hora que deixou de estar no horário.
  const t = teoricaNoBloco(instrutorId, inicio);
  const m = agenda.get(inicio);
  if (!t && !m && !horasDoDia(dia, definicoes().horario).includes(hora)) {
    return `<div class="bloco fechado" title="Fechado" aria-label="Fechado"></div>`;
  }
  if (t) {
    const extra = apagado("marcada", null) ? " apagado" : "";
    const texto = t.inicio === inicio ? esc(t.tema) : "Continua";
    return `<a class="bloco teorica${extra}" href="#teoricas" title="${esc(t.tema)}"><strong>Aula teórica</strong><span class="tema">${texto}</span></a>`;
  }
  if (m) {
    const nomeTexto = nomeDe(m.alunoId);
    const nome = esc(nomeTexto);
    if (m.exameId) return blocoExame(m, inicio, agora, nome, apagado("marcada", nomeTexto) ? " apagado" : "");
    const tipo = { REALIZADA: "realizada", PEDIDA: "pedida", PROPOSTA: "proposta" }[m.estado] ?? "marcada";
    // Aulas seguidas: a primeira diz quantas são, as outras dizem qual é.
    const grupo = grupoSeguido(m, dados.marcacoes);
    const extra = (apagado(tipo, nomeTexto) ? " apagado" : "") + (grupo.some((x) => x.id === destaque) ? " destaque" : "");
    const pos = grupo.findIndex((x) => x.id === m.id);
    const estadoTexto = { realizada: "Realizada", pedida: "Pedido", marcada: "Marcada", proposta: "À espera do aluno" }[tipo];
    const texto = grupo.length > 1 && (pos > 0 || tipo !== "proposta") ? (pos === 0 ? `${grupo.length} aulas seguidas` : `${pos + 1}.ª aula`) : estadoTexto;
    if ((tipo !== "marcada" && tipo !== "proposta") || inicio <= agora) return `<div class="bloco ${tipo}${extra}"><strong>${nome}</strong>${texto}</div>`;
    return `<button class="bloco ${tipo}${extra}" data-cancelar="${esc(m.id)}" title="Clica para cancelar"><strong>${nome}</strong>${texto}</button>`;
  }
  if (inicio <= agora || !estaAtivo(dados.users.find((u) => u.id === instrutorId))) return `<div class="bloco passado"></div>`;
  const extra = apagado("livre", null) ? " apagado" : "";
  return `<button class="bloco${extra}" data-livre="${inicio}" data-instrutor="${esc(instrutorId)}" aria-label="Marcar ${esc(dataEHora(inicio))} com ${esc(nomeDe(instrutorId))}"></button>`;
}

/** Um bloco ocupado por um exame prático. O primeiro diz que é exame; antes da hora, clicar cancela o exame. */
function blocoExame(m, inicio, agora, nome, extra) {
  const exame = dados.exames.find((e) => e.id === m.exameId);
  const primeiro = !exame || exame.inicio === m.inicio;
  const texto = primeiro ? "Exame prático" : "Exame (continua)";
  if (!exame || exame.inicio <= agora) return `<div class="bloco exame${extra}"><strong>${nome}</strong>${texto}</div>`;
  return `<button class="bloco exame${extra}" data-cancelar-exame="${esc(exame.id)}" title="Clica para cancelar o exame"><strong>${nome}</strong>${texto}</button>`;
}

/** Janela para marcar uma aula num bloco livre, com o aluno de "Propor outra" já escolhido, se houver. Fica fora do #app para não desaparecer quando os dados mudam. */
function abrirNovaMarcacao(instrutorId, inicio, estado) {
  const doInstrutor = alunos().filter((a) => a.instrutorId === instrutorId && estaAtivo(a));
  const propor = doInstrutor.some((a) => a.id === estado.aPropor) ? estado.aPropor : null;
  estado.aPropor = null;
  const cabem = seguidasLivres(instrutorId, inicio);
  const janela = document.createElement("dialog");
  janela.innerHTML = `
    <form method="dialog">
      <h2>Nova marcação</h2>
      <p class="nota">${esc(dataCurta(inicio))}, ${esc(dataEHora(inicio).split(", ").pop())} com ${esc(nomeDe(instrutorId))}</p>
      ${doInstrutor.length === 0 ? `<p class="erro">Este instrutor ainda não tem alunos.</p>` : `
      <label class="campo">Aluno
        <select id="aluno-marcacao">${doInstrutor.map((a) => `<option value="${esc(a.id)}" ${a.id === propor ? "selected" : ""}>${esc(a.nome)}</option>`).join("")}</select>
      </label>
      ${cabem > 1 ? `
      <label class="campo">Aulas
        <select id="quantas-marcacao">
          ${Array.from({ length: cabem }, (_, k) => k + 1).map((n) => `<option value="${n}">${n === 1 ? "1 aula" : `${n} seguidas`}</option>`).join("")}
        </select>
      </label>` : ""}
      <label class="campo">Como fica
        <select id="como-marcacao">
          <option value="marcada">Marcada</option>
          <option value="proposta" ${propor ? "selected" : ""}>O aluno confirma (${definicoes().prazoProposta} h)</option>
        </select>
      </label>
      <p class="nota atencao" id="codigo-marcacao" hidden></p>
      <p class="erro" id="erro-marcacao" role="alert" hidden></p>`}
      <div class="botoes">
        <button class="botao secundario" type="button" data-fechar>Cancelar</button>
        <button class="botao" value="marcar" id="marcar-marcacao" ${doInstrutor.length === 0 ? "disabled" : ""}>Marcar</button>
      </div>
    </form>`;
  document.body.appendChild(janela);
  ligarJanela(janela);
  const alunoEscolhido = () => janela.querySelector("#aluno-marcacao").value;
  const quantasEscolhidas = () => Number(janela.querySelector("#quantas-marcacao")?.value ?? 1);
  if (doInstrutor.length) {
    const atualizar = () => avisarCodigo(janela.querySelector("#codigo-marcacao"), alunoEscolhido(), inicio, quantasEscolhidas());
    janela.querySelectorAll("#aluno-marcacao, #quantas-marcacao").forEach((s) => s.addEventListener("change", atualizar));
    atualizar();
    // Com a janela aberta, a escola pode ter tirado o acesso ao instrutor ou ao aluno.
    janela.querySelector("#marcar-marcacao").addEventListener("click", (ev) => {
      const texto = semAcesso(instrutorId) ? SEM_INSTRUTOR : semAcesso(alunoEscolhido()) ? "O aluno está sem acesso." : "";
      const erro = janela.querySelector("#erro-marcacao");
      erro.textContent = texto;
      erro.hidden = !texto;
      if (texto) ev.preventDefault();
    });
  }
  janela.addEventListener("close", async () => {
    if (janela.returnValue === "marcar") {
      const alunoId = alunoEscolhido();
      const quantas = quantasEscolhidas();
      const proposta = janela.querySelector("#como-marcacao").value === "proposta";
      const feito = proposta ? "Proposta enviada ao aluno" : quantas > 1 ? `${quantas} aulas marcadas` : "Aula marcada";
      await executar(() => marcar(alunoId, instrutorId, inicio, quantas, proposta), feito);
    }
    janela.remove();
  });
  janela.showModal();
}

function hojeMeiaNoite() {
  const d = new Date();
  d.setHours(0, 0, 0, 0);
  return d;
}

function mesmoDia(a, b) {
  return a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate();
}

/** O primeiro dia aberto a partir de [d], a andar [passo] dias de cada vez (no máximo 2 semanas). */
function proximoAberto(d, passo, aberto) {
  let dia = new Date(d);
  for (let i = 0; i < 14 && !aberto(dia); i++) dia = maisDias(dia, passo);
  return aberto(dia) ? dia : new Date(d);
}

/** Data no formato do campo de data (AAAA-MM-DD), na hora local. */
function dataIso(d) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}


/** Quantas aulas seguidas cabem a partir de [inicio] (blocos livres no mesmo dia, até ao máximo da escola). */
function seguidasLivres(instrutorId, inicio) {
  const dia = new Date(inicio);
  const horas = horasDoDia(dia, definicoes().horario);
  const ocupado = ocupados(instrutorId);
  let n = 0;
  while (n < definicoes().maxSeguidas && horas.includes(dia.getHours() + n) && !ocupado.has(inicio + n * 3_600_000)) n++;
  return Math.max(1, n);
}
