// Lista de alunos com o resumo de cada um (aulas, última e próxima aula, estado). Sem notas.
import { dados, alunos, instrutores, nomeDe, eAdmin, desenhar, estaAtivo, definicoes } from "../app.js";
import { esc, dataCurta, dataEHora } from "../util.js";
import { estadoDoAluno, botaoAcesso, ligarBotoesAcesso } from "./comum.js";

export function paginaAlunos(raiz, _parametro, estado) {
  estado.filtro ??= "";
  estado.instrutor ??= "";
  const resumos = new Map(dados.resumos.map((r) => [r.id, r]));
  const agora = Date.now();
  const texto = estado.filtro.trim().toLowerCase();
  const lista = alunos()
    .filter((a) => !estado.instrutor || a.instrutorId === estado.instrutor)
    .filter((a) => !texto || a.nome.toLowerCase().includes(texto));

  raiz.innerHTML = `
    <div class="cabecalho">
      <div><h1>Alunos</h1><p class="sub">${lista.length} ${lista.length === 1 ? "aluno" : "alunos"}</p></div>
      <div class="acoes">
        <label class="campo" style="flex-direction: row; align-items: center; gap: 8px">Procurar
          <input id="procurar" type="search" value="${esc(estado.filtro)}" placeholder="Nome do aluno">
        </label>
        <label class="campo" style="flex-direction: row; align-items: center; gap: 8px">Instrutor
          <select id="filtro-instrutor">
            <option value="">Todos</option>
            ${instrutores().map((i) => `<option value="${esc(i.id)}" ${i.id === estado.instrutor ? "selected" : ""}>${esc(i.nome)}</option>`).join("")}
          </select>
        </label>
      </div>
    </div>

    <section class="cartao" style="padding: 0; overflow: hidden">
      <div class="tabela-caixa">
        <table>
          <thead><tr><th>Aluno</th><th>Instrutor</th><th>Aulas</th><th>Última aula</th><th>Próxima aula</th><th>Estado</th><th></th></tr></thead>
          <tbody>
            ${lista.length === 0 ? `<tr><td colspan="7" class="nota">Sem alunos.</td></tr>` : ""}
            ${lista.map((a) => {
              const r = resumos.get(a.id);
              const proxima = dados.marcacoes
                .filter((m) => m.alunoId === a.id && m.inicio > agora && m.estado === "MARCADA")
                .sort((x, y) => x.inicio - y.inicio)[0];
              const e = estaAtivo(a) ? estadoDoAluno(r) : { texto: "Sem acesso", tipo: "aviso" };
              const nome = eAdmin() ? `<a href="#aluno/${esc(a.id)}">${esc(a.nome)}</a>` : `<strong>${esc(a.nome)}</strong>`;
              return `<tr class="${estaAtivo(a) ? "" : "desativado"}">
                <td>${nome}</td>
                <td>${esc(nomeDe(a.instrutorId))}</td>
                <td>${r?.aulas ?? 0} / ${definicoes().minAulas}</td>
                <td>${r ? esc(dataCurta(r.ultimaAula)) : "-"}</td>
                <td>${proxima ? esc(dataEHora(proxima.inicio)) : `<span class="nota">Sem marcação</span>`}</td>
                <td><span class="chip ${e.tipo}">${esc(e.texto)}</span></td>
                <td>${botaoAcesso(a)}</td>
              </tr>`;
            }).join("")}
          </tbody>
        </table>
      </div>
    </section>
    ${eAdmin() ? `<p class="nota">Clica no nome para ver a ficha completa com as notas.</p>`
      : `<p class="nota">As notas de cada aluno só estão visíveis para o instrutor, o próprio aluno e o admin.</p>`}`;

  const procurar = raiz.querySelector("#procurar");
  procurar.addEventListener("input", () => { estado.filtro = procurar.value; desenhar(); });
  raiz.querySelector("#filtro-instrutor").addEventListener("change", (ev) => { estado.instrutor = ev.target.value; desenhar(); });
  ligarBotoesAcesso(raiz);
}
