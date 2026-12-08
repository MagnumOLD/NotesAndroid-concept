package com.magnumold.notes
import android.content.SharedPreferences
internal data class AppChromeSettings(val topBarFontOffsetSp:Int=0,val topBarHeightOffsetDp:Int=0,val secondaryBarFontOffsetSp:Int=0,val secondaryBarHeightOffsetDp:Int=0){
 fun normalized()=copy(topBarFontOffsetSp=topBarFontOffsetSp.coerceIn(-4,4),topBarHeightOffsetDp=height(topBarHeightOffsetDp),secondaryBarFontOffsetSp=secondaryBarFontOffsetSp.coerceIn(-4,4),secondaryBarHeightOffsetDp=height(secondaryBarHeightOffsetDp))
 private fun height(value:Int):Int{val v=value.coerceIn(-8,12);return v-(v+8)%2}
}
internal class DeveloperSettingsStore(private val preferences:SharedPreferences){
 fun loadEnabled()=preferences.getBoolean(KEY_ENABLED,false)
 fun saveEnabled(enabled:Boolean){preferences.edit().putBoolean(KEY_ENABLED,enabled).apply()}
 fun loadChromeSettings()=AppChromeSettings(preferences.getInt(KEY_TOP_FONT,0),preferences.getInt(KEY_TOP_HEIGHT,0),preferences.getInt(KEY_SECONDARY_FONT,0),preferences.getInt(KEY_SECONDARY_HEIGHT,0)).normalized()
 fun saveChromeSettings(settings:AppChromeSettings){val s=settings.normalized();preferences.edit().putInt(KEY_TOP_FONT,s.topBarFontOffsetSp).putInt(KEY_TOP_HEIGHT,s.topBarHeightOffsetDp).putInt(KEY_SECONDARY_FONT,s.secondaryBarFontOffsetSp).putInt(KEY_SECONDARY_HEIGHT,s.secondaryBarHeightOffsetDp).apply()}
 private companion object{const val KEY_ENABLED="developer_mode_enabled";const val KEY_TOP_FONT="chrome_top_font_offset_sp";const val KEY_TOP_HEIGHT="chrome_top_height_offset_dp";const val KEY_SECONDARY_FONT="chrome_secondary_font_offset_sp";const val KEY_SECONDARY_HEIGHT="chrome_secondary_height_offset_dp"}
}