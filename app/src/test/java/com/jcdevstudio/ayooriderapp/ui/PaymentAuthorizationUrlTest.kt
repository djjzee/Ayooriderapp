package com.jcdevstudio.ayooriderapp.ui
import org.junit.Assert.*
import org.junit.Test
class PaymentAuthorizationUrlTest {
 @Test fun acceptsKnownProviderHttpsAndGcashLinks() { listOf("https://payments.gcash.com/auth","gcash://pay/authorized","https://secure.mynt.xyz/auth","https://checkout.paymongo.com/test").forEach { assertTrue(paymentAuthorizationUrl(it)) } }
 @Test fun rejectsDomainSpoofingAndCredentials() { listOf("https://paymongo.com.evil.test/x","https://paymongo.com@evil.test/x","https://user@paymongo.com/x").forEach { assertFalse(paymentAuthorizationUrl(it)) } }
 @Test fun rejectsUnsafeProtocolsAndPorts() { listOf("javascript:alert(1)","intent://evil","http://paymongo.com/x","https://gcash.com:444/x","file:///x").forEach { assertFalse(paymentAuthorizationUrl(it)) } }
 @Test fun rejectsMalformedDestinations() { listOf("","https://gcash.com/\nattack","https://gcash.com/\\attack").forEach { assertFalse(paymentAuthorizationUrl(it)) } }
}
