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

Também cria aulas teóricas (de segunda a sexta às 18:00, das últimas 8 semanas até ao fim das marcações, com
presenças e sumário nas já dadas), exames de código e práticos para os alunos mais adiantados e os nomes dos
alunos (nomes/{uid}), que o instrutor usa nas presenças.

Casos difíceis, para testar o layout e as regras:
- um aluno com nome comprido (já pode ir ao código) e um aluno desativado que foi a teóricas antes de sair;
- tema de teórica com 118 caracteres (uma já dada e uma de 2 horas nos próximos dias);
- uma teórica fora do horário, das 22:00 à meia-noite;
- teóricas sem presenças, sumários vazios e um sumário longo;
- código reprovado e depois aprovado, prático reprovado com 2.ª tentativa marcada;
- um código e um prático já feitos sem resultado registado (aparecem "por registar" no painel).

Uso:
    pip install firebase-admin
    python scripts/dados_ficticios.py --password --chave NOME-DO-FICHEIRO.json          (cria)
    python scripts/dados_ficticios.py --apagar --chave NOME-DO-FICHEIRO.json            (deixa só o admin)
    python scripts/dados_ficticios.py --limpar-tudo --chave NOME-DO-FICHEIRO.json       (esvazia o Firestore)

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
    "minTeoricas": 28,
    "teoricasPorHora": False,
    "prazoProposta": 24,
}

HORA_MS = 3_600_000
DIA_MS = 86_400_000
MAX_ERRADAS = 3  # no código passa quem tem até 3 respostas erradas

INSTRUTORES = [("rui-costa", "Rui Costa"), ("sofia-almeida", "Sofia Almeida")]
SECRETARIA = ("joana-reis", "Joana Reis")

# (nome, fase). As fases dizem quantas aulas tem e como está.
ALUNOS = [
    ("Beatriz Santos", "pronto"), ("Diogo Ferreira", "quase"), ("Inês Carvalho", "meio"), ("João Martins", "novo"),
    ("Leonor Sousa", "pronto"), ("Miguel Pereira", "meio"), ("Mariana Lopes", "parado"), ("Pedro Gomes", "inicio"),
    ("Rita Marques", "quase"), ("Tiago Rodrigues", "meio"), ("Carolina Alves", "inicio"), ("Gonçalo Ribeiro", "pronto"),
    ("Maria Francisca Vasconcelos de Albuquerque", "quase"),  # pode ir ao código e ainda não está marcada
]
# Aluno com o acesso desativado: tem aulas antigas e foi a teóricas, mas já não marca nada.
DESATIVADO = ("Rafael Teixeira", "parado")

TEMAS = [
    "Sinais de perigo", "Sinais de proibição e de obrigação", "Cedência de passagem", "Ultrapassagem",
    "Velocidade e distâncias de segurança", "Álcool, drogas e fadiga", "Paragem e estacionamento",
    "Iluminação e visibilidade", "Autoestradas e vias reservadas", "Peões e velocípedes", "Rotundas e cruzamentos",
    "Documentos e seguro", "Primeiros socorros", "Condução defensiva", "Condução económica", "Mecânica básica",
]
TEMA_LONGO = "Rotundas com várias faixas, cruzamentos sem sinalização e cedência de passagem a veículos prioritários e de emergência"

SUMARIOS = [
    "Sinais de perigo e de prioridade, com ficha no fim.",
    "Revisão da cedência de passagem. Muitas dúvidas nas rotundas.",
    "Distâncias de segurança e tempo de reação. Ficha de 30 perguntas: quase todos com menos de 4 erradas, "
    "mas a pergunta da distância de travagem com piso molhado continua a falhar. Na próxima aula voltamos a "
    "este tema com exemplos de autoestrada e de chuva, antes de passar às regras de ultrapassagem.",
    "Correção da ficha da aula anterior.",
    "",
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

    def reservar(self, instrutor_id, inicio, blocos=1) -> bool:
        """Ocupa [blocos] horas seguidas a partir de [inicio], se estiverem todas livres."""
        inicios = [inicio + k * HORA_MS for k in range(blocos)]
        ocupados = self.ocupados.setdefault(instrutor_id, set())
        if any(i in ocupados for i in inicios):
            return False
        ocupados.update(inicios)
        return True

    def dia_aberto(self, dia: dt.date, passo=1) -> dt.date:
        """O primeiro dia com horário a partir de [dia], andando [passo] dias de cada vez."""
        while not horas_do_dia(dia, self.d["horario"]):
            dia += dt.timedelta(days=passo)
        return dia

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
        e, de vez em quando, um pedido do aluno ou uma proposta do instrutor por responder
        (algumas já caducadas, que deixam a hora livre).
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
                sorte = self.r.random()
                expira = None
                if sorte < 0.15:
                    estado, por = "PEDIDA", aluno_id
                elif sorte < 0.28:
                    estado, por = "PROPOSTA", instrutor_id
                    prazo = self.d.get("prazoProposta", 24) * HORA_MS
                    # Uma em cada quatro já caducou (o aluno não respondeu a tempo).
                    expira = self.agora_ms - 3 * HORA_MS if sorte < 0.18 else min(inicio, self.agora_ms + prazo)
                else:
                    estado, por = "MARCADA", instrutor_id
                for k in range(numero):
                    m = self.marcacao(aluno_id, instrutor_id, inicio + k * 3_600_000, estado, por)
                    if expira is not None:
                        m["expiraEm"] = expira
                        m["criadoEm"] = min(m["criadoEm"], expira - HORA_MS)
                    resultado.append(m)
            dia = semana[-1] + dt.timedelta(days=1)
        return resultado

    def aviso(self, aluno_id, instrutor_id, fase):
        """
        De vez em quando, uma aula que saiu da agenda nos próximos dias: uma proposta que o aluno recusou
        (aviso para o instrutor) ou um pedido recusado ou aula cancelada (aviso para o aluno). A hora fica livre.
        """
        if fase == "parado" or self.r.random() > 0.35:
            return None
        dia = self.dia_aberto(self.hoje + dt.timedelta(days=self.r.randint(2, 9)))
        inicio = self.bloco_livre(instrutor_id, dia)
        if inicio is None:
            return None
        tipo = self.r.choice(["PROPOSTA_RECUSADA", "PROPOSTA_RECUSADA", "PEDIDO_RECUSADO", "AULA_CANCELADA"])
        return {
            "tipo": tipo, "alunoId": aluno_id, "instrutorId": instrutor_id, "inicio": inicio, "quantas": 1,
            "criadoPor": aluno_id if tipo == "PROPOSTA_RECUSADA" else instrutor_id,
            "criadoEm": self.agora_ms - self.r.randint(1, 30) * HORA_MS,
        }

    def marcacao(self, aluno_id, instrutor_id, inicio, estado, criada_por, lesson_id=None):
        m = {
            "alunoId": aluno_id, "instrutorId": instrutor_id, "inicio": inicio, "duracaoMin": 60,
            # Criada uns dias antes da aula, mas nunca no futuro.
            "estado": estado, "criadaPor": criada_por, "criadoEm": min(inicio - 5 * 86_400_000, self.agora_ms),
        }
        if lesson_id:
            m["lessonId"] = lesson_id
        return m

    def teoricas(self, instrutores, alunos, criado_por):
        """
        Teóricas de segunda a sexta às 18:00 (ou à última hora do dia), das últimas 8 semanas até [ate],
        dadas à vez pelo primeiro e pelo último instrutor, mais os casos difíceis.
        As que já acabaram têm presenças e sumário. alunos: (uid, fase, ativo).
        """
        primeiro, segundo = instrutores[0], instrutores[-1]
        dia = self.hoje - dt.timedelta(weeks=8)
        lista = []
        while dia <= self.ate:
            horas = horas_do_dia(dia, self.d["horario"])
            if horas and dia.weekday() < 5:
                instrutor = primeiro if dia.weekday() in (0, 2, 4) else segundo
                hora = 18 if 18 in horas else horas[-1]
                lista.append(self.teorica(instrutor, epoch_lisboa(dia, hora), 1, TEMAS[len(lista) % len(TEMAS)], criado_por))
            dia += dt.timedelta(days=1)

        # Tema no máximo (uma já dada e uma de 2 horas nos próximos dias) e uma das 22:00 à meia-noite.
        dada = self.dia_aberto(self.hoje - dt.timedelta(days=3), -1)
        proxima = self.dia_aberto(self.hoje + dt.timedelta(days=1))
        noite = self.dia_aberto(self.hoje + dt.timedelta(days=8))
        horas = horas_do_dia(proxima, self.d["horario"])
        lista += [
            self.teorica(primeiro, epoch_lisboa(dada, horas_do_dia(dada, self.d["horario"])[0]), 1, TEMA_LONGO, criado_por),
            self.teorica(segundo, epoch_lisboa(proxima, max(horas[0], horas[-1] - 2)), 2, TEMA_LONGO, criado_por),
            self.teorica(primeiro, epoch_lisboa(noite, 22), 2, "Condução noturna e iluminação", criado_por),
        ]
        lista = [t for t in lista if t]

        for t in lista:
            # Às vezes ninguém foi: fica "Sem presenças".
            if t["inicio"] + t["blocos"] * HORA_MS > self.agora_ms or self.r.random() < 0.12:
                continue
            t["presencas"] = [uid for uid, fase, ativo in alunos if self.foi_a_teorica(fase, ativo, t["inicio"])]
            sumario = self.r.choice(SUMARIOS)
            if sumario:
                t["sumario"] = sumario
        return lista

    def teorica(self, instrutor_id, inicio, blocos, tema, criado_por):
        if not self.reservar(instrutor_id, inicio, blocos):
            return None
        return {
            "id": f"{instrutor_id}_{inicio}", "instrutorId": instrutor_id, "inicio": inicio, "blocos": blocos,
            "tema": tema, "presencas": [], "criadoPor": criado_por, "criadoEm": min(inicio - 7 * DIA_MS, self.agora_ms),
        }

    def foi_a_teorica(self, fase, ativo, inicio):
        """Quem está mais adiantado foi a mais teóricas. Os novos só às mais recentes; o desativado só às antigas."""
        dias = (self.agora_ms - inicio) / DIA_MS
        if dias > {"novo": 6, "inicio": 15}.get(fase, 60) or (not ativo and dias < 21):
            return False
        return self.r.random() < {"pronto": 0.9, "quase": 0.85, "meio": 0.5, "inicio": 0.6, "parado": 0.4, "novo": 0.7}.get(fase, 0.5)

    def exames(self, alunos, secretaria):
        """
        alunos: (uid, instrutorId, fase). Os "prontos" têm o código aprovado e o prático, à vez: marcado,
        reprovado com a 2.ª tentativa marcada (e o código reprovado à primeira), ou feito sem resultado.
        Dos "quase", um tem o código marcado e outro já o fez mas está sem resultado.
        """
        lista = []
        prontos = [a for a in alunos if a[2] == "pronto" and a[1]]
        for i, (uid, instrutor, _) in enumerate(prontos):
            caso = i % 3
            if caso == 1:
                lista.append(self.codigo(uid, -30, 10, secretaria, erradas=6))
            lista.append(self.codigo(uid, -18 + caso, 10, secretaria, erradas=self.r.randint(0, MAX_ERRADAS)))
            if caso == 0:
                lista.append(self.pratico(uid, instrutor, 6, secretaria))
            elif caso == 1:
                lista.append(self.pratico(uid, instrutor, -4, secretaria, "REPROVADO"))
                lista.append(self.pratico(uid, instrutor, 12, secretaria))
            else:
                lista.append(self.pratico(uid, instrutor, -2, secretaria))
        quase = [a for a in alunos if a[2] == "quase"]
        if quase:
            lista.append(self.codigo(quase[0][0], 3, 10, secretaria))
        if len(quase) > 1:
            lista.append(self.codigo(quase[1][0], -2, 11, secretaria, minutos=30))
        return [e for e in lista if e]

    def codigo(self, aluno_id, dias, hora, secretaria, erradas=None, minutos=0):
        """Exame de código a [dias] de hoje (negativo: já foi). Com [erradas], tem resultado."""
        dia = self.dia_aberto(self.hoje + dt.timedelta(days=dias), 1 if dias >= 0 else -1)
        inicio = epoch_lisboa(dia, hora) + minutos * 60_000
        e = {
            "id": f"codigo_{aluno_id}_{inicio}", "alunoId": aluno_id, "tipo": "codigo", "inicio": inicio,
            "criadoPor": secretaria, "criadoEm": min(inicio - 14 * DIA_MS, self.agora_ms),
        }
        if erradas is not None:
            e.update(erradas=erradas, resultado="APROVADO" if erradas <= MAX_ERRADAS else "REPROVADO",
                     resultadoEm=min(inicio + 3 * HORA_MS, self.agora_ms), resultadoPor=secretaria)
        return e

    def pratico(self, aluno_id, instrutor_id, dias, secretaria, resultado=None):
        """Exame prático de 2 horas na agenda do instrutor do aluno, a [dias] de hoje ou no primeiro dia com espaço."""
        passo = 1 if dias >= 0 else -1
        dia = self.hoje + dt.timedelta(days=dias)
        for _ in range(14):
            dia = self.dia_aberto(dia, passo)
            inicio = self.bloco_livre(instrutor_id, dia, 2)
            if inicio is not None:
                break
            dia += dt.timedelta(days=passo)
        else:
            return None
        e = {
            "id": f"{instrutor_id}_{inicio}", "alunoId": aluno_id, "instrutorId": instrutor_id, "tipo": "pratico",
            "inicio": inicio, "blocos": 2, "criadoPor": secretaria, "criadoEm": min(inicio - 14 * DIA_MS, self.agora_ms),
        }
        if resultado:
            e.update(resultado=resultado, resultadoEm=min(inicio + 5 * HORA_MS, self.agora_ms), resultadoPor=secretaria)
        return e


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
                print(f"{email}: ainda não entrou com Google. Entra uma vez na app e volta a correr o script.")
                continue
            extra = {"password": password} if password else {}
            uid = auth.create_user(email=email, display_name=c["nome"], email_verified=True, **extra).uid
            print(f"{email}: conta criada" + ("" if password else " (sem password)"))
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
                print(f"{email}: o instrutor {c.get('instrutor')} não foi encontrado, perfil não criado.")
                continue
            perfil["instrutorId"] = instrutor
        ref.set(perfil)
        print(f"{email}: perfil criado ({c['role']})")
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


def sincronizar_nomes(db):
    """nomes/{uid} de cada aluno, só com o nome e se está ativo (como o painel faz)."""
    alunos = {d.id: d.to_dict() for d in db.collection("users").where(filter=FieldFilter("role", "==", "aluno")).stream()}
    ops = [("set", db.collection("nomes").document(uid), {"nome": u.get("nome", ""), "ativo": u.get("ativo") is not False})
           for uid, u in alunos.items()]
    ops += [("delete", d.reference, None) for d in db.collection("nomes").stream() if d.id not in alunos]
    escrever(db, ops)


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

    garantir_admin(db, base)
    uids = resolver_base(db, [c for c in base if c.get("role") != "admin"], password)
    ops = []

    def perfil_ficticio(chave, nome, role, **extra):
        uid = f"{PREFIXO}{chave}"
        email = f"{chave.replace('-', '.')}@{DOMINIO}"
        conta(uid, nome, email, password)
        ops.append(("set", db.collection("users").document(uid), {"nome": nome, "role": role, "email": email, **extra}))
        return uid

    instrutores_ficticios = [perfil_ficticio(chave, nome, "instrutor") for chave, nome in INSTRUTORES]
    secretaria = perfil_ficticio(SECRETARIA[0], SECRETARIA[1], "secretaria")

    # O primeiro instrutor das contas base (tu) fica com 4 alunos fictícios; os outros vão para os fictícios.
    instrutor_base = next((uids[c["email"].strip().lower()] for c in base
                           if c["role"] == "instrutor" and c["email"].strip().lower() in uids), None)
    instrutores = ([instrutor_base] if instrutor_base else []) + instrutores_ficticios

    # Alunos: os fictícios e os das contas base que têm "fase" (por exemplo a Ana e o Tomás).
    alunos = []
    for i, (nome, fase) in enumerate(ALUNOS):
        instrutor_id = instrutores[min(i // 4, len(instrutores) - 1)]
        alunos.append((perfil_ficticio(sem_acentos(nome), nome, "aluno", instrutorId=instrutor_id), instrutor_id, fase, True))
    nome, fase = DESATIVADO
    alunos.append((perfil_ficticio(sem_acentos(nome), nome, "aluno", instrutorId=instrutores[-1], ativo=False),
                   instrutores[-1], fase, False))
    for c in base:
        email = c["email"].strip().lower()
        if c["role"] == "aluno" and c.get("fase") and email in uids:
            alunos.append((uids[email], uids.get(c.get("instrutor", "").strip().lower()), c["fase"], True))

    # As teóricas primeiro: ficam à hora certa e as aulas práticas arrumam-se à volta.
    teoricas = g.teoricas(instrutores, [(a, f, ativo) for a, _, f, ativo in alunos], secretaria)
    for t in teoricas:
        ops.append(("set", db.collection("teoricas").document(t.pop("id")), t))
        for k in range(t["blocos"]):
            inicio = t["inicio"] + k * HORA_MS
            ops.append(("set", db.collection("ocupacao").document(f"{t['instrutorId']}_{inicio}"),
                        {"instrutorId": t["instrutorId"], "inicio": inicio, "teoricaId": f"{t['instrutorId']}_{t['inicio']}"}))

    total_aulas = 0
    for aluno_id, instrutor_id, fase, _ in alunos:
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
            prazo = {"expiraEm": m["expiraEm"]} if "expiraEm" in m else {}
            ops.append(("set", db.collection("ocupacao").document(mid),
                        {"instrutorId": instrutor_id, "inicio": m["inicio"], **prazo}))
        aviso = g.aviso(aluno_id, instrutor_id, fase)
        if aviso:
            ops.append(("set", db.collection("avisos").document(), aviso))

    # Exames: o prático ocupa a agenda do instrutor (marcações com exameId), o código não ocupa ninguém.
    exames = g.exames([(a, i, f) for a, i, f, ativo in alunos if ativo], secretaria)
    for e in exames:
        exame_id = e.pop("id")
        ops.append(("set", db.collection("exames").document(exame_id), e))
        for k in range(e["blocos"] if e["tipo"] == "pratico" else 0):
            inicio = e["inicio"] + k * HORA_MS
            mid = f"{e['instrutorId']}_{inicio}"
            ops.append(("set", db.collection("marcacoes").document(mid),
                        {**g.marcacao(e["alunoId"], e["instrutorId"], inicio, "MARCADA", secretaria), "exameId": exame_id}))
            ops.append(("set", db.collection("ocupacao").document(mid), {"instrutorId": e["instrutorId"], "inicio": inicio}))

    escrever(db, ops)
    recalcular_tudo(db, definicoes)
    sincronizar_nomes(db)
    print(f"Criados {len(INSTRUTORES)} instrutores, 1 secretaria e {len(ALUNOS) + 1} alunos fictícios (1 desativado), "
          f"com {total_aulas} aulas no total{' (incluindo as das contas base)' if uids else ''}, "
          f"{len(teoricas)} teóricas e {len(exames)} exames.")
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
                print(f"Admin a mais removido: {nome}")
        return fica.id

    try:
        uid = auth.get_user_by_email(email).uid
    except auth.UserNotFoundError:
        password = pedir_password(f"Não há admin. Password para a nova conta {email}: ")
        if len(password) < 8:
            sys.exit("A password tem de ter pelo menos 8 caracteres. Nada foi apagado nem criado.")
        uid = auth.create_user(email=email, display_name=escolhido["nome"], email_verified=True, password=password).uid
    db.collection("users").document(uid).set({"nome": escolhido["nome"], "role": "admin", "email": email})
    print(f"Admin criado: {email}")
    return uid


# Coleções que o --apagar esvazia. Os perfis (users) e as definições da escola (escola) ficam.
DADOS = ["lessons", "marcacoes", "ocupacao", "avisos", "resumos", "estatisticas", "convites", "ativacoes", "teoricas", "exames",
         "nomes"]


def apagar(db, base):
    """
    Deixa a base de dados limpa: fica só o perfil de admin (para continuares a entrar no painel)
    e as definições da escola. Sai tudo o resto: aulas, marcações, teóricas, exames, resumos, estatísticas,
    avisos, convites, códigos, os outros perfis e as contas demo-. Voltar a correr o script repõe as contas base.
    """
    if input("Isto apaga tudo menos o admin e as definições da escola. Escreve 'sim' para continuar: ").strip().lower() != "sim":
        print("Cancelado.")
        return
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


COLECOES = ["users", "lessons", "resumos", "estatisticas", "marcacoes", "ocupacao", "avisos", "convites", "ativacoes",
            "escola", "teoricas", "exames", "nomes"]


def limpar_tudo(db):
    """Esvazia o Firestore inteiro e apaga as contas demo-. As contas base continuam no Authentication."""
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
    p.add_argument("--limpar-tudo", action="store_true", help="esvazia o Firestore inteiro (pede confirmação)")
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
