package com.vibeflow.translator.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyShieldTest {

    @Test
    fun blocksOtpMessages() {
        val res1 = PrivacyShield.scan("Your OTP for login is 482910")
        assertTrue(res1.isBlocked)
        assertTrue("OTP" in res1.matchedCategories)

        val res2 = PrivacyShield.scan("918273 is your verification code")
        assertTrue(res2.isBlocked)
        assertTrue("OTP" in res2.matchedCategories)
    }

    @Test
    fun blocksUpiIdButAllowsStandardEmail() {
        val upi = PrivacyShield.scan("Send money to rohit.sharma@okicici")
        assertTrue(upi.isBlocked)
        assertTrue("UPI" in upi.matchedCategories)

        val email = PrivacyShield.scan("Mail me at rohit.sharma@gmail.com")
        assertFalse(email.isBlocked)
    }

    @Test
    fun blocksIndianPhoneNumbers() {
        val res = PrivacyShield.scan("Call me at +91 98765 43210")
        assertTrue(res.isBlocked)
        assertTrue("Number" in res.matchedCategories)
    }

    @Test
    fun blocksPasswordSharing() {
        val res = PrivacyShield.scan("wifi password: SuperSecret123")
        assertTrue(res.isBlocked)
        assertTrue("Password" in res.matchedCategories)
    }

    @Test
    fun blocksLuhnValidCardNumber() {
        val validCard = PrivacyShield.scan("Card number 4532 0151 1283 0366")
        assertTrue(validCard.isBlocked)
        assertTrue("Card" in validCard.matchedCategories)
    }

    @Test
    fun allowsNormalChatText() {
        val res = PrivacyShield.scan("or bhai kya haal h kya kr rha h aaj milte hai 5 baje")
        assertFalse(res.isBlocked)
        assertTrue(res.matchedCategories.isEmpty())
    }
}
