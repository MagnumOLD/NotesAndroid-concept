package com.magnumold.notes
import org.junit.Assert.assertEquals
import org.junit.Test
class DeveloperSettingsStoreTest{
 @Test fun defaultsKeepApprovedMetrics(){assertEquals(AppChromeSettings(),AppChromeSettings().normalized())}
 @Test fun fontOffsetsAreClampedToFourSp(){val s=AppChromeSettings(topBarFontOffsetSp=9,secondaryBarFontOffsetSp=-9).normalized();assertEquals(4,s.topBarFontOffsetSp);assertEquals(-4,s.secondaryBarFontOffsetSp)}
 @Test fun heightOffsetsAreClampedAndRoundedToTwoDpSteps(){val s=AppChromeSettings(topBarHeightOffsetDp=99,secondaryBarHeightOffsetDp=-99).normalized();assertEquals(12,s.topBarHeightOffsetDp);assertEquals(-8,s.secondaryBarHeightOffsetDp);assertEquals(0,AppChromeSettings(topBarHeightOffsetDp=3).normalized().topBarHeightOffsetDp);assertEquals(10,AppChromeSettings(secondaryBarHeightOffsetDp=11).normalized().secondaryBarHeightOffsetDp)}
}