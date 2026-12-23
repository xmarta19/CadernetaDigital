// Exames de código e práticos: marcar, registar ou corrigir o resultado e cancelar. Só a secretaria e o admin.
// O prático ocupa blocos da agenda do instrutor do aluno, que o acompanha. O código não ocupa ninguém.
import {
  dados, alunos, nomeDe, avisar, estaAtivo, definicoes, examesPorRegistar,
  praticos, codigos, numTeoricas, codigoAprovado, ocupados, codigoNaHora, semAcesso,
} from "../app.js";
import {
  marcarExame, cancelarExame, registarResultado, marcarExameCodigo, cancelarExameCodigo, registarCodigo,
} from "../acoes.js";
import { executar, ligarJanela } from "./comum.js";
import { esc, dataCurta, dataEHora, horasDoDia, inicioDoBloco, lerDia, dataIso, ultimoDia, MAX_ERRADAS } from "../util.js";

const HORA_MS = 3_600_000;
const hh = (h) => `${String(h).padStart(2, "0")}:00`;
const eCodigo = (e) => e.tipo === "codigo";

/** "Qui, 17 dez, 10:00 - 12:00" no prático, "Qui, 17 dez, 10:00" no código. */
export function horarioExame(e) {
  if (eCodigo(e)) return dataEHora(e.inicio);
  const h = new Date(e.inicio).getHours();
  return `${dataCurta(e.inicio)}, ${hh(h)} - ${hh((h + e.blocos) % 24)}`;
}

export const SEM_INSTRUTOR = "O instrutor está sem acesso.";

/** "10:15" */
const horaDe = (ms) => dataEHora(ms).split(", ").pop();

/** Mostra em [el] se o aluno tem o exame de código às horas que se estão a marcar. Não impede de marcar. */
export function avisarCodigo(el, alunoId, inicio, horas) {
  const codigo = inicio && codigoNaHora(alunoId, inicio, horas);
  el.hidden = !codigo;
  if (codigo) el.textContent = `Este aluno tem o exame de código às ${horaDe(codigo.inicio)}.`;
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

export function paginaExames(raiz, _parametro, estado) {
  // O que já se escreveu não se perde quando os dados mudam.
  estado.erradas ??= {};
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
            <input class="erradas" id="erradas-${esc(e.id)}" type="number" min="0" max="30" step="1" inputmode="numeric" value="${esc(estado.erradas[e.id] ?? "")}">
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
          <thead><tr><th>Data</th><th>Aluno</th><th>Exame</th><th>Tentativa</th><th>Resultado</th><th></th></tr></thead>
          <tbody>
            ${resultados.length === 0 ? `<tr><td colspan="6" class="nota">Ainda sem resultados.</td></tr>` : resultados.map((e) => `
              <tr>
                <td>${esc(dataCurta(e.inicio))}</td>
                <td>${esc(nomeDe(e.alunoId))}</td>
                <td>${eCodigo(e) ? "Código" : `Prático, com ${esc(nomeDe(e.instrutorId))}`}</td>
                <td>${tentativa(e)}.ª</td>
                <td><span class="chip ${e.resultado === "APROVADO" ? "forte" : "aviso"}">${esc(textoResultado(e))}</span></td>
                <td class="acao"><button class="botao discreto pequeno" type="button" data-corrigir="${esc(e.id)}">Corrigir</button></td>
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
      await executar(() => registarResultado(e, b.dataset.resultado), "Resultado registado");
    }));

  raiz.querySelectorAll("input.erradas").forEach((c) =>
    c.addEventListener("input", () => { estado.erradas[c.id.replace("erradas-", "")] = c.value; }));

  raiz.querySelectorAll("[data-codigo]").forEach((b) =>
    b.addEventListener("click", async () => {
      const e = dados.exames.find((x) => x.id === b.dataset.codigo);
      const campo = raiz.querySelector(`#erradas-${CSS.escape(b.dataset.codigo)}`);
      const erradas = lerErradas(campo);
      if (!e || erradas === null) {
        avisar(FALTAM_ERRADAS);
        campo.focus();
        return;
      }
      const texto = erradas <= MAX_ERRADAS ? "aprovado" : "reprovado";
      if (!confirm(`${nomeDe(e.alunoId)}: ${erradas} ${erradas === 1 ? "errada" : "erradas"}. Resultado: ${texto}. Registar?`)) return;
      await executar(() => registarCodigo(e, erradas), "Resultado registado");
    }));

  raiz.querySelectorAll("[data-cancelar-exame]").forEach((b) =>
    b.addEventListener("click", () => perguntarCancelar(b.dataset.cancelarExame)));

  raiz.querySelectorAll("[data-corrigir]").forEach((b) =>
    b.addEventListener("click", () => {
      const e = dados.exames.find((x) => x.id === b.dataset.corrigir);
      if (e?.resultado) abrirCorrigir(e);
    }));
}

const FALTAM_ERRADAS = "Escreve quantas respostas errou, de 0 a 30.";

/** Respostas erradas escritas no campo, ou null se não forem um número de 0 a 30. */
function lerErradas(campo) {
  const n = Number(campo.value);
  return campo.value !== "" && Number.isInteger(n) && n >= 0 && n <= 30 ? n : null;
}

/** Janela para corrigir um resultado já registado. */
function abrirCorrigir(e) {
  const janela = document.createElement("dialog");
  janela.innerHTML = `
    <form method="dialog">
      <h2>Corrigir resultado</h2>
      <p class="nota">${esc(nomeDe(e.alunoId))}, ${eCodigo(e) ? "código" : "prático"}, ${esc(horarioExame(e))}</p>
      ${eCodigo(e) ? `
      <label class="campo">Respostas erradas
        <input id="cr-valor" type="number" min="0" max="30" step="1" inputmode="numeric" value="${esc(e.erradas)}">
      </label>` : `
      <label class="campo">Resultado
        <select id="cr-valor">
          ${[["APROVADO", "Aprovado"], ["REPROVADO", "Reprovado"]].map(([v, texto]) => `<option value="${v}" ${v === e.resultado ? "selected" : ""}>${texto}</option>`).join("")}
        </select>
      </label>`}
      <p class="nota" id="cr-info"></p>
      <p class="erro" id="cr-erro" role="alert" hidden></p>
      <div class="botoes">
        <button class="botao secundario" type="button" data-fechar>Cancelar</button>
        <button class="botao" value="marcar" id="cr-guardar">Guardar</button>
      </div>
    </form>`;
  document.body.appendChild(janela);
  ligarJanela(janela);
  const valor = janela.querySelector("#cr-valor");
  const info = janela.querySelector("#cr-info");
  const erro = janela.querySelector("#cr-erro");
  /** O resultado que fica, ou null se faltar o número. */
  const novo = () => {
    if (!eCodigo(e)) return valor.value;
    const erradas = lerErradas(valor);
    return erradas === null ? null : erradas <= MAX_ERRADAS ? "APROVADO" : "REPROVADO";
  };
  const atualizar = () => {
    const fica = novo();
    // Sem o código aprovado não se vai ao prático.
    const semCodigo = eCodigo(e) && fica === "REPROVADO" && temPraticoMarcado(e.alunoId);
    info.textContent = [
      eCodigo(e) && fica ? `Fica ${fica === "APROVADO" ? "aprovado" : "reprovado"}.` : "",
      semCodigo ? "Este aluno tem um exame prático marcado." : "",
    ].filter(Boolean).join(" ");
    info.hidden = !info.textContent;
    info.classList.toggle("atencao", semCodigo);
    erro.hidden = true;
  };
  valor.addEventListener("input", atualizar);
  atualizar();
  janela.querySelector("#cr-guardar").addEventListener("click", (ev) => {
    if (novo()) return;
    erro.textContent = FALTAM_ERRADAS;
    erro.hidden = false;
    ev.preventDefault();
  });
  janela.addEventListener("close", async () => {
    const igual = eCodigo(e) ? lerErradas(valor) === e.erradas : valor.value === e.resultado;
    if (janela.returnValue === "marcar" && !igual) {
      await executar(() => (eCodigo(e) ? registarCodigo(e, lerErradas(valor)) : registarResultado(e, valor.value)), "Resultado corrigido");
    }
    janela.remove();
  });
  janela.showModal();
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
        <label class="campo">Dia <input id="ex-dia" type="date" min="${dataIso(new Date())}" max="${ultimoDia()}" value="${dataIso(amanha)}"></label>
        <label class="campo">Duração
          <select id="ex-blocos">
            ${[1, 2, 3].map((n) => `<option value="${n}" ${n === 2 ? "selected" : ""}>${n === 1 ? "1 hora" : `${n} horas`}</option>`).join("")}
          </select>
        </label>
      </div>
      <label class="campo">Hora <select id="ex-hora"></select></label>
      <p class="nota atencao" id="ex-mesma-hora" hidden></p>
      <p class="nota" id="ex-sem-horas" hidden></p>
      <p class="erro" id="ex-erro" role="alert" hidden></p>`}
      <div class="botoes">
        <button class="botao secundario" type="button" data-fechar>Cancelar</button>
        ${lista.length ? `<button class="botao" value="marcar" id="ex-marcar">Marcar</button>` : ""}
      </div>
    </form>`;
  document.body.appendChild(janela);
  ligarJanela(janela);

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
    const parado = semAcesso(aluno.instrutorId);
    const horas = valor && !parado ? horasLivres(aluno.instrutorId, lerDia(valor), Number(campo("#ex-blocos").value)) : [];
    const antes = campo("#ex-hora").value;
    campo("#ex-hora").innerHTML = horas.map((h) => `<option value="${h}" ${String(h) === antes ? "selected" : ""}>${hh(h)}</option>`).join("");
    campo("#ex-sem-horas").textContent = parado ? SEM_INSTRUTOR : "O instrutor não tem horas livres seguidas neste dia.";
    campo("#ex-sem-horas").hidden = horas.length > 0;
    campo("#ex-erro").hidden = true;
    campo("#ex-marcar").disabled = horas.length === 0;
    mostrarHora();
  };
  const mostrarHora = () => {
    const hora = campo("#ex-hora").value;
    avisarCodigo(campo("#ex-mesma-hora"), campo("#ex-aluno").value,
      hora === "" ? null : inicioDoBloco(lerDia(campo("#ex-dia").value), Number(hora)), Number(campo("#ex-blocos").value));
  };
  if (lista.length) {
    ["#ex-aluno", "#ex-dia", "#ex-blocos"].forEach((id) => campo(id).addEventListener("change", atualizar));
    campo("#ex-hora").addEventListener("change", mostrarHora);
    atualizar();
    // Com a janela aberta, outra pessoa pode ter marcado um exame a este aluno ou desativado o instrutor.
    campo("#ex-marcar").addEventListener("click", (ev) => {
      const id = campo("#ex-aluno").value;
      const { instrutorId } = lista.find((a) => a.id === id);
      const erro = semAcesso(instrutorId) ? SEM_INSTRUTOR
        : temPraticoMarcado(id) || aprovado(id) ? "Este aluno já tem um exame marcado." : "";
      campo("#ex-erro").textContent = erro;
      campo("#ex-erro").hidden = !erro;
      if (erro) ev.preventDefault();
    });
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
        <label class="campo">Dia <input id="co-dia" type="date" min="${dataIso(new Date())}" max="${ultimoDia()}" value="${dataIso(amanha)}"></label>
        <label class="campo">Hora <input id="co-hora" type="time" step="900" value="10:00"></label>
      </div>
      <p class="nota atencao" id="co-mesma-hora" hidden></p>
      <p class="erro" id="co-erro" role="alert" hidden></p>`}
      <div class="botoes">
        <button class="botao secundario" type="button" data-fechar>Cancelar</button>
        ${lista.length ? `<button class="botao" value="marcar" id="co-marcar">Marcar</button>` : ""}
      </div>
    </form>`;
  document.body.appendChild(janela);
  ligarJanela(janela);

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
    const inicio = campo("#co-dia").value && campo("#co-hora").value ? inicioEscolhido() : NaN;
    const aula = dados.marcacoes.find((m) => m.alunoId === aluno.id && m.inicio < inicio + HORA_MS && m.inicio + HORA_MS > inicio);
    campo("#co-mesma-hora").hidden = !aula;
    if (aula) campo("#co-mesma-hora").textContent = `Este aluno tem ${aula.exameId ? "exame prático" : aula.estado === "MARCADA" ? "aula" : "uma aula por confirmar"} às ${horaDe(aula.inicio)}.`;
  };
  if (lista.length) {
    ["#co-aluno", "#co-dia", "#co-hora"].forEach((id) => campo(id).addEventListener("change", atualizar));
    atualizar();
    campo("#co-marcar").addEventListener("click", (ev) => {
      const id = campo("#co-aluno").value;
      const erro = !(campo("#co-dia").value && campo("#co-hora").value && inicioEscolhido() > Date.now())
        ? "Escolhe um dia e uma hora que ainda não passaram."
        : temCodigoMarcado(id) || codigoAprovado(id) ? "Este aluno já tem um exame marcado." : "";
      campo("#co-erro").textContent = erro;
      campo("#co-erro").hidden = !erro;
      if (erro) ev.preventDefault();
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
