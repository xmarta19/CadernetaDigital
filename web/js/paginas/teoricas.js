// Aulas teóricas: marcar (uma ou todas as semanas), mudar o tema e cancelar. Só a secretaria e o admin.
// A teórica ocupa a agenda do instrutor que a dá. As presenças marca-as o instrutor, na app.
import { dados, instrutores, nomeDe, avisar, mensagemDeErro, mesmaPessoa, estaAtivo, definicoes, ocupados, semAcesso } from "../app.js";
import { marcarTeorica, cancelarTeorica, mudarTema } from "../acoes.js";
import { SEM_INSTRUTOR } from "./exames.js";
import { executar, ligarJanela } from "./comum.js";
import { esc, dataCurta, dataEHora, horasDoDia, inicioDoBloco, inicioDaSemana, maisDias, lerDia, dataIso, diaEMes, ultimoDia } from "../util.js";

const HORA_MS = 3_600_000;
const hh = (h) => `${String(h).padStart(2, "0")}:00`;

/** "Seg, 7 dez, 19:00 - 20:00" */
export function horarioTeorica(t) {
  const h = new Date(t.inicio).getHours();
  return `${dataCurta(t.inicio)}, ${hh(h)} - ${hh((h + t.blocos) % 24)}`;
}

export function paginaTeoricas(raiz, _parametro, estado) {
  estado.semana ??= 0;
  const segunda = maisDias(inicioDaSemana(new Date()), 7 * estado.semana);
  const domingo = maisDias(segunda, 7);
  const agora = Date.now();
  const daSemana = dados.teoricas
    .filter((t) => t.inicio >= segunda.getTime() && t.inicio < domingo.getTime())
    .sort((a, b) => a.inicio - b.inicio);

  raiz.innerHTML = `
    <div class="cabecalho">
      <div><h1>Teóricas</h1><p class="sub">Semana de ${esc(diaEMes(segunda))}</p></div>
      <div class="acoes">
        <button class="botao secundario pequeno" id="anterior" aria-label="Semana anterior">‹</button>
        <button class="botao secundario pequeno" id="hoje" ${estado.semana === 0 ? "disabled" : ""}>Esta semana</button>
        <button class="botao secundario pequeno" id="seguinte" aria-label="Semana seguinte">›</button>
        <button class="botao principal" id="nova" type="button">Nova aula teórica</button>
      </div>
    </div>

    <section class="cartao">
      ${daSemana.length === 0 ? `<p class="nota">Sem aulas teóricas nesta semana.</p>` : daSemana.map((t) => {
        const n = t.presencas?.length ?? 0;
        const estadoTexto = n ? `${n} ${n === 1 ? "presença" : "presenças"}` : t.inicio > agora ? "Por dar" : "Sem presenças";
        return `
        <div class="linha-exame">
          <div>
            <strong>${esc(horarioTeorica(t))}</strong>
            <span class="nota">${esc(t.tema)}, com ${esc(nomeDe(t.instrutorId))}</span>
            ${t.sumario ? `<span class="nota">${esc(t.sumario)}</span>` : ""}
          </div>
          <div class="botoes">
            <span class="chip ${n ? "principal" : "neutro"}">${estadoTexto}</span>
            <button class="botao discreto pequeno" type="button" data-tema="${esc(t.id)}">Mudar tema</button>
            ${n === 0 ? `<button class="botao discreto pequeno" type="button" data-cancelar="${esc(t.id)}">Cancelar</button>` : ""}
          </div>
        </div>`;
      }).join("")}
    </section>`;

  raiz.querySelector("#anterior").addEventListener("click", () => { estado.semana--; paginaTeoricas(raiz, _parametro, estado); });
  raiz.querySelector("#seguinte").addEventListener("click", () => { estado.semana++; paginaTeoricas(raiz, _parametro, estado); });
  raiz.querySelector("#hoje").addEventListener("click", () => { estado.semana = 0; paginaTeoricas(raiz, _parametro, estado); });
  raiz.querySelector("#nova").addEventListener("click", () => abrirNovaTeorica());

  raiz.querySelectorAll("[data-tema]").forEach((b) =>
    b.addEventListener("click", async () => {
      const t = dados.teoricas.find((x) => x.id === b.dataset.tema);
      const tema = t && prompt("Tema da aula", t.tema)?.trim();
      if (!tema || tema === t.tema) return;
      if (tema.length > 120) return avisar("O tema tem no máximo 120 caracteres.");
      await executar(() => mudarTema(t, tema), "Tema mudado");
    }));

  raiz.querySelectorAll("[data-cancelar]").forEach((b) =>
    b.addEventListener("click", async () => {
      const t = dados.teoricas.find((x) => x.id === b.dataset.cancelar);
      if (!t || !confirm(`Cancelar a teórica de ${horarioTeorica(t)}? As horas ficam livres na agenda de ${nomeDe(t.instrutorId)}.`)) return;
      await executar(() => cancelarTeorica(t), "Teórica cancelada");
    }));
}

/** Horas do dia em que a teórica cabe: [blocos] horas seguidas, livres e ainda por vir. */
function horasLivres(instrutorId, dia, blocos) {
  const horas = horasDoDia(dia, definicoes().horario);
  const ocupado = ocupados(instrutorId);
  const agora = Date.now();
  return horas.filter((h) => {
    const inicio = inicioDoBloco(dia, h);
    return inicio > agora && Array.from({ length: blocos }, (_, k) => k).every((k) =>
      horas.includes(h + k) && !ocupado.has(inicio + k * HORA_MS));
  });
}

/** Janela para marcar uma teórica, ou a mesma teórica todas as semanas até uma data. */
function abrirNovaTeorica() {
  const lista = instrutores().filter(estaAtivo);
  const temas = [...new Set(dados.teoricas.map((t) => t.tema))].sort((a, b) => a.localeCompare(b));
  const amanha = maisDias(new Date(), 1);
  const janela = document.createElement("dialog");
  janela.innerHTML = `
    <form method="dialog">
      <h2>Nova aula teórica</h2>
      ${lista.length === 0 ? `<p class="nota">Ainda não há instrutores. Convida um na página Convites.</p>` : `
      <label class="campo">Instrutor
        <select id="te-instrutor">${lista.map((i) => `<option value="${esc(i.id)}">${esc(i.nome)}</option>`).join("")}</select>
      </label>
      <label class="campo">Tema
        <input id="te-tema" type="text" maxlength="120" list="te-temas">
        <datalist id="te-temas">${temas.map((t) => `<option value="${esc(t)}">`).join("")}</datalist>
      </label>
      <div class="campos-linha">
        <label class="campo">Dia <input id="te-dia" type="date" min="${dataIso(new Date())}" max="${ultimoDia()}" value="${dataIso(amanha)}"></label>
        <label class="campo">Duração
          <select id="te-blocos">${[1, 2, 3].map((n) => `<option value="${n}">${n === 1 ? "1 hora" : `${n} horas`}</option>`).join("")}</select>
        </label>
      </div>
      <label class="campo">Hora <select id="te-hora"></select></label>
      <p class="nota" id="te-sem-horas" hidden>O instrutor não tem horas livres seguidas neste dia.</p>
      <label class="campo-check"><input id="te-repetir" type="checkbox"> Repetir todas as semanas até</label>
      <div class="campo" id="te-ate-caixa" hidden><input id="te-ate" type="date" max="${ultimoDia()}" aria-label="Repetir até"></div>
      <p class="erro" id="te-erro" role="alert" hidden></p>`}
      <div class="botoes">
        <button class="botao secundario" type="button" data-fechar>Cancelar</button>
        ${lista.length ? `<button class="botao" value="marcar" id="te-marcar">Marcar</button>` : ""}
      </div>
    </form>`;
  document.body.appendChild(janela);
  ligarJanela(janela);

  const campo = (id) => janela.querySelector(id);
  let ateEscolhido = false;
  const atualizar = () => {
    const valor = campo("#te-dia").value;
    const horas = valor ? horasLivres(campo("#te-instrutor").value, lerDia(valor), Number(campo("#te-blocos").value)) : [];
    const antes = campo("#te-hora").value;
    campo("#te-hora").innerHTML = horas.map((h) => `<option value="${h}" ${String(h) === antes ? "selected" : ""}>${hh(h)}</option>`).join("");
    campo("#te-sem-horas").hidden = horas.length > 0;
    campo("#te-marcar").disabled = horas.length === 0;
    campo("#te-ate-caixa").hidden = !campo("#te-repetir").checked;
    campo("#te-ate").disabled = !campo("#te-repetir").checked; // escondido e fora dos limites, impedia de marcar
    if (valor) campo("#te-ate").min = valor;
    // A data final anda com o dia, até a pessoa a escolher.
    if (!ateEscolhido && valor) campo("#te-ate").value = [dataIso(maisDias(lerDia(valor), 28)), ultimoDia()].sort()[0];
  };
  if (lista.length) {
    ["#te-instrutor", "#te-dia", "#te-blocos", "#te-repetir"].forEach((id) => campo(id).addEventListener("change", atualizar));
    campo("#te-ate").addEventListener("change", () => { ateEscolhido = true; });
    atualizar();
    // Valida antes de fechar: o tema é obrigatório e a data final não pode ser antes do dia.
    campo("#te-marcar").addEventListener("click", (ev) => {
      const erro = semAcesso(campo("#te-instrutor").value) ? SEM_INSTRUTOR
        : !campo("#te-tema").value.trim() ? "Escreve o tema da aula."
        : campo("#te-repetir").checked && campo("#te-ate").value < campo("#te-dia").value ? "A data final tem de ser depois do dia da aula."
          : "";
      campo("#te-erro").textContent = erro;
      campo("#te-erro").hidden = !erro;
      if (erro) ev.preventDefault();
    });
    ["#te-tema", "#te-instrutor"].forEach((id) => campo(id).addEventListener("input", () => { campo("#te-erro").hidden = true; }));
  }

  janela.addEventListener("close", async () => {
    if (janela.returnValue === "marcar" && lista.length) {
      const instrutorId = campo("#te-instrutor").value;
      const tema = campo("#te-tema").value.trim();
      const blocos = Number(campo("#te-blocos").value);
      const inicio = inicioDoBloco(lerDia(campo("#te-dia").value), Number(campo("#te-hora").value));
      const ate = campo("#te-repetir").checked ? maisDias(lerDia(campo("#te-ate").value), 1).getTime() : inicio + 1;
      janela.remove();
      await marcarVarias(instrutorId, inicio, blocos, tema, ate);
      return;
    }
    janela.remove();
  });
  janela.showModal();
}

/** Marca a teórica em cada semana até [ate]. As semanas com o horário ocupado ficam de fora e são indicadas. */
async function marcarVarias(instrutorId, inicio, blocos, tema, ate) {
  const aindaEu = mesmaPessoa();
  const ocupadas = [];
  let marcadas = 0;
  // Anda pelo calendário e não de 7 em 7 dias certos: assim a hora fica igual quando muda a hora de verão.
  for (let semana = 0; ; semana++) {
    const certo = maisDias(new Date(inicio), 7 * semana).getTime();
    if (certo >= ate) break;
    try {
      await marcarTeorica(instrutorId, certo, blocos, tema);
      marcadas++;
    } catch (e) {
      if (!aindaEu()) return;
      if (e?.message !== "ocupado") {
        console.warn(e);
        avisar(`${mensagemDeErro(e)} Marcadas: ${marcadas}.`);
        return;
      }
      ocupadas.push(dataEHora(certo));
    }
    if (!aindaEu()) return;
  }
  const texto = marcadas === 1 ? "Teórica marcada" : `${marcadas} teóricas marcadas`;
  avisar(ocupadas.length ? `${texto}. Horário ocupado em: ${ocupadas.join("; ")}.` : texto);
}
