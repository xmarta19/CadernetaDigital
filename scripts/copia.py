"""
Cópia de segurança do Firestore num ficheiro JSON, e reposição.

    python scripts/copia.py --chave chave.json                        (guarda em scripts/copias/)
    python scripts/copia.py --chave chave.json --repor ficheiro.json  (volta ao estado da cópia)

Repor guarda primeiro uma cópia do que lá está e pede confirmação. Depois o Firestore fica igual ao
ficheiro: o que foi criado a seguir à cópia é apagado. As contas de login (Authentication) não entram.

A cópia tem dados pessoais. A pasta está no .gitignore: não a partilhes.
"""

import argparse
import datetime as dt
import json
import sys
from pathlib import Path

from dados_ficticios import COLECOES, escrever, ligar

PASTA = Path(__file__).parent / "copias"


def ler_tudo(db):
    return {c: {d.id: d.to_dict() for d in db.collection(c).stream()} for c in COLECOES}


def guardar(dados, nome="caderneta"):
    PASTA.mkdir(exist_ok=True)
    ficheiro = PASTA / f"{nome}-{dt.datetime.now():%Y-%m-%d-%H%M%S}.json"
    # Um tipo que o JSON não aceite dá erro aqui, em vez de sair mal na cópia.
    texto = json.dumps(dados, ensure_ascii=False, indent=1)
    with ficheiro.open("x", encoding="utf-8") as f:  # "x": nunca escreve por cima de outra cópia
        f.write(texto)
    print(f"Guardados {sum(map(len, dados.values()))} documentos em {ficheiro}")
    return ficheiro


def carregar(caminho):
    dados = json.loads(Path(caminho).read_text(encoding="utf-8"))
    if not isinstance(dados, dict) or set(dados) != set(COLECOES) or not dados["users"]:
        sys.exit("Este ficheiro não é uma cópia completa da Caderneta Digital.")
    return dados


def diferencas(atual, copia):
    """O que é preciso gravar e apagar para o Firestore ficar igual à cópia."""
    gravar = [(c, i, d) for c in COLECOES for i, d in copia[c].items() if atual[c].get(i) != d]
    apagar = [(c, i) for c in COLECOES for i in atual[c] if i not in copia[c]]
    return gravar, apagar


def repor(db, caminho):
    copia = carregar(caminho)
    atual = ler_tudo(db)
    gravar, apagar = diferencas(atual, copia)
    if not gravar and not apagar:
        print("Já está tudo igual à cópia.")
        return
    print(f"Vão ser gravados {len(gravar)} documentos e apagados {len(apagar)}.")
    if input("Escreve 'sim' para continuar: ").strip().lower() != "sim":
        print("Cancelado.")
        return
    guardar(atual, "antes-de-repor")
    escrever(db, [("set", db.collection(c).document(i), d) for c, i, d in gravar]
             + [("delete", db.collection(c).document(i), None) for c, i in apagar])
    print("Reposto.")


def main():
    p = argparse.ArgumentParser(description="Cópia de segurança da Caderneta Digital.")
    p.add_argument("--chave", required=True, help="ficheiro JSON da conta de serviço do Firebase")
    p.add_argument("--repor", metavar="FICHEIRO", help="volta ao estado desta cópia")
    a = p.parse_args()
    db = ligar(a.chave)
    if a.repor:
        repor(db, a.repor)
    else:
        guardar(ler_tudo(db))


if __name__ == "__main__":
    main()
