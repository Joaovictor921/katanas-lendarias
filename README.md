# Katanas Lendárias

Addon para **Epic Fight** (NeoForge **1.21.1**) com quatro katanas lendárias em 3D, combos com animações no estilo do sistema de postura do Vanguard, efeitos visuais próprios (sem partículas vanilla) e uma **ultimate** cinematográfica para cada katana.

| Katana | Habilidade inata | Ultimate (tecla **V**) |
|---|---|---|
| Sol Dourado | Portão Dourado | Julgamento do Rei Dourado |
| Lua Rubra | Lua Crescente Rubra | Lua de Sangue |
| Tempestade | Mil Cortes da Tempestade | Ira do Trovão |
| Eclipse do Vazio | Eclipse do Vazio | Colapso Estelar |

## Controles
| Tecla | Ação |
|---|---|
| X | Dash |
| B | Poder 1 |
| N | Poder 2 |
| V | Ultimate |

Os botões aparecem no canto inferior esquerdo (estilo Vanguard), com recarga e tecla. Funciona junto com o mod Vanguard.

## Requisitos
- Minecraft 1.21.1 + NeoForge 21.1.x
- Epic Fight 21.17+ (NeoForge 1.21.1)

## Como usar
- Habilidade inata: segure o clique esquerdo no modo de batalha do Epic Fight (tecla R).
- Ultimate: a barra acima da hotbar enche ao acertar inimigos; aperte **V** quando estiver cheia (no criativo está sempre disponível).

## Compilar
Coloque em `libs/` os jars `epicfight.jar` (Epic Fight 21.17.3.1) e `godwand.jar` (God Wand 1.8.4, só para compilar a integração opcional) e rode `./gradlew build`. Opcionalmente `libs/vanguard.jar` para testar junto com o Vanguard.

## Integração opcional com God Wand
Se o mod **God Wand** (de HyIsNoob) estiver instalado, as ultimates passam a usar as habilidades dele pela API pública (código MIT):
- Sol Dourado → **Sword Rain**
- Eclipse do Vazio → **Supernova** (destrói terreno; pode ser desligado na config do God Wand)
- Lua Rubra → **Fuga**

As poses de conjuração foram adaptadas das animações do *God Wand: Animation & Camera Compat* (MIT). Nenhum asset do God Wand é distribuído neste mod. Sem o God Wand, as katanas usam as ultimates próprias.
