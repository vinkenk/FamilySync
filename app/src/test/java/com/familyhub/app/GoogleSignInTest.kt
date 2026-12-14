package com.familyhub.app

import com.familyhub.app.data.GoogleSignIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class GoogleSignInTest {
    @Test fun nonce_is_hashed_with_sha256_as_lowercase_hex() {
        // The standard SHA-256 test vector for "abc".
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            GoogleSignIn.hashNonce("abc"),
        )
    }

    @Test fun different_nonces_give_different_hashes() {
        assertNotEquals(GoogleSignIn.hashNonce("one"), GoogleSignIn.hashNonce("two"))
        assertEquals(64, GoogleSignIn.hashNonce("anything").length)
    }
}
