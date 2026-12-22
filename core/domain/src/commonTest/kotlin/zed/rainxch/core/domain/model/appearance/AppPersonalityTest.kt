package zed.rainxch.core.domain.model.appearance

import kotlin.test.Test
import kotlin.test.assertEquals

class AppPersonalityTest {
    @Test
    fun missingPreferenceUsesClassic() {
        assertEquals(AppPersonality.CLASSIC, AppPersonality.fromName(null))
    }

    @Test
    fun savedPreferencesSurvive() {
        AppPersonality.entries.forEach { saved ->
            assertEquals(saved, AppPersonality.fromName(saved.name))
        }
    }
}
