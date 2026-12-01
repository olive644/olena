# Três destaques preenchidos — teste preparado

Base: f065ebd9. Referência: captura web real 1000117880.jpg.

CollectionFilledHighlightsParityTest acrescenta 12 cenários: 360/411/840 dp,
claro/escuro, fonte 100%/200%. Usa os Rows existentes, sem padding lateral,
em fundo de tema. O intervalo de 24dp entre Rows é apenas separador da fixture;
não representa a composição externa do perfil, que pertence à Andreyna.

IDs confirmados nos JSONs locais:

- rounds-50: Explorador das contas, meta 50, arte rounds-50.
- general-agenda: Compromisso em dia, meta 1, arte general-agenda.
- days-7: Compasso constante, meta 7, arte days-7.
- major-17 / major-19 / wands-03: A Estrela / O Sol / Três de Paus.

Todas as seis entradas são obtidas e favoritas na ordem acima, em memória.
Nenhuma conta, gravação, concessão de item ou callback de persistência.

Limites calculados do candidato, ainda não medidos em captura:

| Largura dp | Arte conquista por slot, teto dp | Carta por slot, largura dp |
| ---------- | -------------------------------- | -------------------------- |
| 360        | 113,33                           | 104,8                      |
| 411        | 116                              | 110                        |
| 840        | 140                              | 150                        |

Conquista: min(teto116 móvel/140 largo, (largura−20)/3).
Arcano: row máximo700, gap clamp(8, viewport×0,03,24), padding4 por lado,
miniatura máxima110 móvel/150 largo, aspecto348/598. Rótulos são os dos Rows
originais, escalados por LocalDensity para 100%/200%, sem substituir textos.

Renderização solicitada (não executada, sem janela Gradle atual confirmada):

```powershell
.\gradlew.bat :app:recordPaparazziDebug --tests '*CollectionFilledHighlightsParityTest' --no-daemon --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx1536m' '-Dorg.gradle.parallel=false'
```

Executar em android/. Revisar os 12 PNGs em
android/app/src/test/snapshots/images/ antes de aprovar qualquer golden.
Não repetir os 61 testes anteriores só por esta fixture. Comparar nomes,
recortes, tamanho por slot e ausência de sobreposição, sobretudo fonte200%.
Não prova perfil integrado, áudio, toques ou Samsung. Nenhuma captura nova
foi produzida nesta entrega; compilação e renderização estão pendentes.
