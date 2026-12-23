// Definições da escola: regras que mudam de escola para escola. Só o admin vê esta página.
// A app e o painel leem estas definições do Firestore (escola/definicoes) e mudam logo.
import { dados, definicoes, avisar, mensagemDeErro, mesmaPessoa, desenhar } from "../app.js";
import { guardarDefinicoes, atualizarProntos } from "../acoes.js";
import { esc } from "../util.js";

const DIAS = [[1, "Segunda"], [2, "Terça"], [3, "Quarta"], [4, "Quinta"], [5, "Sexta"], [6, "Sábado"], [7, "Domingo"]];
const hora = (h) => `${String(h).padStart(2, "0")}:00`;

export function paginaEscola(raiz, _parametro, estado) {
  // O formulário guarda o que está a ser escrito, para não se perder quando os dados mudam.
  // Enquanto o admin não mexer em nada, acompanha as definições guardadas: se a página abrir antes de
  // elas chegarem do Firestore, os valores certos aparecem quando chegam (e não se gravam os de omissão por cima).
  if (!estado.form || (!estado.editado && estado.fonte !== dados.definicoes)) {
    estado.form = copiar(definicoes());
    estado.fonte = dados.definicoes;
  }
  const f = estado.form;
  const editado = () => { estado.editado = true; };

  raiz.innerHTML = `
    <div class="cabecalho">
      <div>
        <h1>Escola</h1>
      </div>
    </div>

    <form id="form-escola" class="definicoes" novalidate>
      <section class="cartao">
        <h2>Dados da escola</h2>
        <label class="campo">Nome da escola
          <input id="d-nome" type="text" maxlength="80" autocomplete="organization" value="${esc(f.nome)}">
        </label>
      </section>

      <section class="cartao">
        <h2>Pronto para exame</h2>
        <div class="campos-linha">
          <label class="campo">Mínimo de aulas
            <input id="d-min-aulas" type="number" min="1" max="200" step="1" value="${esc(f.minAulas)}">
          </label>
          <label class="campo">Avaliações por competência
            <input id="d-min-avaliacoes" type="number" min="1" max="10" step="1" value="${esc(f.minAvaliacoes)}">
          </label>
          <label class="campo">Média mínima das 3 últimas notas
            <input id="d-media" type="number" min="1" max="5" step="0.5" value="${esc(f.mediaMinima)}">
          </label>
        </div>
      </section>

      <section class="cartao">
        <h2>Horário</h2>
        <table class="horario">
          <thead><tr><th>Dia</th><th>Aberta</th><th>Abre</th><th>Fecha</th></tr></thead>
          <tbody>
            ${DIAS.map(([dia, nome]) => {
              const h = f.horario[dia];
              return `<tr>
                <td>${nome}</td>
                <td><input type="checkbox" data-aberto="${dia}" ${h ? "checked" : ""} aria-label="${nome} aberta"></td>
                <td>${seletor(`data-abre="${dia}"`, h?.[0] ?? 9, 6, 23, !h, `${nome}, abre`)}</td>
                <td>${seletor(`data-fecha="${dia}"`, h?.[1] ?? 19, 7, 24, !h, `${nome}, fecha`)}</td>
              </tr>`;
            }).join("")}
          </tbody>
        </table>
      </section>

      <section class="cartao">
        <h2>Aulas</h2>
        <div class="campos-linha">
          <label class="campo">Duração de uma aula
            <span class="com-unidade">
              <input id="d-duracao" type="number" min="30" max="120" step="5" value="${esc(f.duracaoAula)}">
              <span aria-hidden="true">min</span>
            </span>
          </label>
          <label class="campo">Aulas seguidas
            <select id="d-seguidas">
              ${[[1, "Não"], [2, "Até 2 seguidas"], [3, "Até 3 seguidas"]].map(([n, t]) =>
                `<option value="${n}" ${Number(f.maxSeguidas) === n ? "selected" : ""}>${t}</option>`).join("")}
            </select>
          </label>
          <label class="campo">Teóricas para ir ao código
            <input id="d-min-teoricas" type="number" min="1" max="100" step="1" value="${esc(f.minTeoricas)}">
          </label>
          <label class="campo">Teórica de 2 horas
            <select id="d-teoricas-hora">
              <option value="nao" ${f.teoricasPorHora ? "" : "selected"}>Conta 1 aula</option>
              <option value="sim" ${f.teoricasPorHora ? "selected" : ""}>Conta 2 aulas</option>
            </select>
          </label>
          <label class="campo">Resposta a uma proposta
            <select id="d-prazo-proposta">
              ${PRAZOS.map((h) => `<option value="${h}" ${Number(f.prazoProposta) === h ? "selected" : ""}>Até ${h} horas</option>`).join("")}
            </select>
          </label>
        </div>
      </section>

      ${estado.erro ? `<p class="erro" role="alert">${esc(estado.erro)}</p>` : ""}
      <div class="botoes-fundo">
        <button class="botao principal" type="submit" ${estado.aGuardar ? "disabled" : ""}>Guardar definições</button>
      </div>
    </form>`;

  // Enquanto guarda não se escreve: o que se mudasse agora perdia-se.
  if (estado.aGuardar) raiz.querySelectorAll("input, select").forEach((c) => { c.disabled = true; });

  // Guarda cada alteração no estado do formulário
  raiz.querySelector("#d-nome").addEventListener("input", (e) => { estado.form.nome = e.target.value; editado(); });
  raiz.querySelector("#d-min-aulas").addEventListener("input", (e) => { estado.form.minAulas = e.target.value; editado(); });
  raiz.querySelector("#d-min-avaliacoes").addEventListener("input", (e) => { estado.form.minAvaliacoes = e.target.value; editado(); });
  raiz.querySelector("#d-media").addEventListener("input", (e) => { estado.form.mediaMinima = e.target.value; editado(); });
  raiz.querySelector("#d-duracao").addEventListener("input", (e) => { estado.form.duracaoAula = e.target.value; editado(); });
  raiz.querySelector("#d-seguidas").addEventListener("change", (e) => { estado.form.maxSeguidas = e.target.value; editado(); });
  raiz.querySelector("#d-min-teoricas").addEventListener("input", (e) => { estado.form.minTeoricas = e.target.value; editado(); });
  raiz.querySelector("#d-teoricas-hora").addEventListener("change", (e) => { estado.form.teoricasPorHora = e.target.value === "sim"; editado(); });
  raiz.querySelector("#d-prazo-proposta").addEventListener("change", (e) => { estado.form.prazoProposta = e.target.value; editado(); });
  raiz.querySelectorAll("[data-aberto]").forEach((c) =>
    c.addEventListener("change", () => {
      const dia = c.dataset.aberto;
      if (c.checked) estado.form.horario[dia] = [9, dia === "6" ? 13 : 19];
      else delete estado.form.horario[dia];
      editado();
      desenhar();
    }));
  raiz.querySelectorAll("[data-abre], [data-fecha]").forEach((s) =>
    s.addEventListener("change", () => {
      const dia = s.dataset.abre ?? s.dataset.fecha;
      const indice = s.dataset.abre ? 0 : 1;
      estado.form.horario[dia][indice] = Number(s.value);
      editado();
      desenhar();
    }));

  raiz.querySelector("#form-escola").addEventListener("submit", async (ev) => {
    ev.preventDefault();
    const { valores, erro } = validar(estado.form);
    estado.erro = erro;
    if (erro) return desenhar();
    const aindaEu = mesmaPessoa();
    estado.aGuardar = true;
    desenhar();
    try {
      // Se outra pessoa guardou entretanto, só se grava por cima se esta quiser.
      const base = estado.fonte?.alteradoEm ?? 0;
      let guardadas = null;
      try {
        guardadas = await guardarDefinicoes(valores, base);
      } catch (e) {
        if (e?.message !== "mudou" || !aindaEu()) throw e;
        if (confirm("Outra pessoa mudou as definições entretanto. Guardar as tuas por cima? Se cancelares, ficam as dela.")) {
          guardadas = await guardarDefinicoes(valores, null);
        }
      }
      if (!aindaEu()) return;
      if (guardadas) {
        dados.definicoes = estado.fonte = guardadas;
        await atualizarProntos(valores);
        if (aindaEu()) avisar("Definições guardadas");
      }
      estado.form = null; // volta a ler do Firestore
      estado.editado = false;
    } catch (e) {
      console.warn(e);
      estado.erro = mensagemDeErro(e);
    }
    estado.aGuardar = false;
    desenhar();
  });
}

function copiar(d) {
  return {
    nome: d.nome,
    minAulas: d.minAulas,
    minAvaliacoes: d.minAvaliacoes,
    mediaMinima: d.mediaMinima,
    horario: Object.fromEntries(Object.entries(d.horario).map(([k, v]) => [k, [...v]])),
    duracaoAula: d.duracaoAula,
    maxSeguidas: d.maxSeguidas,
    minTeoricas: d.minTeoricas,
    teoricasPorHora: d.teoricasPorHora === true,
    prazoProposta: d.prazoProposta,
  };
}

/** Horas que o aluno pode ter para aceitar uma proposta. */
const PRAZOS = [12, 24, 48, 72];

function seletor(atributo, valor, de, ate, desligado, rotulo) {
  const opcoes = [];
  for (let h = de; h <= ate; h++) opcoes.push(`<option value="${h}" ${h === valor ? "selected" : ""}>${hora(h)}</option>`);
  return `<select ${atributo} ${desligado ? "disabled" : ""} aria-label="${esc(rotulo)}">${opcoes.join("")}</select>`;
}

/** Confere os valores antes de guardar. As regras do Firestore conferem o mesmo no servidor. */
function validar(f) {
  const nome = String(f.nome ?? "").trim().replace(/\s+/g, " ");
  const minAulas = Number(f.minAulas);
  const minAvaliacoes = Number(f.minAvaliacoes);
  const mediaMinima = Number(f.mediaMinima);
  const duracaoAula = Number(f.duracaoAula);
  const maxSeguidas = Number(f.maxSeguidas);
  const minTeoricas = Number(f.minTeoricas);
  const horario = Object.fromEntries(Object.entries(f.horario).map(([k, v]) => [k, [Number(v[0]), Number(v[1])]]));

  const erro =
    nome.length > 80 ? "O nome da escola tem de ter até 80 letras."
    : !Number.isInteger(minAulas) || minAulas < 1 || minAulas > 200 ? "O mínimo de aulas tem de ser um número inteiro entre 1 e 200."
      : !Number.isInteger(minAvaliacoes) || minAvaliacoes < 1 || minAvaliacoes > 10 ? "As avaliações por competência têm de ser entre 1 e 10."
        : !(mediaMinima >= 1 && mediaMinima <= 5) ? "A média mínima tem de ser entre 1 e 5."
          : Object.keys(horario).length === 0 ? "A escola tem de abrir pelo menos um dia."
            : Object.values(horario).some(([a, b]) => a >= b) ? "Em cada dia aberto, a hora de fecho tem de ser depois da de abertura."
              : !Number.isInteger(duracaoAula) || duracaoAula < 30 || duracaoAula > 120 || duracaoAula % 5 !== 0
                ? "Uma aula tem de durar entre 30 e 120 minutos, de 5 em 5."
                : ![1, 2, 3].includes(maxSeguidas) ? "Escolhe quantas aulas seguidas se podem marcar."
                  : !Number.isInteger(minTeoricas) || minTeoricas < 1 || minTeoricas > 100
                    ? "As teóricas para ir ao código têm de ser um número inteiro entre 1 e 100."
                    : null;
  const teoricasPorHora = f.teoricasPorHora === true;
  const prazoProposta = PRAZOS.includes(Number(f.prazoProposta)) ? Number(f.prazoProposta) : 24;
  return {
    erro,
    valores: { nome, minAulas, minAvaliacoes, mediaMinima, horario, duracaoAula, maxSeguidas, minTeoricas, teoricasPorHora, prazoProposta },
  };
}
