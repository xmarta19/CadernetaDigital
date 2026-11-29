# Caderneta Digital

Marcação e acompanhamento das aulas práticas de condução.

> **Em desenvolvimento.** Projeto individual de portefólio (Licenciatura em Informática).

## O problema

- O aluno não sabe que manobras ainda precisa de treinar nem quando está pronto para o exame.
- O instrutor não tem, dentro do carro, um histórico rápido do que cada aluno já fez.
- A marcação das aulas faz-se muitas vezes por telefone ou por mensagem.

O registo oficial das aulas (horas e duração) já é feito pelo dispositivo obrigatório do carro e pelo programa ligado ao IMT. A Caderneta Digital não repete isso.

**O dispositivo do carro regista que a aula aconteceu. A Caderneta Digital regista o que o aluno aprendeu.**

## Funcionalidades (planeadas)

**Aluno (app Android)**
- [ ] Ver as próximas aulas e pedir uma aula num horário livre
- [ ] Ver o progresso em cada uma das 12 competências da categoria B
- [ ] Indicador "pronto para exame", com o que ainda falta

**Instrutor (app Android)**
- [ ] Agenda do dia e marcação de aulas
- [ ] Ficha do aluno com as competências a treinar na próxima aula
- [ ] Registo de uma aula em menos de 30 segundos, mesmo sem rede

**Secretaria e direção (painel web)**
- [ ] Calendário semanal por instrutor e resposta aos pedidos dos alunos
- [ ] Resumo da escola, ficha de cada aluno e página por instrutor

## Tecnologias

- Android: Kotlin, Jetpack Compose, Material 3, Navigation Compose
- Dados: Firebase Authentication, Cloud Firestore, Room
- Sincronização: WorkManager
- Painel web: HTML, CSS e JavaScript com o Firebase Web SDK

## Decisões em estudo

- **Rede fraca no carro:** comparação entre gravar diretamente no Firestore (online-only) e gravar primeiro no telemóvel com sincronização posterior (offline-first).
- **Segurança:** acesso por perfil (aluno, instrutor, secretaria, direção) garantido pelas Firestore Security Rules, não só pela interface.

## Como correr

1. Abrir o projeto no Android Studio.
2. Criar um projeto no Firebase, registar a app Android com o package `pt.cadernetadigital.app` e colocar o `google-services.json` em `app/`. Este ficheiro não está no repositório.
3. Correr a app num emulador ou num telemóvel com Android 8.0 ou superior.

## Dados

Só são usados dados fictícios. Nenhum dado real de alunos.
