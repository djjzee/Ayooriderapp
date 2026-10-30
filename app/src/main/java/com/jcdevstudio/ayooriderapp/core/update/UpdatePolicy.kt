package com.jcdevstudio.ayooriderapp.core.update

/** Release priority 4â€“5 is reserved for critical releases in Google Play. */
internal object UpdatePolicy {
    const val PROMPT_DELAY_MS = 24 * 60 * 60 * 1000L
    fun critical(priority: Int) = priority >= 4
    fun mayPrompt(now: Long, lastPrompt: Long): Boolean =
        lastPrompt == 0L || now < lastPrompt || now - lastPrompt >= PROMPT_DELAY_MS
    fun mayInterrupt(screenSafe: Boolean, resumed: Boolean, workSafe: Boolean) =
        screenSafe && resumed && workSafe
    fun riderSafe(online: String, activeDeliveries: Int) =
        online == "offline" && activeDeliveries == 0
    fun mayAutoPrompt(now: Long, lastPrompt: Long, critical: Boolean, continuing: Boolean, declined: Boolean) =
        !(critical && declined) && (continuing || mayPrompt(now, lastPrompt))
}
