# 2024115351_40356_aed_poo_202627

# RoboLabyrinth: Exploration and Collection

Projeto desenvolvido no âmbito das Unidades Curriculares de **Algoritmos e Estruturas de Dados (AED)** e **Programação Orientada aos Objetos (POO)** — Ano Letivo 2026/2027, Universidade Fernando Pessoa (Faculdade de Ciência e Tecnologia).

## Autores
* **João Miguel Moreira Silva** — Nº 2024115351 (2024115351@ufp.edu.pt)
* **Tiago Gonçalves Martins** — Nº 40356 (40356@ufp.edu.pt)

---

## 1. Arquitetura do Projeto

O código-fonte está modularizado em pacotes que separam o modelo de domínio, a camada de persistência/indexação (Fase 1), a representação em grafo e algoritmos (Fase 2) e os casos de teste:

```text
src/
├── domain/                  # Modelo de Entidades (Fase 1)
│   ├── Artifacts/           # EnergyCrystal, RadioactiveMaterial, TechRelic
│   ├── Common/              # Artifact, Entity (classe base com ID único), Robot, Room
│   └── Robots/              # CarrierRobot, ExplorerRobot
├── graph/                   # Grafo Heterogéneo Multi-relacional (R7, R8)
│   ├── Enums/               # RelationType, WeightType
│   ├── Interfaces/          # GraphManagement
│   ├── Model/               # LabyrinthGraph, MultiEdge
│   └── Results/             # CollectionStats, PathResult, RobotPair (Java Records)
├── gui/                     # Interface Gráfica JavaFX + FXML (R9)
│   ├── DemoData.java                   # Dados e cenário de demonstração
│   ├── GraphCanvas.java                # Desenho do grafo (modo labirinto/círculo, arrastar nós, destaque de rotas)
│   ├── RoboLabyrinthApp.java           # Ponto de entrada da aplicação
│   ├── RoboLabyrinthController.java    # Ações da interface: entidades, pesquisas, grafo e simulações
│   └── RoboLabyrinthView.fxml          # Layout em três separadores
├── io/                      # Persistência em Ficheiros (R10, R11)                     
│   ├── BinaryFileManager.java          # Serialização binária do grafo (R11)
│   └── TextFileManager.java            # Importação, exportação e scripts de missão (R10)
├── repository/              # Base de Dados e Gestão de Estruturas (R2, R3, R4)
│   ├── DatabaseManager.java
│   ├── EntityBSTManagement.java
│   ├── EntityConsistencyManagement.java
│   └── EntityHashManagement.java
└── test/                    # Unidades de Teste (R5)
    ├── Common/              # TestUtil
    ├── R2/                  # DatabaseManagerTest
    ├── R3/                  # SearchTest
    ├── R4/                  # ConsistencyTest
    ├── R7/                  # TestR7
    ├── R8/                  # GraphAlgorithmsTest, LargeScaleGraphTest
    ├── R10/                 # TestR10
    ├── R11/                 # TestR11
    └── AllTests.java        # Runner global com exportação de relatório
```
---
## 2. Estruturas de Dados e Algoritmos Implementados

### Fase 1: Base de Dados e Indexação (`repository`)
* **Tabelas de Símbolos Não Ordenadas (`R2` - `EntityHashManagement`):** Armazenamento primário das entidades (`Robot`, `Artifact`, `Room`) indexadas por ID único, garantindo operações de inserção, remoção, edição e pesquisa direta em tempo constante médio.
* **Árvores Binárias de Pesquisa Balanceadas (`R3` - `EntityBSTManagement`):** Utilização de `RedBlackBST` (biblioteca `algs4`) para indexar atributos ordenáveis e suportar pesquisas por intervalos inclusivos (nível de bateria dos robôs, valor científico dos artefactos e índice de perigo das salas), bem como filtragem por substring.
* **Consistência e Arquivo (`R4` - `EntityConsistencyManagement`):** Sincronização automática entre as STs e as BSTs durante edições (`editEntity`) e remoções (`removeEntity`). As entidades removidas são transferidas para uma ST auxiliar de arquivo e persistidas em ficheiro de texto (`ARCHIVED;...`), impedindo a reutilização do seu ID. Inclui ainda validação de integridade (`validateConsistency`) e reconstrução de índices (`rebuildIndexes`).

### Fase 2: Grafo Direcionado Ponderado (`graph`)
* **Representação em Grafo (`R7` - `LabyrinthGraph` & `MultiEdge`):** grafo próprio que guarda os vértices heterogéneos (Salas, Robôs e Artefactos) numa lista, o mapeamento ID → índice numa `SeparateChainingHashST` e as arestas `MultiEdge` numa `Queue`. Cada aresta tem tipo (`CORRIDOR`, `LOCATION`, `TRAVERSAL`, `COLLECTS`, `MAINTENANCE`, `COMMUNICATION`), quatro pesos e *timestamp*. Os grafos da `algs4` são construídos a partir destas arestas em cada consulta, usando apenas as navegáveis (`isRoutable()`).
* **Caminhos Mais Curtos (`R8a`):** **Dijkstra** (`DijkstraSP`) sobre um `EdgeWeightedDigraph` pesado segundo o `WeightType` pedido. A classe interna `EdgeRef` estende `DirectedEdge` para guardar a `MultiEdge` original.
* **Análise de Conectividade (`R8c`):** conectividade fraca com `CC` sobre um `Graph`, conectividade forte com `KosarajuSharirSCC` sobre um `Digraph` e deteção de vértices sem arestas navegáveis (`findIsolatedVertices`).
* **Recomendação de Rotas Ótimas (`R8d`):** Avaliação dos artefactos ainda não recolhidos que cumprem o valor científico mínimo, selecionando o caminho de menor custo energético que respeita a bateria atual do robô e o limite máximo de radiação permitido (`recommendOptimalRoute`).
* **Análise Temporal e Estatísticas (`R8e`, `R8f`, `R8g`):** Filtragem de arestas relacionais por janelas temporais (`[t_inicio, t_fim]`) para calcular estatísticas de recolha (`CollectionStats`), identificar robôs em setores perigosos e detetar pares de robôs que operaram no mesmo setor (`RobotPair`).

### Interface Gráfica (`gui`)
* **GUI JavaFX + FXML (`R9`):** três separadores para (a) inserir, editar, remover e pesquisar entidades, (b) visualizar o grafo e o layout do labirinto, com subgrafos e verificação de conectividade, e (c) simular caminhos mais curtos, recomendações de rota e consultas temporais.

### Persistência (`io`)
* **Ficheiros de texto (`R10` - `TextFileManager`):** exportação de relatórios, carregamento de entidades e arestas para o grafo e execução em batch de scripts de missão (`MOVE`, `COLLECT`).
* **Serialização binária (`R11` - `BinaryFileManager`):** gravação e leitura do grafo, com as suas entidades e arestas, em ficheiro binário.
---

## 3. Análise de Desempenho (Complexidade)

Considerando $N$ o número de entidades na base de dados, $V$ o número de vértices no grafo e $E$ o número de arestas/relações:

| Operação / Requisito | Estrutura / Algoritmo                  | Complexidade Temporal                 | Complexidade Espacial |
| :--- |:---------------------------------------|:--------------------------------------| :--- |
| Inserção / Pesquisa por ID (`R2`) | Hash Table (`SeparateChainingHashST`)  | $O(1)$ médio                          | $O(N)$ |
| Pesquisa por intervalos (`R3`) | `RedBlackBST` (`algs4`)                | $O(\log N + K)$ *(K = resultados)*    | $O(N)$ |
| Pesquisa por substring (`R3`) | Iteração linear sobre ST               | $O(N \cdot L)$ *(L = tamanho string)* | $O(K)$ |
| Validação de consistência (`R4`) | Cruzamento ST $\leftrightarrow$ BST    | $O(N \log N)$                         | $O(N)$ |
| Caminho mais curto (`R8a`) | Construção do digrafo + `DijkstraSP` | $O(V + E \log V)$ | $O(V + E)$ |
| Conectividade fraca e forte (`R8c`) | `CC` e `KosarajuSharirSCC` | $O(V + E)$ | $O(V + E)$ |
| Recomendação de rota (`R8d`) | Um Dijkstra + reconstrução dos caminhos | $O(V + E \log V + A \cdot V)$ *(A = artefactos)* | $O(V + E)$ |
| Consultas temporais (`R8e-g`) | Percurso das arestas com `SET` / `RedBlackBST` | $O(E \log V + P)$ *(P = pares em R8g)* | $O(V + P)$ |

---

## 4. Testes Efetuados (`R5`)

Os requisitos R2, R3, R4, R7, R8, R10 e R11 dispõem de unidades de teste estáticas e isoladas no pacote `test`:

* **`test.R2.DatabaseManagerTest`:** Valida inserção (ID manual e automático), rejeição de duplicados/valores inválidos, pesquisas por ID, edições polimórficas e remoção.
* **`test.R3.SearchTest`:** Testa pesquisas por intervalos inclusivos (incluindo chaves repetidas na BST) e pesquisas *case-insensitive* por substring antes e após alterações na BD.
* **`test.R4.ConsistencyTest`:** Valida sincronização ST/BST, arquivo em ficheiro de texto, bloqueio de reutilização de IDs arquivados, *rollback* em caso de falha de I/O e deteção/reparação de dessincronizações (`validateConsistency` / `rebuildIndexes`).
* **`test.R7.TestR7`:** Valida a construção do `LabyrinthGraph` com vértices heterogéneos, arestas multi-ponderadas (`MultiEdge`) e rejeição de ligações a nós inexistentes.
* **`test.R8.GraphAlgorithmsTest`:** Testa exaustivamente todas as alíneas (`R8a` a `R8g`) e casos limite (*edge cases* como pesos negativos, grafos desconexos, robôs sem bateria e janelas temporais vazias).
* **`test.R8.LargeScaleGraphTest`:** Teste de volume/escalabilidade parametrizável (testado até **600 vértices**: 500 salas em anel com atalhos, 50 robôs e 50 artefactos), validando desempenho, caminhos ótimos em lote e provas positivas/negativas de conectividade forte.
* **`test.R10.TestR10`:** valida a importação de dados, a execução de um script de missão e a exportação de um relatório.
* **`test.R11.TestR11`:** grava o grafo em binário, volta a lê-lo e compara vértices, arestas e a bateria de um robô.
### Execução Global e Relatórios
A classe `test.AllTests` executa sequencialmente todas as suites (`R2`, `R3`, `R4`, `R7`, `R8`,`R10`,`R11`), escrevendo os ficheiros auxiliares em `test_output/` e exportando o relatório completo da consola para `test_results/AllTests_output.txt`.

---

## 5. Como Compilar e Executar

1. **Pré-requisitos:**
   * Java JDK 21
   * JavaFX SDK 21
   * Biblioteca `algs4.jar` (Princeton University) incluída no *classpath*.
2. **Executar a Suite Completa de Testes:**
   * Correr o método `main` da classe `test.AllTests`.
3. **Executar a Interface Gráfica (`R9`):**
   * Correr a classe `gui.RoboLabyrinthApp` com as VM options:
     `--module-path "<caminho-do-javafx>/lib" --add-modules javafx.controls,javafx.fxml`