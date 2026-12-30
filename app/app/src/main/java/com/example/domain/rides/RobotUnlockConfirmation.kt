package com.example.domain.rides

/**
 * Política pura da trava de segurança de destravamento do robô.
 *
 * Regras invariantes:
 * - Abrir o diálogo NUNCA destrava.
 * - O motorista tem [UNLOCK_CONFIRM_WINDOW_SECONDS] segundos para tocar em "Sim".
 * - "Não", fechar, voltar, tocar fora ou o término da contagem de 5 segundos
 *   fecham o diálogo e MANTÊM o robô travado. Nenhum timeout pode destravar sozinho.
 */
object RobotUnlockConfirmationPolicy {
    const val UNLOCK_CONFIRM_WINDOW_SECONDS: Int = 5
    const val TICK_INTERVAL_MS: Long = 1_000L

    enum class TickResult {
        COUNTING,
        TIMED_OUT_KEEP_LOCKED,
        IGNORED
    }

    data class State(
        val isVisible: Boolean = false,
        val remainingSeconds: Int = UNLOCK_CONFIRM_WINDOW_SECONDS,
        val reason: String = ""
    )

    fun open(reason: String = ""): State = State(
        isVisible = true,
        remainingSeconds = UNLOCK_CONFIRM_WINDOW_SECONDS,
        reason = reason
    )

    fun tickSecond(current: State): Pair<State, TickResult> {
        if (!current.isVisible) return current to TickResult.IGNORED
        val next = current.remainingSeconds - 1
        return if (next <= 0) {
            current.copy(isVisible = false, remainingSeconds = 0) to TickResult.TIMED_OUT_KEEP_LOCKED
        } else {
            current.copy(remainingSeconds = next) to TickResult.COUNTING
        }
    }

    /**
     * Retorna `true` SOMENTE quando o motorista confirmou "Sim" com o diálogo
     * aberto e dentro da janela de 5 segundos.
     */
    fun confirmYes(current: State): Pair<State, Boolean> {
        if (!current.isVisible || current.remainingSeconds <= 0) {
            return current.copy(isVisible = false, remainingSeconds = 0) to false
        }
        return State(isVisible = false, remainingSeconds = 0, reason = "") to true
    }

    /** "Não", voltar, fechar ou tocar fora: sempre mantém travado. */
    fun dismissKeepLocked(): State = State(
        isVisible = false,
        remainingSeconds = 0,
        reason = ""
    )
}
