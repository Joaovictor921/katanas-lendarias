# Tsukikage: Katanas Lendárias

![Tsukikage](docs/banner.png)

Addon para **Epic Fight** (NeoForge **1.21.1**) com 21 katanas lendárias em 3D e nove armaduras samurai, combos com animações no estilo do sistema de postura do Vanguard, efeitos visuais próprios (sem partículas vanilla) e uma **ultimate** cinematográfica para cada katana.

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
| V | Ultimate: com a barra cheia você sobe no ar e tem 8s para escolher o alvo; clique esquerdo (ou V) solta. Sem dano de queda depois. |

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

## Novas katanas (0.7.0)
- **Katana Glacial**: Lança de Gelo (B), Nova Congelante (N), ultimate Era Glacial.
- **Katana Infernal**: Bola de Fogo (B), Roda de Chamas (N), ultimate Chuva de Meteoros.
- **Katana do Portão Silencioso**: Disparo do Portão (B), Passo Silencioso (N), ultimate Portão Silencioso (do God Wand quando instalado; versão própria sem ele).

## Como forjar (0.9.0)
Cada katana tem seu próprio jeito de criar. Quanto mais forte, mais difícil:

| Nível | Katanas | Sem Vanguard | Com Vanguard |
|---|---|---|---|
| ★ | Tempestade, Glacial, Infernal, Vento, Maré | Bancada (receita própria) | Bancada com Lingote de Celestita e Lingote de Astralita |
| ★★ | Rubra ← Infernal, Terremoto ← Tempestade, Titã ← Vento, Domínio ← Maré, Portão Silencioso ← Glacial | Mesa de Ferraria: Molde de Melhoria de Netherite + katana ★ + item raro | Forja Astral: katana ★ + Barra de Astralita + catalisador do Vanguard |
| ★★★ | Sol Dourado ← Portão, Vazio ← Rubra, Púrpura ← Domínio, Atômica ← Titã, Singularidade ← Terremoto | Mesa de Ferraria: Núcleo Lendário + katana ★★ + item lendário | Forja Astral: katana ★★ + Núcleo Lendário + item de chefe do Vanguard |

O **Núcleo Lendário** é feito com 4 lingotes de netherite, 4 blocos de diamante e 1 estrela do Nether. Todas as receitas estão no livro guia que você recebe ao entrar no mundo.

## Ataques únicos
Cada katana tem sua própria ordem de combo, sua própria habilidade inata (segurar o clique) e um efeito próprio em cada golpe (ex.: Rubra rouba vida, Glacial congela, Infernal incendeia, Vento arremessa, Titã atravessa armadura).

## Novas katanas (0.8.0)
- **Katana da Singularidade**: Poço Gravitacional (B), Esmagamento (N), ultimate Singularidade (do God Wand).
- **Katana do Terremoto**: Espinhos de Pedra (B), Terremoto (N), ultimate Perfuração da Terra (do God Wand).
- **Katana do Domínio**: Rajada de Blocos (B), Escudo de Pedra (N), ultimate Domínio dos Blocos (do God Wand).

Sem o God Wand, as três usam versões próprias da ultimate.

## Novas katanas (0.9.0)
- **Katana do Vento**: Rajada Cortante (B), Corrente Ascendente (N), ultimate Tufão.
- **Katana da Maré**: Jato d'Água (B), Maré Curativa (N), ultimate Maremoto.
- **Katana do Titã**: Rocha Arremessada (B), Pisada do Titã (N), ultimate Canhão de Pedra (do God Wand; versão própria sem ele).

## Novidades da 1.0.0
- **Novas katanas**: **Sombras** (★★: Golpe Sombrio, Manto Sombrio, ultimate Noite Eterna), **Floresta** (★: Raízes, Florescer, ultimate Fúria da Floresta, que faz nascer uma árvore gigante) e **Dragão** (★★★: Sopro do Dragão, Asas do Dragão, ultimate Fúria do Dragão).
- **Ultimates únicas**: Vento (Tufão), Maré (Maremoto), Titã (Canhão do Titã) e as versões próprias de Singularidade, Terremoto e Domínio foram refeitas, cada uma com animação e efeitos próprios. As ultimates próprias antigas ficaram mais fortes.
- **Destruição de terreno**: poderes e ultimates abrem crateras, arrancam blocos, congelam (Glacial), queimam (Infernal/Dragão) ou cobrem de musgo (Floresta). Segue a regra `mobGriefing`; baús e blocos com conteúdo nunca são destruídos.
- **Fuga (God Wand)**: o personagem fala o "Fuga" inteiro carregando o arco; depois aparece a mira e o clique esquerdo solta a flecha onde você mirar.

## Novidades da 1.1.0
- **Novas katanas**: **Cristal** (★: Lanças de Cristal, Prisma, ultimate Catedral de Cristal), **Veneno** (★★: Poça Tóxica, Bote da Serpente, ultimate Hidra Venenosa) e **Lunar** (★★★: Feixe Lunar, Eclipse Lunar, ultimate Queda da Lua).
- **Katana do Dragão**: na ultimate um dragão de verdade voa em círculo sobre o alvo cuspindo bolas de fogo.
- **Fuga**: a explosão agora aparece sempre (a flecha cai a no máximo 90 blocos) e o efeito de carga não some mais.

## Novidades da 1.2.0
- **Ultimates literais**: a **lua de verdade** (3D, com crateras) cai do céu na Lunar, com uma explosão gigante e ondas de choque; uma **onda de tsunami** atravessa o campo na Maré; um **tornado** enorme arranca blocos e inimigos no Vento; **meteoros de rocha em brasa** caem na Infernal; a Titã arremessa uma **rocha gigante**; nascem **espinhos de gelo** reais na Glacial e de **ametista** na Cristal.

## Novidades da 1.3.0
- **Câmera de cinema em todas as ultimates**: close do portador, planos próprios de cada katana (a Lua começa no espaço e a câmera desce atrás dela) e um plano aberto do impacto. Shift pula a cena.
- **Gráficos realistas**: Lua com crateras, explosões volumétricas com **nuvem de cogumelo** (★★★), tsunami, tornado, buraco negro com disco de acreção, hidra, nuvens de tempestade, gelo e cristais. Todas as texturas são próprias.
- **Destruição pelas estrelas**: ★ cratera pequena (raio 6), ★★ média (17), ★★★ gigante (44) e a Lua com raio 60, com borda de terra, chão derretido e floresta arrasada. Respeita a regra `mobGriefing`.
- **Queda da Lua** mais rápida (impacto em 4,6 s).
- **Funciona na Ilha Astral do Vanguard**, inclusive com shaders: os efeitos do God Wand sumiam atrás do céu da ilha e agora aparecem. A torre protegida e o portal de volta não são destruídos.
- **Com God Wand**, Singularidade, Terremoto, Domínio e Titã fazem a cena completa e disparam o poder do God Wand junto.

## Novidades da 1.4.0
- **Nove armaduras samurai** em 3D, com kabuto, máscara e placas próprias. Vista as 4 peças para ganhar os poderes, cada um com animação, som e recarga próprios:

| Armadura | Poderes (Z, H, J, I) e recarga | Passivo |
|---|---|---|
| ★ da Andorinha | Voo da Andorinha (10 s), Corte Rasante (2 s) | Sem dano de queda |
| ★ da Névoa | Passo da Névoa (1,5 s), Invisibilidade (25 s) | Velocidade |
| ★ da Tartaruga | Casco Eterno (3,5 s), Casco Giratório (6 s) | Resistência |
| ★★ do Tengu | Asas do Corvo (14 s), Rajada de Penas (4 s), Vendaval (7 s) | Sem dano de queda, salto maior |
| ★★ do Oni | Martelo do Oni (9 s), Grito de Guerra (18 s), Punho de Fogo (3 s) | Imune a fogo, Força |
| ★★ da Kitsune | Fogo de Raposa (1,5 s), Nove Chamas (9 s), Ilusões (20 s) | Velocidade II, visão noturna |
| ★★★ de Ryujin | Ascensão do Dragão (22 s), Sopro de Ryujin (14 s), Tempestade do Dragão (15 s), Escamas do Mar (16 s) | Respira na água, sem dano de queda, Força |
| ★★★ de Tsukuyomi | Passo da Lua (1,5 s), Tempo Parado (30 s), Lâminas da Lua (6 s), Voltar no Tempo (25 s) | Visão noturna; à noite, Força II e Regeneração |
| ★★★ do Shogun | Espectro do Shogun (14 s), Guarda do Espectro (18 s), Investida Imperial (5,5 s), Chuva de Lâminas (13 s) | Força II, Resistência |

- **Como forjar**: ★ na bancada (peça de diamante + 8 materiais), ★★ na ferraria (molde de netherite + peça ★ + material) e ★★★ na ferraria (Núcleo Lendário + peça ★★ + material). As receitas estão no livro-guia.
- **Bainha**: a katana fica guardada no quadril. O primeiro golpe é um saque direto da bainha; uns 5 segundos depois da luta ela volta para a bainha com uma animação própria. A espada também aparece na cintura quando você segura outro item.
- **Postura samurai** nova parado, andando e correndo.
- **Lunar**: se for dia, o céu escurece só durante a cena, e a lua sai do lugar onde a lua do jogo está. Depois o dia volta.
- **Singularidade**: a ultimate virou **Gravidade Invertida** (o chão se solta, flutua e desaba). Ela era igual ao buraco negro do Vazio.
- **33 sons novos**, criados para o mod, nos golpes, poderes e ultimates.


## Novidades da 1.4.1
- Corrigido: com shader ligado, as asas do Tengu não apareciam durante o voo. As asas da Andorinha também ficaram mais firmes.

## Novidades da 1.5.0
- **Katanas mais fortes**: ★ +5, ★★ +7 e ★★★ +10 de dano. Poderes e ultimates crescem junto, porque usam o dano da katana
- **Armaduras protegem mais**: mais pontos de armadura, e cada peça corta uma parte de todo golpe (★ 4,5%, ★★ 6,5%, ★★★ 9%)
- **Invisibilidade de verdade**: nenhum mob enxerga, ouve ou persegue você, nem os chefes do Vanguard. Quem estava atacando perde o alvo na hora. Vale para a armadura da Névoa e para a katana das Sombras
- **Ultimate do Sol refeita**: as espadas caem sem parar no alvo escolhido, um sol nasce sobre ele, cresce e despenca. Passou de 23 para 12 segundos, sem momentos vazios
- **Ultimate da Lua corrigida**: a lua sai do céu e cresce sem parar até tocar o chão. Não some mais, não é coberta pelo fogo e não deixa um anel no céu
- **Sons novos**: 36 sons refeitos ou criados, e todas as ultimates ganharam trilha própria (terremoto, incêndio, nevasca, eletricidade, coração no escuro...)
