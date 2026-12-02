// Calendário semanal por instrutor, com os pedidos dos alunos e nova marcação.
import { dados, instrutores, alunos, nomeDe, pedidosPorResponder, avisar, mensagemDeErro, desenhar, estaAtivo, definicoes } from "../app.js";
import { marcar, aceitar, apagarMarcacao } from "../acoes.js";
import { esc, horasDoDia, horasDaSemana, inicioDoBloco, inicioDaSemana, maisDias, nomeDia, diaEMes, dataEHora, dataCurta } from "../util.js";

export function paginaCalendario(raiz, _parametro, estado) {
  const listaInstrutores = instrutores().filter(estaAtivo);
  if (!estado.instrutorId || !listaInstrutores.some((i) => i.id === estado.instrutorId)) {
    estado.instrutorId = listaInstrutores[0]?.id ?? null;
  }
  estado.semana ??= 0;
  const segunda = maisDias(inicioDaSemana(new Date()), 7 * estado.semana);
  // Só os dias em que a escola abre (segundo as definições), incluindo o domingo se abrir.
  const horario = definicoes().horario;
  const dias = [0, 1, 2, 3, 4, 5, 6].map((n) => maisDias(segunda, n)).filter((d) => horasDoDia(d, horario).length > 0);
  const agora = Date.now();
  const daAgenda = new Map(
    dados.marcacoes.filter((m) => m.instrutorId === estado.instrutorId).map((m) => [m.inicio, m]),
  );
  const pedidos = pedidosPorResponder();

  raiz.innerHTML = `
    <div class="cabecalho">
      <div>
        <h1>Calendário</h1>
        <p class="sub">Semana de ${diaEMes(dias[0])} a ${diaEMes(dias[dias.length - 1])}</p>
      </div>
      <div class="acoes">
        <label class="campo" style="flex-direction: row; align-items: center; gap: 8px">Instrutor
          <select id="instrutor">
            ${listaInstrutores.map((i) => `<option value="${esc(i.id)}" ${i.id === estado.instrutorId ? "selected" : ""}>${esc(i.nome)}</option>`).join("")}
          </select>
        </label>
        <button class="botao secundario pequeno" id="anterior" ${estado.semana <= 0 ? "disabled" : ""}>Semana anterior</button>
        <button class="botao secundario pequeno" id="seguinte">Semana seguinte</button>
      </div>
    </div>

    <div class="lado-a-lado">
      <section class="cartao principal" aria-label="Agenda da semana">
        <div class="legenda">
          <span><i style="background: var(--verde-claro); border: 1px solid #b9cfc0"></i>Marcada</span>
          <span><i style="background: var(--laranja-claro); border: 1px dashed var(--laranja-borda)"></i>Pedido por responder</span>
          <span><i style="background: var(--variante)"></i>Realizada</span>
          <span><i style="background: #fff; border: 1px solid var(--contorno)"></i>Livre (clica para marcar)</span>
        </div>
        ${listaInstrutores.length === 0 ? `<p class="nota">Ainda não há instrutores. Convida um na página Convites.</p>` : `
        <div class="tabela-caixa">
          <div class="semana" style="grid-template-columns: 56px repeat(${dias.length}, minmax(0, 1fr))">
            <span></span>
            ${dias.map((d) => `<div class="dia"><span>${nomeDia(d)}</span><strong>${d.getDate()}</strong></div>`).join("")}
            ${horasDaSemana(horario).map((h) => `
              <span class="hora">${String(h).padStart(2, "0")}:00</span>
              ${dias.map((d) => bloco(d, h, daAgenda, agora)).join("")}
            `).join("")}
          </div>
        </div>
        <p class="nota" style="margin-top: 12px">Cada bloco só aceita uma marcação por instrutor. As regras do Firestore recusam a segunda.</p>`}
      </section>

      <section class="cartao lateral" aria-label="Pedidos dos alunos">
        <h2>Pedidos dos alunos ${pedidos.length ? `<span class="chip aviso">${pedidos.length}</span>` : ""}</h2>
        ${pedidos.length === 0 ? `<p class="nota">Não há pedidos por responder.</p>` : ""}
        <div style="display: flex; flex-direction: column; gap: 10px">
          ${pedidos.map((m) => `
            <div class="pedido">
              <div>
                <strong>${esc(nomeDe(m.alunoId))}</strong>
                <div class="nota">${esc(dataEHora(m.inicio))} - ${esc(nomeDe(m.instrutorId))}</div>
              </div>
              <div class="botoes">
                <button class="botao principal pequeno" data-aceitar="${esc(m.id)}">Aceitar</button>
                <button class="botao secundario pequeno" data-recusar="${esc(m.id)}">Recusar</button>
              </div>
            </div>`).join("")}
        </div>
      </section>
    </div>`;

  raiz.querySelector("#instrutor")?.addEventListener("change", (e) => {
    estado.instrutorId = e.target.value;
    desenhar();
  });
  raiz.querySelector("#anterior").addEventListener("click", () => { estado.semana--; desenhar(); });
  raiz.querySelector("#seguinte").addEventListener("click", () => { estado.semana++; desenhar(); });

  raiz.querySelectorAll("[data-aceitar]").forEach((b) =>
    b.addEventListener("click", () => executar(() => aceitar(b.dataset.aceitar), "Pedido aceite")));
  raiz.querySelectorAll("[data-recusar]").forEach((b) =>
    b.addEventListener("click", () => {
      if (confirm("Recusar este pedido? O horário fica livre.")) executar(() => apagarMarcacao(b.dataset.recusar), "Pedido recusado");
    }));
  raiz.querySelectorAll("[data-livre]").forEach((b) =>
    b.addEventListener("click", () => abrirNovaMarcacao(estado.instrutorId, Number(b.dataset.livre))));
  raiz.querySelectorAll("[data-cancelar]").forEach((b) =>
    b.addEventListener("click", () => {
      const m = dados.marcacoes.find((x) => x.id === b.dataset.cancelar);
      if (m && confirm(`Cancelar a aula de ${nomeDe(m.alunoId)} (${dataEHora(m.inicio)})? O horário fica livre.`)) {
        executar(() => apagarMarcacao(m.id), "Marcação cancelada");
      }
    }));
}

function bloco(dia, hora, daAgenda, agora) {
  if (!horasDoDia(dia, definicoes().horario).includes(hora)) return `<div class="bloco fechado">Fechado</div>`;
  const inicio = inicioDoBloco(dia, hora);
  const m = daAgenda.get(inicio);
  if (m) {
    const nome = esc(nomeDe(m.alunoId));
    if (m.estado === "REALIZADA") return `<div class="bloco realizada"><strong>${nome}</strong>Realizada</div>`;
    if (m.estado === "PEDIDA") return `<div class="bloco pedida"><strong>${nome}</strong>Pedido</div>`;
    return inicio > agora
      ? `<button class="bloco marcada" data-cancelar="${esc(m.id)}" title="Clica para cancelar"><strong>${nome}</strong>Marcada</button>`
      : `<div class="bloco marcada"><strong>${nome}</strong>Marcada</div>`;
  }
  if (inicio <= agora) return `<div class="bloco passado"></div>`;
  return `<button class="bloco" data-livre="${inicio}" aria-label="Marcar ${esc(dataEHora(inicio))}"></button>`;
}

async function executar(acao, sucesso) {
  try {
    await acao();
    avisar(sucesso);
  } catch (e) {
    console.warn(e);
    avisar(mensagemDeErro(e));
  }
}

/** Janela para marcar uma aula num bloco livre. Fica fora do #app para não desaparecer quando os dados mudam. */
function abrirNovaMarcacao(instrutorId, inicio) {
  const doInstrutor = alunos().filter((a) => a.instrutorId === instrutorId && estaAtivo(a));
  const janela = document.createElement("dialog");
  janela.innerHTML = `
    <form method="dialog">
      <h2>Nova marcação</h2>
      <p class="nota">${esc(dataCurta(inicio))}, ${esc(dataEHora(inicio).split(", ").pop())} com ${esc(nomeDe(instrutorId))}</p>
      ${doInstrutor.length === 0 ? `<p class="erro">Este instrutor ainda não tem alunos.</p>` : `
      <label class="campo">Aluno
        <select id="aluno-marcacao">${doInstrutor.map((a) => `<option value="${esc(a.id)}">${esc(a.nome)}</option>`).join("")}</select>
      </label>`}
      <div class="botoes">
        <button class="botao secundario" value="cancelar">Cancelar</button>
        <button class="botao" value="marcar" ${doInstrutor.length === 0 ? "disabled" : ""}>Marcar</button>
      </div>
    </form>`;
  document.body.appendChild(janela);
  janela.addEventListener("close", async () => {
    if (janela.returnValue === "marcar") {
      const alunoId = janela.querySelector("#aluno-marcacao").value;
      await executar(() => marcar(alunoId, instrutorId, inicio), "Aula marcada");
    }
    janela.remove();
  });
  janela.showModal();
}
