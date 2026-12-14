# TorreGA

Modo torre do **GA Vision**: o totem com webcam que acorda quando alguém chega perto, pergunta se a pessoa quer
ser escaneada e lê rosto, tronco e armação (com/sem óculos) em tempo real, com valores medidos de verdade.

## Como funciona

1. **Repouso** – a torre fica dormindo ("Aproxime-se"). Só um rosto dentro da distância de ativação a acorda.
2. **Boas-vindas** – pergunta se quer escanear.
3. **Escaneamento** – varredura real sobre o rosto, depois ombros e quadril (a câmera tem zoom forte; o corpo
   inteiro não é exigido). Detecta com/sem armação.
4. **Resultado** – rosto, corpo e armação, cada um com o que foi de fato lido.
5. **Ociosidade** – sem movimento do rosto próximo nem toque por 20 s, volta ao repouso.

## Módulos

| Módulo | Tipo | Função |
|---|---|---|
| `core`, `calibration`, `optical`, `measurement`, `framing` | JVM | Motor óptico e de enquadramento |
| `tracking` | JVM | Presença, proximidade, sessão de escaneamento, óculos, ociosidade |
| `diagnostics` | JVM | Configurações e métricas de depuração |
| `vision` | Android | MediaPipe (rosto e pose) |
| `camera` | Android | Captura (CameraX) e `DebugEngine` |
| `torre` | Android (app) | Interface da torre, em Compose |

Os módulos JVM não dependem de Android e podem ser reaproveitados no app GA Vision.

## Rodando

Requisitos: JDK 21, Android SDK (compileSdk 36).

```bash
./tools/fetch_models.sh          # baixa os modelos MediaPipe para ./models (fora do git)
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./gradlew :torre:assembleDebug   # APK em torre/build/outputs/apk/debug
./gradlew test detekt ktlintCheck
```

No emulador com a webcam do computador, abra o emulador pelo terminal do macOS (permissão de câmera) com
`-camera-back webcam0 -camera-front webcam0`.

## Arte em 3D (Blender)

A torre e a abertura são geradas por script, sem arquivo `.blend`:

```bash
blender -b -P tools/blender/torre.py -- logo.png torre.png -26      # imagem com fundo transparente
blender -b -P tools/blender/abertura.py -- logo.png abertura.mp4    # vídeo de abertura (~12 min em CPU)
```

Os resultados ficam em `torre/src/main/res/drawable-nodpi/torre_hero.png` e `torre/src/main/res/raw/abertura.mp4`.

## Ajustar a distância de ativação

No repouso, fique na distância em que a torre deve acordar (60 ou 90 cm, medida com fita) e **segure o dedo na torre
desenhada** por cerca de 1 s. O tamanho do rosto naquele ponto vira o limiar. Antes disso vale um padrão provisório.

## Premissas ainda não validadas

- Detecção de armação foi ajustada com cenas sintéticas; falta validar com óculos reais.
- Limiar de movimento (ociosidade) e padrão de distância precisam de teste no hardware real.
- A distância usa a largura entre os olhos na imagem: varia alguns por cento entre pessoas.

Veja [CONTRIBUTING.md](CONTRIBUTING.md) para branches e commits, e [CHANGELOG.md](CHANGELOG.md).
