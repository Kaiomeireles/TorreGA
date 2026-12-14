# Contribuindo

## Branches

- `main`: sempre compila e passa nos testes. Só recebe merge de branches de trabalho.
- `feature/<assunto>`: funcionalidade nova (`feature/torre-ux`).
- `fix/<assunto>`: correção.
- `docs/<assunto>`: só documentação.

Merge em `main` com `--no-ff` (ou pull request). Versões são tags `vMAJOR.MINOR.PATCH`.

## Commits

Mensagens curtas no formato `tipo(escopo): resumo` (`feat`, `fix`, `docs`, `refactor`, `test`, `chore`), em português.

## Antes de abrir o merge

```bash
./gradlew test detekt ktlintCheck :torre:assembleDebug
```

Regras: nenhum valor medido pode ser estimado ou inventado; heurísticas (como a distância de ativação)
precisam estar declaradas como tais. Modelos `.task` e capturas biométricas nunca entram no git.
