"""Servidor local para o painel web: python web/servir.py e abrir http://localhost:8080

O login do Firebase não funciona a partir de file://, por isso o painel tem de ser servido em localhost.
No Windows, o servidor normal do Python às vezes manda os ficheiros .js como texto simples
e o browser recusa-os. Este servidor manda sempre o tipo certo.
"""
import http.server
import os
from pathlib import Path

PASTA = Path(__file__).resolve().parent
PORTA = int(os.environ.get("PORT", "8080"))


class Pedidos(http.server.SimpleHTTPRequestHandler):
    extensions_map = {
        **http.server.SimpleHTTPRequestHandler.extensions_map,
        ".js": "text/javascript",
        ".css": "text/css",
        ".html": "text/html",
        ".svg": "image/svg+xml",
    }

    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(PASTA), **kwargs)

    def end_headers(self):
        # Sem cache, para ver logo as alterações durante o desenvolvimento.
        self.send_header("Cache-Control", "no-store")
        super().end_headers()


class Servidor(http.server.ThreadingHTTPServer):
    # O painel pede muitos ficheiros de uma vez: com a fila normal (5), alguns pedidos eram recusados.
    request_queue_size = 64


if __name__ == "__main__":
    with Servidor(("localhost", PORTA), Pedidos) as servidor:
        print(f"Painel em http://localhost:{PORTA}")
        servidor.serve_forever()
