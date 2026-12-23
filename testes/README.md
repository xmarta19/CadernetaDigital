# Testes

| Testes | Quantos | Resultado | Data |
|---|---|---|---|
| Unitários da app (JUnit) | 108 | Todos passam | 23 de dezembro de 2026 |
| Regras do Firestore, por perfil | 73 | Todos passam ([captura](regras/resultado.png)) | 23 de dezembro de 2026 |
| Instalação e demonstração na app e no painel | [Relatório](instalacao) | Como esperado | 17 de dezembro de 2026 |

## Casos testados

### Uso normal

| # | Caso | Esperado | Obtido | Evidência |
|---|---|---|---|---|
| 1 | O instrutor marca uma aula | Aparece no calendário do painel, sem recarregar | Como esperado | [Painel](instalacao/1-painel-aula-marcada.png) |
| 2 | O aluno pede uma aula | O pedido chega ao painel e à agenda do instrutor | Como esperado | [Pedido](instalacao/5-app-pedido-aluno.png), [agenda](instalacao/5-app-agenda-instrutor.png) |
| 3 | Uma pessoa convidada entra com Google | Entra com o perfil do convite, e o convite sai da lista | Como esperado | [Convite](instalacao/8-painel-convite-admin.png), [entrada](instalacao/8-painel-admin-entrou.png), [teste](regras/sem-acesso.test.js) |

### Falha e acesso indevido

| # | Caso | Esperado | Obtido | Evidência |
|---|---|---|---|---|
| 4 | Conta Google sem convite | Não entra, e o painel explica porquê | "Esta conta não tem acesso. Pede um convite à escola." | [Painel](instalacao/6-painel-google.png), [teste](regras/sem-acesso.test.js) |
| 5 | Sem sessão ou com a conta desativada, ler os dados da escola | Recusado | Recusado | [Teste](regras/sem-acesso.test.js) |
| 6 | Convite de aluno usado para entrar como admin | Recusado | Recusado | [Teste](regras/sem-acesso.test.js) |
| 7 | Aluno lê as notas ou as marcações de outro aluno | Recusado | Recusado | [Teste](regras/aluno.test.js) |
| 8 | Aluno altera as suas notas ou passa a admin | Recusado | Recusado | [Teste](regras/aluno.test.js) |
| 9 | Aluno retira um pedido mas deixa a hora do instrutor ocupada | Recusado | Recusado | [Teste](regras/aluno.test.js) |
| 10 | Instrutor lê ou regista aulas de um aluno de outro instrutor | Recusado | Recusado | [Teste](regras/instrutor.test.js) |
| 11 | Secretaria lê as notas ou convida um admin | Recusado | Recusado | [Teste](regras/secretaria.test.js) |
| 12 | Secretaria vê ou apaga o código de ativação de um admin | Recusado | Recusado | [Teste](regras/secretaria.test.js) |
| 13 | Admin altera ou apaga uma aula já registada | Recusado | Recusado | [Teste](regras/admin.test.js) |

### Limite e recuperação

| # | Caso | Esperado | Obtido | Evidência |
|---|---|---|---|---|
| 14 | Registar uma aula sem rede | Fica guardada no telemóvel, com aviso | "1 aula por sincronizar" | [App](instalacao/2-app-sem-rede.png) |
| 15 | A rede volta | A aula é enviada sozinha | Enviada em cerca de 5 segundos, o aluno passa de 24 para 25 aulas | [Painel](instalacao/4-painel-diogo-25-aulas.png) |
| 16 | Marcar uma aula sem rede | Botão desativado, com aviso de que é precisa internet | Como esperado | [App](instalacao/3-app-marcar-sem-rede.png) |
| 17 | Marcar numa hora já ocupada | Recusado | Recusado | [Teste](regras/instrutor.test.js) |
| 18 | Nota 0, nota 6 ou aula que ainda não começou | Recusado | Recusado | [Teste](regras/instrutor.test.js) |
| 19 | Exame de código com 4 respostas erradas dado como aprovado | Recusado | Recusado | [Teste](regras/secretaria.test.js) |

## Regras do Firestore

Os testes correm só no emulador do Firestore, no computador, com uma escola inventada.

| Perfil | Testes |
|---|---|
| [Sem sessão, sem perfil ou desativado](regras/sem-acesso.test.js) | 6 |
| [Aluno](regras/aluno.test.js) | 17 |
| [Instrutor](regras/instrutor.test.js) | 22 |
| [Secretaria](regras/secretaria.test.js) | 17 |
| [Admin](regras/admin.test.js) | 11 |

<p align="center"><img src="regras/resultado.png" alt="Resultado dos 73 testes das regras" width="700"></p>

Para correr, com o Firebase CLI e o JDK 25 instalados:

```powershell
cd testes/regras
```

```powershell
npm install
```

```powershell
npm test
```

## Testes unitários

```powershell
.\gradlew test
```

| Ficheiro | Testes | O que cobre |
|---|---|---|
| `ExamReadinessTest` | 12 | Regra "pronto para exame" |
| `HorarioEscolaTest` | 10 | Horário da escola, blocos livres e dias da agenda |
| `AulasSeguidasTest` e `HorarioDasAulasTest` | 7 | Aulas seguidas |
| `PropostasTest` | 7 | Propostas de aula |
| `AvisosTest` | 4 | Avisos de recusa e cancelamento |
| `DefinicoesEscolaTest` | 5 | Regras definidas pela escola |
| `MudancasTeoricaTest` | 4 | Aulas teóricas |
| `ResumosTreinoTest` | 11 | Resumos, estatísticas e o que treinar |
| `RegrasTest` | 15 | Notificações |
| `ConteudoFichaTest` | 11 | Fichas em PDF |
| `ConversoresTest` | 4 | Dados guardados no telemóvel |
| `ExameTest` | 2 | Exame de código à hora de uma aula |
| `RegistoRecusadoTest` e `InstrutorEstadoTest` | 4 | Aulas não aceites pelas regras |
| `LeituraTest` | 3 | Campos do Firestore com o tipo errado |
| `AtivacaoTest` e `LoginValidacaoTest` | 7 | Ativação da conta e login |
| `TextoAtualizadoTest` | 2 | Texto da última atualização |
