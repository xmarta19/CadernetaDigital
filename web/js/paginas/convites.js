// Convites: quem pode entrar e com que perfil. A secretaria convida alunos e instrutores, o admin convida todos.
import { dados, instrutores, nomeDe, eAdmin, avisar, mensagemDeErro, desenhar } from "../app.js";
import { convidar, apagarConvite } from "../acoes.js";
import { esc, dataCurta } from "../util.js";

const NOMES_PERFIL = { aluno: "Aluno", instrutor: "Instrutor", secretaria: "Secretaria", admin: "Admin" };
const FORMATO_EMAIL = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;

export function paginaConvites(raiz, _parametro, estado) {
  estado.role ??= "aluno";
  const perfis = eAdmin() ? ["aluno", "instrutor", "secretaria", "admin"] : ["aluno", "instrutor"];
  const emailsComConta = new Set(dados.users.map((u) => u.email).filter(Boolean));
  const convites = [...dados.convites].sort((a, b) => (b.criadoEm ?? 0) - (a.criadoEm ?? 0));

  raiz.innerHTML = `
    <div class="cabecalho">
      <div>
        <h1>Convites</h1>
        <p class="sub">Quem entra com Google precisa de um convite com o seu email. O convite define o perfil.</p>
      </div>
    </div>

    <div class="lado-a-lado">
      <section class="cartao lateral">
        <h2>Novo convite</h2>
        <form id="form-convite" style="display: flex; flex-direction: column; gap: 14px" novalidate>
          <label class="campo">Email (conta Google)
            <input id="c-email" type="email" required value="${esc(estado.email ?? "")}">
          </label>
          <label class="campo">Nome
            <input id="c-nome" type="text" required maxlength="80" value="${esc(estado.nome ?? "")}">
          </label>
          <label class="campo">Perfil
            <select id="c-role">
              ${perfis.map((p) => `<option value="${p}" ${p === estado.role ? "selected" : ""}>${NOMES_PERFIL[p]}</option>`).join("")}
            </select>
          </label>
          ${estado.role === "aluno" ? `
          <label class="campo">Instrutor
            <select id="c-instrutor">
              ${instrutores().map((i) => `<option value="${esc(i.id)}" ${i.id === estado.instrutor ? "selected" : ""}>${esc(i.nome)}</option>`).join("")}
            </select>
          </label>` : ""}
          ${estado.erro ? `<p class="erro" role="alert">${esc(estado.erro)}</p>` : ""}
          <button class="botao" type="submit">Criar convite</button>
          ${eAdmin() ? "" : `<p class="nota">Só o admin pode convidar secretarias e admins.</p>`}
        </form>
      </section>

      <section class="cartao principal" style="padding: 0; overflow: hidden">
        <div class="tabela-caixa">
          <table>
            <thead><tr><th>Email</th><th>Nome</th><th>Perfil</th><th>Instrutor</th><th>Estado</th><th></th></tr></thead>
            <tbody>
              ${convites.length === 0 ? `<tr><td colspan="6" class="nota">Ainda não há convites.</td></tr>` : ""}
              ${convites.map((c) => {
                const entrou = emailsComConta.has(c.id);
                const podeApagar = eAdmin() || c.role === "aluno" || c.role === "instrutor";
                return `<tr>
                  <td>${esc(c.id)}</td>
                  <td>${esc(c.nome)}</td>
                  <td>${esc(NOMES_PERFIL[c.role] ?? c.role)}</td>
                  <td>${c.instrutorId ? esc(nomeDe(c.instrutorId)) : "-"}</td>
                  <td>${entrou ? `<span class="chip principal">Já entrou</span>`
                    : `<span class="chip aviso">À espera${c.criadoEm ? ` desde ${esc(dataCurta(c.criadoEm))}` : ""}</span>`}</td>
                  <td>${podeApagar && !entrou ? `<button class="botao perigo pequeno" data-apagar="${esc(c.id)}">Apagar</button>` : ""}</td>
                </tr>`;
              }).join("")}
            </tbody>
          </table>
        </div>
      </section>
    </div>`;

  // Guarda o que já foi escrito, para o formulário não se apagar quando os dados mudam.
  const guardar = () => {
    estado.email = raiz.querySelector("#c-email").value;
    estado.nome = raiz.querySelector("#c-nome").value;
    estado.instrutor = raiz.querySelector("#c-instrutor")?.value ?? estado.instrutor;
  };
  raiz.querySelector("#c-email").addEventListener("input", guardar);
  raiz.querySelector("#c-nome").addEventListener("input", guardar);
  raiz.querySelector("#c-instrutor")?.addEventListener("change", guardar);
  raiz.querySelector("#c-role").addEventListener("change", (ev) => { guardar(); estado.role = ev.target.value; desenhar(); });

  raiz.querySelector("#form-convite").addEventListener("submit", async (ev) => {
    ev.preventDefault();
    guardar();
    const email = (estado.email ?? "").trim().toLowerCase();
    const nome = (estado.nome ?? "").trim();
    const instrutorId = estado.role === "aluno" ? (raiz.querySelector("#c-instrutor")?.value ?? "") : null;
    estado.erro =
      !FORMATO_EMAIL.test(email) ? "O email não é válido."
        : nome.length < 2 ? "Escreve o nome."
          : estado.role === "aluno" && !instrutorId ? "Escolhe o instrutor (primeiro convida um instrutor)."
            : dados.convites.some((c) => c.id === email) ? "Já existe um convite para este email."
              : null;
    if (estado.erro) return desenhar();
    try {
      await convidar(email, nome, estado.role, instrutorId);
      estado.email = "";
      estado.nome = "";
      avisar("Convite criado");
    } catch (e) {
      console.warn(e);
      estado.erro = mensagemDeErro(e);
    }
    desenhar();
  });

  raiz.querySelectorAll("[data-apagar]").forEach((b) =>
    b.addEventListener("click", async () => {
      if (!confirm(`Apagar o convite de ${b.dataset.apagar}?`)) return;
      try {
        await apagarConvite(b.dataset.apagar);
        avisar("Convite apagado");
      } catch (e) {
        avisar(mensagemDeErro(e));
      }
    }));
}
