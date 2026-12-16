package com.magnumold.notes
import org.junit.Assert.assertEquals
import org.junit.Test
class DeveloperSettingsStoreTest{
 @Test fun defaultsKeepApprovedMetrics(){assertEquals(AppChromeSettings(),AppChromeSettings().normalized())}
 @Test fun cardTypographyDefaultsKeepApprovedFontSizes(){assertEquals(AppCardTypographySettings(),AppCardTypographySettings().normalized())}
 @Test fun cardTypographyFontSizesAreClampedToSupportedRanges(){
  val settings=AppCardTypographySettings(primaryFontSizeSp=99,secondaryFontSizeSp=1).normalized()
  assertEquals(24,settings.primaryFontSizeSp);assertEquals(10,settings.secondaryFontSizeSp)
 }
 @Test fun cardTypographySecondaryTextSpacingDefaultsToAppSpacingXs(){
  assertEquals(AppSpacing.xs.value.toInt(),AppCardTypographySettings().normalized().secondaryTextTopSpacingDp)
 }
 @Test fun cardTypographySecondaryTextSpacingIsClampedToZeroThroughTwentyFourDp(){
  assertEquals(24,AppCardTypographySettings(secondaryTextTopSpacingDp=99).normalized().secondaryTextTopSpacingDp)
  assertEquals(0,AppCardTypographySettings(secondaryTextTopSpacingDp=-1).normalized().secondaryTextTopSpacingDp)
  assertEquals(12,AppCardTypographySettings(secondaryTextTopSpacingDp=12).normalized().secondaryTextTopSpacingDp)
 }
 @Test fun cardTypographyLineHeightDefaultsKeepApprovedValues(){
  val settings=AppCardTypographySettings().normalized()
  assertEquals(22,settings.primaryLineHeightSp);assertEquals(20,settings.secondaryLineHeightSp)
 }
 @Test fun cardTypographyLineHeightsAreClampedIndependently(){
  val settings=AppCardTypographySettings(primaryLineHeightSp=99,secondaryLineHeightSp=1).normalized()
  assertEquals(36,settings.primaryLineHeightSp);assertEquals(18,settings.secondaryLineHeightSp)
  val changedPrimary=AppCardTypographySettings(primaryLineHeightSp=30).normalized()
  assertEquals(30,changedPrimary.primaryLineHeightSp);assertEquals(20,changedPrimary.secondaryLineHeightSp)
 }
 @Test fun topBarLineHeightDefaultsTo24Sp(){assertEquals(24,AppChromeSettings().topBarLineHeightSp)}
 @Test fun topBarLineHeightIsClampedTo18Through32Sp(){assertEquals(32,AppChromeSettings(topBarLineHeightSp=99).normalized().topBarLineHeightSp);assertEquals(18,AppChromeSettings(topBarLineHeightSp=1).normalized().topBarLineHeightSp)}
 @Test fun secondaryBarLineHeightDefaultsTo24Sp(){assertEquals(24,AppChromeSettings().secondaryBarLineHeightSp)}
 @Test fun secondaryBarLineHeightIsClampedTo18Through32Sp(){assertEquals(32,AppChromeSettings(secondaryBarLineHeightSp=99).normalized().secondaryBarLineHeightSp);assertEquals(18,AppChromeSettings(secondaryBarLineHeightSp=1).normalized().secondaryBarLineHeightSp)}
 @Test fun fontOffsetsAreClampedToFourSp(){val s=AppChromeSettings(topBarFontOffsetSp=9,secondaryBarFontOffsetSp=-9).normalized();assertEquals(4,s.topBarFontOffsetSp);assertEquals(-4,s.secondaryBarFontOffsetSp)}
 @Test fun heightOffsetsAreClampedAndRoundedToTwoDpSteps(){val s=AppChromeSettings(topBarHeightOffsetDp=99,secondaryBarHeightOffsetDp=-99).normalized();assertEquals(12,s.topBarHeightOffsetDp);assertEquals(-8,s.secondaryBarHeightOffsetDp);assertEquals(2,AppChromeSettings(topBarHeightOffsetDp=3).normalized().topBarHeightOffsetDp);assertEquals(10,AppChromeSettings(secondaryBarHeightOffsetDp=11).normalized().secondaryBarHeightOffsetDp)}
}