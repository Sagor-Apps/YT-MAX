package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom Iconsax Broken-style vector icon library (24dp viewport, 1.5dp rounded strokes with
 * signature broken contour gaps). Used consistently across the entire YT Max app.
 */
object IconsaxBroken {

    private fun brokenIcon(
        name: String,
        strokeWidth: Float = 1.6f,
        builder: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = "IconsaxBroken.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            fillAlpha = 1f,
            stroke = SolidColor(Color.Black),
            strokeAlpha = 1f,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            strokeLineMiter = 4f,
            pathFillType = PathFillType.NonZero
        ) {
            builder()
        }
    }.build()

    // --- Navigation ---
    val Home: ImageVector by lazy {
        brokenIcon("Home") {
            moveTo(22f, 10.5f)
            curveTo(22f, 9.29f, 21.19f, 7.74f, 20.2f, 7.05f)
            lineTo(14.02f, 2.72f)
            curveTo(12.62f, 1.74f, 10.37f, 1.79f, 9.02f, 2.84f)
            lineTo(3.63f, 7.04f)
            curveTo(2.73f, 7.74f, 2f, 9.23f, 2f, 10.36f)
            verticalLineTo(17.77f)
            curveTo(2f, 20.09f, 3.89f, 21.99f, 6.21f, 21.99f)
            horizontalLineTo(17.79f)
            curveTo(20.11f, 21.99f, 22f, 20.09f, 22f, 17.78f)
            verticalLineTo(14.68f)
            moveTo(12f, 17.99f)
            verticalLineTo(14.99f)
        }
    }

    val TrendUp: ImageVector by lazy {
        brokenIcon("TrendUp") {
            moveTo(16.5f, 9.5f)
            lineTo(12.3f, 13.7f)
            lineTo(10.7f, 11.3f)
            lineTo(7.5f, 14.5f)
            moveTo(14.5f, 9.5f)
            horizontalLineTo(16.5f)
            verticalLineTo(11.5f)
            moveTo(2f, 12.98f)
            verticalLineTo(15f)
            curveTo(2f, 20f, 4f, 22f, 9f, 22f)
            horizontalLineTo(15f)
            curveTo(20f, 22f, 22f, 20f, 22f, 15f)
            verticalLineTo(9f)
            curveTo(22f, 4f, 20f, 2f, 15f, 2f)
            horizontalLineTo(9f)
            curveTo(4f, 2f, 2f, 4f, 2f, 9f)
        }
    }

    val Subscriptions: ImageVector by lazy {
        brokenIcon("Subscriptions") {
            moveTo(2f, 12.97f)
            verticalLineTo(15f)
            curveTo(2f, 20f, 4f, 22f, 9f, 22f)
            horizontalLineTo(15f)
            curveTo(20f, 22f, 22f, 20f, 22f, 15f)
            verticalLineTo(9f)
            curveTo(22f, 4f, 20f, 2f, 15f, 2f)
            horizontalLineTo(9f)
            curveTo(4f, 2f, 2f, 4f, 2f, 9f)
            moveTo(9.1f, 12f)
            verticalLineTo(10.52f)
            curveTo(9.1f, 8.61f, 10.45f, 7.84f, 12.1f, 8.79f)
            lineTo(13.38f, 9.53f)
            lineTo(14.66f, 10.27f)
            curveTo(16.31f, 11.22f, 16.31f, 12.78f, 14.66f, 13.73f)
            lineTo(13.38f, 14.47f)
            lineTo(12.1f, 15.21f)
            curveTo(10.45f, 16.16f, 9.1f, 15.38f, 9.1f, 13.48f)
        }
    }

    val Library: ImageVector by lazy {
        brokenIcon("Library") {
            moveTo(22f, 11f)
            verticalLineTo(17f)
            curveTo(22f, 21f, 21f, 22f, 17f, 22f)
            horizontalLineTo(7f)
            curveTo(3f, 22f, 2f, 21f, 2f, 17f)
            verticalLineTo(7f)
            curveTo(2f, 3f, 3f, 2f, 7f, 2f)
            horizontalLineTo(8.5f)
            curveTo(10f, 2f, 10.33f, 2.44f, 10.9f, 3.2f)
            lineTo(12.4f, 5.2f)
            curveTo(12.78f, 5.7f, 13f, 6f, 14f, 6f)
            horizontalLineTo(17f)
            curveTo(21f, 6f, 22f, 7f, 22f, 11f)
            moveTo(8f, 14f)
            horizontalLineTo(16f)
            moveTo(8f, 17.5f)
            horizontalLineTo(13f)
        }
    }

    val Download: ImageVector by lazy {
        brokenIcon("Download") {
            moveTo(9f, 11f)
            verticalLineTo(17f)
            lineTo(11f, 15f)
            moveTo(9f, 17f)
            lineTo(7f, 15f)
            moveTo(2f, 9f)
            curveTo(2f, 4f, 4f, 2f, 9f, 2f)
            horizontalLineTo(14f)
            moveTo(22f, 10f)
            verticalLineTo(15f)
            curveTo(22f, 20f, 20f, 22f, 15f, 22f)
            horizontalLineTo(9f)
            curveTo(4f, 22f, 2f, 20f, 2f, 15f)
            verticalLineTo(13f)
            moveTo(18f, 10f)
            curveTo(15f, 10f, 14f, 9f, 14f, 6f)
            verticalLineTo(2f)
            lineTo(22f, 10f)
        }
    }

    val Search: ImageVector by lazy {
        brokenIcon("Search") {
            moveTo(11.5f, 21f)
            curveTo(16.75f, 21f, 21f, 16.75f, 21f, 11.5f)
            curveTo(21f, 6.25f, 16.75f, 2f, 11.5f, 2f)
            curveTo(6.25f, 2f, 2f, 6.25f, 2f, 11.5f)
            curveTo(2f, 14.3f, 3.21f, 16.82f, 5.13f, 18.56f)
            moveTo(22f, 22f)
            lineTo(20f, 20f)
        }
    }

    val Settings: ImageVector by lazy {
        brokenIcon("Settings") {
            moveTo(12f, 15f)
            curveTo(13.66f, 15f, 15f, 13.66f, 15f, 12f)
            curveTo(15f, 10.34f, 13.66f, 9f, 12f, 9f)
            curveTo(10.34f, 9f, 9f, 10.34f, 9f, 12f)
            curveTo(9f, 12.66f, 9.21f, 13.27f, 9.57f, 13.77f)
            moveTo(2f, 12.88f)
            verticalLineTo(11.12f)
            curveTo(2f, 10.08f, 2.85f, 9.22f, 3.9f, 9.22f)
            curveTo(5.71f, 9.22f, 6.45f, 7.94f, 5.54f, 6.37f)
            curveTo(5.02f, 5.47f, 5.33f, 4.3f, 6.24f, 3.78f)
            lineTo(7.97f, 2.79f)
            curveTo(8.76f, 2.32f, 9.78f, 2.6f, 10.25f, 3.39f)
            lineTo(10.36f, 3.58f)
            curveTo(11.26f, 5.15f, 12.74f, 5.15f, 13.65f, 3.58f)
            lineTo(13.76f, 3.39f)
            curveTo(14.23f, 2.6f, 15.25f, 2.32f, 16.04f, 2.79f)
            lineTo(17.77f, 3.78f)
            curveTo(18.68f, 4.3f, 18.99f, 5.47f, 18.47f, 6.37f)
            curveTo(17.56f, 7.94f, 18.3f, 9.22f, 20.11f, 9.22f)
            curveTo(21.15f, 9.22f, 22.01f, 10.07f, 22.01f, 11.12f)
            verticalLineTo(12.88f)
            curveTo(22.01f, 13.92f, 21.16f, 14.78f, 20.11f, 14.78f)
            curveTo(18.3f, 14.78f, 17.56f, 16.06f, 18.47f, 17.63f)
            curveTo(18.99f, 18.54f, 18.68f, 19.7f, 17.77f, 20.22f)
            lineTo(16.04f, 21.21f)
            curveTo(15.25f, 21.68f, 14.23f, 21.4f, 13.76f, 20.61f)
            lineTo(13.65f, 20.42f)
            curveTo(12.75f, 18.85f, 11.27f, 18.85f, 10.36f, 20.42f)
            lineTo(10.25f, 20.61f)
            curveTo(9.78f, 21.4f, 8.76f, 21.68f, 7.97f, 21.21f)
            lineTo(6.24f, 20.22f)
            curveTo(5.33f, 19.7f, 5.02f, 18.53f, 5.54f, 17.63f)
            curveTo(6.45f, 16.06f, 5.71f, 14.78f, 3.9f, 14.78f)
        }
    }

    // --- Playback Controls ---
    val Play: ImageVector by lazy {
        brokenIcon("Play") {
            moveTo(4f, 12f)
            verticalLineTo(8.44f)
            curveTo(4f, 4.02f, 7.13f, 2.21f, 10.96f, 4.42f)
            lineTo(14.05f, 6.2f)
            lineTo(17.14f, 7.98f)
            curveTo(20.97f, 10.19f, 20.97f, 13.81f, 17.14f, 16.02f)
            lineTo(14.05f, 17.8f)
            lineTo(10.96f, 19.58f)
            curveTo(7.13f, 21.79f, 4f, 19.98f, 4f, 15.56f)
        }
    }

    val Pause: ImageVector by lazy {
        brokenIcon("Pause") {
            moveTo(10.65f, 19.11f)
            verticalLineTo(4.89f)
            curveTo(10.65f, 3.54f, 10.08f, 3f, 8.64f, 3f)
            horizontalLineTo(5.01f)
            curveTo(3.57f, 3f, 3f, 3.54f, 3f, 4.89f)
            verticalLineTo(19.11f)
            curveTo(3f, 20.46f, 3.57f, 21f, 5.01f, 21f)
            horizontalLineTo(8.64f)
            moveTo(21f, 19.11f)
            verticalLineTo(4.89f)
            curveTo(21f, 3.54f, 20.43f, 3f, 18.99f, 3f)
            horizontalLineTo(15.36f)
            curveTo(13.93f, 3f, 13.35f, 3.54f, 13.35f, 4.89f)
            verticalLineTo(19.11f)
            curveTo(13.35f, 20.46f, 13.92f, 21f, 15.36f, 21f)
            horizontalLineTo(18.99f)
        }
    }

    val Next: ImageVector by lazy {
        brokenIcon("Next") {
            moveTo(3.76f, 7.22f)
            curveTo(3.76f, 5.26f, 5.89f, 4.03f, 7.59f, 5.02f)
            lineTo(11.74f, 7.41f)
            lineTo(15.89f, 9.8f)
            curveTo(17.59f, 10.78f, 17.59f, 13.23f, 15.89f, 14.21f)
            lineTo(11.74f, 16.6f)
            lineTo(7.59f, 18.99f)
            curveTo(5.89f, 19.97f, 3.76f, 18.74f, 3.76f, 16.78f)
            verticalLineTo(11.99f)
            moveTo(20.24f, 18.18f)
            verticalLineTo(5.82f)
        }
    }

    val Previous: ImageVector by lazy {
        brokenIcon("Previous") {
            moveTo(20.24f, 7.22f)
            curveTo(20.24f, 5.26f, 18.11f, 4.03f, 16.41f, 5.02f)
            lineTo(12.26f, 7.41f)
            lineTo(8.11f, 9.8f)
            curveTo(6.41f, 10.78f, 6.41f, 13.23f, 8.11f, 14.21f)
            lineTo(12.26f, 16.6f)
            lineTo(16.41f, 18.99f)
            curveTo(18.11f, 19.97f, 20.24f, 18.74f, 20.24f, 16.78f)
            verticalLineTo(11.99f)
            moveTo(3.76f, 18.18f)
            verticalLineTo(5.82f)
        }
    }

    val Backward10: ImageVector by lazy {
        brokenIcon("Backward10") {
            moveTo(9.54f, 15.92f)
            verticalLineTo(10.58f)
            lineTo(8.04f, 12.25f)
            moveTo(10.02f, 4.47f)
            lineTo(12f, 2f)
            moveTo(4.91f, 7.8f)
            curveTo(3.8f, 9.28f, 3.11f, 11.11f, 3.11f, 13.11f)
            curveTo(3.11f, 18.02f, 7.09f, 22f, 12f, 22f)
            curveTo(16.91f, 22f, 20.89f, 18.02f, 20.89f, 13.11f)
            curveTo(20.89f, 8.2f, 16.91f, 4.22f, 12f, 4.22f)
            curveTo(11.32f, 4.22f, 10.66f, 4.31f, 10.02f, 4.46f)
            moveTo(14f, 10.58f)
            curveTo(15.1f, 10.58f, 16f, 11.48f, 16f, 12.58f)
            verticalLineTo(13.93f)
            curveTo(16f, 15.03f, 15.1f, 15.93f, 14f, 15.93f)
            curveTo(12.9f, 15.93f, 12f, 15.03f, 12f, 13.93f)
            verticalLineTo(12.58f)
            curveTo(12f, 11.48f, 12.9f, 10.58f, 14f, 10.58f)
        }
    }

    val Forward10: ImageVector by lazy {
        brokenIcon("Forward10") {
            moveTo(13.98f, 4.47f)
            lineTo(12f, 2f)
            moveTo(19.09f, 7.8f)
            curveTo(20.2f, 9.28f, 20.89f, 11.11f, 20.89f, 13.11f)
            curveTo(20.89f, 18.02f, 16.91f, 22f, 12f, 22f)
            curveTo(7.09f, 22f, 3.11f, 18.02f, 3.11f, 13.11f)
            curveTo(3.11f, 8.2f, 7.09f, 4.22f, 12f, 4.22f)
            curveTo(12.68f, 4.22f, 13.34f, 4.31f, 13.98f, 4.46f)
            moveTo(9.54f, 15.92f)
            verticalLineTo(10.58f)
            lineTo(8.04f, 12.25f)
            moveTo(14f, 10.58f)
            curveTo(15.1f, 10.58f, 16f, 11.48f, 16f, 12.58f)
            verticalLineTo(13.93f)
            curveTo(16f, 15.03f, 15.1f, 15.93f, 14f, 15.93f)
            curveTo(12.9f, 15.93f, 12f, 15.03f, 12f, 13.93f)
            verticalLineTo(12.58f)
            curveTo(12f, 11.48f, 12.9f, 10.58f, 14f, 10.58f)
        }
    }

    val VolumeHigh: ImageVector by lazy {
        brokenIcon("VolumeHigh") {
            moveTo(2f, 14f)
            curveTo(2f, 16f, 3f, 17f, 5f, 17f)
            horizontalLineTo(6.43f)
            curveTo(6.8f, 17f, 7.17f, 17.11f, 7.49f, 17.3f)
            lineTo(10.41f, 19.13f)
            curveTo(12.93f, 20.71f, 15f, 19.56f, 15f, 16.59f)
            verticalLineTo(7.41f)
            curveTo(15f, 4.43f, 12.93f, 3.29f, 10.41f, 4.87f)
            lineTo(7.49f, 6.7f)
            curveTo(7.17f, 6.89f, 6.8f, 7f, 6.43f, 7f)
            horizontalLineTo(5f)
            curveTo(3f, 7f, 2f, 8f, 2f, 10f)
            moveTo(18f, 8f)
            curveTo(19.78f, 10.37f, 19.78f, 13.63f, 18f, 16f)
            moveTo(19.83f, 5.5f)
            curveTo(22.72f, 9.35f, 22.72f, 14.65f, 19.83f, 18.5f)
        }
    }

    val VolumeSlash: ImageVector by lazy {
        brokenIcon("VolumeSlash") {
            moveTo(15f, 8.37f)
            verticalLineTo(7.41f)
            curveTo(15f, 4.43f, 12.93f, 3.29f, 10.41f, 4.87f)
            lineTo(7.49f, 6.7f)
            curveTo(7.17f, 6.89f, 6.8f, 7f, 6.43f, 7f)
            horizontalLineTo(5f)
            curveTo(3f, 7f, 2f, 8f, 2f, 10f)
            verticalLineTo(14f)
            curveTo(2f, 16f, 3f, 17f, 5f, 17f)
            horizontalLineTo(7f)
            moveTo(10.41f, 19.13f)
            curveTo(12.93f, 20.71f, 15f, 19.56f, 15f, 16.59f)
            verticalLineTo(12.95f)
            moveTo(18.81f, 9.42f)
            curveTo(19.71f, 11.57f, 19.44f, 14.08f, 18f, 16f)
            moveTo(22f, 2f)
            lineTo(2f, 22f)
        }
    }

    val Brightness: ImageVector by lazy {
        brokenIcon("Brightness") {
            moveTo(12f, 8f)
            verticalLineTo(16f)
            curveTo(14.21f, 16f, 16f, 14.21f, 16f, 12f)
            curveTo(16f, 9.79f, 14.21f, 8f, 12f, 8f)
            moveTo(12f, 3f)
            verticalLineTo(5f)
            moveTo(12f, 19f)
            verticalLineTo(21f)
            moveTo(4.93f, 4.93f)
            lineTo(6.34f, 6.34f)
            moveTo(17.66f, 17.66f)
            lineTo(19.07f, 19.07f)
            moveTo(3f, 12f)
            horizontalLineTo(5f)
            moveTo(19f, 12f)
            horizontalLineTo(21f)
            moveTo(6.34f, 17.66f)
            lineTo(4.93f, 19.07f)
            moveTo(19.07f, 4.93f)
            lineTo(17.66f, 6.34f)
        }
    }

    val Maximize: ImageVector by lazy {
        brokenIcon("Maximize") {
            moveTo(21f, 9f)
            verticalLineTo(3f)
            horizontalLineTo(15f)
            moveTo(3f, 15f)
            verticalLineTo(21f)
            horizontalLineTo(9f)
            moveTo(21f, 3f)
            lineTo(13.5f, 10.5f)
            moveTo(10.5f, 13.5f)
            lineTo(3f, 21f)
        }
    }

    val Minimize: ImageVector by lazy {
        brokenIcon("Minimize") {
            moveTo(13f, 11f)
            lineTo(21f, 3f)
            moveTo(13f, 11f)
            horizontalLineTo(18f)
            moveTo(13f, 11f)
            verticalLineTo(6f)
            moveTo(11f, 13f)
            lineTo(3f, 21f)
            moveTo(11f, 13f)
            horizontalLineTo(6f)
            moveTo(11f, 13f)
            verticalLineTo(18f)
        }
    }

    val Pip: ImageVector by lazy {
        brokenIcon("Pip") {
            moveTo(2f, 9f)
            curveTo(2f, 4f, 4f, 2f, 9f, 2f)
            horizontalLineTo(15f)
            curveTo(20f, 2f, 22f, 4f, 22f, 9f)
            verticalLineTo(15f)
            curveTo(22f, 20f, 20f, 22f, 15f, 22f)
            horizontalLineTo(9f)
            curveTo(4f, 22f, 2f, 20f, 2f, 15f)
            verticalLineTo(13f)
            moveTo(12f, 14f)
            horizontalLineTo(17f)
            curveTo(18.1f, 14f, 19f, 14.9f, 19f, 16f)
            verticalLineTo(18f)
            curveTo(19f, 19.1f, 18.1f, 20f, 17f, 20f)
            horizontalLineTo(12f)
            curveTo(10.9f, 20f, 10f, 19.1f, 10f, 18f)
            verticalLineTo(16f)
        }
    }

    val Headphone: ImageVector by lazy {
        brokenIcon("Headphone") {
            moveTo(2f, 14f)
            verticalLineTo(12.22f)
            curveTo(2f, 6.57f, 6.48f, 2f, 12f, 2f)
            curveTo(17.52f, 2f, 22f, 6.57f, 22f, 12.22f)
            verticalLineTo(15.55f)
            curveTo(22f, 17.55f, 20.5f, 19f, 18.5f, 19f)
            curveTo(17f, 19f, 16f, 18f, 16f, 16.5f)
            verticalLineTo(14.5f)
            curveTo(16f, 13f, 17f, 12f, 18.5f, 12f)
            curveTo(19.5f, 12f, 20.5f, 12.5f, 21f, 13.5f)
            moveTo(2f, 15.55f)
            curveTo(2f, 17.55f, 3.5f, 19f, 5.5f, 19f)
            curveTo(7f, 19f, 8f, 18f, 8f, 16.5f)
            verticalLineTo(14.5f)
            curveTo(8f, 13f, 7f, 12f, 5.5f, 12f)
            curveTo(4.5f, 12f, 3.5f, 12.5f, 3f, 13.5f)
        }
    }

    val Speedometer: ImageVector by lazy {
        brokenIcon("Speedometer") {
            moveTo(19.14f, 19.5f)
            curveTo(20.91f, 17.7f, 22f, 15.23f, 22f, 12.5f)
            curveTo(22f, 6.98f, 17.52f, 2.5f, 12f, 2.5f)
            curveTo(6.48f, 2.5f, 2f, 6.98f, 2f, 12.5f)
            curveTo(2f, 15.23f, 3.09f, 17.7f, 4.86f, 19.5f)
            moveTo(12f, 15.5f)
            curveTo(13.1f, 15.5f, 14f, 14.6f, 14f, 13.5f)
            curveTo(14f, 12.4f, 13.1f, 11.5f, 12f, 11.5f)
            curveTo(10.9f, 11.5f, 10f, 12.4f, 10f, 13.5f)
            moveTo(13.5f, 12f)
            lineTo(17f, 8.5f)
        }
    }

    val Subtitle: ImageVector by lazy {
        brokenIcon("Subtitle") {
            moveTo(2f, 12.97f)
            verticalLineTo(15f)
            curveTo(2f, 20f, 4f, 22f, 9f, 22f)
            horizontalLineTo(15f)
            curveTo(20f, 22f, 22f, 20f, 22f, 15f)
            verticalLineTo(9f)
            curveTo(22f, 4f, 20f, 2f, 15f, 2f)
            horizontalLineTo(9f)
            curveTo(4f, 2f, 2f, 4f, 2f, 9f)
            moveTo(17.5f, 17.08f)
            horizontalLineTo(15.65f)
            moveTo(12.97f, 17.08f)
            horizontalLineTo(6.5f)
            moveTo(17.5f, 13.32f)
            horizontalLineTo(11.97f)
            moveTo(9.27f, 13.32f)
            horizontalLineTo(6.5f)
        }
    }

    val MusicNote: ImageVector by lazy {
        brokenIcon("MusicNote") {
            moveTo(6.28f, 22f)
            curveTo(7.99f, 22f, 9.38f, 20.61f, 9.38f, 18.9f)
            curveTo(9.38f, 17.19f, 7.99f, 15.8f, 6.28f, 15.8f)
            curveTo(4.57f, 15.8f, 3.18f, 17.19f, 3.18f, 18.9f)
            moveTo(9.38f, 18.9f)
            verticalLineTo(6.68f)
            curveTo(9.38f, 5.14f, 10.37f, 4.46f, 11.83f, 4.06f)
            lineTo(17.87f, 2.41f)
            curveTo(19.63f, 1.93f, 20.82f, 2.75f, 20.82f, 4.58f)
            verticalLineTo(16.84f)
            moveTo(17.72f, 19.94f)
            curveTo(19.43f, 19.94f, 20.82f, 18.55f, 20.82f, 16.84f)
            curveTo(20.82f, 15.13f, 19.43f, 13.74f, 17.72f, 13.74f)
            curveTo(16.01f, 13.74f, 14.62f, 15.13f, 14.62f, 16.84f)
            moveTo(9.38f, 9.52f)
            lineTo(20.82f, 6.4f)
        }
    }

    val Layer: ImageVector by lazy {
        brokenIcon("Layer") {
            moveTo(13.01f, 2.92f)
            lineTo(18.91f, 5.54f)
            curveTo(20.61f, 6.29f, 20.61f, 7.53f, 18.91f, 8.28f)
            lineTo(13.01f, 10.9f)
            curveTo(12.34f, 11.2f, 11.24f, 11.2f, 10.57f, 10.9f)
            lineTo(4.67f, 8.28f)
            curveTo(2.97f, 7.53f, 2.97f, 6.29f, 4.67f, 5.54f)
            lineTo(8.18f, 3.98f)
            moveTo(3f, 11f)
            curveTo(3f, 11.84f, 3.63f, 12.81f, 4.4f, 13.15f)
            lineTo(11.19f, 16.17f)
            curveTo(11.71f, 16.4f, 12.3f, 16.4f, 12.81f, 16.17f)
            lineTo(19.6f, 13.15f)
            curveTo(20.37f, 12.81f, 21f, 11.84f, 21f, 11f)
            moveTo(3f, 16f)
            curveTo(3f, 16.93f, 3.55f, 17.77f, 4.4f, 18.15f)
            lineTo(11.19f, 21.17f)
            curveTo(11.71f, 21.4f, 12.3f, 21.4f, 12.81f, 21.17f)
            lineTo(19.6f, 18.15f)
            curveTo(20.45f, 17.77f, 21f, 16.93f, 21f, 16f)
        }
    }

    val Clock: ImageVector by lazy {
        brokenIcon("Clock") {
            moveTo(15.71f, 15.18f)
            lineTo(12.61f, 13.33f)
            curveTo(12.07f, 13.01f, 11.63f, 12.24f, 11.63f, 11.61f)
            verticalLineTo(7.51f)
            moveTo(4f, 6f)
            curveTo(2.75f, 7.67f, 2f, 9.75f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            curveTo(10.57f, 2f, 9.2f, 2.3f, 7.97f, 2.85f)
        }
    }

    val Repeat: ImageVector by lazy {
        brokenIcon("Repeat") {
            moveTo(3.58f, 5.16f)
            horizontalLineTo(17.42f)
            curveTo(19.08f, 5.16f, 20.42f, 6.5f, 20.42f, 8.16f)
            verticalLineTo(11.48f)
            moveTo(6.74f, 2f)
            lineTo(3.58f, 5.16f)
            lineTo(6.74f, 8.32f)
            moveTo(20.42f, 18.84f)
            horizontalLineTo(6.58f)
            curveTo(4.92f, 18.84f, 3.58f, 17.5f, 3.58f, 15.84f)
            verticalLineTo(12.52f)
            moveTo(17.26f, 22f)
            lineTo(20.42f, 18.84f)
            lineTo(17.26f, 15.68f)
        }
    }

    val RepeatOne: ImageVector by lazy {
        brokenIcon("RepeatOne") {
            moveTo(3.58f, 5.16f)
            horizontalLineTo(17.42f)
            curveTo(19.08f, 5.16f, 20.42f, 6.5f, 20.42f, 8.16f)
            verticalLineTo(11.48f)
            moveTo(6.74f, 2f)
            lineTo(3.58f, 5.16f)
            lineTo(6.74f, 8.32f)
            moveTo(20.42f, 18.84f)
            horizontalLineTo(6.58f)
            curveTo(4.92f, 18.84f, 3.58f, 17.5f, 3.58f, 15.84f)
            verticalLineTo(12.52f)
            moveTo(17.26f, 22f)
            lineTo(20.42f, 18.84f)
            lineTo(17.26f, 15.68f)
            moveTo(12.25f, 14.67f)
            verticalLineTo(9.33f)
            lineTo(10.75f, 10.67f)
        }
    }

    val Shuffle: ImageVector by lazy {
        brokenIcon("Shuffle") {
            moveTo(3f, 17.98f)
            lineTo(5.55f, 17.99f)
            curveTo(6.46f, 17.99f, 7.31f, 17.54f, 7.81f, 16.79f)
            lineTo(14.2f, 7.21f)
            curveTo(14.7f, 6.46f, 15.55f, 6.01f, 16.45f, 6.01f)
            lineTo(21.01f, 6.03f)
            moveTo(19f, 19.98f)
            lineTo(21f, 17.98f)
            moveTo(8.89f, 8.62f)
            lineTo(7.81f, 7.12f)
            curveTo(7.3f, 6.41f, 6.48f, 5.99f, 5.61f, 6f)
            lineTo(3f, 6.01f)
            moveTo(12.97f, 15.38f)
            lineTo(14.19f, 16.95f)
            curveTo(14.7f, 17.61f, 15.48f, 17.99f, 16.31f, 17.99f)
            lineTo(21.01f, 17.97f)
            moveTo(21f, 6.02f)
            lineTo(19f, 4.02f)
        }
    }

    // --- Actions & Chevrons ---
    val ArrowLeft: ImageVector by lazy {
        brokenIcon("ArrowLeft") {
            moveTo(9.57f, 5.93f)
            lineTo(3.5f, 12f)
            lineTo(9.57f, 18.07f)
            moveTo(20.5f, 12f)
            horizontalLineTo(12f)
            moveTo(8f, 12f)
            horizontalLineTo(3.67f)
        }
    }

    val ArrowRight: ImageVector by lazy {
        brokenIcon("ArrowRight") {
            moveTo(14.43f, 5.93f)
            lineTo(20.5f, 12f)
            lineTo(14.43f, 18.07f)
            moveTo(3.5f, 12f)
            horizontalLineTo(12f)
            moveTo(16f, 12f)
            horizontalLineTo(20.33f)
        }
    }

    val ArrowDown: ImageVector by lazy {
        brokenIcon("ArrowDown") {
            moveTo(19.92f, 8.95f)
            lineTo(13.4f, 15.47f)
            curveTo(12.63f, 16.24f, 11.37f, 16.24f, 10.6f, 15.47f)
            lineTo(4.08f, 8.95f)
        }
    }

    val ArrowUp: ImageVector by lazy {
        brokenIcon("ArrowUp") {
            moveTo(19.92f, 15.05f)
            lineTo(13.4f, 8.53f)
            curveTo(12.63f, 7.76f, 11.37f, 7.76f, 10.6f, 8.53f)
            lineTo(4.08f, 15.05f)
        }
    }

    val More: ImageVector by lazy {
        brokenIcon("More") {
            moveTo(12f, 6.5f)
            curveTo(12.83f, 6.5f, 13.5f, 5.83f, 13.5f, 5f)
            curveTo(13.5f, 4.17f, 12.83f, 3.5f, 12f, 3.5f)
            curveTo(11.17f, 3.5f, 10.5f, 4.17f, 10.5f, 5f)
            moveTo(12f, 13.5f)
            curveTo(12.83f, 13.5f, 13.5f, 12.83f, 13.5f, 12f)
            curveTo(13.5f, 11.17f, 12.83f, 10.5f, 12f, 10.5f)
            curveTo(11.17f, 10.5f, 10.5f, 11.17f, 10.5f, 12f)
            moveTo(12f, 20.5f)
            curveTo(12.83f, 20.5f, 13.5f, 19.83f, 13.5f, 19f)
            curveTo(13.5f, 18.17f, 12.83f, 17.5f, 12f, 17.5f)
            curveTo(11.17f, 17.5f, 10.5f, 18.17f, 10.5f, 19f)
        }
    }

    val Add: ImageVector by lazy {
        brokenIcon("Add") {
            moveTo(12f, 18f)
            verticalLineTo(6f)
            moveTo(16f, 12f)
            horizontalLineTo(18f)
            moveTo(6f, 12f)
            horizontalLineTo(12f)
        }
    }

    val CloseCircle: ImageVector by lazy {
        brokenIcon("CloseCircle") {
            moveTo(13.99f, 10.01f)
            lineTo(14.83f, 9.17f)
            moveTo(9.17f, 14.83f)
            lineTo(11.92f, 12.08f)
            moveTo(14.83f, 14.83f)
            lineTo(9.17f, 9.17f)
            moveTo(4f, 6f)
            curveTo(2.75f, 7.67f, 2f, 9.75f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            curveTo(10.57f, 2f, 9.2f, 2.3f, 7.97f, 2.85f)
        }
    }

    val Close: ImageVector by lazy {
        brokenIcon("Close") {
            moveTo(18f, 6f)
            lineTo(14f, 10f)
            moveTo(6f, 18f)
            lineTo(11f, 13f)
            moveTo(18f, 18f)
            lineTo(6f, 6f)
        }
    }

    val TickCircle: ImageVector by lazy {
        brokenIcon("TickCircle") {
            moveTo(4f, 6f)
            curveTo(2.75f, 7.67f, 2f, 9.75f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            curveTo(10.57f, 2f, 9.2f, 2.3f, 7.97f, 2.85f)
            moveTo(15f, 10.38f)
            lineTo(16.12f, 9.25f)
            moveTo(7.88f, 12f)
            lineTo(10.62f, 14.75f)
            lineTo(13.17f, 12.21f)
        }
    }

    val Trash: ImageVector by lazy {
        brokenIcon("Trash") {
            moveTo(21f, 5.98f)
            curveTo(17.67f, 5.65f, 14.32f, 5.48f, 10.98f, 5.48f)
            curveTo(9f, 5.48f, 7.02f, 5.58f, 5.04f, 5.78f)
            lineTo(3f, 5.98f)
            moveTo(8.5f, 4.97f)
            lineTo(8.72f, 3.66f)
            curveTo(8.88f, 2.71f, 9f, 2f, 10.69f, 2f)
            horizontalLineTo(13.31f)
            curveTo(15f, 2f, 15.13f, 2.75f, 15.28f, 3.67f)
            lineTo(15.5f, 4.97f)
            moveTo(18.85f, 9.14f)
            lineTo(18.2f, 19.21f)
            curveTo(18.09f, 20.78f, 18f, 22f, 15.21f, 22f)
            horizontalLineTo(8.79f)
            curveTo(6f, 22f, 5.91f, 20.78f, 5.8f, 19.21f)
            lineTo(5.15f, 9.14f)
            moveTo(10.33f, 16.5f)
            horizontalLineTo(13.66f)
            moveTo(9.5f, 12.5f)
            horizontalLineTo(14.5f)
        }
    }

    val Edit: ImageVector by lazy {
        brokenIcon("Edit") {
            moveTo(13.26f, 3.6f)
            lineTo(5.05f, 12.29f)
            curveTo(4.74f, 12.62f, 4.44f, 13.27f, 4.38f, 13.72f)
            lineTo(4.01f, 16.96f)
            curveTo(3.88f, 18.13f, 4.72f, 18.93f, 5.88f, 18.73f)
            lineTo(9.1f, 18.18f)
            curveTo(9.55f, 18.1f, 10.18f, 17.77f, 10.49f, 17.43f)
            lineTo(18.7f, 8.74f)
            curveTo(20.12f, 7.24f, 20.76f, 5.53f, 18.55f, 3.44f)
            curveTo(16.35f, 1.37f, 14.68f, 2.1f, 13.26f, 3.6f)
            moveTo(11.89f, 5.05f)
            curveTo(12.32f, 7.81f, 14.56f, 9.92f, 17.34f, 10.2f)
            moveTo(3f, 22f)
            horizontalLineTo(14f)
            moveTo(18f, 22f)
            horizontalLineTo(21f)
        }
    }

    val Copy: ImageVector by lazy {
        brokenIcon("Copy") {
            moveTo(16f, 12.9f)
            verticalLineTo(17.1f)
            curveTo(16f, 20.6f, 14.6f, 22f, 11.1f, 22f)
            horizontalLineTo(6.9f)
            curveTo(3.4f, 22f, 2f, 20.6f, 2f, 17.1f)
            verticalLineTo(12.9f)
            curveTo(2f, 9.4f, 3.4f, 8f, 6.9f, 8f)
            horizontalLineTo(11.1f)
            moveTo(22f, 11.1f)
            curveTo(22f, 14.6f, 20.6f, 16f, 17.1f, 16f)
            horizontalLineTo(16f)
            verticalLineTo(12.9f)
            curveTo(16f, 9.4f, 14.6f, 8f, 11.1f, 8f)
            horizontalLineTo(8f)
            verticalLineTo(6.9f)
            curveTo(8f, 3.4f, 9.4f, 2f, 12.9f, 2f)
            horizontalLineTo(17.1f)
            curveTo(20.6f, 2f, 22f, 3.4f, 22f, 6.9f)
        }
    }

    val Share: ImageVector by lazy {
        brokenIcon("Share") {
            moveTo(16.96f, 6.17f)
            curveTo(18.96f, 7.56f, 20.34f, 9.77f, 20.62f, 12.32f)
            moveTo(3.49f, 12.37f)
            curveTo(3.75f, 9.83f, 5.11f, 7.62f, 7.09f, 6.22f)
            moveTo(8.19f, 20.94f)
            curveTo(9.35f, 21.41f, 10.62f, 21.67f, 11.96f, 21.67f)
            curveTo(13.24f, 21.67f, 14.47f, 21.43f, 15.59f, 20.99f)
            moveTo(14.84f, 5.1f)
            curveTo(14.84f, 6.66f, 13.58f, 7.93f, 12.02f, 7.93f)
            curveTo(10.46f, 7.93f, 9.2f, 6.66f, 9.2f, 5.1f)
            curveTo(9.2f, 3.54f, 10.46f, 2.27f, 12.02f, 2.27f)
            moveTo(7.66f, 17.5f)
            curveTo(7.66f, 19.06f, 6.4f, 20.33f, 4.84f, 20.33f)
            curveTo(3.28f, 20.33f, 2.02f, 19.06f, 2.02f, 17.5f)
            curveTo(2.02f, 15.94f, 3.28f, 14.67f, 4.84f, 14.67f)
            moveTo(21.98f, 17.5f)
            curveTo(21.98f, 19.06f, 20.72f, 20.33f, 19.16f, 20.33f)
            curveTo(17.6f, 20.33f, 16.34f, 19.06f, 16.34f, 17.5f)
            curveTo(16.34f, 15.94f, 17.6f, 14.67f, 19.16f, 14.67f)
        }
    }

    val Export: ImageVector by lazy {
        brokenIcon("Export") {
            moveTo(13f, 11f)
            lineTo(21.2f, 2.8f)
            moveTo(22f, 6.8f)
            verticalLineTo(2f)
            horizontalLineTo(17.2f)
            moveTo(11f, 2f)
            horizontalLineTo(9f)
            curveTo(4f, 2f, 2f, 4f, 2f, 9f)
            verticalLineTo(15f)
            curveTo(2f, 20f, 4f, 22f, 9f, 22f)
            horizontalLineTo(15f)
            curveTo(20f, 22f, 22f, 20f, 22f, 15f)
            verticalLineTo(13f)
        }
    }

    val Import: ImageVector by lazy {
        brokenIcon("Import") {
            moveTo(22f, 2f)
            lineTo(13.8f, 10.2f)
            moveTo(13f, 6.17f)
            verticalLineTo(11f)
            horizontalLineTo(17.83f)
            moveTo(11f, 2f)
            horizontalLineTo(9f)
            curveTo(4f, 2f, 2f, 4f, 2f, 9f)
            verticalLineTo(15f)
            curveTo(2f, 20f, 4f, 22f, 9f, 22f)
            horizontalLineTo(15f)
            curveTo(20f, 22f, 22f, 20f, 22f, 15f)
            verticalLineTo(13f)
        }
    }

    val Refresh: ImageVector by lazy {
        brokenIcon("Refresh") {
            moveTo(14.55f, 21.67f)
            curveTo(18.84f, 20.54f, 22f, 16.64f, 22f, 12f)
            curveTo(22f, 6.48f, 17.56f, 2f, 12f, 2f)
            curveTo(5.33f, 2f, 2f, 7.56f, 2f, 7.56f)
            moveTo(2f, 7.56f)
            verticalLineTo(3f)
            moveTo(2f, 7.56f)
            horizontalLineTo(6.44f)
            moveTo(2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
        }
    }

    val Pin: ImageVector by lazy {
        brokenIcon("Pin") {
            moveTo(17f, 4.5f)
            lineTo(19.5f, 7f)
            lineTo(15.5f, 11f)
            lineTo(16f, 15f)
            lineTo(13.5f, 17.5f)
            lineTo(6.5f, 10.5f)
            lineTo(9f, 8f)
            lineTo(13f, 8.5f)
            lineTo(15.5f, 6f)
            moveTo(10f, 14f)
            lineTo(4f, 20f)
        }
    }

    val Sort: ImageVector by lazy {
        brokenIcon("Sort") {
            moveTo(10f, 7f)
            horizontalLineTo(21f)
            moveTo(3f, 7f)
            horizontalLineTo(6f)
            moveTo(6f, 12f)
            horizontalLineTo(18f)
            moveTo(10f, 17f)
            horizontalLineTo(14f)
        }
    }

    val Filter: ImageVector by lazy {
        brokenIcon("Filter") {
            moveTo(5.4f, 2.1f)
            horizontalLineTo(18.6f)
            curveTo(19.7f, 2.1f, 20.6f, 3f, 20.6f, 4.1f)
            verticalLineTo(6.3f)
            curveTo(20.6f, 7.1f, 20.1f, 8.1f, 19.6f, 8.6f)
            lineTo(15.3f, 12.4f)
            curveTo(14.7f, 12.9f, 14.3f, 13.9f, 14.3f, 14.7f)
            verticalLineTo(19f)
            curveTo(14.3f, 19.6f, 13.9f, 20.4f, 13.4f, 20.7f)
            lineTo(12f, 21.6f)
            curveTo(10.7f, 22.4f, 8.9f, 21.5f, 8.9f, 19.9f)
            verticalLineTo(14.6f)
            curveTo(8.9f, 13.9f, 8.5f, 13f, 8.1f, 12.5f)
            lineTo(4.3f, 8.5f)
            curveTo(3.8f, 8f, 3.4f, 7.1f, 3.4f, 6.5f)
            verticalLineTo(4.2f)
            curveTo(3.4f, 3f, 4.3f, 2.1f, 5.4f, 2.1f)
        }
    }

    val DragHandle: ImageVector by lazy {
        brokenIcon("DragHandle") {
            moveTo(9.01f, 20.5f)
            lineTo(3.99f, 15.49f)
            moveTo(9.01f, 3.5f)
            verticalLineTo(13.5f)
            moveTo(9.01f, 17.5f)
            verticalLineTo(20.5f)
            moveTo(14.99f, 3.5f)
            lineTo(20.01f, 8.51f)
            moveTo(14.99f, 20.5f)
            verticalLineTo(10.5f)
            moveTo(14.99f, 6.5f)
            verticalLineTo(3.5f)
        }
    }

    val Like: ImageVector by lazy {
        brokenIcon("Like") {
            moveTo(7.48f, 18.35f)
            lineTo(10.58f, 20.75f)
            curveTo(10.98f, 21.15f, 11.88f, 21.35f, 12.48f, 21.35f)
            horizontalLineTo(16.28f)
            curveTo(17.48f, 21.35f, 18.78f, 20.45f, 19.08f, 19.25f)
            lineTo(21.48f, 11.95f)
            curveTo(21.98f, 10.55f, 21.08f, 9.35f, 19.58f, 9.35f)
            horizontalLineTo(15.58f)
            curveTo(14.98f, 9.35f, 14.48f, 8.85f, 14.58f, 8.15f)
            lineTo(15.08f, 4.95f)
            curveTo(15.28f, 4.05f, 14.68f, 3.05f, 13.78f, 2.75f)
            curveTo(12.98f, 2.45f, 11.98f, 2.85f, 11.58f, 3.45f)
            lineTo(7.48f, 9.55f)
            moveTo(2.38f, 18.35f)
            verticalLineTo(8.55f)
            curveTo(2.38f, 7.15f, 2.98f, 6.65f, 4.38f, 6.65f)
            horizontalLineTo(5.38f)
            curveTo(6.78f, 6.65f, 7.38f, 7.15f, 7.38f, 8.55f)
            verticalLineTo(18.35f)
            curveTo(7.38f, 19.75f, 6.78f, 20.25f, 5.38f, 20.25f)
        }
    }

    val Dislike: ImageVector by lazy {
        brokenIcon("Dislike") {
            moveTo(16.52f, 5.65f)
            lineTo(13.42f, 3.25f)
            curveTo(13.02f, 2.85f, 12.12f, 2.65f, 11.52f, 2.65f)
            horizontalLineTo(7.72f)
            curveTo(6.52f, 2.65f, 5.22f, 3.55f, 4.92f, 4.75f)
            lineTo(2.52f, 12.05f)
            curveTo(2.02f, 13.45f, 2.92f, 14.65f, 4.42f, 14.65f)
            horizontalLineTo(8.42f)
            curveTo(9.02f, 14.65f, 9.52f, 15.15f, 9.42f, 15.85f)
            lineTo(8.92f, 19.05f)
            curveTo(8.72f, 19.95f, 9.32f, 20.95f, 10.22f, 21.25f)
            curveTo(11.02f, 21.55f, 12.02f, 21.15f, 12.42f, 20.55f)
            lineTo(16.52f, 14.45f)
            moveTo(21.62f, 5.65f)
            verticalLineTo(15.45f)
            curveTo(21.62f, 16.85f, 21.02f, 17.35f, 19.62f, 17.35f)
            horizontalLineTo(18.62f)
            curveTo(17.22f, 17.35f, 16.62f, 16.85f, 16.62f, 15.45f)
            verticalLineTo(5.65f)
            curveTo(16.62f, 4.25f, 17.22f, 3.75f, 18.62f, 3.75f)
        }
    }

    val Comment: ImageVector by lazy {
        brokenIcon("Comment") {
            moveTo(2f, 12.97f)
            verticalLineTo(16f)
            curveTo(2f, 19f, 4f, 21f, 7f, 21f)
            horizontalLineTo(17f)
            curveTo(20f, 21f, 22f, 19f, 22f, 16f)
            verticalLineTo(8f)
            curveTo(22f, 5f, 20f, 3f, 17f, 3f)
            horizontalLineTo(7f)
            curveTo(4f, 3f, 2f, 5f, 2f, 8f)
            moveTo(7f, 9.5f)
            horizontalLineTo(17f)
            moveTo(7f, 14.5f)
            horizontalLineTo(13f)
        }
    }

    val Description: ImageVector by lazy {
        brokenIcon("Description") {
            moveTo(22f, 10f)
            verticalLineTo(15f)
            curveTo(22f, 20f, 20f, 22f, 15f, 22f)
            horizontalLineTo(9f)
            curveTo(4f, 22f, 2f, 20f, 2f, 15f)
            verticalLineTo(9f)
            curveTo(2f, 4f, 4f, 2f, 9f, 2f)
            horizontalLineTo(14f)
            moveTo(22f, 10f)
            horizontalLineTo(18f)
            curveTo(15f, 10f, 14f, 9f, 14f, 6f)
            verticalLineTo(2f)
            moveTo(7f, 13f)
            horizontalLineTo(13f)
            moveTo(7f, 17f)
            horizontalLineTo(11f)
        }
    }

    // --- Status & Utility ---
    val WifiSlash: ImageVector by lazy {
        brokenIcon("WifiSlash") {
            moveTo(2f, 9.96f)
            curveTo(4.71f, 7.62f, 8.21f, 6.22f, 12.04f, 6.22f)
            curveTo(13.6f, 6.22f, 15.1f, 6.46f, 16.51f, 6.91f)
            moveTo(6.8f, 15.49f)
            curveTo(8.3f, 14.42f, 10.09f, 13.79f, 12f, 13.79f)
            curveTo(13.91f, 13.79f, 15.7f, 14.42f, 17.2f, 15.49f)
            moveTo(9.4f, 19.15f)
            curveTo(10.2f, 18.67f, 11.08f, 18.41f, 12f, 18.41f)
            curveTo(12.92f, 18.41f, 13.8f, 18.67f, 14.6f, 19.15f)
            moveTo(22f, 2f)
            lineTo(2f, 22f)
        }
    }

    val FlashCache: ImageVector by lazy {
        brokenIcon("FlashCache") {
            moveTo(10.07f, 2.82f)
            lineTo(4.97f, 11.32f)
            curveTo(4.12f, 12.74f, 4.94f, 14.53f, 6.59f, 14.53f)
            horizontalLineTo(10.67f)
            verticalLineTo(20.6f)
            curveTo(10.67f, 21.84f, 12.24f, 22.38f, 13.02f, 21.41f)
            lineTo(18.92f, 12.91f)
            curveTo(19.78f, 11.49f, 18.96f, 9.7f, 17.3f, 9.7f)
            horizontalLineTo(13.33f)
            verticalLineTo(4.2f)
        }
    }

    val ShieldTick: ImageVector by lazy {
        brokenIcon("ShieldTick") {
            moveTo(10.49f, 2.23f)
            lineTo(5.5f, 4.11f)
            curveTo(4.35f, 4.54f, 3.41f, 5.9f, 3.41f, 7.12f)
            verticalLineTo(14.55f)
            curveTo(3.41f, 15.73f, 4.19f, 17.28f, 5.14f, 17.99f)
            lineTo(9.44f, 21.2f)
            curveTo(10.85f, 22.26f, 13.17f, 22.26f, 14.58f, 21.2f)
            lineTo(18.88f, 17.99f)
            curveTo(19.83f, 17.28f, 20.61f, 15.73f, 20.61f, 14.55f)
            verticalLineTo(7.12f)
            curveTo(20.61f, 5.89f, 19.67f, 4.53f, 18.52f, 4.1f)
            lineTo(13.53f, 2.23f)
            moveTo(9.05f, 11.87f)
            lineTo(10.66f, 13.48f)
            lineTo(14.96f, 9.18f)
        }
    }

    val Folder: ImageVector by lazy {
        brokenIcon("Folder") {
            moveTo(22f, 11f)
            verticalLineTo(17f)
            curveTo(22f, 21f, 21f, 22f, 17f, 22f)
            horizontalLineTo(7f)
            curveTo(3f, 22f, 2f, 21f, 2f, 17f)
            verticalLineTo(7f)
            curveTo(2f, 3f, 3f, 2f, 7f, 2f)
            horizontalLineTo(8.5f)
            curveTo(10f, 2f, 10.33f, 2.44f, 10.9f, 3.2f)
            lineTo(12.4f, 5.2f)
            curveTo(12.78f, 5.7f, 13f, 6f, 14f, 6f)
            horizontalLineTo(17f)
            curveTo(21f, 6f, 22f, 7f, 22f, 11f)
        }
    }

    val User: ImageVector by lazy {
        brokenIcon("User") {
            moveTo(12f, 12f)
            curveTo(14.76f, 12f, 17f, 9.76f, 17f, 7f)
            curveTo(17f, 4.24f, 14.76f, 2f, 12f, 2f)
            curveTo(9.24f, 2f, 7f, 4.24f, 7f, 7f)
            moveTo(20.59f, 22f)
            curveTo(20.59f, 18.13f, 16.74f, 15f, 12f, 15f)
            curveTo(7.26f, 15f, 3.41f, 18.13f, 3.41f, 22f)
        }
    }

    val Notification: ImageVector by lazy {
        brokenIcon("Notification") {
            moveTo(12.02f, 2.91f)
            curveTo(8.71f, 2.91f, 6.02f, 5.6f, 6.02f, 8.91f)
            verticalLineTo(11.8f)
            curveTo(6.02f, 12.41f, 5.76f, 13.34f, 5.45f, 13.86f)
            lineTo(4.3f, 15.77f)
            curveTo(3.59f, 16.95f, 4.08f, 18.26f, 5.38f, 18.7f)
            curveTo(9.69f, 20.14f, 14.34f, 20.14f, 18.65f, 18.7f)
            curveTo(19.86f, 18.3f, 20.39f, 16.87f, 19.73f, 15.77f)
            lineTo(18.58f, 13.86f)
            curveTo(18.28f, 13.34f, 18.02f, 12.41f, 18.02f, 11.8f)
            verticalLineTo(8.91f)
            curveTo(18.02f, 6.81f, 16.93f, 4.96f, 15.29f, 3.89f)
            moveTo(15.02f, 19.06f)
            curveTo(15.02f, 20.71f, 13.67f, 22.06f, 12.02f, 22.06f)
            curveTo(11.2f, 22.06f, 10.44f, 21.72f, 9.9f, 21.18f)
        }
    }

    val Bookmark: ImageVector by lazy {
        brokenIcon("Bookmark") {
            moveTo(16.82f, 2f)
            horizontalLineTo(7.18f)
            curveTo(5.05f, 2f, 3.32f, 3.74f, 3.32f, 5.86f)
            verticalLineTo(19.95f)
            curveTo(3.32f, 21.75f, 4.61f, 22.51f, 6.19f, 21.64f)
            lineTo(11.07f, 18.93f)
            curveTo(11.59f, 18.64f, 12.43f, 18.64f, 12.94f, 18.93f)
            lineTo(17.82f, 21.64f)
            curveTo(19.4f, 22.52f, 20.69f, 21.76f, 20.69f, 19.95f)
            verticalLineTo(12f)
            moveTo(20.69f, 8.5f)
            verticalLineTo(5.86f)
            curveTo(20.69f, 4.46f, 19.93f, 3.23f, 18.8f, 2.56f)
        }
    }

    val InfoCircle: ImageVector by lazy {
        brokenIcon("InfoCircle") {
            moveTo(12f, 8f)
            verticalLineTo(13f)
            moveTo(12f, 16f)
            verticalLineTo(16.1f)
            moveTo(4f, 6f)
            curveTo(2.75f, 7.67f, 2f, 9.75f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            curveTo(10.57f, 2f, 9.2f, 2.3f, 7.97f, 2.85f)
        }
    }

    val Warning: ImageVector by lazy {
        brokenIcon("Warning") {
            moveTo(12f, 9f)
            verticalLineTo(14f)
            moveTo(12f, 21.41f)
            horizontalLineTo(5.94f)
            curveTo(2.47f, 21.41f, 1.02f, 18.93f, 2.7f, 15.9f)
            lineTo(5.82f, 10.28f)
            lineTo(8.76f, 5f)
            curveTo(10.54f, 1.79f, 13.46f, 1.79f, 15.24f, 5f)
            lineTo(18.18f, 10.29f)
            lineTo(21.3f, 15.91f)
            curveTo(22.98f, 18.94f, 21.52f, 21.42f, 18.06f, 21.42f)
            horizontalLineTo(15.5f)
            moveTo(11.99f, 17f)
            horizontalLineTo(12.01f)
        }
    }

    val Link: ImageVector by lazy {
        brokenIcon("Link") {
            moveTo(14.99f, 17.5f)
            horizontalLineTo(16.5f)
            curveTo(19.52f, 17.5f, 22f, 15.03f, 22f, 12f)
            curveTo(22f, 8.98f, 19.53f, 6.5f, 16.5f, 6.5f)
            horizontalLineTo(14.99f)
            moveTo(9f, 6.5f)
            horizontalLineTo(7.5f)
            curveTo(4.47f, 6.5f, 2f, 8.97f, 2f, 12f)
            curveTo(2f, 15.02f, 4.47f, 17.5f, 7.5f, 17.5f)
            horizontalLineTo(9f)
            moveTo(8f, 12f)
            horizontalLineTo(16f)
        }
    }

    val Queue: ImageVector by lazy {
        brokenIcon("Queue") {
            moveTo(3f, 6f)
            horizontalLineTo(15f)
            moveTo(3f, 12f)
            horizontalLineTo(12f)
            moveTo(3f, 18f)
            horizontalLineTo(9f)
            moveTo(17f, 12f)
            verticalLineTo(19f)
            moveTo(13.5f, 15.5f)
            horizontalLineTo(20.5f)
        }
    }

    val PlaylistAdd: ImageVector by lazy {
        brokenIcon("PlaylistAdd") {
            moveTo(3f, 6f)
            horizontalLineTo(17f)
            moveTo(3f, 11.5f)
            horizontalLineTo(14f)
            moveTo(3f, 17f)
            horizontalLineTo(10f)
            moveTo(17f, 14f)
            verticalLineTo(20f)
            moveTo(14f, 17f)
            horizontalLineTo(20f)
        }
    }

    val Globe: ImageVector by lazy {
        brokenIcon("Globe") {
            moveTo(12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            curveTo(2f, 14.5f, 2.92f, 16.79f, 4.44f, 18.54f)
            moveTo(8f, 3f)
            horizontalLineTo(9f)
            curveTo(7.05f, 8.84f, 7.05f, 15.16f, 9f, 21f)
            horizontalLineTo(8f)
            moveTo(15f, 3f)
            curveTo(16.95f, 8.84f, 16.95f, 15.16f, 15f, 21f)
            moveTo(3f, 16f)
            verticalLineTo(15f)
            curveTo(8.84f, 16.95f, 15.16f, 16.95f, 21f, 15f)
            verticalLineTo(16f)
            moveTo(3f, 9f)
            curveTo(8.84f, 7.05f, 15.16f, 7.05f, 21f, 9f)
        }
    }

    val Palette: ImageVector by lazy {
        brokenIcon("Palette") {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(13.1f, 22f, 14f, 21.1f, 14f, 20f)
            curveTo(14f, 19.5f, 13.8f, 19.04f, 13.49f, 18.69f)
            curveTo(13.19f, 18.35f, 13f, 17.91f, 13f, 17.42f)
            curveTo(13f, 16.32f, 13.9f, 15.42f, 15f, 15.42f)
            horizontalLineTo(17.36f)
            curveTo(19.92f, 15.42f, 22f, 13.34f, 22f, 10.78f)
            curveTo(22f, 5.94f, 17.52f, 2f, 12f, 2f)
            moveTo(7.5f, 11.5f)
            horizontalLineTo(7.51f)
            moveTo(10f, 7.5f)
            horizontalLineTo(10.01f)
            moveTo(14.5f, 7.5f)
            horizontalLineTo(14.51f)
            moveTo(17f, 11.5f)
            horizontalLineTo(17.01f)
        }
    }

    val Storage: ImageVector by lazy {
        brokenIcon("Storage") {
            moveTo(19f, 10f)
            horizontalLineTo(5f)
            curveTo(3.34f, 10f, 2f, 8.66f, 2f, 7f)
            curveTo(2f, 5.34f, 3.34f, 4f, 5f, 4f)
            horizontalLineTo(19f)
            curveTo(20.66f, 4f, 22f, 5.34f, 22f, 7f)
            moveTo(19f, 20f)
            horizontalLineTo(5f)
            curveTo(3.34f, 20f, 2f, 18.66f, 2f, 17f)
            curveTo(2f, 15.34f, 3.34f, 14f, 5f, 14f)
            horizontalLineTo(19f)
            curveTo(20.66f, 14f, 22f, 15.34f, 22f, 17f)
            moveTo(6f, 7f)
            horizontalLineTo(6.02f)
            moveTo(6f, 17f)
            horizontalLineTo(6.02f)
        }
    }

    val Duplicate: ImageVector by lazy {
        brokenIcon("Duplicate") {
            moveTo(16f, 12.9f)
            verticalLineTo(17.1f)
            curveTo(16f, 20.6f, 14.6f, 22f, 11.1f, 22f)
            horizontalLineTo(6.9f)
            curveTo(3.4f, 22f, 2f, 20.6f, 2f, 17.1f)
            verticalLineTo(12.9f)
            curveTo(2f, 9.4f, 3.4f, 8f, 6.9f, 8f)
            horizontalLineTo(11.1f)
            moveTo(16f, 15f)
            horizontalLineTo(17.1f)
            curveTo(20.6f, 15f, 22f, 13.6f, 22f, 10.1f)
            verticalLineTo(5.9f)
            curveTo(22f, 2.4f, 20.6f, 1f, 17.1f, 1f)
            horizontalLineTo(12.9f)
            curveTo(9.4f, 1f, 8f, 2.4f, 8f, 5.9f)
            verticalLineTo(8f)
        }
    }
}
