package com.jcdevstudio.ayooriderapp.calling
import org.junit.Assert.*
import org.junit.Test
class IncomingCallDeliveryTest {
 @Test fun rejectedCallStyleUsesBasicNotificationWithoutCrashing() {
  var basic=0;val errors=mutableListOf<String>()
  assertTrue(IncomingCallDelivery.post({throw IllegalArgumentException("style rejected")},{basic++}){stage,_ -> errors.add(stage)})
  assertEquals(1,basic);assertEquals(listOf("incoming_call_style"),errors)
 }
 @Test fun successfulCallStyleDoesNotRingTwice() {
  var styled=0;var basic=0
  assertTrue(IncomingCallDelivery.post({styled++},{basic++}){_,_ -> fail("unexpected rejection")})
  assertEquals(1,styled);assertEquals(0,basic)
 }
 @Test fun deniedNotificationsCannotEscapeToFirebaseService() {
  val errors=mutableListOf<String>()
  assertFalse(IncomingCallDelivery.post({throw SecurityException()},{throw SecurityException()}){stage,_ -> errors.add(stage)})
  assertEquals(listOf("incoming_call_style","incoming_call_fallback"),errors)
 }
 @Test fun brokenDiagnosticsDoNotPreventFallbackDelivery() {
  var basic=0
  assertTrue(IncomingCallDelivery.post({throw IllegalArgumentException()},{basic++}){_,_ -> throw IllegalStateException()})
  assertEquals(1,basic)
 }
}
