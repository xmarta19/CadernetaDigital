# Instalação num Firebase novo

Instalação feita a partir do README, num projeto Firebase novo e numa cópia limpa do repositório.

- **Data:** 17 de dezembro de 2026
- **App:** emulador Android 16 com Google Play
- **Painel:** Chrome, em `localhost`

## Instalação

| Passo | Resultado |
|---|---|
| Regras e índices do Firestore (`firebase deploy`) | Publicados ([captura](0-regras-e-indices.png)) |
| Compilação da app | Sem erros |
| Dados de exemplo | 18 contas, 220 aulas, 55 teóricas e 10 exames ([captura](0-dados-de-exemplo.png)) |

## Demonstração

Contas usadas: instrutor Rui Costa e aluno Diogo Ferreira.

**1. Marcar uma aula.** Aula da Inês Carvalho marcada na app para segunda, 21, às 16:00. Aparece no calendário do painel sem recarregar a página.

<p align="center"><img src="1-painel-aula-marcada.png" alt="Aula marcada no painel" width="600"></p>

**2. Registar uma aula sem rede.** Com a internet do telemóvel desligada, a aula do Diogo fica guardada no telemóvel, com o aviso "1 aula por sincronizar".

<p align="center"><img src="2-app-sem-rede.png" alt="Aula por sincronizar" width="260"></p>

**3. Marcar sem rede.** O botão fica desativado, com o aviso "Precisas de internet para marcar uma aula".

<p align="center"><img src="3-app-marcar-sem-rede.png" alt="Marcar sem rede" width="260"></p>

**4. Voltar a ter rede.** O aviso desaparece em cerca de 5 segundos. No painel, o Diogo passa de 24 para 25 aulas.

<p align="center"><img src="4-painel-diogo-25-aulas.png" alt="Diogo com 25 aulas" width="600"></p>

**5. Pedido do aluno.** Pedido do Diogo para terça, 22, às 10:00. Chega ao painel e à agenda do Rui, na app. O início da app do aluno mostra a aula do passo 2, com as notas.

<p align="center"><img src="5-app-pedido-aluno.png" alt="Pedido na app do aluno" width="260"> <img src="5-app-inicio-aluno.png" alt="Início do aluno" width="260"></p>

<p align="center"><img src="5-painel-pedido.png" alt="Pedido no painel" width="600"></p>

<p align="center"><img src="5-app-agenda-instrutor.png" alt="Pedido na agenda do instrutor" width="260"></p>

A captura da agenda é de uma segunda vez, com os dados de exemplo criados de novo e o mesmo pedido.

## Convites e login com Google no painel

**Sem convite.** Uma conta Google sem perfil na escola não entra: "Esta conta não tem acesso. Pede um convite à escola."

<p align="center"><img src="6-painel-google.png" alt="Conta Google sem convite" width="300"></p>

**Convidar.** Em Convites, o admin escolhe Google, escreve o email e o nome e escolhe o perfil. O convite fica "À espera".

<p align="center"><img src="8-painel-convite-admin.png" alt="Convite de admin" width="600"></p>

**Com convite.** A conta convidada entra com Google como admin, e o convite sai da lista.

<p align="center"><img src="8-painel-admin-entrou.png" alt="Painel depois de entrar com o convite" width="600"></p>

## Login com Google na app

A conta Google entra e abre a agenda do instrutor.

<p align="center"><img src="7-app-google-contas.png" alt="Escolha da conta Google" width="260"> <img src="7-app-google-agenda.png" alt="Agenda depois de entrar com Google" width="260"></p>
