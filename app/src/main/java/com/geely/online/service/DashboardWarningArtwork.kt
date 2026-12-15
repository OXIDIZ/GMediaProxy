package com.geely.online.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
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
    private const val OUTPUT_SIZE = 512
    private const val FILTER_SIZE = 192
    private const val RENDER_SIZE = FILTER_SIZE * 4
    private const val SIGN_SCALE = 0.92f
    private const val CAMERA_SCALE = 0.74f
    private const val LIMIT_BASELINE = 59f
    private const val DISTANCE_BASELINE = 236f
    private const val LABEL_SIZE = 61f * 0.95f
    private const val EXIT_NUMBER_SIZE = 39f * 0.72f * 0.95f
    private var dashboardFont: Typeface? = null

    fun save(context: Context, warning: DashboardWarning, showMeters: Boolean): String? {
        var file: File? = null
        return try {
            val directory = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                ".gmp_ohu_navigation"
            )
            directory.mkdirs()
            val pending = File.createTempFile("maneuver-", ".tmp", directory)
            file = pending
            val bitmap = draw(context, warning, showMeters)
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

    private fun draw(context: Context, warning: DashboardWarning, showMeters: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(RENDER_SIZE, RENDER_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(RENDER_SIZE / 256f, RENDER_SIZE / 256f)
        canvas.drawColor(Color.rgb(14, 23, 30))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 13f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        val distance = warning.distanceMeters?.let {
            val meters = NavigationDistance.rounded(it)
            if (showMeters) context.getString(R.string.ohu_nav_distance, meters)
            else context.getString(R.string.ohu_nav_distance_number, meters)
        }
        val limit = warning.camera?.speedLimit?.takeIf { it > 0 }?.toString()
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        prepareText(context, labelPaint, LABEL_SIZE)
        // Fit both rows together. The upper row has less room due to the badge.
        val widthRatio = maxOf(
            labelPaint.measureText(distance.orEmpty()) / 220f,
            labelPaint.measureText(limit.orEmpty()) / 108f
        )
        if (widthRatio > 1f) labelPaint.textSize /= widthRatio
        if (limit != null) canvas.drawText(limit, 128f, LIMIT_BASELINE, labelPaint)
        if (distance != null) canvas.drawText(distance, 128f, DISTANCE_BASELINE, labelPaint)

        // Reserve both rows even if the warning omits one or both values.
        val bounds = Rect()
        val upper = limit ?: "90"
        val lower = distance ?: context.getString(R.string.ohu_nav_distance, 120)
        labelPaint.getTextBounds(upper, 0, upper.length, bounds)
        val limitBottom = LIMIT_BASELINE + bounds.bottom
        labelPaint.getTextBounds(lower, 0, lower.length, bounds)
        val distanceTop = DISTANCE_BASELINE + bounds.top
        val cameraCenter = (limitBottom + distanceTop) / 2f
        val signBottom = cameraCenter + 64f * CAMERA_SCALE

        canvas.save()
        if (warning.camera != null) {
            canvas.translate(0f, cameraCenter - 83f)
            canvas.scale(CAMERA_SCALE, CAMERA_SCALE, 128f, 83f)
        } else {
            // Align each silhouette to the bottom edge of the 128-unit camera icon.
            val bottom = when {
                warning.maneuver != null -> DashboardManeuverIcon.bottom(warning.maneuver.arrow)
                warning.image != null -> 159f
                else -> 90f + 52f + paint.strokeWidth / 2f
            }
            canvas.translate(0f, signBottom - bottom)
            canvas.scale(SIGN_SCALE, SIGN_SCALE, 128f, bottom)
        }
        when {
            warning.maneuver != null -> {
                DashboardManeuverIcon.draw(canvas, warning.maneuver)
                warning.maneuver.exitNumber?.let {
                    // Keep the label size independent of the scale applied to the sign.
                    val size = EXIT_NUMBER_SIZE / SIGN_SCALE
                    prepareText(context, paint, size)
                    canvas.drawText(it.toString(), 116f, 83f + size * 0.36f, paint)
                }
            }
            warning.camera != null -> drawCamera(context, canvas, paint, warning.camera)
            warning.image != null -> {
                val image = warning.image
                val scale = 136f / maxOf(image.width, image.height)
                val width = image.width * scale
                val height = image.height * scale
                canvas.drawBitmap(image, null, RectF(128f - width / 2, 159f - height,
                    128f + width / 2, 159f), Paint(Paint.FILTER_BITMAP_FLAG))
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
        canvas.restore()

        // Filter before OneOS resamples the cover. Two bilinear halvings average
        // 4x4 samples per pixel. Interpolate back to the established transport size.
        val half = bitmap.resample(FILTER_SIZE * 2)
        val filtered = half.resample(FILTER_SIZE)
        return filtered.resample(OUTPUT_SIZE)
    }

    private fun Bitmap.resample(side: Int): Bitmap {
        val result = Bitmap.createScaledBitmap(this, side, side, true)
        recycle()
        return result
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
            canvas.drawRoundRect(60f, 37.5f, 196f, 128.5f, 14f, 14f, paint)
            canvas.drawCircle(128f, 83f, 27f, paint)
        }
        if (camera.direction == 1 || camera.direction == 3 || camera.direction == 4) {
            // Side indicators extend beyond the sign. Keep them below the badge.
            paint.strokeWidth = 10f
            if (camera.direction != 3) {
                canvas.drawLine(25f, 73f, 36f, 83f, paint)
                canvas.drawLine(36f, 83f, 25f, 93f, paint)
            }
            if (camera.direction != 1) {
                canvas.drawLine(231f, 73f, 220f, 83f, paint)
                canvas.drawLine(220f, 83f, 231f, 93f, paint)
            }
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
        paint.isSubpixelText = true
        paint.hinting = Paint.HINTING_OFF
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
