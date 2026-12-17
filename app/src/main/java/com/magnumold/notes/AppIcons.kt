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
    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "Settings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Видимая геометрия ровно 18×18 dp: границы 3..21 на холсте 24×24.
            // Толщина полосок — ровно 2 dp. Точки удалены.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 4f)
                lineTo(12.25f, 4f)
                moveTo(17.75f, 4f)
                lineTo(20f, 4f)

                moveTo(4f, 12f)
                lineTo(6.45f, 12f)
                moveTo(11.15f, 12f)
                lineTo(20f, 12f)

                moveTo(4f, 20f)
                lineTo(12.25f, 20f)
                moveTo(17.75f, 20f)
                lineTo(20f, 20f)
            }
        }.build()
    }
}
