package com.example.vertex.core.util

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test fun `english only for an english system`() {
        assertEquals("en", AppLanguage.fromSystem(Locale("en", "US")))
        assertEquals("en", AppLanguage.fromSystem(Locale.UK))
    }

    @Test fun `ukrainian system gives ukrainian`() {
        assertEquals("uk", AppLanguage.fromSystem(Locale("uk", "UA")))
    }

    @Test fun `russian and belarusian systems give ukrainian (the app default)`() {
        assertEquals("uk", AppLanguage.fromSystem(Locale("ru", "RU")))
        assertEquals("uk", AppLanguage.fromSystem(Locale("ru", "UA")))
        assertEquals("uk", AppLanguage.fromSystem(Locale("be", "BY")))
    }

    @Test fun `any other language falls back to ukrainian too`() {
        assertEquals("uk", AppLanguage.fromSystem(Locale.GERMANY))
        assertEquals("uk", AppLanguage.fromSystem(Locale.JAPAN))
    }

    @Test fun `date locale follows the app language, not the system one`() {
        assertEquals("uk", AppLanguage.locale("uk").language)
        assertEquals("en", AppLanguage.locale("en").language)
    }
}
