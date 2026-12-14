package com.geely.online.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import java.io.File

/**
 * Use the same public Documents storage and JPEG format as music artwork. Keep a separate
 * directory so the media cache's cleanup cannot delete an image the cluster is about to read.
 */
internal object DashboardWarningArtwork {
    private const val SIZE = 512
    private var dashboardFont: Typeface? = null

    fun save(context: Context, warning: DashboardWarning): String? {
        var file: File? = null
        return try {
            val directory = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                ".gmp_ohu_navigation"
            )
            directory.mkdirs()
            val pending = File.createTempFile("maneuver-", ".tmp", directory)
            file = pending
            val bitmap = draw(context, warning)
            try {
                pending.outputStream().use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 100, stream))
                }
            } finally {
                bitmap.recycle()
            }
            // Give each completed file a fresh URI so cached covers cannot mask distance updates.
            val output = File(directory, "${pending.nameWithoutExtension}.jpg")
            check(pending.renameTo(output))
            file = output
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
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(SIZE / 256f, SIZE / 256f)
        canvas.drawColor(Color.rgb(14, 23, 30))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 13f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        when {
            warning.maneuver != null -> {
                DashboardManeuverIcon.draw(canvas, warning.maneuver)
                warning.maneuver.exitNumber?.let {
                    prepareText(context, paint, 39f)
                    canvas.drawText(it.toString(), 116f, 97f, paint)
                }
            }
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
        warning.distanceMeters?.let { distance ->
            val text = context.getString(R.string.ohu_nav_distance, NavigationDistance.rounded(distance))
            val hasSpeedLimit = (warning.camera?.speedLimit ?: 0) > 0
            prepareText(context, paint, if (hasSpeedLimit) 51f else 61f)
            val width = paint.measureText(text)
            if (width > 220f) paint.textSize *= 220f / width
            canvas.drawText(text, 128f, if (hasSpeedLimit) 232f else 226f, paint)
        }
        return bitmap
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
            prepareText(context, paint, 36f)
            canvas.drawText(camera.speedLimit.toString(), 128f, 181f, paint)
        }
    }

    private fun loadCameraIcon(context: Context, type: Int): Bitmap? =
        runCatching { context.assets.open("dashboard_cameras/cam_type_$type.png").use {
            BitmapFactory.decodeStream(it)
        } }.getOrNull()

    private fun prepareText(context: Context, paint: Paint, size: Float) {
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = dashboardFont ?: loadDashboardFont(context).also { dashboardFont = it }
        paint.fontFeatureSettings = "'tnum'"
        paint.textSize = size
    }

    private fun loadDashboardFont(context: Context): Typeface {
        val filenames = listOf("AdelleSans-Regular.ttf", "AdelleSans-Regular.otf")
        for (name in filenames) {
            val path = "fonts/$name"
            runCatching { Typeface.createFromAsset(context.assets, path) }.getOrNull()?.let { return it }
        }
        for (directory in listOf("/system/fonts", "/product/fonts", "/vendor/fonts", "/system_ext/fonts")) {
            for (name in filenames) {
                val file = File(directory, name)
                if (file.canRead()) {
                    runCatching { Typeface.createFromFile(file) }.getOrNull()?.let { return it }
                }
            }
        }
        for (family in listOf("AdelleSans-Regular", "AdelleSans", "adelle-sans")) {
            val font = Typeface.create(family, Typeface.NORMAL)
            if (font != Typeface.DEFAULT) return font
        }
        AppLogger.log { "Dashboard warning: AdelleSans-Regular unavailable, using system font" }
        return Typeface.DEFAULT
    }
}
