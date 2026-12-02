// Definições da escola: regras que mudam de escola para escola. Só o admin vê esta página.
// A app e o painel leem estas definições do Firestore (escola/definicoes) e mudam logo.
import { dados, definicoes, avisar, mensagemDeErro, desenhar } from "../app.js";
import { guardarDefinicoes } from "../acoes.js";
import { esc, blocosPorSemana } from "../util.js";

const DIAS = [[1, "Segunda"], [2, "Terça"], [3, "Quarta"], [4, "Quinta"], [5, "Sexta"], [6, "Sábado"], [7, "Domingo"]];
const hora = (h) => `${String(h).padStart(2, "0")}:00`;

export function paginaEscola(raiz, _parametro, estado) {
  // O formulário guarda o que está a ser escrito, para não se perder quando os dados mudam.
  estado.form ??= copiar(definicoes());
  const f = estado.form;

  raiz.innerHTML = `
    <div class="cabecalho">
      <div>
        <h1>Escola</h1>
        <p class="sub">Regras desta escola. Quando guardas, a app e o painel passam a usá-las logo.</p>
      </div>
    </div>

    <form id="form-escola" class="definicoes" novalidate>
      <section class="cartao">
        <h2>Pronto para exame</h2>
        <div class="campos-linha">
          <label class="campo">Mínimo de aulas
            <input id="d-min-aulas" type="number" min="1" max="200" step="1" value="${esc(f.minAulas)}">
          </label>
          <label class="campo">Avaliações por competência
            <input id="d-min-avaliacoes" type="number" min="1" max="10" step="1" value="${esc(f.minAvaliacoes)}">
          </label>
          <label class="campo">Média mínima (1 a 5)
            <input id="d-media" type="number" min="1" max="5" step="0.5" value="${esc(f.mediaMinima)}">
          </label>
        </div>
        <p class="nota">Conta a média das 3 últimas notas de cada competência.</p>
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
        <p class="nota">${blocosPorSemana(f.horario)} blocos de 1 hora por semana, por instrutor.</p>
      </section>

      <section class="cartao">
        <h2>Durações rápidas</h2>
        <div class="campos-linha">
          ${[0, 1, 2, 3].map((i) => `
          <label class="campo">${i + 1}.ª (minutos)
            <input type="number" data-duracao="${i}" min="15" max="240" step="15" value="${esc(f.duracoes[i] ?? "")}">
          </label>`).join("")}
        </div>
        <p class="nota">Aparecem como botões no registo da aula. O instrutor pode sempre escolher outra.</p>
      </section>

      ${estado.erro ? `<p class="erro" role="alert">${esc(estado.erro)}</p>` : ""}
      <div class="botoes-fundo">
        <button class="botao principal" type="submit" ${estado.aGuardar ? "disabled" : ""}>Guardar definições</button>
        ${dados.definicoes ? "" : `<span class="nota">Ainda estão os valores por omissão.</span>`}
      </div>
    </form>`;

  // Guarda cada alteração no estado do formulário
  raiz.querySelector("#d-min-aulas").addEventListener("input", (e) => { f.minAulas = e.target.value; });
  raiz.querySelector("#d-min-avaliacoes").addEventListener("input", (e) => { f.minAvaliacoes = e.target.value; });
  raiz.querySelector("#d-media").addEventListener("input", (e) => { f.mediaMinima = e.target.value; });
  raiz.querySelectorAll("[data-duracao]").forEach((c) =>
    c.addEventListener("input", () => { f.duracoes[Number(c.dataset.duracao)] = c.value; }));
  raiz.querySelectorAll("[data-aberto]").forEach((c) =>
    c.addEventListener("change", () => {
      const dia = c.dataset.aberto;
      if (c.checked) f.horario[dia] = [9, dia === "6" ? 13 : 19];
      else delete f.horario[dia];
      desenhar();
    }));
  raiz.querySelectorAll("[data-abre], [data-fecha]").forEach((s) =>
    s.addEventListener("change", () => {
      const dia = s.dataset.abre ?? s.dataset.fecha;
      const indice = s.dataset.abre ? 0 : 1;
      f.horario[dia][indice] = Number(s.value);
      desenhar();
    }));

  raiz.querySelector("#form-escola").addEventListener("submit", async (ev) => {
    ev.preventDefault();
    const { valores, erro } = validar(f);
    estado.erro = erro;
    if (erro) return desenhar();
    estado.aGuardar = true;
    desenhar();
    try {
      await guardarDefinicoes(valores);
      estado.form = null; // volta a ler do Firestore
      avisar("Definições guardadas");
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
    minAulas: d.minAulas,
    minAvaliacoes: d.minAvaliacoes,
    mediaMinima: d.mediaMinima,
    horario: Object.fromEntries(Object.entries(d.horario).map(([k, v]) => [k, [...v]])),
    duracoes: [...d.duracoes],
  };
}

function seletor(atributo, valor, de, ate, desligado, rotulo) {
  const opcoes = [];
  for (let h = de; h <= ate; h++) opcoes.push(`<option value="${h}" ${h === valor ? "selected" : ""}>${hora(h)}</option>`);
  return `<select ${atributo} ${desligado ? "disabled" : ""} aria-label="${esc(rotulo)}">${opcoes.join("")}</select>`;
}

/** Confere os valores antes de guardar. As regras do Firestore conferem o mesmo no servidor. */
function validar(f) {
  const minAulas = Number(f.minAulas);
  const minAvaliacoes = Number(f.minAvaliacoes);
  const mediaMinima = Number(f.mediaMinima);
  const duracoes = [...new Set(f.duracoes.filter((d) => d !== "" && d !== undefined && d !== null).map(Number))].sort((a, b) => a - b);
  const horario = Object.fromEntries(Object.entries(f.horario).map(([k, v]) => [k, [Number(v[0]), Number(v[1])]]));

  const erro =
    !Number.isInteger(minAulas) || minAulas < 1 || minAulas > 200 ? "O mínimo de aulas tem de ser um número inteiro entre 1 e 200."
      : !Number.isInteger(minAvaliacoes) || minAvaliacoes < 1 || minAvaliacoes > 10 ? "As avaliações por competência têm de ser entre 1 e 10."
        : !(mediaMinima >= 1 && mediaMinima <= 5) ? "A média mínima tem de ser entre 1 e 5."
          : Object.keys(horario).length === 0 ? "A escola tem de abrir pelo menos um dia."
            : Object.values(horario).some(([a, b]) => a >= b) ? "Em cada dia aberto, a hora de fecho tem de ser depois da de abertura."
              : duracoes.length === 0 ? "Indica pelo menos uma duração rápida."
                : duracoes.some((d) => !Number.isInteger(d) || d < 15 || d > 240 || d % 15 !== 0)
                  ? "Cada duração tem de ser de 15 em 15 minutos, entre 15 e 240."
                  : null;
  return { erro, valores: { minAulas, minAvaliacoes, mediaMinima, horario, duracoes } };
}
