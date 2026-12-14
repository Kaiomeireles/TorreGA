package br.com.gavision.afericao.tracking

/**
 * Inatividade: considera a torre ociosa quando passam [timeoutSeconds] sem nenhuma atividade (movimento na imagem
 * ou toque na tela). Serve para voltar a tela de repouso mesmo com alguem parado na frente da camera.
 */
class IdleWatch(private val timeoutSeconds: Double) {
    private var lastActive = 0.0

    /** Zera a contagem (ex.: ao sair do repouso). */
    fun reset(timeSeconds: Double) {
        lastActive = timeSeconds
    }

    /** Registra o quadro e diz se a torre esta ociosa. */
    fun update(
        timeSeconds: Double,
        active: Boolean,
    ): Boolean {
        if (active) lastActive = timeSeconds
        return timeSeconds - lastActive >= timeoutSeconds
    }
}
