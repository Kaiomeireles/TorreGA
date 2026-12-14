package br.com.gavision.afericao.tracking

/**
 * Histerese de presenca: so "acorda" depois de [enterSeconds] vendo alguem sem interrupcao e so "dorme" depois de
 * [exitSeconds] sem ver ninguem. Evita acordar com quem so passa e dormir num piscar de deteccao perdida.
 * A fonte de "visto" e plugavel (camera hoje, sensor de presenca da torre depois).
 */
class PresenceGate(
    private val enterSeconds: Double = 0.8,
    private val exitSeconds: Double = 3.0,
) {
    var present = false
        private set
    private var seenSince: Double? = null
    private var lastSeen = Double.NEGATIVE_INFINITY

    fun update(
        timeSeconds: Double,
        seen: Boolean,
    ): Boolean {
        if (seen) {
            lastSeen = timeSeconds
            val since = seenSince ?: timeSeconds.also { seenSince = it }
            if (!present && timeSeconds - since >= enterSeconds) present = true
        } else {
            seenSince = null
            if (present && timeSeconds - lastSeen >= exitSeconds) present = false
        }
        return present
    }
}
