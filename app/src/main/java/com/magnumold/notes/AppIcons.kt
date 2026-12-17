package com.magnumold.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Собственные векторные иконки приложения.
 *
 * Единая сетка: 24×24 dp. Цвет задаётся через tint в Icon.
 */
internal object AppIcons {
    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "Search",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Собственная лупа: круглая линза и короткая диагональная ручка.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
moveTo(16.5000f, 10.0000f)
                lineTo(16.3751f, 11.2681f)
                lineTo(16.0052f, 12.4874f)
                lineTo(15.4046f, 13.6112f)
                lineTo(14.5962f, 14.5962f)
                lineTo(13.6112f, 15.4046f)
                lineTo(12.4874f, 16.0052f)
                lineTo(11.2681f, 16.3751f)
                lineTo(10.0000f, 16.5000f)
                lineTo(8.7319f, 16.3751f)
                lineTo(7.5126f, 16.0052f)
                lineTo(6.3888f, 15.4046f)
                lineTo(5.4038f, 14.5962f)
                lineTo(4.5954f, 13.6112f)
                lineTo(3.9948f, 12.4874f)
                lineTo(3.6249f, 11.2681f)
                lineTo(3.5000f, 10.0000f)
                lineTo(3.6249f, 8.7319f)
                lineTo(3.9948f, 7.5126f)
                lineTo(4.5954f, 6.3888f)
                lineTo(5.4038f, 5.4038f)
                lineTo(6.3888f, 4.5954f)
                lineTo(7.5126f, 3.9948f)
                lineTo(8.7319f, 3.6249f)
                lineTo(10.0000f, 3.5000f)
                lineTo(11.2681f, 3.6249f)
                lineTo(12.4874f, 3.9948f)
                lineTo(13.6112f, 4.5954f)
                lineTo(14.5962f, 5.4038f)
                lineTo(15.4046f, 6.3888f)
                lineTo(16.0052f, 7.5126f)
                lineTo(16.3751f, 8.7319f)
                lineTo(16.5000f, 10.0000f)
                close()

                moveTo(14.8f, 14.8f)
                lineTo(20.2f, 20.2f)
            }
        }.build()
    }

    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "Settings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Видимая геометрия ровно 16×16 dp: границы 4..20 на холсте 24×24.
            // Толщина полосок — ровно 2 dp. Разрывы между концами линий — ровно 5 dp.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(5f, 5f)
                lineTo(12.125f, 5f)
                moveTo(17.125f, 5f)
                lineTo(19f, 5f)

                moveTo(5f, 12f)
                lineTo(6.7f, 12f)
                moveTo(11.7f, 12f)
                lineTo(19f, 12f)

                moveTo(5f, 19f)
                lineTo(12.125f, 19f)
                moveTo(17.125f, 19f)
                lineTo(19f, 19f)
            }
        }.build()
    }
}
