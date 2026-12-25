package com.example.myapplication.powerlog

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Clean 1.7dp stroke icons aligned on a 24x24 grid (zero external icon pack dependency).
 */
object PowerLogIcons {

    private fun strokeIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    val Home: ImageVector by lazy {
        strokeIcon("PowerLogHome") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 10.5f)
                lineTo(12f, 3.5f)
                lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9.5f)
                verticalLineTo(19.5f)
                horizontalLineTo(18.5f)
                verticalLineTo(9.5f)
            }
        }
    }

    val Graph: ImageVector by lazy {
        strokeIcon("PowerLogGraph") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 19.5f)
                horizontalLineTo(20f)
                moveTo(7f, 16f)
                verticalLineTo(11f)
                moveTo(12f, 16f)
                verticalLineTo(6.5f)
                moveTo(17f, 16f)
                verticalLineTo(9f)
            }
        }
    }

    val Log: ImageVector by lazy {
        strokeIcon("PowerLogList") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 6.5f)
                horizontalLineTo(19.5f)
                moveTo(4.5f, 12f)
                horizontalLineTo(19.5f)
                moveTo(4.5f, 17.5f)
                horizontalLineTo(13.5f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("PowerLogSettings") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(13.5f)
                moveTo(17.5f, 7f)
                horizontalLineTo(20f)
                moveTo(4f, 17f)
                horizontalLineTo(7.5f)
                moveTo(11.5f, 17f)
                horizontalLineTo(20f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.5f, 5f)
                curveTo(16.6f, 5f, 17.5f, 5.9f, 17.5f, 7f)
                curveTo(17.5f, 8.1f, 16.6f, 9f, 15.5f, 9f)
                curveTo(14.4f, 9f, 13.5f, 8.1f, 13.5f, 7f)
                curveTo(13.5f, 5.9f, 14.4f, 5f, 15.5f, 5f)
                close()
                moveTo(9.5f, 15f)
                curveTo(10.6f, 15f, 11.5f, 15.9f, 11.5f, 17f)
                curveTo(11.5f, 18.1f, 10.6f, 19f, 9.5f, 19f)
                curveTo(8.4f, 19f, 7.5f, 18.1f, 7.5f, 17f)
                curveTo(7.5f, 15.9f, 8.4f, 15f, 9.5f, 15f)
                close()
            }
        }
    }

    val Bolt: ImageVector by lazy {
        strokeIcon("PowerLogBolt") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(13.5f, 3.5f)
                lineTo(6f, 13.2f)
                horizontalLineTo(12f)
                lineTo(10.5f, 20.5f)
                lineTo(18f, 10.8f)
                horizontalLineTo(12f)
                close()
            }
        }
    }

    val Pulse: ImageVector by lazy {
        strokeIcon("PowerLogPulse") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 12.5f)
                horizontalLineTo(6.5f)
                lineTo(9.2f, 6.5f)
                lineTo(13.8f, 17.5f)
                lineTo(16.8f, 12.5f)
                horizontalLineTo(21f)
            }
        }
    }

    val Pump: ImageVector by lazy {
        strokeIcon("PowerLogPump") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Compact motor box + volute + discharge pipe
                moveTo(3f, 10f)
                horizontalLineTo(9.5f)
                verticalLineTo(16.5f)
                horizontalLineTo(3f)
                close()
                moveTo(9.5f, 13.2f)
                horizontalLineTo(11.8f)
                moveTo(16.2f, 8.8f)
                curveTo(18.7f, 8.8f, 20.7f, 10.8f, 20.7f, 13.3f)
                curveTo(20.7f, 15.8f, 18.7f, 17.8f, 16.2f, 17.8f)
                curveTo(13.7f, 17.8f, 11.7f, 15.8f, 11.7f, 13.3f)
                curveTo(11.7f, 10.8f, 13.7f, 8.8f, 16.2f, 8.8f)
                close()
                moveTo(16.2f, 5f)
                verticalLineTo(8.8f)
                moveTo(14.5f, 5f)
                horizontalLineTo(18f)
                moveTo(3.5f, 19f)
                horizontalLineTo(20f)
            }
        }
    }

    val Power: ImageVector by lazy {
        strokeIcon("PowerLogPower") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f)
                verticalLineTo(11.5f)
                moveTo(7.2f, 6.8f)
                curveTo(5.3f, 8.2f, 4.2f, 10.5f, 4.2f, 13f)
                curveTo(4.2f, 17.3f, 7.7f, 20.5f, 12f, 20.5f)
                curveTo(16.3f, 20.5f, 19.8f, 17.3f, 19.8f, 13f)
                curveTo(19.8f, 10.5f, 18.7f, 8.2f, 16.8f, 6.8f)
            }
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("PowerLogShield") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f)
                lineTo(19f, 6.5f)
                verticalLineTo(11.8f)
                curveTo(19f, 16.2f, 16f, 19.2f, 12f, 20.8f)
                curveTo(8f, 19.2f, 5f, 16.2f, 5f, 11.8f)
                verticalLineTo(6.5f)
                close()
                moveTo(9.2f, 12.2f)
                lineTo(11.2f, 14.2f)
                lineTo(15f, 10f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        strokeIcon("PowerLogClock") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f)
                curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
                curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
                curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f)
                curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
                close()
                moveTo(12f, 7.5f)
                verticalLineTo(12.2f)
                lineTo(15.2f, 14f)
            }
        }
    }

    val Phone: ImageVector by lazy {
        strokeIcon("PowerLogPhone") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 4.5f)
                horizontalLineTo(9.5f)
                lineTo(10.8f, 8.2f)
                lineTo(8.8f, 9.8f)
                curveTo(9.8f, 12f, 11.8f, 14f, 14.2f, 15.2f)
                lineTo(15.8f, 13.2f)
                lineTo(19.5f, 14.5f)
                verticalLineTo(17.5f)
                curveTo(19.5f, 18.6f, 18.6f, 19.5f, 17.5f, 19.5f)
                curveTo(10.5f, 19.5f, 4.5f, 13.5f, 4.5f, 6.5f)
                curveTo(4.5f, 5.4f, 5.4f, 4.5f, 6.5f, 4.5f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("PowerLogRefresh") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f)
                curveTo(19f, 15.9f, 15.9f, 19f, 12f, 19f)
                curveTo(8.1f, 19f, 5f, 15.9f, 5f, 12f)
                curveTo(5f, 8.1f, 8.1f, 5f, 12f, 5f)
                curveTo(14.5f, 5f, 16.7f, 6.3f, 17.9f, 8.2f)
                moveTo(18.5f, 4.5f)
                verticalLineTo(8.5f)
                horizontalLineTo(14.5f)
            }
        }
    }

    val TrendUp: ImageVector by lazy {
        strokeIcon("PowerLogTrendUp") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 16.5f)
                lineTo(9.5f, 11f)
                lineTo(13.5f, 15f)
                lineTo(20f, 7.5f)
                moveTo(15.5f, 7.5f)
                horizontalLineTo(20f)
                verticalLineTo(12f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        strokeIcon("PowerLogCalendar") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 6.5f)
                horizontalLineTo(19f)
                verticalLineTo(19.5f)
                horizontalLineTo(5f)
                close()
                moveTo(5f, 10.5f)
                horizontalLineTo(19f)
                moveTo(8.5f, 4f)
                verticalLineTo(7.5f)
                moveTo(15.5f, 4f)
                verticalLineTo(7.5f)
            }
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("PowerLogClose") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 7f)
                lineTo(17f, 17f)
                moveTo(17f, 7f)
                lineTo(7f, 17f)
            }
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("PowerLogDownload") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f)
                verticalLineTo(15f)
                moveTo(7.5f, 10.8f)
                lineTo(12f, 15.3f)
                lineTo(16.5f, 10.8f)
                moveTo(5f, 19f)
                horizontalLineTo(19f)
            }
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("PowerLogShare") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(14.5f, 4.5f)
                horizontalLineTo(19.5f)
                verticalLineTo(9.5f)
                moveTo(19.5f, 4.5f)
                lineTo(11f, 13f)
                moveTo(19f, 14f)
                verticalLineTo(18.5f)
                horizontalLineTo(5.5f)
                verticalLineTo(5f)
                horizontalLineTo(10f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("PowerLogChevronRight") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.5f, 6.5f)
                lineTo(15f, 12f)
                lineTo(9.5f, 17.5f)
            }
        }
    }

    val Hisab: ImageVector by lazy {
        strokeIcon("PowerLogHisab") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Minimalist Rupee symbol (₹)
                moveTo(7f, 5.5f)
                horizontalLineTo(17f)
                moveTo(7f, 9.5f)
                horizontalLineTo(17f)
                moveTo(10.5f, 5.5f)
                curveTo(13.8f, 5.5f, 14.5f, 12.5f, 9.2f, 12.8f)
                lineTo(7.5f, 12.8f)
                lineTo(14.8f, 19f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("PowerLogTrash") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.5f, 7f)
                horizontalLineTo(18.5f)
                moveTo(9.5f, 7f)
                verticalLineTo(4.8f)
                horizontalLineTo(14.5f)
                verticalLineTo(7f)
                moveTo(7.5f, 7f)
                lineTo(8.3f, 19f)
                horizontalLineTo(15.7f)
                lineTo(16.5f, 7f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon("PowerLogArrowBack") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f)
                horizontalLineTo(5.5f)
                moveTo(11f, 6.5f)
                lineTo(5.5f, 12f)
                lineTo(11f, 17.5f)
            }
        }
    }
}
