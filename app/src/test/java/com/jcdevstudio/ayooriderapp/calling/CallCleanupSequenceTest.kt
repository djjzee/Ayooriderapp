package com.jcdevstudio.ayooriderapp.calling
import org.junit.Assert.*
import org.junit.Test
class CallCleanupSequenceTest {
 @Test fun failedPeerReleaseDoesNotSkipServiceAndAudio() {
  val done=mutableListOf<String>();val errors=mutableListOf<String>()
  CallCleanupSequence.run(listOf("peer" to {throw IllegalStateException("disposed")},"service" to {done.add("service");Unit},"audio" to {done.add("audio");Unit})){stage,_ -> errors.add(stage)}
  assertEquals(listOf("peer"),errors);assertEquals(listOf("service","audio"),done)
 }
 @Test fun multipleFailuresStillReleaseRemainingResources() {
  val errors=mutableListOf<String>();var released=false
  CallCleanupSequence.run(listOf("track" to {throw IllegalStateException()},"source" to {throw SecurityException()},"factory" to {released=true})){stage,_ -> errors.add(stage)}
  assertEquals(listOf("track","source"),errors);assertTrue(released)
 }
 @Test fun successfulReleasesRunInDependencyOrderExactlyOnce() {
  val done=mutableListOf<String>()
  CallCleanupSequence.run(listOf("peer","track","source","factory").map { stage -> stage to {done.add(stage);Unit} }){_,_ -> fail("unexpected failure")}
  assertEquals(listOf("peer","track","source","factory"),done)
 }
 @Test fun failedDiagnosticReportingCannotStrandAudio() {
  var restored=false
  CallCleanupSequence.run(listOf("peer" to {throw IllegalStateException()},"audio" to {restored=true})){_,_ -> throw IllegalStateException("diagnostic unavailable")}
  assertTrue(restored)
 }
}
