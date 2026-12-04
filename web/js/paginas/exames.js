// Exames de código e práticos: marcar, registar o resultado e cancelar. Só a secretaria e o admin.
// O prático ocupa blocos da agenda do instrutor do aluno, que o acompanha. O código não ocupa ninguém.
import {
  dados, alunos, nomeDe, avisar, mensagemDeErro, estaAtivo, definicoes, examesPorRegistar,
  praticos, codigos, numTeoricas, codigoAprovado,
} from "../app.js";
import {
  marcarExame, cancelarExame, registarResultado, marcarExameCodigo, cancelarExameCodigo, registarCodigo,
} from "../acoes.js";
import { esc, dataCurta, dataEHora, horasDoDia, inicioDoBloco, lerDia, dataIso, MAX_ERRADAS } from "../util.js";

const HORA_MS = 3_600_000;
const hh = (h) => `${String(h).padStart(2, "0")}:00`;
const eCodigo = (e) => e.tipo === "codigo";

/** "Qui, 17 dez, 10:00 - 12:00" no prático, "Qui, 17 dez, 10:00" no código. */
export function horarioExame(e) {
  if (eCodigo(e)) return dataEHora(e.inicio);
  const h = new Date(e.inicio).getHours();
  return `${dataCurta(e.inicio)}, ${hh(h)} - ${hh((h + e.blocos) % 24)}`;
}

/** Número da tentativa: quantos exames do mesmo tipo o aluno tem até este, incluído. */
export function tentativa(e) {
  return dados.exames.filter((x) => x.alunoId === e.alunoId && x.tipo === e.tipo && x.inicio <= e.inicio).length;
}

const aprovado = (alunoId) => praticos().some((e) => e.alunoId === alunoId && e.resultado === "APROVADO");
const temPraticoMarcado = (alunoId) => praticos().some((e) => e.alunoId === alunoId && !e.resultado);
const temCodigoMarcado = (alunoId) => codigos().some((e) => e.alunoId === alunoId && !e.resultado);

function textoResultado(e) {
  const r = e.resultado === "APROVADO" ? "Aprovado" : "Reprovado";
  return eCodigo(e) ? `${r}, ${e.erradas} ${e.erradas === 1 ? "errada" : "erradas"}` : r;
}

export function paginaExames(raiz) {
  const agora = Date.now();
  const porRegistar = examesPorRegistar();
  const marcados = dados.exames.filter((e) => !e.resultado && e.inicio > agora).sort((a, b) => a.inicio - b.inicio);
  const resultados = dados.exames.filter((e) => e.resultado).sort((a, b) => b.inicio - a.inicio);
  const onde = (e) => eCodigo(e) ? `Código, ${esc(horarioExame(e))}` : `Prático, ${esc(horarioExame(e))}, com ${esc(nomeDe(e.instrutorId))}`;
  const nTentativa = (e) => (tentativa(e) > 1 ? `, ${tentativa(e)}.ª tentativa` : "");

  raiz.innerHTML = `
    <div class="cabecalho">
      <div><h1>Exames</h1><p class="sub">Código e prático</p></div>
      <div class="acoes">
        <button class="botao secundario" id="marcar-codigo" type="button">Marcar código</button>
        <button class="botao principal" id="marcar-exame" type="button">Marcar exame prático</button>
      </div>
    </div>

    ${porRegistar.length ? `
    <section class="cartao">
      <h2>Resultados por registar</h2>
      ${porRegistar.map((e) => `
        <div class="linha-exame">
          <div><strong>${esc(nomeDe(e.alunoId))}</strong><span class="nota">${onde(e)}</span></div>
          ${eCodigo(e) ? `
          <div class="botoes">
            <label class="nota" for="erradas-${esc(e.id)}">Erradas</label>
            <input class="erradas" id="erradas-${esc(e.id)}" type="number" min="0" max="30" step="1" inputmode="numeric">
            <button class="botao pequeno" type="button" data-codigo="${esc(e.id)}">Registar</button>
            <button class="botao discreto pequeno" type="button" data-cancelar-exame="${esc(e.id)}">Cancelar</button>
          </div>` : `
          <div class="botoes">
            <button class="botao pequeno" type="button" data-resultado="APROVADO" data-exame="${esc(e.id)}">Aprovado</button>
            <button class="botao secundario pequeno" type="button" data-resultado="REPROVADO" data-exame="${esc(e.id)}">Reprovado</button>
            <button class="botao discreto pequeno" type="button" data-cancelar-exame="${esc(e.id)}">Cancelar</button>
          </div>`}
        </div>`).join("")}
    </section>` : ""}

    <section class="cartao">
      <h2>Marcados</h2>
      ${marcados.length === 0 ? `<p class="nota">Sem exames marcados.</p>` : marcados.map((e) => `
        <div class="linha-exame">
          <div><strong>${esc(nomeDe(e.alunoId))}</strong><span class="nota">${onde(e)}${nTentativa(e)}</span></div>
          <button class="botao discreto pequeno" type="button" data-cancelar-exame="${esc(e.id)}">Cancelar</button>
        </div>`).join("")}
    </section>

    <section class="cartao" style="padding: 0; overflow: hidden">
      <h2 style="padding: 16px 18px 0">Resultados</h2>
      <div class="tabela-caixa">
        <table>
          <thead><tr><th>Data</th><th>Aluno</th><th>Exame</th><th>Tentativa</th><th>Resultado</th></tr></thead>
          <tbody>
            ${resultados.length === 0 ? `<tr><td colspan="5" class="nota">Ainda sem resultados.</td></tr>` : resultados.map((e) => `
              <tr>
                <td>${esc(dataCurta(e.inicio))}</td>
                <td>${esc(nomeDe(e.alunoId))}</td>
                <td>${eCodigo(e) ? "Código" : `Prático, com ${esc(nomeDe(e.instrutorId))}`}</td>
                <td>${tentativa(e)}.ª</td>
                <td><span class="chip ${e.resultado === "APROVADO" ? "forte" : "aviso"}">${esc(textoResultado(e))}</span></td>
              </tr>`).join("")}
          </tbody>
        </table>
      </div>
    </section>`;

  raiz.querySelector("#marcar-exame").addEventListener("click", () => abrirMarcarExame());
  raiz.querySelector("#marcar-codigo").addEventListener("click", () => abrirMarcarCodigo());

  raiz.querySelectorAll("[data-resultado]").forEach((b) =>
    b.addEventListener("click", async () => {
      const e = dados.exames.find((x) => x.id === b.dataset.exame);
      if (!e) return;
      const texto = b.dataset.resultado === "APROVADO" ? "aprovado" : "reprovado";
      if (!confirm(`Registar ${nomeDe(e.alunoId)} como ${texto}?`)) return;
      await executar(() => registarResultado(e.id, b.dataset.resultado), "Resultado registado");
    }));

  raiz.querySelectorAll("[data-codigo]").forEach((b) =>
    b.addEventListener("click", async () => {
      const e = dados.exames.find((x) => x.id === b.dataset.codigo);
      const campo = raiz.querySelector(`#erradas-${CSS.escape(b.dataset.codigo)}`);
      const erradas = Number(campo.value);
      if (!e || campo.value === "" || !Number.isInteger(erradas) || erradas < 0 || erradas > 30) {
        avisar("Escreve quantas respostas errou, de 0 a 30.");
        campo.focus();
        return;
      }
      const texto = erradas <= MAX_ERRADAS ? "aprovado" : "reprovado";
      if (!confirm(`${nomeDe(e.alunoId)}: ${erradas} ${erradas === 1 ? "errada" : "erradas"}. Resultado: ${texto}. Registar?`)) return;
      await executar(() => registarCodigo(e.id, erradas), "Resultado registado");
    }));

  raiz.querySelectorAll("[data-cancelar-exame]").forEach((b) =>
    b.addEventListener("click", () => perguntarCancelar(b.dataset.cancelarExame)));
}

/** Pede confirmação e cancela o exame (também usado no calendário). */
export async function perguntarCancelar(exameId) {
  const e = dados.exames.find((x) => x.id === exameId);
  if (!e) return;
  if (eCodigo(e)) {
    if (!confirm(`Cancelar o código de ${nomeDe(e.alunoId)} (${horarioExame(e)})?`)) return;
    await executar(() => cancelarExameCodigo(e), "Exame cancelado");
    return;
  }
  const livres = e.inicio > Date.now() ? ` As horas ficam livres na agenda de ${nomeDe(e.instrutorId)}.` : "";
  if (!confirm(`Cancelar o exame de ${nomeDe(e.alunoId)} (${horarioExame(e)})?${livres}`)) return;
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

/** Blocos ocupados na agenda de um instrutor: marcações e teóricas. */
function ocupados(instrutorId) {
  const s = new Set(dados.marcacoes.filter((m) => m.instrutorId === instrutorId).map((m) => m.inicio));
  for (const t of dados.teoricas.filter((x) => x.instrutorId === instrutorId)) {
    for (let k = 0; k < t.blocos; k++) s.add(t.inicio + k * HORA_MS);
  }
  return s;
}

/** Horas do dia em que o exame cabe: [blocos] horas seguidas, livres na agenda do instrutor e ainda por vir. */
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

/** Janela para marcar um exame prático. Fica fora do #app para não desaparecer quando os dados mudam. */
function abrirMarcarExame() {
  const resumos = new Map(dados.resumos.map((r) => [r.id, r]));
  // Só vai ao prático quem já tem o código aprovado.
  const lista = alunos().filter((a) => estaAtivo(a) && a.instrutorId && codigoAprovado(a.id) && !aprovado(a.id) && !temPraticoMarcado(a.id));
  const amanha = new Date();
  amanha.setDate(amanha.getDate() + 1);
  const janela = document.createElement("dialog");
  janela.innerHTML = `
    <form method="dialog">
      <h2>Marcar exame prático</h2>
      ${lista.length === 0 ? `<p class="nota">Nenhum aluno pode ir ao prático agora: é preciso ter o código aprovado e não ter já um prático marcado.</p>` : `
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
    const anteriores = praticos().filter((e) => e.alunoId === aluno.id).length;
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

/** Janela para marcar um exame de código: aluno, dia e hora. */
function abrirMarcarCodigo() {
  const lista = alunos().filter((a) => estaAtivo(a) && !codigoAprovado(a.id) && !temCodigoMarcado(a.id));
  const minimo = definicoes().minTeoricas;
  const amanha = new Date();
  amanha.setDate(amanha.getDate() + 1);
  const janela = document.createElement("dialog");
  janela.innerHTML = `
    <form method="dialog">
      <h2>Marcar exame de código</h2>
      ${lista.length === 0 ? `<p class="nota">Todos os alunos já têm o código marcado ou aprovado.</p>` : `
      <label class="campo">Aluno
        <select id="co-aluno">${lista.map((a) => `<option value="${esc(a.id)}">${esc(a.nome)}</option>`).join("")}</select>
      </label>
      <p class="nota" id="co-info"></p>
      <div class="campos-linha">
        <label class="campo">Dia <input id="co-dia" type="date" min="${dataIso(new Date())}" value="${dataIso(amanha)}"></label>
        <label class="campo">Hora <input id="co-hora" type="time" step="900" value="10:00"></label>
      </div>
      <p class="erro" id="co-erro" role="alert" hidden></p>`}
      <div class="botoes">
        <button class="botao secundario" value="cancelar">Cancelar</button>
        ${lista.length ? `<button class="botao" value="marcar" id="co-marcar">Marcar</button>` : ""}
      </div>
    </form>`;
  document.body.appendChild(janela);

  const campo = (id) => janela.querySelector(id);
  const inicioEscolhido = () => {
    const [h, m] = campo("#co-hora").value.split(":").map(Number);
    const d = lerDia(campo("#co-dia").value);
    d.setHours(h, m, 0, 0);
    return d.getTime();
  };
  const atualizar = () => {
    const aluno = lista.find((a) => a.id === campo("#co-aluno").value);
    const feitas = numTeoricas(aluno.id);
    const anteriores = codigos().filter((e) => e.alunoId === aluno.id).length;
    campo("#co-info").textContent = [
      `${feitas} de ${minimo} teóricas`,
      anteriores ? `${anteriores + 1}.ª tentativa` : null,
    ].filter(Boolean).join(", ") + ".";
    campo("#co-info").style.color = feitas >= minimo ? "" : "var(--laranja-texto)";
  };
  if (lista.length) {
    campo("#co-aluno").addEventListener("change", atualizar);
    atualizar();
    campo("#co-marcar").addEventListener("click", (ev) => {
      const ok = campo("#co-dia").value && campo("#co-hora").value && inicioEscolhido() > Date.now();
      campo("#co-erro").textContent = ok ? "" : "Escolhe um dia e uma hora que ainda não passaram.";
      campo("#co-erro").hidden = ok;
      if (!ok) ev.preventDefault();
    });
  }

  janela.addEventListener("close", async () => {
    if (janela.returnValue === "marcar" && lista.length) {
      const aluno = lista.find((a) => a.id === campo("#co-aluno").value);
      await executar(() => marcarExameCodigo(aluno.id, inicioEscolhido()), "Código marcado");
    }
    janela.remove();
  });
  janela.showModal();
}
