package com.majia.mjmattress.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {

    @Test
    fun supportedTagsMapToTheirOwnOption() {
        assertEquals(AppLanguage.Option.ZH, AppLanguage.optionForTag("zh-CN"))
        assertEquals(AppLanguage.Option.ZH, AppLanguage.optionForTag("zh-Hans-CN"))
        assertEquals(AppLanguage.Option.EN, AppLanguage.optionForTag("en-US"))
        assertEquals(AppLanguage.Option.RU, AppLanguage.optionForTag("ru"))
        assertEquals(AppLanguage.Option.JA, AppLanguage.optionForTag("ja-JP"))
        assertEquals(AppLanguage.Option.ES, AppLanguage.optionForTag("es"))
        assertEquals(AppLanguage.Option.ES, AppLanguage.optionForTag("es-ES"))
    }

    @Test
    fun unsupportedTagIsNotTreatedAsEnglish() {
        assertNull(AppLanguage.optionForTag("fr"))
    }
}
