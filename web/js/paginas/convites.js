// Convites: quem pode entrar e com que perfil. A secretaria adiciona alunos e instrutores, o admin adiciona todos.
// Quem entra com Google recebe um convite. Quem entra com email e password recebe um código de ativação:
// na app escreve o email, o código e escolhe a sua password.
import { dados, instrutores, nomeDe, eAdmin, avisar, mensagemDeErro, desenhar, estaAtivo } from "../app.js";
import { convidar, criarAtivacao, apagarConvite, apagarAtivacao, mostrarCodigo } from "../acoes.js";
import { esc, dataCurta } from "../util.js";

const NOMES_PERFIL = { aluno: "Aluno", instrutor: "Instrutor", secretaria: "Secretaria", admin: "Admin" };
const FORMATO_EMAIL = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;

export function paginaConvites(raiz, _parametro, estado) {
  estado.role ??= "aluno";
  estado.entrada ??= "google";
  const comEmail = estado.entrada === "email";
  const perfis = eAdmin() ? ["aluno", "instrutor", "secretaria", "admin"] : ["aluno", "instrutor"];
  const emailsComConta = new Set(dados.users.map((u) => u.email).filter(Boolean));
  // Só quem ainda não entrou: convites Google e códigos por usar, do mais recente para o mais antigo.
  // Quem já entrou aparece nos Alunos ou nos Instrutores. Os convites antigos, de antes de serem apagados
  // ao entrar, também ficam de fora.
  const linhas = [
    ...dados.convites.filter((c) => !emailsComConta.has(c.id)).map((c) => ({ ...c, email: c.id, tipo: "google" })),
    ...dados.ativacoes.map((a) => ({ ...a, codigo: a.id, tipo: "email" })),
  ].sort((a, b) => (b.criadoEm ?? 0) - (a.criadoEm ?? 0));

  raiz.innerHTML = `
    <div class="cabecalho">
      <div>
        <h1>Convites</h1>
        <p class="sub">Quem entra com Google recebe um convite. Quem entra com email recebe um código para ativar a conta na app e escolher a password.</p>
      </div>
    </div>

    <div class="lado-a-lado">
      <section class="cartao lateral">
        <h2>Adicionar pessoa</h2>
        <form id="form-convite" style="display: flex; flex-direction: column; gap: 14px" novalidate>
          <fieldset class="entrada">
            <legend>Entra com</legend>
            <label><input type="radio" name="entrada" value="google" ${comEmail ? "" : "checked"}> Google</label>
            <label><input type="radio" name="entrada" value="email" ${comEmail ? "checked" : ""}> Email</label>
          </fieldset>
          <label class="campo">${comEmail ? "Email" : "Email (conta Google)"}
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
              ${instrutores().filter(estaAtivo).map((i) => `<option value="${esc(i.id)}" ${i.id === estado.instrutor ? "selected" : ""}>${esc(i.nome)}</option>`).join("")}
            </select>
          </label>` : ""}
          ${estado.erro ? `<p class="erro" role="alert">${esc(estado.erro)}</p>` : ""}
          <button class="botao principal" type="submit" ${estado.aCriar ? "disabled" : ""}>${comEmail ? "Criar código" : "Criar convite"}</button>
          ${eAdmin() ? "" : `<p class="nota">Só o admin pode convidar secretarias e admins.</p>`}
        </form>
      </section>

      <section class="cartao principal" style="padding: 0; overflow: hidden">
        <div class="tabela-caixa">
          <table>
            <thead><tr><th>Email</th><th>Nome</th><th>Perfil</th><th>Instrutor</th><th>Estado</th><th></th></tr></thead>
            <tbody>
              ${linhas.length === 0 ? `<tr><td colspan="6" class="nota">Ninguém à espera de entrar. Quem já entrou está nos Alunos e nos Instrutores.</td></tr>` : ""}
              ${linhas.map((c) => {
                const podeApagar = eAdmin() || c.role === "aluno" || c.role === "instrutor";
                if (c.tipo === "email") {
                  return `<tr>
                  <td>${esc(c.email)}</td>
                  <td>${esc(c.nome)}</td>
                  <td>${esc(NOMES_PERFIL[c.role] ?? c.role)}</td>
                  <td>${c.instrutorId ? esc(nomeDe(c.instrutorId)) : "-"}</td>
                  <td><span class="chip aviso">Código <strong class="codigo">${esc(mostrarCodigo(c.codigo))}</strong></span></td>
                  <td>${podeApagar ? `<button class="botao perigo pequeno" data-apagar-codigo="${esc(c.codigo)}" data-email="${esc(c.email)}">Apagar</button>` : ""}</td>
                </tr>`;
                }
                return `<tr>
                  <td>${esc(c.email)}</td>
                  <td>${esc(c.nome)}</td>
                  <td>${esc(NOMES_PERFIL[c.role] ?? c.role)}</td>
                  <td>${c.instrutorId ? esc(nomeDe(c.instrutorId)) : "-"}</td>
                  <td><span class="chip aviso">À espera${c.criadoEm ? ` desde ${esc(dataCurta(c.criadoEm))}` : ""}</span></td>
                  <td>${podeApagar ? `<button class="botao perigo pequeno" data-apagar="${esc(c.id)}">Apagar</button>` : ""}</td>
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
  raiz.querySelectorAll('input[name="entrada"]').forEach((r) =>
    r.addEventListener("change", () => { guardar(); estado.entrada = r.value; estado.erro = null; desenhar(); }));
  raiz.querySelector("#c-role").addEventListener("change", (ev) => { guardar(); estado.role = ev.target.value; desenhar(); });

  raiz.querySelector("#form-convite").addEventListener("submit", async (ev) => {
    ev.preventDefault();
    guardar();
    const email = (estado.email ?? "").trim().toLowerCase();
    const nome = (estado.nome ?? "").trim();
    const instrutorId = estado.role === "aluno" ? (raiz.querySelector("#c-instrutor")?.value ?? "") : null;
    estado.erro =
      !FORMATO_EMAIL.test(email) ? "O email não é válido. Confirma se tem @ e o domínio, por exemplo nome@gmail.com."
        : nome.length < 2 ? "Escreve o nome da pessoa (pelo menos 2 letras)."
          : estado.role === "aluno" && !instrutorId ? "Escolhe o instrutor (primeiro convida um instrutor)."
            : dados.users.some((u) => u.email === email) ? "Esta pessoa já tem conta."
              : dados.convites.some((c) => c.id === email) ? "Já existe um convite para este email."
                : dados.ativacoes.some((a) => a.email === email) ? "Já existe um código para este email. Está na lista ao lado."
                  : null;
    if (estado.erro) return desenhar();
    estado.aCriar = true;
    desenhar();
    try {
      if (comEmail) {
        const codigo = await criarAtivacao(email, nome, estado.role, instrutorId);
        avisar(`Código de ${nome}: ${mostrarCodigo(codigo)}`);
      } else {
        await convidar(email, nome, estado.role, instrutorId);
        avisar("Convite criado");
      }
      estado.email = "";
      estado.nome = "";
    } catch (e) {
      console.warn(e);
      estado.erro = mensagemDeErro(e);
    }
    estado.aCriar = false;
    desenhar();
  });

  raiz.querySelectorAll("[data-apagar-codigo]").forEach((b) =>
    b.addEventListener("click", async () => {
      if (!confirm(`Apagar o código de ${b.dataset.email}? Deixa de dar para ativar a conta.`)) return;
      try {
        await apagarAtivacao(b.dataset.apagarCodigo);
        avisar("Código apagado");
      } catch (e) {
        avisar(mensagemDeErro(e));
      }
    }));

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

