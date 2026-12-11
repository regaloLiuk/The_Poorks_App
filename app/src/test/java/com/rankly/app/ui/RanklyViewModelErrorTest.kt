package com.rankly.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RanklyViewModelErrorTest {

    @Test
    fun `anonymous sign-in disabled returns actionable configuration message`() {
        val error = IllegalStateException("Anonymous sign-ins are disabled")

        assertEquals(
            "Login anonimo disabilitato: abilita \"Anonymous Sign-ins\" in Supabase Dashboard > Authentication > Providers.",
            error.toUserMessage("Operazione non riuscita.")
        )
    }
}
