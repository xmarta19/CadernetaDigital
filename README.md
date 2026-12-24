# Caderneta Digital

App Android e painel web para uma escola de condução marcar as aulas práticas e teóricas e acompanhar cada aluno ao seu ritmo.

https://github.com/user-attachments/assets/3dad162c-1bbd-4a0d-8525-28da31184747

## O problema

Tirar a carta demora meses e junta três realidades distintas: o aluno, o instrutor e a escola.

- **O aluno** não tem um sítio onde ver as aulas, as presenças, os exames e o que ainda lhe falta treinar.
- **O instrutor** gere a agenda e vários alunos ao mesmo tempo, e tem de se lembrar de onde ficou cada um.
- **A escola** marca, remarca e responde a pedidos, sem uma visão clara de todos os alunos e instrutores.

Atualmente, na maioria das escolas, cada um recorre a ferramentas externas para gerir tudo isto, como papel, telefonemas, mensagens e folhas de cálculo, que não estão ligadas entre si.

A Caderneta Digital une as três no mesmo sítio, da primeira aula teórica ao exame prático: marcações, presenças, progresso, exames e avisos. Cada pessoa vê só o que lhe diz respeito.

O registo oficial das horas e dos quilómetros continua a ser feito pelo aparelho do carro. O aparelho regista que a aula aconteceu, enquanto a Caderneta Digital acompanha todo o **percurso do aluno**.

## O que faz

**Aluno (app)**
- Vê as próximas aulas, pede aulas em horários livres e responde às propostas do instrutor
- Vê o progresso nas 12 competências e o que falta para estar "pronto para exame"
- Vê as aulas teóricas, as presenças e os exames

**Instrutor (app)**
- Agenda do dia, marcação de aulas, pedidos e propostas
- Regista uma aula com notas de 1 a 5 por competência, mesmo sem rede
- Ficha de cada aluno com o que treinar a seguir
- Presenças e sumário das aulas teóricas

**Secretaria e admin (painel web)**
- Calendário por instrutor, pedidos, aulas teóricas e exames
- Resumo da escola, lista de alunos e página dos instrutores
- Convites para novas contas
- Só o admin: notas de cada aluno e regras da escola (horário, mínimos para o exame)

A app também avisa no telemóvel (lembretes, pedidos, propostas e cancelamentos) com a possibilidade de gerar fichas em PDF com toda a informação relevante, de acordo com o seu perfil.

[Consultar todas as funcionalidades](docs/funcionalidades.pdf)

## Como funciona

Este é o caminho de uma aula, desde que o instrutor a guarda até o aluno a ver.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/imagens/como-funciona-escuro.png">
  <img src="docs/imagens/como-funciona-claro.png" alt="A app do instrutor guarda a aula no Room, o SyncWorker envia-a quando há rede, as regras do Firestore aceitam-na e a app do aluno e o painel web recebem-na em tempo real. As marcações vão dos ecrãs diretamente para as regras, só com rede.">
</picture>

1. **Guarda:** o instrutor regista a aula e ela fica logo no telemóvel, na base de dados local (Room).
2. **Espera por rede:** a aula fica pendente até haver ligação, mesmo que a app seja fechada.
3. **Envia:** o `SyncWorker` envia a aula, o resumo do aluno e as estatísticas do instrutor de uma só vez. Ou fica tudo gravado, ou nada.
4. **Aceita e grava:** as regras do Firestore confirmam quem está a enviar e se os dados estão certos. Se não estiverem, recusam.
5. **Tempo real:** a aula aparece na app do aluno e os totais mudam no painel, sem ser preciso atualizar.

**E as marcações?** Marcar, aceitar e cancelar seguem a linha tracejada: vão diretas ao Firestore e só funcionam com rede. Se ficassem guardadas para enviar depois, duas pessoas podiam ficar com a mesma hora.

**Sem rede**, o instrutor continua a registar aulas e presenças, e todos continuam a ver na app a última versão guardada, com a hora da atualização.

## Tecnologias

| Parte | Tecnologias |
|---|---|
| App | Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, Coroutines, Room, WorkManager, Credential Manager (login com Google), notificações e PDF do Android |
| Dados | Firebase Authentication, Cloud Firestore, Firestore Security Rules |
| Painel | HTML, CSS e JavaScript com o Firebase JS SDK, sem framework nem passo de compilação, no Firebase Hosting |
| Scripts e ferramentas | Python 3 com `firebase-admin`, Firebase CLI |
| Testes | JUnit na app, `@firebase/rules-unit-testing` e emulador do Firestore nas regras |

## Instalar

**Demonstração online**

- **Painel:** abre https://cadernetadigital-989c7.web.app.
- **App:** no telemóvel, descarrega o `caderneta-digital.apk` em [Releases](https://github.com/xmarta19/CadernetaDigital/releases).

Os dados são inventados. Entra com uma destas contas, todas com a password `caderneta2027`:

| Perfil | Email | Onde |
|---|---|---|
| Admin | `admin@caderneta.test` | Painel |
| Secretaria | `joana.reis@caderneta.test` | Painel |
| Instrutor | `rui.costa@caderneta.test` | App |
| Aluno | `diogo.ferreira@caderneta.test` | App |

**Instalar tudo, com um Firebase teu:** é preciso o Android Studio com o Android SDK 37, o JDK 25, Python 3.11 ou mais recente, Node.js 22 ou mais recente e uma conta Google para o Firebase (plano gratuito).

### 1. Projeto no Firebase

1. Na [consola do Firebase](https://console.firebase.google.com), cria um projeto.
2. Em **Authentication**, ativa os métodos **Email/password** e **Google**.
3. Em **Firestore Database**, cria a base de dados em modo de produção, numa região da Europa (por exemplo `eur3`).
4. No terminal, dentro da pasta do projeto, publica as regras e os índices. O comando `firebase projects:list` mostra o ID do projeto:

   ```powershell
   npm install -g firebase-tools
   ```

   ```powershell
   firebase login
   ```

   ```powershell
   firebase deploy --only firestore --project ID-DO-PROJETO
   ```

### 2. App Android

1. Na consola, adiciona uma app Android com o package `pt.cadernetadigital.app`.
2. Para entrar com Google, junta o SHA-1 que aparece com:

   ```powershell
   .\gradlew signingReport
   ```

3. Descarrega o `google-services.json` e põe-no na pasta `app/`.
4. Abre o projeto no Android Studio, faz Sync e corre a app num telemóvel ou emulador com Android 8.0 ou superior.

### 3. Painel web

1. Na consola, adiciona uma app Web.
2. Copia `web/js/firebase-config.example.js` para `web/js/firebase-config.js` e preenche com os dados dessa app.
3. Na raiz do projeto:

   ```powershell
   python web/servir.py
   ```

4. Para entrar com Google no painel, confirma que `localhost` está nos [domínios autorizados](https://console.firebase.google.com/project/_/authentication/settings).
5. Abre http://localhost:8080.

Para pôr o painel online, no Firebase Hosting (opcional):

```powershell
firebase deploy --only hosting --project ID-DO-PROJETO
```

## Carregar os dados de exemplo

Um projeto novo começa vazio. Este script cria alunos, instrutores, aulas e exames inventados, para haver o que ver.

1. Na consola do Firebase, abre as [contas de serviço](https://console.firebase.google.com/project/_/settings/serviceaccounts/adminsdk), escolhe o projeto, marca **Python** e gera uma chave privada nova.
2. Põe o ficheiro descarregado na pasta do projeto, sem lhe mudar o nome. Não o partilhes, porque dá acesso total ao Firebase.
3. No terminal, dentro da pasta do projeto:

   ```powershell
   pip install firebase-admin
   ```

   ```powershell
   python scripts/dados_ficticios.py --password --chave NOME-DO-FICHEIRO.json
   ```

4. O terminal pede duas passwords, escolhidas por ti (8 caracteres ou mais): a primeira é das contas de exemplo e a segunda é do admin.

Já podes entrar com as [contas de exemplo](#instalar), com as passwords que escolheste.

Para apagar os dados e ficar só com o admin e as regras da escola (pede confirmação):

```powershell
python scripts/dados_ficticios.py --apagar --chave NOME-DO-FICHEIRO.json
```

## Demonstração

Abre o painel com a conta de admin e a app com a conta do instrutor (Rui Costa).

1. **Marcar uma aula.** Na app, em "Agenda", toca em "Marcar" e escolhe um aluno e uma hora livre. A aula aparece logo no calendário do painel.
2. **Registar uma aula sem rede.** Desliga a internet do telemóvel. Em "Alunos", abre um aluno, toca em "Registar aula", dá as notas e guarda. De volta a "Alunos", aparece "1 aula por sincronizar".
3. **Tentar marcar sem rede.** Toca outra vez em "Marcar". O botão fica desativado e a app avisa que é precisa internet.
4. **Voltar a ter rede.** Liga a internet. O aviso desaparece e, no painel, em "Alunos", o número de aulas desse aluno aumenta.
5. **Pedir uma aula como aluno.** Termina a sessão e entra com a conta do aluno (Diogo Ferreira). Em "Agenda", toca em "Pedir aula" e envia o pedido. Ele aparece no calendário do painel e na agenda do instrutor.

[Ver as capturas de cada passo](testes/instalacao/README.md#demonstração)

## Testes

```powershell
.\gradlew test
```

São 108 testes unitários. Cobrem a regra "pronto para exame", o horário e as marcações, as aulas seguidas, as propostas, os resumos e estatísticas, as notificações, as fichas em PDF, o login e a conversão dos dados guardados no telemóvel.

As regras do Firestore têm mais 73 testes, que tentam acessos indevidos com cada perfil. Os casos testados, os resultados e as evidências estão em [`testes/`](testes).

## Estrutura

| Pasta | O que tem |
|---|---|
| [`app/`](app) | App Android |
| [`web/`](web) | Painel da secretaria e do admin |
| [`scripts/`](scripts) | Dados de exemplo e cópias de segurança |
| [`firestore.rules`](firestore.rules) | Regras de quem pode ler e escrever cada dado |
| [`firestore.indexes.json`](firestore.indexes.json) | Índices do Firestore, usados nos avisos do telemóvel |
| [`testes/`](testes) | Tabela de testes, testes das regras do Firestore e [instalação num Firebase novo](testes/instalacao) |
| [`relatorio/`](relatorio) | Nota técnica em LaTeX |
| [`docs/`](docs) | Imagens deste README e [lista de funcionalidades](docs/funcionalidades.pdf) |

Dentro da app, o código está em [`app/src/main/java/pt/cadernetadigital/app`](app/src/main/java/pt/cadernetadigital/app):

| Pasta | O que tem |
|---|---|
| `ui` | Ecrãs do aluno e do instrutor, login e fichas em PDF |
| `model` | Regras da escola, como o "pronto para exame" e os horários |
| `data` | Leitura e gravação dos dados, no telemóvel e no Firestore |
| `notificacoes` | Lembretes e avisos |

## Decisões

- **Guardar primeiro no telemóvel.** Gravar diretamente no Firestore falha sem rede, e durante uma aula na estrada a rede pode falhar.
- **Marcações só com ligação.** A hora é reservada numa transação, por isso fica com uma só pessoa.
- **Permissões no servidor.** Cada perfil só lê e escreve o que as regras deixam, mesmo que alguém contorne a app.
- **Sem servidor próprio.** As notificações são geradas no telemóvel, o que evita custos e mais uma peça para manter.

## Limites

- Uma instalação serve uma só escola, e só a categoria B.
- As 12 competências são fixas. A escola escolhe quantas vezes cada uma é avaliada e a média mínima.
- O Android pode atrasar os avisos quando a app está fechada, porque são gerados no telemóvel.
- O painel precisa sempre de ligação.

## Possíveis melhorias

- Avisos enviados por um servidor, para chegarem a horas mesmo com a app fechada.
- Perguntas de treino para o exame de código.
- Competências definidas por cada escola.
- Outras categorias além da B, cada uma com as suas competências.
- Várias escolas na mesma instalação.
- Versão para iPhone.
