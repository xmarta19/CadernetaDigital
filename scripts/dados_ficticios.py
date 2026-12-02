"""
Dados fictícios para demonstrar a Caderneta Digital (Firebase Authentication e Firestore).

Cria instrutores, uma secretaria e alunos com nomes inventados, aulas com notas que vão melhorando,
marcações e pedidos para as próximas semanas, e os resumos e estatísticas certos para essas aulas.
As contas fictícias têm o ID a começar por "demo-". O --apagar deixa a base de dados limpa: fica um só
perfil de admin (criado se não houver) e as definições da escola. O --limpar-tudo apaga mesmo tudo;
a seguir, correr o script volta a criar o admin e as contas base.

Usa o Firebase Admin SDK, que passa ao lado das regras do Firestore. Precisa da chave de uma conta
de serviço (consola do Firebase > Definições do projeto > Contas de serviço > Gerar nova chave privada).
A chave dá acesso total ao projeto: não vai para o Git (está no .gitignore) e convém apagá-la depois.

Contas base: scripts/contas-base.json (fora do Git) tem as tuas contas e as de teste (por exemplo a Ana e o
Tomás). O script procura-as pelo email no Authentication e cria-lhes o perfil se faltar. Um aluno com "fase"
também recebe aulas geradas. Assim, depois de limpar o Firestore, basta correr o script para repor tudo.

Uso:
    pip install firebase-admin
    python scripts/dados_ficticios.py --chave caminho/firebase-adminsdk.json               (cria)
    python scripts/dados_ficticios.py --chave caminho/firebase-adminsdk.json --apagar      (deixa só o admin)
    python scripts/dados_ficticios.py --chave caminho/firebase-adminsdk.json --limpar-tudo (esvazia o Firestore)

As contas fictícias são criadas sem password (servem só para encher a app e o painel).
Para entrar com uma delas, passa --password e escreve-a no terminal (não fica guardada em ficheiros).
"""

import argparse
import datetime as dt
import getpass
import json
import random
import sys
import unicodedata
import uuid

try:
    import firebase_admin
    from firebase_admin import auth, credentials, firestore
    from google.cloud.firestore_v1.base_query import FieldFilter
except ImportError:
    sys.exit("Falta o firebase-admin. Instala com: pip install firebase-admin")

PREFIXO = "demo-"
DOMINIO = "caderneta.test"

COMPETENCIAS = {
    1: "Verificações antes de arrancar", 2: "Arranque e paragem", 3: "Mudanças de velocidade",
    4: "Posição na via e direção", 5: "Cruzamentos e prioridades", 6: "Rotundas",
    7: "Sinalização e semáforos", 8: "Mudança de direção e de faixa", 9: "Arranque em subida",
    10: "Estacionamento", 11: "Marcha-atrás", 12: "Condução em via rápida",
}

PADRAO = {
    "minAulas": 30, "minAvaliacoes": 2, "mediaMinima": 4,
    "horario": {"1": [9, 19], "2": [9, 19], "3": [9, 19], "4": [9, 19], "5": [9, 19], "6": [9, 13]},
    "duracaoAula": 60,
    "maxSeguidas": 3,
}

INSTRUTORES = [("rui-costa", "Rui Costa"), ("sofia-almeida", "Sofia Almeida")]
SECRETARIA = ("joana-reis", "Joana Reis")

# (nome, fase). As fases dizem quantas aulas tem e como está.
ALUNOS = [
    ("Beatriz Santos", "pronto"), ("Diogo Ferreira", "quase"), ("Inês Carvalho", "meio"), ("João Martins", "novo"),
    ("Leonor Sousa", "pronto"), ("Miguel Pereira", "meio"), ("Mariana Lopes", "parado"), ("Pedro Gomes", "inicio"),
    ("Rita Marques", "quase"), ("Tiago Rodrigues", "meio"), ("Carolina Alves", "inicio"), ("Gonçalo Ribeiro", "pronto"),
]

OBSERVACOES = [
    "Rotundas melhor, ainda hesita na saída.",
    "Boa aula. Treinar o arranque em subida com mais calma.",
    "Esquece-se dos espelhos antes de mudar de faixa.",
    "Estacionamento em paralelo já sai à primeira.",
    "Nervosismo no início, depois correu bem.",
    "Atenção à velocidade nas zonas de 30.",
    "Primeira vez na via rápida, entrada bem feita.",
    "Marcha-atrás ainda pouco precisa.",
    "",
    "",
    "",
]


def sem_acentos(texto: str) -> str:
    """ "João Gonçalves" -> "joao-goncalves", para IDs e emails."""
    simples = unicodedata.normalize("NFKD", texto).encode("ascii", "ignore").decode()
    return simples.lower().replace(" ", "-")


# Hora de Portugal: inverno UTC+0, verão UTC+1 (do último domingo de março ao último domingo de outubro).
def _ultimo_domingo(ano, mes):
    d = dt.date(ano, mes + 1, 1) - dt.timedelta(days=1) if mes < 12 else dt.date(ano, 12, 31)
    return d - dt.timedelta(days=(d.weekday() + 1) % 7)


def epoch_lisboa(dia: dt.date, hora: int) -> int:
    inicio_verao = _ultimo_domingo(dia.year, 3)
    fim_verao = _ultimo_domingo(dia.year, 10)
    desvio = 1 if inicio_verao <= dia < fim_verao else 0
    utc = dt.datetime(dia.year, dia.month, dia.day, hora, tzinfo=dt.timezone.utc) - dt.timedelta(hours=desvio)
    return int(utc.timestamp() * 1000)


def horas_do_dia(dia: dt.date, horario) -> list[int]:
    h = horario.get(str(dia.isoweekday()))
    return list(range(h[0], h[1])) if h else []


def avaliar_prontidao(aulas, definicoes):
    """A mesma regra da app (ExamReadiness.kt): mínimo de aulas, vezes avaliada e média das 3 últimas."""
    ordenadas = sorted(aulas, key=lambda a: (a["data"], a["criadoEm"]))
    prontas = 0
    for cid in COMPETENCIAS:
        notas = [a["avaliacoes"][str(cid)] for a in ordenadas if str(cid) in a["avaliacoes"]]
        ultimas = notas[-3:]
        media = sum(ultimas) / len(ultimas) if ultimas else None
        if len(notas) >= definicoes["minAvaliacoes"] and media is not None and media >= definicoes["mediaMinima"]:
            prontas += 1
    feitas = sum(a.get("numeroAulas", 1) for a in aulas)
    pronto = feitas >= definicoes["minAulas"] and prontas == len(COMPETENCIAS)
    return pronto, prontas


class Gerador:
    def __init__(self, db, definicoes, hoje: dt.date, semente: int = 7, ate: dt.date | None = None):
        self.db = db
        self.d = definicoes
        self.hoje = hoje
        # Marcações até ao fim da semana de [ate] (por omissão, daqui a 2 semanas e meia).
        fim = ate or hoje + dt.timedelta(days=17)
        self.ate = fim + dt.timedelta(days=6 - fim.weekday())
        self.r = random.Random(semente)
        self.ocupados: dict[str, set[int]] = {}  # instrutorId -> inícios já ocupados
        self.agora_ms = int(dt.datetime.now(dt.timezone.utc).timestamp() * 1000)

    def ocupar(self, instrutor_id, inicio) -> bool:
        livres = self.ocupados.setdefault(instrutor_id, set())
        if inicio in livres:
            return False
        livres.add(inicio)
        return True

    def bloco_livre(self, instrutor_id, dia: dt.date, seguidas: int = 1):
        """Início de [seguidas] blocos livres e encostados nesse dia (e ocupa-os), ou None."""
        horas = horas_do_dia(dia, self.d["horario"])
        ocupados = self.ocupados.setdefault(instrutor_id, set())
        candidatas = horas[:]
        self.r.shuffle(candidatas)
        for h in candidatas:
            blocos = [epoch_lisboa(dia, h + k) for k in range(seguidas)]
            if all(h + k in horas for k in range(seguidas)) and not any(b in ocupados for b in blocos):
                ocupados.update(blocos)
                return blocos[0]
        return None

    def seguidas(self, probabilidade):
        """2 aulas seguidas de vez em quando (se a escola deixar), senão 1."""
        return 2 if self.d["maxSeguidas"] >= 2 and self.r.random() < probabilidade else 1

    def numero_aulas(self, fase):
        minimo = self.d["minAulas"]
        return {
            "pronto": minimo + self.r.randint(1, 4),
            "quase": max(1, minimo - self.r.randint(3, 6)),
            "meio": max(1, minimo // 2 + self.r.randint(-3, 2)),
            "inicio": self.r.randint(2, 4),
            "parado": max(1, minimo // 3),
            "novo": 0,
        }[fase]

    def aulas_do_aluno(self, aluno_id, instrutor_id, fase):
        """Aulas no passado, a cada 2 a 4 dias, com notas que melhoram ao longo do tempo."""
        n = self.numero_aulas(fase)
        if n == 0:
            return []
        # A última aula: o aluno parado não tem aulas há 3 semanas.
        # Os alunos "prontos" têm depois 3 aulas de fecho mais recentes (ver fechar_competencias).
        recuo = {"parado": 22, "pronto": 8}.get(fase, self.r.randint(1, 3))
        dia = self.hoje - dt.timedelta(days=recuo)
        dias = []
        while len(dias) < n:
            if horas_do_dia(dia, self.d["horario"]):
                dias.append(dia)
            dia -= dt.timedelta(days=self.r.randint(2, 4))
        dias.reverse()

        teto = {"pronto": 5.2, "quase": 5.0, "meio": 4.1, "inicio": 3.0, "parado": 3.4}[fase]
        aulas = []
        contadas = 0
        for i, dia in enumerate(dias):
            if contadas >= n:
                break
            # Às vezes 2 aulas seguidas (um só registo, que conta 2).
            numero = self.seguidas(0.2) if fase != "inicio" and contadas + 1 < n else 1
            inicio = self.bloco_livre(instrutor_id, dia, numero)
            if inicio is None and numero > 1:
                numero, inicio = 1, self.bloco_livre(instrutor_id, dia)
            if inicio is None:
                continue
            contadas += numero
            progresso = i / max(1, n - 1)
            # Primeiro as competências básicas; as avançadas (via rápida...) só depois de umas 15 aulas.
            alcance = min(12, 4 + i // 2)
            ids = self.r.sample(range(1, min(12, alcance) + 1), k=min(self.r.randint(3, 5), min(12, alcance)))
            avaliacoes = {}
            for cid in ids:
                base = 2 + (teto - 2) * progresso - (cid - 1) * 0.05
                avaliacoes[str(cid)] = max(1, min(5, round(base + self.r.uniform(-0.8, 0.8))))
            aulas.append(self.nova_aula(aluno_id, instrutor_id, inicio, avaliacoes, numero))

        if fase == "pronto":
            aulas += self.fechar_competencias(aluno_id, instrutor_id, aulas)
        return aulas

    def fechar_competencias(self, aluno_id, instrutor_id, aulas):
        """Garante que um aluno "pronto" cumpre mesmo a regra: aulas recentes com todas as competências a 4 ou 5."""
        extra = []
        dia = self.hoje - dt.timedelta(days=1)
        for _ in range(3):
            while not horas_do_dia(dia, self.d["horario"]):
                dia -= dt.timedelta(days=1)
            inicio = self.bloco_livre(instrutor_id, dia)
            dia -= dt.timedelta(days=1)
            if inicio is None:
                continue
            notas = {str(c): self.r.choice([4, 5, 5]) for c in COMPETENCIAS}
            extra.append(self.nova_aula(aluno_id, instrutor_id, inicio, notas))
        # Se o mínimo de aulas da escola for alto, acrescenta aulas até lá chegar.
        while sum(a["numeroAulas"] for a in aulas + extra) < self.d["minAulas"]:
            dia -= dt.timedelta(days=1)
            if not horas_do_dia(dia, self.d["horario"]):
                continue
            inicio = self.bloco_livre(instrutor_id, dia)
            if inicio is not None:
                extra.append(self.nova_aula(aluno_id, instrutor_id, inicio, {"1": 4, "2": 5}))
        return extra

    def nova_aula(self, aluno_id, instrutor_id, inicio, avaliacoes, numero=1):
        duracao = self.d["duracaoAula"] * numero
        return {
            "id": f"{PREFIXO}{uuid.UUID(int=self.r.getrandbits(128))}",
            "alunoId": aluno_id,
            "instrutorId": instrutor_id,
            "data": inicio,
            "duracaoMin": duracao,
            "numeroAulas": numero,
            "avaliacoes": avaliacoes,
            "observacoes": self.r.choice(OBSERVACOES),
            "criadoEm": inicio + duracao * 60_000,
            "marcacaoId": None,
        }

    def marcacoes_futuras(self, aluno_id, instrutor_id, fase):
        """
        De amanhã até ao fim da semana de [ate]: algumas aulas por semana (às vezes 2 seguidas)
        e, de vez em quando, um pedido do aluno por responder.
        """
        if fase == "parado":
            return []
        por_semana = {"novo": 2, "inicio": 2, "meio": 2, "quase": 2, "pronto": 1}[fase]
        resultado = []
        dia = self.hoje + dt.timedelta(days=1)
        while dia <= self.ate:
            semana = [dia + dt.timedelta(days=k) for k in range(7 - dia.weekday()) if dia + dt.timedelta(days=k) <= self.ate]
            abertos = [d for d in semana if horas_do_dia(d, self.d["horario"])]
            for d in self.r.sample(abertos, k=min(por_semana, len(abertos))):
                numero = self.seguidas(0.3)
                inicio = self.bloco_livre(instrutor_id, d, numero)
                if inicio is None:
                    continue
                pedido = self.r.random() < 0.15
                estado, por = ("PEDIDA", aluno_id) if pedido else ("MARCADA", instrutor_id)
                for k in range(numero):
                    resultado.append(self.marcacao(aluno_id, instrutor_id, inicio + k * 3_600_000, estado, por))
            dia = semana[-1] + dt.timedelta(days=1)
        return resultado

    def marcacao(self, aluno_id, instrutor_id, inicio, estado, criada_por, lesson_id=None):
        m = {
            "alunoId": aluno_id, "instrutorId": instrutor_id, "inicio": inicio, "duracaoMin": 60,
            # Criada uns dias antes da aula, mas nunca no futuro.
            "estado": estado, "criadaPor": criada_por, "criadoEm": min(inicio - 5 * 86_400_000, self.agora_ms),
        }
        if lesson_id:
            m["lessonId"] = lesson_id
        return m


def ligar(chave):
    firebase_admin.initialize_app(credentials.Certificate(chave))
    return firestore.client()


def escrever(db, operacoes):
    """Grava em lotes de 400 (o limite do Firestore é 500 operações por lote)."""
    for i in range(0, len(operacoes), 400):
        lote = db.batch()
        for tipo, ref, dados in operacoes[i:i + 400]:
            if tipo == "set":
                lote.set(ref, dados)
            else:
                lote.delete(ref)
        lote.commit()


def conta(uid, nome, email, password):
    try:
        auth.get_user(uid)
    except auth.UserNotFoundError:
        extra = {"password": password} if password else {}
        auth.create_user(uid=uid, email=email, display_name=nome, email_verified=True, **extra)


def recalcular_estatisticas(db, instrutor_id):
    """Estatísticas do instrutor a partir de todas as aulas dele (como a app as soma, aula a aula)."""
    aulas = [d.to_dict() for d in db.collection("lessons").where(filter=FieldFilter("instrutorId", "==", instrutor_id)).stream()]
    if not aulas:
        db.collection("estatisticas").document(instrutor_id).delete()
        return
    soma, contagem = {}, {}
    for a in aulas:
        for k, nota in a.get("avaliacoes", {}).items():
            if isinstance(nota, int) and 1 <= nota <= 5:
                soma[k] = soma.get(k, 0) + nota
                contagem[k] = contagem.get(k, 0) + 1
    ultima = max(aulas, key=lambda a: (a.get("data", 0), a.get("criadoEm", 0)))
    db.collection("estatisticas").document(instrutor_id).set(
        {"aulas": sum(a.get("numeroAulas", 1) for a in aulas), "soma": soma, "contagem": contagem, "ultimaAulaId": ultima["id"]}
    )


def carregar_base(caminho):
    """Contas base (as tuas e de teste), num ficheiro local que não vai para o Git."""
    try:
        with open(caminho, encoding="utf-8") as f:
            return json.load(f)
    except FileNotFoundError:
        print(f"Sem {caminho}: só os dados fictícios. Vê o exemplo em scripts/contas-base.exemplo.json.")
        return []


def resolver_base(db, base, password):
    """
    Encontra cada conta base no Authentication pelo email e garante que tem perfil.
    Um perfil que já existe fica como está (não mexe no nome, no instrutor nem no acesso).
    Devolve email -> uid.
    """
    uids = {}
    for c in base:
        email = c["email"].strip().lower()
        try:
            uid = auth.get_user_by_email(email).uid
        except auth.UserNotFoundError:
            if c.get("google"):
                print(f"  {email}: ainda não entrou com Google. Entra uma vez na app e volta a correr o script.")
                continue
            extra = {"password": password} if password else {}
            uid = auth.create_user(email=email, display_name=c["nome"], email_verified=True, **extra).uid
            print(f"  {email}: conta criada" + ("" if password else " (sem password)"))
        uids[email] = uid
    for c in base:
        email = c["email"].strip().lower()
        if email not in uids:
            continue
        ref = db.collection("users").document(uids[email])
        if ref.get().exists:
            continue
        perfil = {"nome": c["nome"], "role": c["role"], "email": email}
        if c["role"] == "aluno":
            instrutor = uids.get(c.get("instrutor", "").strip().lower())
            if not instrutor:
                print(f"  {email}: o instrutor {c.get('instrutor')} não foi encontrado, perfil não criado.")
                continue
            perfil["instrutorId"] = instrutor
        ref.set(perfil)
        print(f"  {email}: perfil criado ({c['role']})")
    return uids


def recalcular_resumos(db, definicoes):
    """Resumo de cada aluno a partir das aulas que existem (corrige também números antigos)."""
    por_aluno = {}
    for d in db.collection("lessons").stream():
        a = d.to_dict()
        por_aluno.setdefault(a.get("alunoId"), []).append(a)
    for d in db.collection("resumos").stream():
        if d.id not in por_aluno:
            d.reference.delete()
    for aluno_id, aulas in por_aluno.items():
        pronto, prontas = avaliar_prontidao(aulas, definicoes)
        ultima = max(aulas, key=lambda a: (a.get("data", 0), a.get("criadoEm", 0)))
        db.collection("resumos").document(aluno_id).set({
            "instrutorId": ultima["instrutorId"], "aulas": sum(a.get("numeroAulas", 1) for a in aulas), "ultimaAula": ultima["data"],
            "ultimaAulaId": ultima["id"], "pronto": pronto, "competenciasProntas": prontas,
        })


def recalcular_tudo(db, definicoes):
    recalcular_resumos(db, definicoes)
    instrutores = {d.id for d in db.collection("users").where(filter=FieldFilter("role", "==", "instrutor")).stream()}
    instrutores |= {d.id for d in db.collection("estatisticas").stream()}
    for instrutor_id in instrutores:
        recalcular_estatisticas(db, instrutor_id)


def ler_definicoes(db):
    doc = db.collection("escola").document("definicoes").get()
    return {**PADRAO, **(doc.to_dict() if doc.exists else {})}


def criar(db, base, password, ate=None):
    # Correr duas vezes seguidas duplicava a agenda (as marcações da primeira vez ficavam).
    if any(d.id.startswith(PREFIXO) for d in db.collection("users").stream()):
        sys.exit("Já há dados gerados. Corre primeiro com --apagar e depois volta a gerar.")
    definicoes = ler_definicoes(db)
    g = Gerador(db, definicoes, dt.date.today(), ate=ate)
    # Os blocos já ocupados nas agendas ficam de fora, para não estragar marcações que já existem.
    for d in db.collection("ocupacao").stream():
        dados = d.to_dict()
        g.ocupados.setdefault(dados.get("instrutorId"), set()).add(dados.get("inicio"))

    print("Admin:")
    garantir_admin(db, base)
    print("Contas base:")
    uids = resolver_base(db, [c for c in base if c.get("role") != "admin"], password)
    ops = []

    def perfil_ficticio(chave, nome, role, **extra):
        uid = f"{PREFIXO}{chave}"
        email = f"{chave.replace('-', '.')}@{DOMINIO}"
        conta(uid, nome, email, password)
        ops.append(("set", db.collection("users").document(uid), {"nome": nome, "role": role, "email": email, **extra}))
        return uid

    instrutores_ficticios = [perfil_ficticio(chave, nome, "instrutor") for chave, nome in INSTRUTORES]
    perfil_ficticio(SECRETARIA[0], SECRETARIA[1], "secretaria")

    # O primeiro instrutor das contas base (tu) fica com 4 alunos fictícios; os outros vão para os fictícios.
    instrutor_base = next((uids[c["email"].strip().lower()] for c in base
                           if c["role"] == "instrutor" and c["email"].strip().lower() in uids), None)
    instrutores = ([instrutor_base] if instrutor_base else []) + instrutores_ficticios

    # Alunos: os fictícios e os das contas base que têm "fase" (por exemplo a Ana e o Tomás).
    alunos = []
    for i, (nome, fase) in enumerate(ALUNOS):
        instrutor_id = instrutores[min(i // 4, len(instrutores) - 1)]
        alunos.append((perfil_ficticio(sem_acentos(nome), nome, "aluno", instrutorId=instrutor_id), instrutor_id, fase))
    for c in base:
        email = c["email"].strip().lower()
        if c["role"] == "aluno" and c.get("fase") and email in uids:
            alunos.append((uids[email], uids.get(c.get("instrutor", "").strip().lower()), c["fase"]))

    total_aulas = 0
    for aluno_id, instrutor_id, fase in alunos:
        if not instrutor_id:
            continue
        aulas = g.aulas_do_aluno(aluno_id, instrutor_id, fase)
        for j, aula in enumerate(aulas):
            # Mais ou menos metade das aulas veio da agenda: a marcação fica REALIZADA.
            if j % 2 == 0:
                aula["marcacaoId"] = f"{instrutor_id}_{aula['data']}"
                for k in range(aula["numeroAulas"]):
                    inicio = aula["data"] + k * 3_600_000
                    mid = f"{instrutor_id}_{inicio}"
                    ops.append(("set", db.collection("marcacoes").document(mid),
                                g.marcacao(aluno_id, instrutor_id, inicio, "REALIZADA", instrutor_id, aula["id"])))
                    ops.append(("set", db.collection("ocupacao").document(mid),
                                {"instrutorId": instrutor_id, "inicio": inicio}))
            ops.append(("set", db.collection("lessons").document(aula["id"]), aula))
        total_aulas += len(aulas)
        for m in g.marcacoes_futuras(aluno_id, instrutor_id, fase):
            mid = f"{instrutor_id}_{m['inicio']}"
            ops.append(("set", db.collection("marcacoes").document(mid), m))
            ops.append(("set", db.collection("ocupacao").document(mid),
                        {"instrutorId": instrutor_id, "inicio": m["inicio"]}))

    escrever(db, ops)
    recalcular_tudo(db, definicoes)
    print(f"Criados {len(INSTRUTORES)} instrutores, 1 secretaria e {len(ALUNOS)} alunos fictícios, "
          f"com {total_aulas} aulas no total (incluindo as das contas base).")
    print("Para deixar a base de dados limpa outra vez: --apagar")


ADMIN_PADRAO = {"email": f"admin@{DOMINIO}", "nome": "Administração", "role": "admin"}


def admin_da_base(base):
    """A conta de admin do contas-base.json, ou a de omissão (admin@caderneta.test)."""
    return next((c for c in base if c.get("role") == "admin"), ADMIN_PADRAO)


def garantir_admin(db, base, pedir_password=getpass.getpass):
    """
    Garante que há exatamente um perfil de admin (fora das contas demo-).
    - Se houver mais do que um, fica o do contas-base.json (se lá estiver) e os outros saem.
    - Se não houver nenhum, cria-o: usa a conta do Authentication com esse email, ou cria uma nova
      com a password escrita no terminal (não fica guardada em ficheiros).
    Devolve o UID do admin.
    """
    escolhido = admin_da_base(base)
    email = escolhido["email"].strip().lower()
    admins = [d for d in db.collection("users").stream()
              if not d.id.startswith(PREFIXO) and d.to_dict().get("role") == "admin"]

    if admins:
        fica = next((d for d in admins if (d.to_dict().get("email") or "").lower() == email), admins[0])
        for d in admins:
            if d.id != fica.id:
                nome = d.to_dict().get("nome")
                d.reference.delete()
                print(f"  Admin a mais removido: {nome}")
        return fica.id

    try:
        uid = auth.get_user_by_email(email).uid
    except auth.UserNotFoundError:
        password = pedir_password(f"Não há admin. Password para a nova conta {email}: ")
        if len(password) < 8:
            sys.exit("A password tem de ter pelo menos 8 caracteres. Nada foi apagado nem criado.")
        uid = auth.create_user(email=email, display_name=escolhido["nome"], email_verified=True, password=password).uid
    db.collection("users").document(uid).set({"nome": escolhido["nome"], "role": "admin", "email": email})
    print(f"  Admin criado: {email}")
    return uid


# Coleções que o --apagar esvazia. Os perfis (users) e as definições da escola (escola) ficam.
DADOS = ["lessons", "marcacoes", "ocupacao", "resumos", "estatisticas", "convites", "ativacoes"]


def apagar(db, base):
    """
    Deixa a base de dados limpa: fica só o perfil de admin (para continuares a entrar no painel)
    e as definições da escola. Sai tudo o resto: aulas, marcações, resumos, estatísticas, convites,
    códigos, os outros perfis e as contas demo-. Voltar a correr o script repõe as contas base.
    """
    # Primeiro o admin (criado se não houver), para nunca ficares sem acesso ao painel.
    admin_uid = garantir_admin(db, base)
    ops = [("delete", d.reference, None) for c in DADOS for d in db.collection(c).stream()]
    ops += [("delete", d.reference, None) for d in db.collection("users").stream() if d.id != admin_uid]
    escrever(db, ops)
    for u in auth.list_users().iterate_all():
        if u.uid.startswith(PREFIXO):
            auth.delete_user(u.uid)
    ficaram = sum(1 for _ in db.collection("users").stream())
    print(f"Apagados {len(ops)} documentos e as contas '{PREFIXO}'. "
          f"Ficou {ficaram} perfil (o admin) e as definições da escola.")


COLECOES = ["users", "lessons", "resumos", "estatisticas", "marcacoes", "ocupacao", "convites", "ativacoes", "escola"]


def limpar_tudo(db):
    """Esvazia o Firestore todo e apaga as contas demo-. As contas base continuam no Authentication."""
    if input("Isto apaga TODOS os dados do Firestore. Escreve 'sim' para continuar: ").strip().lower() != "sim":
        print("Cancelado.")
        return
    ops = [("delete", d.reference, None) for c in COLECOES for d in db.collection(c).stream()]
    escrever(db, ops)
    for u in auth.list_users().iterate_all():
        if u.uid.startswith(PREFIXO):
            auth.delete_user(u.uid)
    print(f"Apagados {len(ops)} documentos. Corre o script outra vez para repor as contas base e os dados.")


def main():
    p = argparse.ArgumentParser(description="Dados fictícios para a Caderneta Digital.")
    p.add_argument("--chave", required=True, help="ficheiro JSON da conta de serviço do Firebase")
    p.add_argument("--base", default="scripts/contas-base.json", help="ficheiro com as contas base")
    p.add_argument("--apagar", action="store_true",
                   help="deixa a base de dados limpa: só fica o admin e as definições da escola")
    p.add_argument("--limpar-tudo", action="store_true", help="esvazia o Firestore todo (pede confirmação)")
    p.add_argument("--password", action="store_true", help="pede uma password para as contas criadas")
    p.add_argument("--ate", type=dt.date.fromisoformat, help="marcações até à semana deste dia (AAAA-MM-DD)")
    a = p.parse_args()
    db = ligar(a.chave)
    if a.limpar_tudo:
        limpar_tudo(db)
    elif a.apagar:
        apagar(db, carregar_base(a.base))
    else:
        password = getpass.getpass("Password para as contas criadas: ") if a.password else None
        criar(db, carregar_base(a.base), password, a.ate)


if __name__ == "__main__":
    main()
