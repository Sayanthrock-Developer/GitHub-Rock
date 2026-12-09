package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.util.Android17Support
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Android17SupportTest {
    @Test fun detectsLocalNetworkHosts() {
        assertTrue(Android17Support.isLocalNetworkHost("localhost"))
        assertTrue(Android17Support.isLocalNetworkHost("git.home.local"))
        assertTrue(Android17Support.isLocalNetworkHost("192.168.1.20"))
        assertTrue(Android17Support.isLocalNetworkHost("10.0.0.5"))
        assertTrue(Android17Support.isLocalNetworkHost("172.16.4.2"))
        assertTrue(Android17Support.isLocalNetworkHost("169.254.1.1"))
        assertTrue(Android17Support.isLocalNetworkHost("[::1]"))
        assertTrue(Android17Support.isLocalNetworkHost("fe80::1"))
    }

    @Test fun publicHostsAreNotLocal() {
        assertFalse(Android17Support.isLocalNetworkHost("github.com"))
        assertFalse(Android17Support.isLocalNetworkHost("codeberg.org"))
        assertFalse(Android17Support.isLocalNetworkHost("172.32.0.1"))
        assertFalse(Android17Support.isLocalNetworkHost("8.8.8.8"))
        assertFalse(Android17Support.isLocalNetworkHost(""))
    }

    @Test fun permissionOnlyRequiredOnAndroid17Target() {
        assertTrue(
            Android17Support.requiresLocalNetworkPermission(37, 37, "192.168.1.20")
        )
        assertFalse(
            Android17Support.requiresLocalNetworkPermission(36, 37, "192.168.1.20")
        )
        assertFalse(
            Android17Support.requiresLocalNetworkPermission(37, 36, "192.168.1.20")
        )
        assertFalse(
            Android17Support.requiresLocalNetworkPermission(37, 37, "github.com")
        )
    }
}
