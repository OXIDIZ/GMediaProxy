package com.geely.online.service

/**
 * OHU's legacy NextTurnDetail wire values. The empty snapshot sent on STOP has type 0
 * and distance -1. Ignore unknown directions rather than guessing a left/right turn.
 */
internal data class OhuNavigationManeuver(
    val arrow: Arrow,
    val left: Boolean,
    val exitNumber: Int?,
    val distanceMeters: Int
) {
    enum class Arrow { STRAIGHT, SLIGHT, TURN, SHARP, U_TURN, EXIT, MERGE, ROUNDABOUT, DESTINATION, FERRY }

    companion object {
        const val ACTION = "com.andrerinas.headunitrevived.NAVIGATION_UPDATE"
        const val MAX_DISTANCE_METERS = 500
        const val TIMEOUT_MS = 10_000L

        fun from(type: Int, side: Int, turnNumber: Int, distanceMeters: Int): OhuNavigationManeuver? {
            if (distanceMeters !in 0..MAX_DISTANCE_METERS) return null
            val arrow = when (type) {
                1, 2, 14 -> Arrow.STRAIGHT
                3 -> Arrow.SLIGHT
                4 -> Arrow.TURN
                5 -> Arrow.SHARP
                6 -> Arrow.U_TURN
                7, 8, 9 -> Arrow.EXIT
                10 -> Arrow.MERGE
                11, 12, 13 -> Arrow.ROUNDABOUT
                16, 17 -> Arrow.FERRY
                19 -> Arrow.DESTINATION
                else -> return null
            }
            if (arrow in directional && side !in 1..2) return null
            return OhuNavigationManeuver(
                arrow, side == 1 && arrow in directional,
                turnNumber.takeIf { arrow == Arrow.ROUNDABOUT && it in 1..99 },
                if (distanceMeters < 10) distanceMeters else ((distanceMeters + 5) / 10) * 10
            )
        }

        private val directional = setOf(
            Arrow.SLIGHT, Arrow.TURN, Arrow.SHARP, Arrow.U_TURN, Arrow.EXIT, Arrow.MERGE
        )
    }
}
