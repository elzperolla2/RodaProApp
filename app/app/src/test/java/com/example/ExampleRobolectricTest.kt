package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.ResilientCryptoManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals(if (com.example.BuildConfig.DEV_BUILD) "RodaNorte DEV" else "RodaNorte", appName)
    }

    @Test
    fun `resilient crypto manager round trips a session token`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val crypto = ResilientCryptoManager(context)
        val token = "header.payload.signature-ação-çãõ"
        val encrypted = crypto.encrypt(token)
        assertEquals(token, crypto.decrypt(encrypted))
    }
}
