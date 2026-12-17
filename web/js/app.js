// Painel web da escola (secretaria e admin): login, dados em tempo real e navegação por "#".
import {
  auth, db, onAuthStateChanged, signInWithEmailAndPassword, signInWithPopup, GoogleAuthProvider, signOut,
  doc, getDoc, collection, onSnapshot, writeBatch,
} from "./firebase.js";
import { esc, iniciais, DEFINICOES_PADRAO, grupoSeguido, caducou } from "./util.js";
import { paginaResumo } from "./paginas/resumo.js";
import { paginaCalendario } from "./paginas/calendario.js";
import { paginaAlunos } from "./paginas/alunos.js";
import { paginaAluno } from "./paginas/aluno.js";
import { paginaInstrutores } from "./paginas/instrutores.js";
import { paginaConvites } from "./paginas/convites.js";
import { paginaEscola } from "./paginas/escola.js";
import { paginaExames } from "./paginas/exames.js";
import { paginaTeoricas } from "./paginas/teoricas.js";
import { sincronizarNomes } from "./acoes.js";

const raiz = document.getElementById("app");

/**
 * Estado partilhado por todas as páginas. É atualizado em tempo real pelo Firestore.
 * A secretaria não lê as aulas (têm as notas): usa os resumos e as estatísticas.
 */
export const dados = {
  eu: null, // { uid, nome, role }
  users: [],
  todasMarcacoes: [], // como vêm do Firestore, com as propostas caducadas
  marcacoes: [], // sem as propostas caducadas (o bloco delas está livre)
  semResposta: [], // propostas caducadas de aulas que ainda não passaram
  avisos: [], // aulas que saíram da agenda por decisão de outra pessoa
  resumos: [],
  estatisticas: [],
  convites: [],
  exames: [], // exames práticos e de código (o resultado fica no próprio exame)
  teoricas: [], // aulas teóricas, com as presenças
  nomes: [], // nomes dos alunos que os instrutores podem ler (nomes/{uid})
  ativacoes: [], // códigos de ativação de quem entra com email e password
  definicoes: null, // documento escola/definicoes (null = ainda não foi guardado)
};

/** Definições da escola, com os valores por omissão no que faltar. */
export const definicoes = () => ({ ...DEFINICOES_PADRAO, ...(dados.definicoes ?? {}) });

let pararDeOuvir = [];
/** Coleções que já chegaram pelo menos uma vez desde o login. */
const carregadas = new Set();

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
export const praticos = () => dados.exames.filter((e) => e.tipo !== "codigo");
export const codigos = () => dados.exames.filter((e) => e.tipo === "codigo");
/** Aulas teóricas a que o aluno foi. */
export const teoricasDe = (alunoId) => dados.teoricas.filter((t) => t.presencas?.includes(alunoId));
/** Quantas teóricas contam para o código: uma por aula ou uma por hora, como a escola definir. */
export const numTeoricas = (alunoId) =>
  teoricasDe(alunoId).reduce((n, t) => n + (definicoes().teoricasPorHora ? t.blocos : 1), 0);
export const codigoAprovado = (alunoId) => codigos().some((e) => e.alunoId === alunoId && e.resultado === "APROVADO");
/** Exames que já começaram e ainda não têm resultado, do mais antigo para o mais recente. */
export const examesPorRegistar = () =>
  dados.exames.filter((e) => !e.resultado && e.inicio <= Date.now()).sort((a, b) => a.inicio - b.inicio);
/**
 * Respostas às propostas que o painel mostra: recusadas (avisos) e sem resposta (caducadas).
 * Cada uma: { id, recusou, alunoId, instrutorId, inicio, quantas, ids }.
 */
export const respostas = () => {
  const agora = Date.now();
  const recusadas = dados.avisos
    .filter((a) => a.tipo === "PROPOSTA_RECUSADA" && a.inicio > agora)
    .map((a) => ({ ...a, recusou: true, ids: [] }));
  const vistas = new Set();
  const semResposta = [];
  for (const m of [...dados.semResposta].sort((a, b) => a.inicio - b.inicio)) {
    if (vistas.has(m.id)) continue;
    const grupo = grupoSeguido(m, dados.semResposta);
    grupo.forEach((x) => vistas.add(x.id));
    semResposta.push({ id: m.id, recusou: false, alunoId: m.alunoId, instrutorId: m.instrutorId, inicio: m.inicio, quantas: grupo.length, ids: grupo.map((x) => x.id) });
  }
  return [...recusadas, ...semResposta].sort((a, b) => a.inicio - b.inicio);
};
/** Blocos ocupados na agenda de um instrutor: marcações e teóricas. */
export const ocupados = (instrutorId) => new Set([
  ...dados.marcacoes.filter((m) => m.instrutorId === instrutorId).map((m) => m.inicio),
  ...dados.teoricas.filter((t) => t.instrutorId === instrutorId)
    .flatMap((t) => Array.from({ length: t.blocos }, (_, k) => t.inicio + k * 3_600_000)),
]);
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

const OLHO_PATH = `<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z"/><circle cx="12" cy="12" r="3"/>`;
const svgOlho = (extra = "") => `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${OLHO_PATH}${extra}</svg>`;
const OLHO = svgOlho();
const OLHO_FECHADO = svgOlho(`<path d="M3 3l18 18"/>`);

function mostrarLogin(erro = "", email = "") {
  raiz.innerHTML = `
    <main class="login">
      <form class="cartao" id="form-login" novalidate>
        <div class="marca">${logo()}<span>Caderneta Digital</span></div>
        <h1>Painel da escola</h1>
        <label class="campo">Email
          <input id="email" type="email" autocomplete="username" required value="${esc(email)}">
        </label>
        <label class="campo">Password
          <span class="com-olho">
            <input id="password" type="password" autocomplete="current-password" required>
            <button type="button" id="ver-password" aria-label="Mostrar password">${OLHO}</button>
          </span>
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
    if (!email || !password) return mostrarLogin("Preenche o email e a password.", email);
    try {
      await signInWithEmailAndPassword(auth, email, password);
    } catch (e) {
      const c = e?.code ?? "";
      mostrarLogin(c.includes("invalid") || c.includes("wrong") || c.includes("user-not-found")
        ? "Email ou password errados." : mensagemDeErro(e), email);
    }
  });
  document.getElementById("ver-password").addEventListener("click", (ev) => {
    const campo = document.getElementById("password");
    const ver = campo.type === "password";
    campo.type = ver ? "text" : "password";
    ev.currentTarget.innerHTML = ver ? OLHO_FECHADO : OLHO;
    ev.currentTarget.setAttribute("aria-label", ver ? "Esconder password" : "Mostrar password");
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
  carregadas.clear();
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
  const ouvir = (nome, chave = nome) => {
    pararDeOuvir.push(
      onSnapshot(
        collection(db, nome),
        (snap) => {
          dados[chave] = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          carregadas.add(nome);
          if (nome === "users" || nome === "nomes") manterNomes();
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
  ouvir("marcacoes", "todasMarcacoes");
  ouvir("avisos");
  ouvir("resumos");
  ouvir("estatisticas");
  ouvir("convites");
  ouvir("exames");
  ouvir("teoricas");
  ouvir("nomes");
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

/** Mantém nomes/{uid} igual aos perfis dos alunos (nome e acesso), depois de ler as duas coleções. */
function manterNomes() {
  clearTimeout(manterNomes.t);
  manterNomes.t = setTimeout(() => {
    if (!carregadas.has("users") || !carregadas.has("nomes")) return;
    sincronizarNomes(alunos()).catch((e) => console.warn("nomes", e));
  }, 1500);
}

// Navegação

const PAGINAS = {
  resumo: { titulo: "Resumo", pagina: paginaResumo },
  calendario: { titulo: "Calendário", pagina: paginaCalendario },
  alunos: { titulo: "Alunos", pagina: paginaAlunos },
  exames: { titulo: "Exames", pagina: paginaExames },
  teoricas: { titulo: "Teóricas", pagina: paginaTeoricas },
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
  // As propostas caducadas saem da agenda (o bloco fica livre) e passam a "sem resposta".
  // Volta a desenhar quando caducar a próxima, mesmo sem dados novos.
  const agora = Date.now();
  dados.marcacoes = dados.todasMarcacoes.filter((m) => !caducou(m, agora));
  dados.semResposta = dados.todasMarcacoes.filter((m) => caducou(m, agora) && m.inicio > agora);
  clearTimeout(desenhar.prazo);
  const prazos = dados.marcacoes.filter((m) => m.estado === "PROPOSTA").map((m) => m.expiraEm);
  if (prazos.length) desenhar.prazo = setTimeout(desenhar, Math.min(...prazos) - Date.now() + 500);
  const { nome, parametro } = rotaAtual();
  const def = PAGINAS[nome];
  const pedidos = gruposDePedidos().length;
  const porRegistar = examesPorRegistar().length;
  const link = (id, texto, extra = "") =>
    `<a href="#${id}" ${(def.menu ?? nome) === id ? 'aria-current="page"' : ""}>${texto}${extra}</a>`;

  // Guarda o foco e o scroll para o redesenho em tempo real não atrapalhar quem está a trabalhar.
  const focado = document.activeElement?.id;
  const cursor = focado ? document.activeElement.selectionStart : null;
  const scroll = window.scrollY;

  raiz.innerHTML = `
    <div class="painel">
      <aside class="menu">
        <div class="marca">${logo()}<span>Caderneta Digital</span></div>
        <nav aria-label="Menu">
          ${link("resumo", "Resumo")}
          ${link("calendario", "Calendário", pedidos ? `<span class="contador" aria-label="${pedidos} pedidos por responder">${pedidos}</span>` : "")}
          ${link("alunos", "Alunos")}
          ${link("exames", "Exames", porRegistar ? `<span class="contador" aria-label="${porRegistar} ${porRegistar === 1 ? "resultado" : "resultados"} por registar">${porRegistar}</span>` : "")}
          ${link("teoricas", "Teóricas")}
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
    if (campo.type === "search" || campo.type === "text") {
      const onde = cursor ?? campo.value.length;
      campo.setSelectionRange(onde, onde);
    }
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
