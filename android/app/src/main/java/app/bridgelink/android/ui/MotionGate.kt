package app.bridgelink.android.ui

/** Animator duration scale 0 is the system reduced-motion switch. */
object MotionGate {
    fun reduced(scale: Float): Boolean = scale == 0f

    fun allows(scale: Float): Boolean = !reduced(scale)
}
