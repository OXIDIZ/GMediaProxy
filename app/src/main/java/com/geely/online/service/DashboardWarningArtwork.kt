package com.geely.online.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import com.geely.online.service.OhuNavigationManeuver.Arrow
import java.io.File

/**
 * Use the same public Documents storage and JPEG format as music artwork. Keep a separate
 * directory so the media cache's cleanup cannot delete an image the cluster is about to read.
 */
internal object DashboardWarningArtwork {
    fun save(context: Context, warning: DashboardWarning): String? {
        var file: File? = null
        return try {
            val directory = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                ".gmp_ohu_navigation"
            )
            directory.mkdirs()
            val output = File.createTempFile("maneuver-", ".jpg", directory)
            file = output
            val bitmap = draw(context, warning)
            try {
                output.outputStream().use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream))
                }
            } finally {
                bitmap.recycle()
            }
            directory.listFiles { entry -> entry.name.startsWith("maneuver-") && entry != output }
                ?.sortedByDescending(File::lastModified)
                ?.drop(15)?.forEach { it.delete() }
            Uri.fromFile(output).toString()
        } catch (e: Exception) {
            file?.delete()
            AppLogger.log { "Dashboard warning: artwork export failed ${e.message}" }
            null
        }
    }

    private fun draw(context: Context, warning: DashboardWarning): Bitmap {
        val bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(14, 23, 30))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 13f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        when {
            warning.maneuver != null -> drawManeuver(canvas, paint, warning.maneuver)
            warning.camera != null -> drawCamera(context, canvas, paint, warning.camera)
            warning.image != null -> {
                val image = warning.image
                val scale = 136f / maxOf(image.width, image.height)
                val width = image.width * scale
                val height = image.height * scale
                canvas.drawBitmap(image, null, RectF(128f - width / 2, 91f - height / 2,
                    128f + width / 2, 91f + height / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            else -> {
                // Some navigator builds send the distance without an icon.
                canvas.drawCircle(128f, 90f, 37f, paint)
                canvas.drawCircle(128f, 90f, 9f, paint)
                for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    canvas.drawLine(128f + 36 * dx, 90f + 36 * dy, 128f + 52 * dx, 90f + 52 * dy, paint)
                }
            }
        }
        prepareText(paint, 51f)
        warning.distanceMeters?.let { distance ->
            val text = context.getString(R.string.ohu_nav_distance, NavigationDistance.rounded(distance))
            canvas.drawText(text, 128f, 226f, paint)
        }
        return bitmap
    }

    private fun drawManeuver(canvas: Canvas, paint: Paint, maneuver: OhuNavigationManeuver) {
        canvas.save()
        if (maneuver.left) canvas.scale(-1f, 1f, 128f, 0f)
        if (maneuver.arrow == Arrow.ROUNDABOUT) {
            canvas.drawArc(83f, 44f, 173f, 134f, 8f, 299f, false, paint)
        }
        val points = when (maneuver.arrow) {
            Arrow.STRAIGHT -> listOf(128f to 141f, 128f to 36f)
            Arrow.SLIGHT -> listOf(88f to 141f, 88f to 101f, 161f to 44f)
            Arrow.TURN -> listOf(82f to 141f, 82f to 69f, 176f to 69f)
            Arrow.SHARP -> listOf(82f to 141f, 82f to 52f, 175f to 104f)
            Arrow.U_TURN -> listOf(76f to 141f, 76f to 70f, 96f to 48f, 150f to 48f, 173f to 70f, 173f to 124f)
            Arrow.EXIT -> listOf(81f to 141f, 81f to 106f, 171f to 44f)
            Arrow.MERGE -> listOf(82f to 141f, 132f to 91f, 132f to 37f)
            Arrow.ROUNDABOUT -> listOf(155f to 53f, 176f to 36f)
            Arrow.DESTINATION, Arrow.FERRY -> emptyList()
        }
        if (points.isNotEmpty()) {
            val path = Path().apply {
                moveTo(points.first().first, points.first().second)
                for ((x, y) in points.drop(1)) lineTo(x, y)
            }
            val (x, y) = points.last()
            val (prevX, prevY) = points[points.lastIndex - 1]
            canvas.drawPath(path, paint)
            canvas.save()
            canvas.rotate(Math.toDegrees(kotlin.math.atan2((y - prevY).toDouble(), (x - prevX).toDouble())).toFloat(), x, y)
            canvas.drawLine(x, y, x - 24f, y - 22f, paint)
            canvas.drawLine(x, y, x - 24f, y + 22f, paint)
            canvas.restore()
        }
        canvas.restore()

        prepareText(paint, 34f)
        maneuver.exitNumber?.let { canvas.drawText(it.toString(), 128f, 101f, paint) }
        when (maneuver.arrow) {
            Arrow.DESTINATION -> {
                canvas.drawRect(92f, 45f, 103f, 145f, paint)
                for (row in 0..2) {
                    for (column in 0..3) {
                        if ((row + column) % 2 == 0) {
                            val x = 103f + column * 17f
                            val y = 45f + row * 17f
                            canvas.drawRect(x, y, x + 17f, y + 17f, paint)
                        }
                    }
                }
            }
            Arrow.FERRY -> {
                canvas.drawRect(118f, 57f, 138f, 75f, paint)
                canvas.drawRect(93f, 75f, 163f, 100f, paint)
                canvas.drawPath(Path().apply {
                    moveTo(75f, 101f)
                    lineTo(181f, 101f)
                    lineTo(160f, 135f)
                    lineTo(96f, 135f)
                    close()
                }, paint)
            }
            else -> Unit
        }
    }

    private fun drawCamera(context: Context, canvas: Canvas, paint: Paint, camera: CameraWarning) {
        val image = loadCameraIcon(context, camera.type) ?: loadCameraIcon(context, 0)
        if (image != null) {
            try {
                canvas.drawBitmap(image, null, RectF(64f, 19f, 192f, 147f), Paint(Paint.FILTER_BITMAP_FLAG))
            } finally {
                image.recycle()
            }
        } else {
            canvas.drawRoundRect(60f, 46f, 196f, 137f, 14f, 14f, paint)
            canvas.drawCircle(128f, 91f, 27f, paint)
        }
        if (camera.direction == 1 || camera.direction == 3 || camera.direction == 4) {
            if (camera.direction != 3) {
                canvas.drawLine(23f, 66f, 39f, 81f, paint)
                canvas.drawLine(39f, 81f, 23f, 96f, paint)
            }
            if (camera.direction != 1) {
                canvas.drawLine(233f, 66f, 217f, 81f, paint)
                canvas.drawLine(217f, 81f, 233f, 96f, paint)
            }
        }
        if (camera.speedLimit > 0) {
            prepareText(paint, 36f)
            canvas.drawText(camera.speedLimit.toString(), 128f, 181f, paint)
        }
    }

    private fun loadCameraIcon(context: Context, type: Int): Bitmap? =
        runCatching { context.assets.open("dashboard_cameras/cam_type_$type.png").use {
            BitmapFactory.decodeStream(it)
        } }.getOrNull()

    private fun prepareText(paint: Paint, size: Float) {
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        paint.textSize = size
    }
}
