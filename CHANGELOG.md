# Changelog

## [Em andamento] feature/menu-coloracao

- Menu vira carrossel vivo: armacao renderizada no Blender por funcionalidade (13), flutuando e respirando,
  reflexo cruzando a lente, fundo que derrama a cor da funcionalidade, textos que trocam a cada slide,
  avanco automatico (pausa ao arrastar). `tools/blender/oculos.py` gera as imagens.
- Leitura concluida volta, com o botao Menu que abre o carrossel.
- Painel de Personalizar compacto (nao cobre mais os olhos).

- Fluxo novo: leitura → menu interativo das funcionalidades → etapas dentro de cada uma. A tela de resultado deu lugar ao menu (resumo da leitura em etiquetas).
- Coloração completa em 3 etapas: Armação (contorno das lentes), Personalizar (total/degradê, 8 cores, intensidade, altura do degradê, comparar com e sem arrastando a divisória) e Resumo.
- Lente estimada pela distância entre os olhos, inclinada com a cabeça; ainda não segue o contorno real da armação.
- Bolha da câmera ao vivo no repouso, nas boas-vindas e no menu: segue o rosto, borda rosa quando há rosto visto, toque para ocultar e "Mostrar câmera" para religar (a escolha fica salva).
- Menu e Coloração não voltam ao repouso porque o rosto sumiu um instante; só a ociosidade encerra.

## [0.3.0] - 2026-12-14

- Espelho ao vivo (GA Live Mirror, primeira fatia): depois da leitura, botão "Experimentar lentes" liga a câmera em tela cheia.
- Menu das tecnologias do roadmap; só a Coloração reage (6 cores + intensidade), as demais aparecem apagadas.
- A lente é pintada quadro a quadro seguindo os olhos. A máscara é provisória (oval a partir dos cantos dos olhos): a armação ainda não é segmentada.
- `docs/GA_VISION_TORRE.md`: visão do produto, módulos, roadmap e pontos a validar.

## [0.2.1] - 2026-12-14

- Corrige o toque na tela de repouso: a torre acordava e voltava a dormir no quadro seguinte por falta de rosto. Sessão aberta por toque agora só encerra por ociosidade (20 s sem toque).

## [0.2.0] - 2026-12-14

- Abertura em vídeo (4 s) renderizada no Blender: a câmera revela a torre enquanto a faixa rosa e a tela acendem.
- Torre renderizada no Blender no repouso e nas boas-vindas, com halo rosa e flutuação lentos; o feixe de leitura é difuso.
- Toque na tela gera ondas rosa suaves e pequenas (rastro leve ao arrastar).
- Letras e botões menores; todas as animações mais lentas e sem "quique".
- A torre acorda sozinha com rosto perto, parado ou em movimento; depois de "Agora não" ou ociosidade espera 10 s e volta a acordar.
- Toque na tela de repouso acorda a torre.
- `tools/blender/torre.py` e `tools/blender/abertura.py` geram a imagem e o vídeo (fonte versionada).

## [0.1.0] - 2026-12-14

Primeira versão do TorreGA, extraída do laboratório de câmera.

- `torre`: app com repouso, boas-vindas, escaneamento (rosto, depois ombros ao quadril) e resultado.
- Acorda só com rosto dentro da distância de ativação, ajustável por toque longo na torre.
- Volta ao repouso após 20 s sem movimento do rosto próximo ou toque.
- Detecção de armação (com/sem óculos) por heurística.
- `tracking`: `PresenceGate`, `FaceProximity`, `LandmarkMotion`, `IdleWatch`, `ScanSession`, `EyewearDetector`.
- `camera`: captura e `DebugEngine` isolados do app de laboratório.
