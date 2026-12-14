package com.estalingradocorp.baphomet

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Test instrumentado: se ejecuta en un dispositivo o emulador real.
 *
 * Verifica que el contexto de la app bajo prueba corresponde al applicationId
 * configurado. Se usa `BuildConfig.APPLICATION_ID` porque el build debug aplica
 * un `applicationIdSuffix` provisional (`.v2`): una constante fija fallaría en
 * cuanto ese sufijo cambie o se quite.
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {

    @Test
    fun useAppContext() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(BuildConfig.APPLICATION_ID, appContext.packageName)
    }

    @Test
    fun appContextIsUsable() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(appContext.resources.getIdentifier("app_name", "string", appContext.packageName) != 0)
    }
}
