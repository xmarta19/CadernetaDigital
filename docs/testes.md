# Testes

## Testes unitários

Correm com `gradlew test`. Todos passam.

| Ficheiro | Testes | O que cobre |
|---|---|---|
| `ExamReadinessTest` | 12 | Regra "pronto para exame": aulas em falta, competências pouco avaliadas, média das 3 últimas, média exatamente 4, ordem das aulas |
| `HorarioEscolaTest` | 7 | Blocos de 1 hora, sábado e domingo, blocos ocupados e passados, hora de verão, ID das marcações |
| `ResumosTreinoTest` | 11 | Resumo do aluno, estatísticas do instrutor, competências a treinar, validação do registo |
| `LoginValidacaoTest` | 3 | Campos vazios e email inválido |
| `ConversoresTest` | 4 | Notas guardadas no telemóvel (Room) e estado pendente |

## Testes manuais

Emulador Android (Google Play), conta do instrutor e aluna de teste com dados fictícios.

| # | Tipo | Caso | Passos | Resultado esperado | Resultado obtido | Evidência |
|---|---|---|---|---|---|---|
| 1 | Normal | Login com Google | Convite com `role` = `instrutor`, "Continuar com Google" | Perfil criado a partir do convite, abre o ecrã do instrutor | ✅ Como esperado | Captura |
| 2 | Normal | Registar aula com rede (modo A) | Ficha da aluna, Registar aula, 5 competências, Guardar | Aula no Firestore, aparece na ficha | ✅ Como esperado | Logcat `TempoRegisto: modo=A tempo=17306ms competencias=5` |
| 3 | Meta | Tempo de registo menor que 30 s | Medido do ecrã aberto até gravar | Menos de 30 000 ms | ✅ 17,3 s (modo A, 5 competências), 3,4 s e 3,7 s (modo B, 2 competências) | Logcat `TempoRegisto` |
| 4 | Falha | Ler alunos sem as regras certas | Regras antigas publicadas | Mensagem de erro, nada mostrado | ✅ "Sem permissão para ler os alunos" | Captura |
| 5 | Caso-limite | Registo sem rede (modo B) | Wi-Fi e dados desligados, registar aula | Aula gravada no telemóvel com "Por sincronizar" | ✅ Como esperado | Captura |
| 6 | Caso-limite | App fechada a meio | Depois do teste 5, matar o processo da app e voltar a ligar a rede | O Android volta a abrir a app sozinho e envia a aula | ✅ Enviada 9 s depois de a rede voltar, por um processo novo | Logcat `SyncWorker: Enviada ...` |
| 7 | Caso-limite | Sem duplicados | Depois dos testes 5 e 6, contar no Firestore | Cada aula aparece uma vez, `resumos` e `estatisticas` contam o mesmo número de aulas | Por confirmar na consola | Captura da consola |

Nota sobre o emulador: o modo avião do emulador não desliga o Wi-Fi. Para os testes sem rede foi preciso desligar também o Wi-Fi e os dados (`adb shell svc wifi disable` e `svc data disable`).
