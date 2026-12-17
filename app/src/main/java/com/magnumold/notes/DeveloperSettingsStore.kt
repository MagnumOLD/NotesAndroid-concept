package com.magnumold.notes
import android.content.SharedPreferences
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.roundToInt
internal data class AppChromeSettings(val topBarFontOffsetSp:Int=0,val topBarHeightOffsetDp:Int=0,val secondaryBarFontOffsetSp:Int=0,val secondaryBarHeightOffsetDp:Int=0,val topBarLineHeightSp:Int=24,val secondaryBarLineHeightSp:Int=24){
 fun normalized()=copy(topBarFontOffsetSp=topBarFontOffsetSp.coerceIn(-4,4),topBarHeightOffsetDp=height(topBarHeightOffsetDp),secondaryBarFontOffsetSp=secondaryBarFontOffsetSp.coerceIn(-4,4),secondaryBarHeightOffsetDp=height(secondaryBarHeightOffsetDp),topBarLineHeightSp=topBarLineHeightSp.coerceIn(18,32),secondaryBarLineHeightSp=secondaryBarLineHeightSp.coerceIn(18,32))
 private fun height(value:Int):Int{val v=value.coerceIn(-8,12);return v-(v+8)%2}
}
internal data class AppCardTypographySettings(
 val primaryFontSizeSp:Int=16,
 val secondaryFontSizeSp:Int=14,
 val primaryLineHeightSp:Int=22,
 val secondaryLineHeightSp:Int=20,
 val secondaryTextTopSpacingDp:Int=AppSpacing.xs.value.toInt()
){
 fun normalized()=copy(
  primaryFontSizeSp=primaryFontSizeSp.coerceIn(12,24),
  secondaryFontSizeSp=secondaryFontSizeSp.coerceIn(10,20),
  primaryLineHeightSp=primaryLineHeightSp.coerceIn(18,36),
  secondaryLineHeightSp=secondaryLineHeightSp.coerceIn(18,36),
  secondaryTextTopSpacingDp=secondaryTextTopSpacingDp.coerceIn(0,24)
 )
}
internal class DeveloperSettingsStore(internal val preferences:SharedPreferences){
 fun loadEnabled()=preferences.getBoolean(KEY_ENABLED,false)
 fun saveEnabled(enabled:Boolean){preferences.edit().putBoolean(KEY_ENABLED,enabled).apply()}
 fun loadChromeSettings()=AppChromeSettings(topBarFontOffsetSp=preferences.getInt(KEY_TOP_FONT,0),topBarHeightOffsetDp=preferences.getInt(KEY_TOP_HEIGHT,0),secondaryBarFontOffsetSp=preferences.getInt(KEY_SECONDARY_FONT,0),secondaryBarHeightOffsetDp=preferences.getInt(KEY_SECONDARY_HEIGHT,0),topBarLineHeightSp=preferences.getInt(KEY_TOP_LINE_HEIGHT,24),secondaryBarLineHeightSp=preferences.getInt(KEY_SECONDARY_LINE_HEIGHT,24)).normalized()
 fun saveChromeSettings(settings:AppChromeSettings){val s=settings.normalized();preferences.edit().putInt(KEY_TOP_FONT,s.topBarFontOffsetSp).putInt(KEY_TOP_HEIGHT,s.topBarHeightOffsetDp).putInt(KEY_SECONDARY_FONT,s.secondaryBarFontOffsetSp).putInt(KEY_SECONDARY_HEIGHT,s.secondaryBarHeightOffsetDp).putInt(KEY_TOP_LINE_HEIGHT,s.topBarLineHeightSp).putInt(KEY_SECONDARY_LINE_HEIGHT,s.secondaryBarLineHeightSp).apply()}
 fun loadCardTypographySettings()=AppCardTypographySettings(
  primaryFontSizeSp=preferences.getInt(KEY_CARD_PRIMARY_FONT,16),
  secondaryFontSizeSp=preferences.getInt(KEY_CARD_SECONDARY_FONT,14),
  primaryLineHeightSp=preferences.getInt(KEY_CARD_PRIMARY_LINE_HEIGHT,22),
  secondaryLineHeightSp=preferences.getInt(KEY_CARD_SECONDARY_LINE_HEIGHT,20),
  secondaryTextTopSpacingDp=preferences.getInt(KEY_CARD_SECONDARY_TEXT_TOP_SPACING,AppSpacing.xs.value.toInt())
 ).normalized()
 fun saveCardTypographySettings(settings:AppCardTypographySettings){
  val s=settings.normalized()
  preferences.edit()
   .putInt(KEY_CARD_PRIMARY_FONT,s.primaryFontSizeSp)
   .putInt(KEY_CARD_SECONDARY_FONT,s.secondaryFontSizeSp)
   .putInt(KEY_CARD_PRIMARY_LINE_HEIGHT,s.primaryLineHeightSp)
   .putInt(KEY_CARD_SECONDARY_LINE_HEIGHT,s.secondaryLineHeightSp)
   .putInt(KEY_CARD_SECONDARY_TEXT_TOP_SPACING,s.secondaryTextTopSpacingDp)
   .apply()
 }
 private companion object{
  const val KEY_ENABLED="developer_mode_enabled";const val KEY_TOP_FONT="chrome_top_font_offset_sp";const val KEY_TOP_HEIGHT="chrome_top_height_offset_dp";const val KEY_SECONDARY_FONT="chrome_secondary_font_offset_sp";const val KEY_SECONDARY_HEIGHT="chrome_secondary_height_offset_dp";const val KEY_TOP_LINE_HEIGHT="chrome_top_line_height_sp";const val KEY_SECONDARY_LINE_HEIGHT="chrome_secondary_line_height_sp"
  const val KEY_CARD_PRIMARY_FONT="unified_card_primary_font_size_sp";const val KEY_CARD_SECONDARY_FONT="unified_card_secondary_font_size_sp"
  const val KEY_CARD_PRIMARY_LINE_HEIGHT="unified_card_primary_line_height_sp";const val KEY_CARD_SECONDARY_LINE_HEIGHT="unified_card_secondary_line_height_sp"
  const val KEY_CARD_SECONDARY_TEXT_TOP_SPACING="unified_card_secondary_text_top_spacing_dp"
 }
}

internal data class TopBarIconSettings(
 val slotSizeDp:Int=16,val canvasSizeDp:Int=16,val drawingSizeDp:Int=16,
 val strokeWidthDp:Float=2f,val spacingDp:Int=24,val touchTargetSizeDp:Int=40
){
 fun normalized()=copy(slotSizeDp=slotSizeDp.coerceIn(8,40),canvasSizeDp=canvasSizeDp.coerceIn(8,40),
  drawingSizeDp=drawingSizeDp.coerceIn(4,32),strokeWidthDp=(strokeWidthDp.coerceIn(1f,4f)*2f).roundToInt()/2f,
  spacingDp=spacingDp.coerceIn(0,40),touchTargetSizeDp=touchTargetSizeDp.coerceIn(24,64))
 companion object { val Defaults=TopBarIconSettings() }
}
internal val LocalTopBarIconSettings=staticCompositionLocalOf { TopBarIconSettings() }
internal fun DeveloperSettingsStore.loadTopBarIconSettings()=TopBarIconSettings(
 slotSizeDp=preferences.getInt("topbar_icon_slot_dp",16),canvasSizeDp=preferences.getInt("topbar_icon_canvas_dp",16),
 drawingSizeDp=preferences.getInt("topbar_icon_drawing_dp",16),strokeWidthDp=preferences.getFloat("topbar_icon_stroke_dp",2f),
 spacingDp=preferences.getInt("topbar_icon_spacing_dp",24),touchTargetSizeDp=preferences.getInt("topbar_icon_touch_dp",40)).normalized()
internal fun DeveloperSettingsStore.saveTopBarIconSettings(settings:TopBarIconSettings){
 val s=settings.normalized()
 preferences.edit().putInt("topbar_icon_slot_dp",s.slotSizeDp).putInt("topbar_icon_canvas_dp",s.canvasSizeDp)
  .putInt("topbar_icon_drawing_dp",s.drawingSizeDp).putFloat("topbar_icon_stroke_dp",s.strokeWidthDp)
  .putInt("topbar_icon_spacing_dp",s.spacingDp).putInt("topbar_icon_touch_dp",s.touchTargetSizeDp).apply()
}
