package com.geely.online.service

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.geely.online.service.OhuNavigationManeuver.Arrow

/** All paths use the same 256-unit cover grid. The tip is at the origin, pointing right. */
internal object DashboardManeuverIcon {
    private val arrowhead = Path().apply {
        moveTo(-6f, -5f)
        quadTo(1f, 0f, -6f, 5f)
        lineTo(-52f, 40f)
        cubicTo(-57f, 44f, -62f, 40f, -60f, 34f)
        lineTo(-49f, 4f)
        quadTo(-48f, 0f, -49f, -4f)
        lineTo(-60f, -34f)
        cubicTo(-62f, -40f, -57f, -44f, -52f, -40f)
        close()
    }

    // Lowest visible point on the design grid, including round stroke caps.
    fun bottom(arrow: Arrow): Float = when (arrow) {
        Arrow.ROUNDABOUT -> 146f + 9f
        Arrow.DESTINATION -> 145f + 7f
        Arrow.FERRY -> 138f
        Arrow.U_TURN -> 152.5f // Rounded tip of the downward arrowhead.
        Arrow.STRAIGHT, Arrow.SLIGHT, Arrow.TURN, Arrow.SHARP, Arrow.EXIT, Arrow.MERGE -> 139f + 12f
    }

    fun draw(canvas: Canvas, maneuver: OhuNavigationManeuver) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 24f
            strokeCap = Paint.Cap.ROUND
            color = Color.WHITE
        }
        canvas.save()
        if (maneuver.left) canvas.scale(-1f, 1f, 128f, 0f)
        when (maneuver.arrow) {
            Arrow.STRAIGHT -> {
                canvas.drawLine(128f, 139f, 128f, 66f, paint)
                drawHead(canvas, paint, 128f, 16f, -90f)
            }
            Arrow.SLIGHT, Arrow.EXIT -> {
                if (maneuver.arrow == Arrow.EXIT) {
                    drawThroughRoad(canvas, paint, 79f)
                }
                canvas.drawPath(Path().apply {
                    moveTo(79f, 139f)
                    lineTo(79f, 128f)
                    quadTo(79f, 108f, 94f, 93f)
                    lineTo(139f, 48f)
                }, paint)
                drawHead(canvas, paint, 173f, 14f, -45f)
            }
            Arrow.TURN -> {
                canvas.drawPath(Path().apply {
                    moveTo(72f, 139f)
                    lineTo(72f, 101f)
                    cubicTo(72f, 77f, 87f, 62f, 111f, 62f)
                    lineTo(149f, 62f)
                }, paint)
                drawHead(canvas, paint, 198f, 62f, 0f)
            }
            Arrow.SHARP -> {
                canvas.drawPath(Path().apply {
                    moveTo(73f, 139f)
                    lineTo(73f, 67f)
                    cubicTo(73f, 43f, 94f, 32f, 114f, 46f)
                    lineTo(157f, 76f)
                }, paint)
                drawHead(canvas, paint, 197f, 104f, 35f)
            }
            Arrow.U_TURN -> {
                canvas.drawPath(Path().apply {
                    moveTo(69f, 139f)
                    lineTo(69f, 77f)
                    cubicTo(69f, 12f, 166f, 12f, 166f, 77f)
                    lineTo(166f, 106f)
                }, paint)
                drawHead(canvas, paint, 166f, 155f, 90f)
            }
            Arrow.MERGE -> {
                drawThroughRoad(canvas, paint, 150f)
                canvas.drawPath(Path().apply {
                    moveTo(74f, 139f)
                    cubicTo(74f, 108f, 150f, 114f, 150f, 65f)
                }, paint)
                drawHead(canvas, paint, 150f, 16f, -90f)
            }
            Arrow.ROUNDABOUT -> {
                paint.strokeWidth = 18f
                paint.color = ROAD_COLOR
                canvas.drawCircle(116f, 83f, 45f, paint)
                paint.color = Color.WHITE
                canvas.drawLine(116f, 146f, 116f, 128f, paint)
                canvas.drawArc(71f, 38f, 161f, 128f, 90f, -135f, false, paint)
                canvas.drawLine(148f, 51f, 162f, 37f, paint)
                drawHead(canvas, paint, 187f, 12f, -45f, 0.72f)
            }
            Arrow.DESTINATION -> {
                paint.strokeWidth = 14f
                canvas.drawLine(78f, 32f, 78f, 145f, paint)
                paint.style = Paint.Style.FILL
                for (row in 0..2) {
                    for (column in 0..3) {
                        if ((row + column) % 2 == 0) {
                            val x = 85f + column * 25f
                            val y = 28f + row * 25f
                            canvas.drawRect(x, y, x + 25f, y + 25f, paint)
                        }
                    }
                }
            }
            Arrow.FERRY -> {
                paint.style = Paint.Style.FILL
                canvas.drawRect(115f, 30f, 141f, 51f, paint)
                canvas.drawRoundRect(84f, 50f, 172f, 99f, 7f, 7f, paint)
                canvas.drawPath(Path().apply {
                    moveTo(58f, 87f)
                    lineTo(198f, 87f)
                    lineTo(170f, 138f)
                    lineTo(86f, 138f)
                    close()
                }, paint)
                paint.color = Color.rgb(14, 23, 30)
                canvas.drawRect(97f, 62f, 159f, 78f, paint)
            }
        }
        canvas.restore()
    }

    private fun drawThroughRoad(canvas: Canvas, paint: Paint, x: Float) {
        paint.color = ROAD_COLOR
        canvas.drawLine(x, 139f, x, 35f, paint)
        paint.color = Color.WHITE
    }

    private fun drawHead(canvas: Canvas, paint: Paint, x: Float, y: Float, degrees: Float, scale: Float = 1f) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(degrees)
        canvas.scale(scale, scale)
        paint.style = Paint.Style.FILL
        canvas.drawPath(arrowhead, paint)
        canvas.restore()
    }

    private val ROAD_COLOR = Color.rgb(104, 128, 143)
}
