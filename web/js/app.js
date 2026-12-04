// Painel web da escola (secretaria e admin): login, dados em tempo real e navegação por "#".
import {
  auth, db, onAuthStateChanged, signInWithEmailAndPassword, signInWithPopup, GoogleAuthProvider, signOut,
  doc, getDoc, collection, onSnapshot, writeBatch,
} from "./firebase.js";
import { esc, iniciais, DEFINICOES_PADRAO, grupoSeguido } from "./util.js";
import { paginaResumo } from "./paginas/resumo.js";
import { paginaCalendario } from "./paginas/calendario.js";
import { paginaAlunos } from "./paginas/alunos.js";
import { paginaAluno } from "./paginas/aluno.js";
import { paginaInstrutores } from "./paginas/instrutores.js";
import { paginaConvites } from "./paginas/convites.js";
import { paginaEscola } from "./paginas/escola.js";
import { paginaExames } from "./paginas/exames.js";

const raiz = document.getElementById("app");

/**
 * Estado partilhado por todas as páginas. É atualizado em tempo real pelo Firestore.
 * A secretaria não lê as aulas (têm as notas): usa os resumos e as estatísticas.
 */
export const dados = {
  eu: null, // { uid, nome, role }
  users: [],
  marcacoes: [],
  resumos: [],
  estatisticas: [],
  convites: [],
  exames: [], // exames práticos (o resultado fica no próprio exame)
  ativacoes: [], // códigos de ativação de quem entra com email e password
  definicoes: null, // documento escola/definicoes (null = ainda não foi guardado)
};

/** Definições da escola, com os valores por omissão no que faltar. */
export const definicoes = () => ({ ...DEFINICOES_PADRAO, ...(dados.definicoes ?? {}) });

let pararDeOuvir = [];

export const eAdmin = () => dados.eu?.role === "admin";
export const nomeDe = (uid) => dados.users.find((u) => u.id === uid)?.nome ?? "Sem nome";
export const alunos = () => dados.users.filter((u) => u.role === "aluno").sort((a, b) => a.nome.localeCompare(b.nome));
export const instrutores = () => dados.users.filter((u) => u.role === "instrutor").sort((a, b) => a.nome.localeCompare(b.nome));
/** Perfil com acesso (a escola pode desativar alguém sem apagar os dados). */
export const estaAtivo = (u) => u?.ativo !== false;
/** Pedidos por responder agrupados (aulas seguidas contam como um pedido). Cada grupo é uma lista. */
export const gruposDePedidos = () => {
  const vistos = new Set();
  const grupos = [];
  for (const m of pedidosPorResponder()) {
    if (vistos.has(m.id)) continue;
    const g = grupoSeguido(m, dados.marcacoes);
    g.forEach((x) => vistos.add(x.id));
    grupos.push(g);
  }
  return grupos;
};
/** Exames que já começaram e ainda não têm resultado, do mais antigo para o mais recente. */
export const examesPorRegistar = () =>
  dados.exames.filter((e) => !e.resultado && e.inicio <= Date.now()).sort((a, b) => a.inicio - b.inicio);
export const pedidosPorResponder = () =>
  dados.marcacoes.filter((m) => m.estado === "PEDIDA" && m.inicio > Date.now()).sort((a, b) => a.inicio - b.inicio);

/** Mensagem curta no fundo do ecrã. */
export function avisar(texto) {
  const el = document.getElementById("aviso");
  el.textContent = texto;
  el.hidden = false;
  clearTimeout(avisar.t);
  avisar.t = setTimeout(() => (el.hidden = true), 3500);
}

/** Mensagem de erro do Firebase em português. */
export function mensagemDeErro(e) {
  const codigo = e?.code ?? "";
  if (codigo.includes("permission-denied")) return "Sem permissão para esta ação. Confirma se entraste com a conta certa.";
  if (codigo.includes("unavailable") || codigo.includes("network")) return "Sem ligação. Tenta outra vez.";
  if (e?.message === "ocupado") return "Esse horário já está ocupado. Escolhe outro bloco livre.";
  return "Não foi possível concluir. Tenta outra vez.";
}

// Login

function mostrarLogin(erro = "") {
  raiz.innerHTML = `
    <main class="login">
      <form class="cartao" id="form-login" novalidate>
        <div class="marca">${logo()}<span>Caderneta Digital</span></div>
        <h1>Painel da escola</h1>
        <label class="campo">Email
          <input id="email" type="email" autocomplete="username" required>
        </label>
        <label class="campo">Password
          <input id="password" type="password" autocomplete="current-password" required>
        </label>
        ${erro ? `<div class="erro" role="alert">${esc(erro)}</div>` : ""}
        <button class="botao largo" type="submit">Entrar</button>
        <div class="ou">ou</div>
        <button class="botao secundario largo" type="button" id="google">Continuar com Google</button>
      </form>
    </main>`;

  document.getElementById("form-login").addEventListener("submit", async (ev) => {
    ev.preventDefault();
    const email = document.getElementById("email").value.trim();
    const password = document.getElementById("password").value;
    if (!email || !password) return mostrarLogin("Preenche o email e a password.");
    try {
      await signInWithEmailAndPassword(auth, email, password);
    } catch (e) {
      const c = e?.code ?? "";
      mostrarLogin(c.includes("invalid") || c.includes("wrong") || c.includes("user-not-found")
        ? "Email ou password errados." : mensagemDeErro(e));
    }
  });
  document.getElementById("google").addEventListener("click", async () => {
    try {
      await signInWithPopup(auth, new GoogleAuthProvider());
    } catch (e) {
      if (!String(e?.code).includes("popup-closed")) mostrarLogin(mensagemDeErro(e));
    }
  });
}

/**
 * Lê o perfil. Se ainda não existir mas houver convite (primeiro login com Google),
 * cria o perfil a partir do convite, tal como a app Android.
 */
async function lerPerfil(user) {
  const ref = doc(db, "users", user.uid);
  const snap = await getDoc(ref);
  if (snap.exists()) return snap.data();
  const email = user.email?.toLowerCase();
  if (!email || !user.emailVerified) return null;
  const refConvite = doc(db, "convites", email);
  const convite = await getDoc(refConvite);
  if (!convite.exists()) return null;
  const c = convite.data();
  const perfil = { nome: c.nome, role: c.role, email };
  if (c.instrutorId) perfil.instrutorId = c.instrutorId;
  // Perfil criado e convite apagado juntos: o convite não volta a servir (as regras exigem as duas coisas).
  const lote = writeBatch(db);
  lote.set(ref, perfil);
  lote.delete(refConvite);
  await lote.commit();
  return perfil;
}

onAuthStateChanged(auth, async (user) => {
  pararDeOuvir.forEach((parar) => parar());
  pararDeOuvir = [];
  if (!user) {
    dados.eu = null;
    return mostrarLogin();
  }
  try {
    const perfil = await lerPerfil(user);
    if (!perfil) {
      await signOut(auth);
      return mostrarLogin("Esta conta não tem acesso. Pede um convite à escola.");
    }
    if (perfil.ativo === false) {
      await signOut(auth);
      return mostrarLogin("A tua conta foi desativada. Fala com a administração da escola.");
    }
    if (perfil.role !== "secretaria" && perfil.role !== "admin") {
      await signOut(auth);
      return mostrarLogin("O painel é só para a secretaria e a administração. Usa a app no telemóvel.");
    }
    dados.eu = { uid: user.uid, nome: perfil.nome, role: perfil.role };
    ouvirDados();
    desenhar();
  } catch (e) {
    console.warn(e);
    await signOut(auth);
    mostrarLogin(mensagemDeErro(e));
  }
});

/** Liga as coleções ao estado. Cada alteração no Firestore volta a desenhar a página. */
function ouvirDados() {
  const ouvir = (nome, transformar = (d) => ({ id: d.id, ...d.data() })) => {
    pararDeOuvir.push(
      onSnapshot(
        collection(db, nome),
        (snap) => {
          dados[nome] = snap.docs.map(transformar);
          desenhar();
        },
        (e) => {
          console.warn(nome, e);
          avisar(`Não foi possível ler "${nome}": ${mensagemDeErro(e)}`);
        },
      ),
    );
  };
  ouvir("users");
  ouvir("marcacoes");
  ouvir("resumos");
  ouvir("estatisticas");
  ouvir("convites");
  ouvir("exames");
  ouvir("ativacoes");
  pararDeOuvir.push(
    onSnapshot(
      doc(db, "escola", "definicoes"),
      (snap) => {
        dados.definicoes = snap.exists() ? snap.data() : null;
        desenhar();
      },
      (e) => console.warn("definicoes", e),
    ),
  );
}

// Navegação

const PAGINAS = {
  resumo: { titulo: "Resumo", pagina: paginaResumo },
  calendario: { titulo: "Calendário", pagina: paginaCalendario },
  alunos: { titulo: "Alunos", pagina: paginaAlunos },
  exames: { titulo: "Exames", pagina: paginaExames },
  aluno: { titulo: "Alunos", pagina: paginaAluno, menu: "alunos" },
  instrutores: { titulo: "Instrutores", pagina: paginaInstrutores },
  convites: { titulo: "Convites", pagina: paginaConvites },
  escola: { titulo: "Escola", pagina: paginaEscola, soAdmin: true },
};

function rotaAtual() {
  const [nome, ...resto] = location.hash.replace(/^#\/?/, "").split("/");
  const existe = PAGINAS[nome] && (!PAGINAS[nome].soAdmin || eAdmin());
  return { nome: existe ? nome : "resumo", parametro: resto.join("/") };
}

let paginaAtiva = null;

/** Desenha o menu e a página atual. As páginas podem guardar o seu estado entre desenhos. */
export function desenhar() {
  if (!dados.eu) return;
  const { nome, parametro } = rotaAtual();
  const def = PAGINAS[nome];
  const pedidos = gruposDePedidos().length;
  const porRegistar = examesPorRegistar().length;
  const link = (id, texto, extra = "") =>
    `<a href="#${id}" ${(def.menu ?? nome) === id ? 'aria-current="page"' : ""}>${texto}${extra}</a>`;

  // Guarda o foco e o scroll para o redesenho em tempo real não atrapalhar quem está a trabalhar.
  const focado = document.activeElement?.id;
  const scroll = window.scrollY;

  raiz.innerHTML = `
    <div class="painel">
      <aside class="menu">
        <div class="marca">${logo()}<span>Caderneta Digital</span></div>
        <nav aria-label="Menu">
          ${link("resumo", "Resumo")}
          ${link("calendario", "Calendário", pedidos ? `<span class="contador" aria-label="${pedidos} pedidos por responder">${pedidos}</span>` : "")}
          ${link("alunos", "Alunos")}
          ${link("exames", "Exames", porRegistar ? `<span class="contador" aria-label="${porRegistar} resultados por registar">${porRegistar}</span>` : "")}
          ${link("instrutores", "Instrutores")}
          ${link("convites", "Convites")}
          ${eAdmin() ? link("escola", "Escola") : ""}
        </nav>
        <div class="quem">
          <span class="avatar">${esc(iniciais(dados.eu.nome))}</span>
          <div>
            <strong>${esc(dados.eu.nome)}</strong>
            <small>${dados.eu.role === "admin" ? "Admin" : "Secretaria"}</small>
          </div>
          <button class="sair" id="sair" type="button" title="Terminar sessão" aria-label="Terminar sessão">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><path d="M16 17l5-5-5-5"/><path d="M21 12H9"/>
            </svg>
          </button>
        </div>
      </aside>
      <main class="conteudo" id="conteudo"></main>
    </div>`;

  document.getElementById("sair").addEventListener("click", () => {
    if (confirm("Queres terminar sessão?")) signOut(auth);
  });
  const conteudo = document.getElementById("conteudo");
  if (paginaAtiva?.nome !== nome) paginaAtiva = { nome, estado: {} };
  def.pagina(conteudo, parametro, paginaAtiva.estado);
  document.title = `${def.titulo} - Caderneta Digital`;

  const campo = focado ? document.getElementById(focado) : null;
  if (campo) {
    campo.focus();
    if (campo.type === "search" || campo.type === "text") campo.setSelectionRange(campo.value.length, campo.value.length);
  }
  window.scrollTo(0, scroll);
}

window.addEventListener("hashchange", () => {
  window.scrollTo(0, 0);
  desenhar();
});

/** Logótipo: caderneta com um visto e um marcador laranja (o mesmo da app e do logo.svg). */
function logo() {
  return `<img class="logo" src="logo.svg" width="32" height="32" alt="">`;
}
