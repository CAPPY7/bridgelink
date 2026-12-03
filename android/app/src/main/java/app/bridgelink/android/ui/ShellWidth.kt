package app.bridgelink.android.ui

/** Wide layout starts at 600 dp. The dp token is BridgeTokens.rail in BridgeTheme.kt. */
object ShellWidth {
    const val RAIL = 600

    fun usesRail(widthDp: Int): Boolean = widthDp >= RAIL
}
