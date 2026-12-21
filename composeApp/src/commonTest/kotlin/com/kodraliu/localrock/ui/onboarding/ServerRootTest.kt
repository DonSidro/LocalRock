package com.kodraliu.localrock.ui.onboarding

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerRootTest {
    @Test
    fun acceptsLocalAddresses() {
        for (root in listOf("https://localhost", "http://rock.local:555/", "https://[::1]:443", "https://192.168.0.2"))
            assertTrue(validServerRoot(root), root)
    }

    @Test
    fun rejectsMissingHostsCredentialsPathsAndBadPorts() {
        for (root in listOf("https://", "http://:80", "https://a@b", "https://a/admin", "https://a?b",
            "http://a#b", "http://a b", "https://a:0", "https://a:65536", "ftp://rock"))
            assertFalse(validServerRoot(root), root)
    }
}
