// Exames práticos: marcar, registar o resultado e cancelar. Só a secretaria e o admin.
// O exame ocupa blocos da agenda do instrutor do aluno, que o acompanha.
import { dados, alunos, nomeDe, avisar, mensagemDeErro, estaAtivo, definicoes, examesPorRegistar } from "../app.js";
import { marcarExame, cancelarExame, registarResultado } from "../acoes.js";
import { esc, dataCurta, horasDoDia, inicioDoBloco } from "../util.js";

const HORA_MS = 3_600_000;
const hh = (h) => `${String(h).padStart(2, "0")}:00`;

/** "Qui, 17 dez, 10:00 - 12:00" */
export function horarioExame(e) {
  const h = new Date(e.inicio).getHours();
  return `${dataCurta(e.inicio)}, ${hh(h)} - ${hh(h + e.blocos)}`;
}

/** Número da tentativa: quantos exames o aluno tem até este, incluído. */
export function tentativa(e) {
  return dados.exames.filter((x) => x.alunoId === e.alunoId && x.inicio <= e.inicio).length;
}

const aprovado = (alunoId) => dados.exames.some((e) => e.alunoId === alunoId && e.resultado === "APROVADO");
const temExameMarcado = (alunoId) => dados.exames.some((e) => e.alunoId === alunoId && !e.resultado);

export function paginaExames(raiz) {
  const agora = Date.now();
  const porRegistar = examesPorRegistar();
  const marcados = dados.exames.filter((e) => !e.resultado && e.inicio > agora).sort((a, b) => a.inicio - b.inicio);
  const resultados = dados.exames.filter((e) => e.resultado).sort((a, b) => b.inicio - a.inicio);
  const com = (e) => `${esc(horarioExame(e))}, com ${esc(nomeDe(e.instrutorId))}`;

  raiz.innerHTML = `
    <div class="cabecalho">
      <div><h1>Exames</h1><p class="sub">Exames práticos</p></div>
      <div class="acoes"><button class="botao principal" id="marcar-exame" type="button">Marcar exame prático</button></div>
    </div>

    ${porRegistar.length ? `
    <section class="cartao">
      <h2>Resultados por registar</h2>
      ${porRegistar.map((e) => `
        <div class="linha-exame">
          <div><strong>${esc(nomeDe(e.alunoId))}</strong><span class="nota">${com(e)}</span></div>
          <div class="botoes">
            <button class="botao pequeno" type="button" data-resultado="APROVADO" data-exame="${esc(e.id)}">Aprovado</button>
            <button class="botao secundario pequeno" type="button" data-resultado="REPROVADO" data-exame="${esc(e.id)}">Reprovado</button>
          </div>
        </div>`).join("")}
    </section>` : ""}

    <section class="cartao">
      <h2>Marcados</h2>
      ${marcados.length === 0 ? `<p class="nota">Sem exames marcados.</p>` : marcados.map((e) => `
        <div class="linha-exame">
          <div><strong>${esc(nomeDe(e.alunoId))}</strong><span class="nota">${com(e)}${tentativa(e) > 1 ? `, ${tentativa(e)}.ª tentativa` : ""}</span></div>
          <button class="botao discreto pequeno" type="button" data-cancelar-exame="${esc(e.id)}">Cancelar</button>
        </div>`).join("")}
    </section>

    <section class="cartao" style="padding: 0; overflow: hidden">
      <h2 style="padding: 16px 18px 0">Resultados</h2>
      <div class="tabela-caixa">
        <table>
          <thead><tr><th>Data</th><th>Aluno</th><th>Instrutor</th><th>Tentativa</th><th>Resultado</th></tr></thead>
          <tbody>
            ${resultados.length === 0 ? `<tr><td colspan="5" class="nota">Ainda sem resultados.</td></tr>` : resultados.map((e) => `
              <tr>
                <td>${esc(dataCurta(e.inicio))}</td>
                <td>${esc(nomeDe(e.alunoId))}</td>
                <td>${esc(nomeDe(e.instrutorId))}</td>
                <td>${tentativa(e)}.ª</td>
                <td><span class="chip ${e.resultado === "APROVADO" ? "forte" : "aviso"}">${e.resultado === "APROVADO" ? "Aprovado" : "Reprovado"}</span></td>
              </tr>`).join("")}
          </tbody>
        </table>
      </div>
    </section>`;

  raiz.querySelector("#marcar-exame").addEventListener("click", () => abrirMarcarExame());

  raiz.querySelectorAll("[data-resultado]").forEach((b) =>
    b.addEventListener("click", async () => {
      const e = dados.exames.find((x) => x.id === b.dataset.exame);
      if (!e) return;
      const texto = b.dataset.resultado === "APROVADO" ? "aprovado" : "reprovado";
      if (!confirm(`Registar ${nomeDe(e.alunoId)} como ${texto}?`)) return;
      await executar(() => registarResultado(e.id, b.dataset.resultado), "Resultado registado");
    }));

  raiz.querySelectorAll("[data-cancelar-exame]").forEach((b) =>
    b.addEventListener("click", () => perguntarCancelar(b.dataset.cancelarExame)));
}

/** Pede confirmação e cancela o exame (também usado no calendário). */
export async function perguntarCancelar(exameId) {
  const e = dados.exames.find((x) => x.id === exameId);
  if (!e) return;
  if (!confirm(`Cancelar o exame de ${nomeDe(e.alunoId)} (${horarioExame(e)})? As horas ficam livres na agenda de ${nomeDe(e.instrutorId)}.`)) return;
  await executar(() => cancelarExame(e), "Exame cancelado");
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

/** Horas do dia em que o exame cabe: [blocos] horas seguidas, livres na agenda do instrutor e ainda por vir. */
function horasLivres(instrutorId, dia, blocos) {
  const horas = horasDoDia(dia, definicoes().horario);
  const ocupados = new Set(dados.marcacoes.filter((m) => m.instrutorId === instrutorId).map((m) => m.inicio));
  const agora = Date.now();
  return horas.filter((h) => {
    const inicio = inicioDoBloco(dia, h);
    return inicio > agora && Array.from({ length: blocos }, (_, k) => k).every((k) =>
      horas.includes(h + k) && !ocupados.has(inicio + k * HORA_MS));
  });
}

/** Data do campo de data (AAAA-MM-DD) na hora local. */
function lerDia(valor) {
  const [a, m, d] = valor.split("-").map(Number);
  return new Date(a, m - 1, d);
}

function dataIso(d) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

/** Janela para marcar um exame prático. Fica fora do #app para não desaparecer quando os dados mudam. */
function abrirMarcarExame() {
  const resumos = new Map(dados.resumos.map((r) => [r.id, r]));
  const lista = alunos().filter((a) => estaAtivo(a) && a.instrutorId && !aprovado(a.id) && !temExameMarcado(a.id));
  const amanha = new Date();
  amanha.setDate(amanha.getDate() + 1);
  const janela = document.createElement("dialog");
  janela.innerHTML = `
    <form method="dialog">
      <h2>Marcar exame prático</h2>
      ${lista.length === 0 ? `<p class="nota">Todos os alunos já têm exame marcado ou foram aprovados.</p>` : `
      <label class="campo">Aluno
        <select id="ex-aluno">${lista.map((a) => `<option value="${esc(a.id)}">${esc(a.nome)}</option>`).join("")}</select>
      </label>
      <p class="nota" id="ex-info"></p>
      <div class="campos-linha">
        <label class="campo">Dia <input id="ex-dia" type="date" min="${dataIso(new Date())}" value="${dataIso(amanha)}"></label>
        <label class="campo">Duração
          <select id="ex-blocos">
            ${[1, 2, 3].map((n) => `<option value="${n}" ${n === 2 ? "selected" : ""}>${n === 1 ? "1 hora" : `${n} horas`}</option>`).join("")}
          </select>
        </label>
      </div>
      <label class="campo">Hora <select id="ex-hora"></select></label>
      <p class="nota" id="ex-sem-horas" hidden>O instrutor não tem horas livres seguidas neste dia.</p>`}
      <div class="botoes">
        <button class="botao secundario" value="cancelar">Cancelar</button>
        ${lista.length ? `<button class="botao" value="marcar" id="ex-marcar">Marcar</button>` : ""}
      </div>
    </form>`;
  document.body.appendChild(janela);

  const campo = (id) => janela.querySelector(id);
  const atualizar = () => {
    if (!lista.length) return;
    const aluno = lista.find((a) => a.id === campo("#ex-aluno").value);
    const pronto = resumos.get(aluno.id)?.pronto;
    const anteriores = dados.exames.filter((e) => e.alunoId === aluno.id).length;
    campo("#ex-info").textContent = [
      `Com ${nomeDe(aluno.instrutorId)}`,
      anteriores ? `${anteriores + 1}.ª tentativa` : null,
      pronto ? null : "ainda não está pronto para exame",
    ].filter(Boolean).join(", ") + ".";
    campo("#ex-info").style.color = pronto ? "" : "var(--laranja-texto)";
    const valor = campo("#ex-dia").value;
    const horas = valor ? horasLivres(aluno.instrutorId, lerDia(valor), Number(campo("#ex-blocos").value)) : [];
    const antes = campo("#ex-hora").value;
    campo("#ex-hora").innerHTML = horas.map((h) => `<option value="${h}" ${String(h) === antes ? "selected" : ""}>${hh(h)}</option>`).join("");
    campo("#ex-sem-horas").hidden = horas.length > 0;
    campo("#ex-marcar").disabled = horas.length === 0;
  };
  if (lista.length) {
    ["#ex-aluno", "#ex-dia", "#ex-blocos"].forEach((id) => campo(id).addEventListener("change", atualizar));
    atualizar();
  }

  janela.addEventListener("close", async () => {
    if (janela.returnValue === "marcar" && lista.length) {
      const aluno = lista.find((a) => a.id === campo("#ex-aluno").value);
      const hora = Number(campo("#ex-hora").value);
      const blocos = Number(campo("#ex-blocos").value);
      const inicio = inicioDoBloco(lerDia(campo("#ex-dia").value), hora);
      await executar(() => marcarExame(aluno.id, aluno.instrutorId, inicio, blocos), "Exame marcado");
    }
    janela.remove();
  });
  janela.showModal();
}
