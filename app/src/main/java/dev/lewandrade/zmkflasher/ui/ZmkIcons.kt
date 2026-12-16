package dev.lewandrade.zmkflasher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object ZmkIcons {
    val Bolt: ImageVector by lazy {
        ImageVector.Builder("Bolt", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(13f, 2f)
                lineTo(4f, 14f)
                horizontalLineTo(11f)
                lineTo(10f, 22f)
                lineTo(20f, 10f)
                horizontalLineTo(13f)
                close()
            }
        }.build()
    }

    val Usb: ImageVector by lazy {
        ImageVector.Builder("Usb", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f); lineTo(12f, 19f)
                moveTo(9f, 6f); lineTo(12f, 3f); lineTo(15f, 6f)
                moveTo(12f, 15f); lineTo(7f, 11f); lineTo(7f, 9f)
                moveTo(12f, 13f); lineTo(17f, 10f); lineTo(17f, 8f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 18f); lineTo(14.5f, 20.5f); lineTo(12f, 23f); lineTo(9.5f, 20.5f); close()
                moveTo(5.5f, 7.5f); horizontalLineToRelative(3f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); close()
                moveTo(15.5f, 6.5f); horizontalLineToRelative(3f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); close()
            }
        }.build()
    }

    val Folder: ImageVector by lazy {
        ImageVector.Builder("Folder", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 7f)
                verticalLineTo(18f)
                arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
                horizontalLineTo(19f)
                arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
                verticalLineTo(9f)
                arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
                horizontalLineTo(11f)
                lineTo(9f, 5f)
                horizontalLineTo(5f)
                arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
                close()
            }
        }.build()
    }

    val History: ImageVector by lazy {
        ImageVector.Builder("History", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 12f)
                arcToRelative(9f, 9f, 0f, true, false, 3f, -6.7f)
                lineTo(3f, 8f)
                moveTo(3f, 3f); lineTo(3f, 8f); lineTo(8f, 8f)
                moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f)
            }
        }.build()
    }

    val Sun: ImageVector by lazy {
        ImageVector.Builder("Sun", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 2f); lineTo(12f, 4f)
                moveTo(12f, 20f); lineTo(12f, 22f)
                moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f)
                moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
                moveTo(2f, 12f); lineTo(4f, 12f)
                moveTo(20f, 12f); lineTo(22f, 12f)
                moveTo(4.93f, 19.07f); lineTo(6.34f, 17.66f)
                moveTo(17.66f, 6.34f); lineTo(19.07f, 4.93f)
                moveTo(16f, 12f)
                arcToRelative(4f, 4f, 0f, true, true, -8f, 0f)
                arcToRelative(4f, 4f, 0f, true, true, 8f, 0f)
            }
        }.build()
    }

    val Moon: ImageVector by lazy {
        ImageVector.Builder("Moon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20.5f, 14.5f)
                arcToRelative(8.5f, 8.5f, 0f, true, true, -11f, -11f)
                arcToRelative(6.5f, 6.5f, 0f, false, false, 11f, 11f)
                close()
            }
        }.build()
    }

    val AutoTheme: ImageVector by lazy {
        ImageVector.Builder("AutoTheme", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(21f, 12f)
                arcToRelative(9f, 9f, 0f, true, true, -18f, 0f)
                arcToRelative(9f, 9f, 0f, true, true, 18f, 0f)
            }
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
                moveTo(12f, 3f)
                arcToRelative(9f, 9f, 0f, false, true, 0f, 18f)
                close()
            }
        }.build()
    }

    val Download: ImageVector by lazy {
        ImageVector.Builder("Download", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f); lineTo(12f, 15f)
                moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f)
                moveTo(5f, 19f); lineTo(19f, 19f)
            }
        }.build()
    }

    val SplitKeyboard: ImageVector by lazy {
        ImageVector.Builder("SplitKeyboard", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Left half
                moveTo(2.5f, 6.5f); horizontalLineTo(10f); verticalLineTo(17.5f); horizontalLineTo(2.5f); close()
                // Right half
                moveTo(14f, 6.5f); horizontalLineTo(21.5f); verticalLineTo(17.5f); horizontalLineTo(14f); close()
                // Key dots
                moveTo(5f, 10f); lineTo(7.5f, 10f)
                moveTo(5f, 14f); lineTo(7.5f, 14f)
                moveTo(16.5f, 10f); lineTo(19f, 10f)
                moveTo(16.5f, 14f); lineTo(19f, 14f)
            }
        }.build()
    }
}
