package com.carrom.aim

import kotlin.math.atan2
import kotlin.math.hypot

data class Point(val x: Float, val y: Float)

data class ShotResult(
    val ghost: Point,
    val angleDegrees: Double,
    val powerEstimate: Float
)

object ShotCalculator {
    fun calculate(
        striker: Point,
        coin: Point,
        pocket: Point,
        coinRadius: Float,
        strikerRadius: Float
    ): ShotResult {
        val dx = pocket.x - coin.x
        val dy = pocket.y - coin.y
        val distance = hypot(dx, dy).coerceAtLeast(0.001f)
        val ux = dx / distance
        val uy = dy / distance
        val totalRadius = coinRadius + strikerRadius

        val ghost = Point(
            coin.x - ux * totalRadius,
            coin.y - uy * totalRadius
        )

        val angle = Math.toDegrees(
            atan2(
                (ghost.y - striker.y).toDouble(),
                (ghost.x - striker.x).toDouble()
            )
        )
        val shotDistance = hypot(ghost.x - striker.x, ghost.y - striker.y)
        val power = (shotDistance / 500f).coerceIn(0.15f, 1f)

        return ShotResult(ghost, angle, power)
    }
}
