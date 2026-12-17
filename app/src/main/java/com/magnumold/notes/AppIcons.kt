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
            // Видимая геометрия ровно 16×16 dp, как у Settings; толщина обводки — 2 dp.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(15.9000f, 10.3216f)
                lineTo(15.7952f, 11.3849f)
                lineTo(15.4852f, 12.4070f)
                lineTo(14.9814f, 13.3491f)
                lineTo(14.3045f, 14.1750f)
                lineTo(13.4786f, 14.8519f)
                lineTo(12.5365f, 15.3557f)
                lineTo(11.5144f, 15.6657f)
                lineTo(10.4511f, 15.7705f)
                lineTo(9.3878f, 15.6657f)
                lineTo(8.3657f, 15.3557f)
                lineTo(7.4236f, 14.8519f)
                lineTo(6.5977f, 14.1750f)
                lineTo(5.9208f, 13.3491f)
                lineTo(5.4170f, 12.4070f)
                lineTo(5.1070f, 11.3849f)
                lineTo(5.0022f, 10.3216f)
                lineTo(5.1070f, 9.2583f)
                lineTo(5.4170f, 8.2362f)
                lineTo(5.9208f, 7.2941f)
                lineTo(6.5977f, 6.4682f)
                lineTo(7.4236f, 5.7913f)
                lineTo(8.3657f, 5.2875f)
                lineTo(9.3878f, 4.9775f)
                lineTo(10.4511f, 4.8727f)
                lineTo(11.5144f, 4.9775f)
                lineTo(12.5365f, 5.2875f)
                lineTo(13.4786f, 5.7913f)
                lineTo(14.3045f, 6.4682f)
                lineTo(14.9814f, 7.2941f)
                lineTo(15.4852f, 8.2362f)
                lineTo(15.7952f, 9.2583f)
                lineTo(15.9000f, 10.3216f)
                close()

                moveTo(14.4750f, 14.4750f)
                lineTo(19.0000f, 19.0000f)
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
