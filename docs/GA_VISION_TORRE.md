# GA Vision Torre — visão do produto

Espelho inteligente e experiência óptica em tempo real. Depois do escaneamento, a câmera fica 100% ligada
(GA Live Mirror) e o cliente experimenta as tecnologias de lentes no próprio rosto e na própria armação.

## Princípios
- Produto próprio, não o GA Vision de tablet em tela maior.
- A imagem do cliente é sempre o elemento principal; sem excesso de botões ou informação.
- Tudo local, sem APIs externas; meta de 60 FPS na interface; imagem sem deformação.
- Sem efeito estático fingindo rastreamento; sem estimativa apresentada como medição sem validação.
- Sem guardar imagem de cliente sem necessidade e consentimento.

## GA Live Mirror (motor central)
Um único motor de câmera/rastreamento compartilhado por todos os módulos: rosto, íris, olhar, cabeça, corpo,
armação, segmentação das lentes, malha 3D, estabilização, profundidade, calibração espacial, renderização.

## Módulos interativos
1. Fotossensíveis · 2. Polarizadas · 3. Ametropias · 4. Espessuras · 5. Esféricas e asféricas · 6. Blended ·
7. Coloração · 8. Espelhadas · 9. Bifocais · 10. Multifocais · 11. Antirreflexo · 12. Ocupacionais ·
13. Antifadiga · 14. Visagismo.

## Medição e personalização
DNP, DP, altura de montagem, distância vértice, ângulos pantoscópico e de curvatura, dimensões da armação,
centralização óptica, mapeamento do olhar, postura, distância de leitura. Cada uma exige calibração e validação
individual antes de valer como medida comercial.

## Fluxo de atendimento
Boas-vindas → posicionar → reconhecer rosto e armação → animação magenta → menu de tecnologias → escolher →
efeito em tempo real → ajustar cor e parâmetros → comparar → preferências → resumo → orçamento e medidas.

## Pontos a validar
- Resolução efetiva, latência e desempenho da EMEET SmartCam S600.
- O MediaPipe não entrega o contorno da armação: o reconhecimento da armação e a máscara das lentes são
  desenvolvimento próprio (fase 3 e 4 do roadmap).
- Espessuras, medidas e simulações refrativas precisam de modelo matemático e calibração.
- Rastreamento do olhar não é exame nem mapeamento da retina.

## Roadmap
01 Câmera · 02 Rosto e olhos · 03 Armação · 04 Máscara das lentes · 05 Motor GA Live Mirror · 06 Design system ·
07 Coloração · 08 Fotossensíveis · 09 Espelhadas · 10 Antirreflexo · 11 Bifocais · 12 Polarizadas · 13 Blended ·
14 Espessuras · 15 Esféricas/asféricas · 16 Ametropias · 17 Multifocais · 18 Ocupacionais/antifadiga ·
19 Visagismo · 20 Medições · 21 Mapa do olhar · 22 Integração com GA Vision · 23 Otimização e validação.

## Estado atual
- Feito: repouso por presença, boas-vindas, leitura de rosto/corpo/armação, abertura em Blender.
- Em andamento: espelho ao vivo (`feature/live-mirror`) com a Coloração como primeiro efeito.
  A máscara da lente é **provisória**, calculada a partir dos olhos, até existir a segmentação da armação.
