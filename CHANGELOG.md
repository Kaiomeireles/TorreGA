# Changelog

## [0.1.0] - 2026-12-14

Primeira versão do TorreGA, extraída do laboratório de câmera.

- `torre`: app com repouso, boas-vindas, escaneamento (rosto, depois ombros ao quadril) e resultado.
- Acorda só com rosto dentro da distância de ativação, ajustável por toque longo na torre.
- Volta ao repouso após 20 s sem movimento do rosto próximo ou toque.
- Detecção de armação (com/sem óculos) por heurística.
- `tracking`: `PresenceGate`, `FaceProximity`, `LandmarkMotion`, `IdleWatch`, `ScanSession`, `EyewearDetector`.
- `camera`: captura e `DebugEngine` isolados do app de laboratório.
