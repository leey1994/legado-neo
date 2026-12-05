package io.legado.neo

import io.legado.neo.data.source.JsRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsRuntimeTest {

    @Test
    fun evaluatesArithmetic() {
        assertEquals("3", JsRuntime.eval("1 + 2", JsRuntime.Env()))
    }

    @Test
    fun bindsKeyword() {
        assertEquals("3", JsRuntime.eval("key.length", JsRuntime.Env(key = "abc")))
    }

    @Test
    fun interpolatesTemplate() {
        assertEquals(
            "search?q=x&p=2",
            JsRuntime.interpolate("search?q={{key}}&p={{page}}", JsRuntime.Env(key = "x", page = 2))
        )
    }

    @Test
    fun base64HelperWorks() {
        assertEquals("YQ==", JsRuntime.eval("java.base64Encode('a')", JsRuntime.Env()))
    }

    @Test
    fun badScriptReturnsEmpty() {
        assertEquals("", JsRuntime.eval("this is not js", JsRuntime.Env()))
        assertTrue(JsRuntime.asJsonLiteral("not json") == "{}")
    }
}
