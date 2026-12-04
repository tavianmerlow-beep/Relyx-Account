package com.example

import com.example.intent.LoginCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `extractTokenFromCommand parses open login relyx-id token`() {
        assertEquals(
            "Beliebig_Token",
            LoginCommandParser.extractTokenFromCommand("open.login.relyx-id[token:Beliebig_Token]")
        )
        assertEquals(
            "rx_live_987654",
            LoginCommandParser.extractTokenFromCommand("relyx://open.login.relyx-id[token:rx_live_987654]?appName=Notes")
        )
        assertNull(LoginCommandParser.extractTokenFromCommand("open.login.relyx-id[token:]"))
        assertNull(LoginCommandParser.extractTokenFromCommand("https://example.com"))
    }
}
