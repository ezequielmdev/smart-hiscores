# Smart Hiscores (RuneLite Plugin)

Um painel de **Hiscores redesenhado** para Old School RuneScape (RuneLite) que resolve a parede de 60+ bosses misturados e adiciona recursos visuais e analíticos:

- **Gráfico Radar 5-Eixos:** avalia *Raids, Endgame, Bossing, Skilling* e *Clues* + Tier da conta (*Bronze* → *Grandmaster*) e Arquétipo.
- **Boss Net Worth & EHB Estimado:** estima horas em PvM e GP médio gerado em bosses.
- **Lista de Bosses Inteligente:** ocultar vazios (`--`), ordenar por maior KC, agrupar em categorias colapsáveis (*Raids, Endgame, DT2, God Wars, Wilderness, Slayer, Outros*) e busca rápida por nome.
- **Comparação 1v1 ("Compare w/ Me"):** mostra a diferença (`+` / `-`) de KC e skills contra a sua própria conta.
- **Rastreamento ao Vivo (sem relogar):** para a **sua própria conta**, soma ao vivo cada XP (`StatChanged`) e kill count no chat (`ChatMessage`) em cima dos Hiscores da Jagex. *(Para outros jogadores, os Hiscores oficiais da Jagex atualizam quando o alvo desloga ou troca de mundo.)*

## Como rodar localmente

```powershell
.\gradlew.bat run
```
