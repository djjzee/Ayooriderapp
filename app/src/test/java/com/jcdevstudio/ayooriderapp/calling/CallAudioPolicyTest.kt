package com.jcdevstudio.ayooriderapp.calling
import org.junit.Assert.*
import org.junit.Test

class CallAudioPolicyTest {
    private val sdp="v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111 0\r\na=rtpmap:111 opus/48000/2\r\na=fmtp:111 minptime=10;stereo=1;useinbandfec=0;maxaveragebitrate=64000\r\na=ptime:20\r\na=ice-ufrag:example\r\nm=application 9 UDP/DTLS/SCTP webrtc-datachannel\r\na=sctp-port:5000\r\na=max-message-size:262144\r\n"
    @Test fun speechHasLowMonoBitrate(){val tuned=CallAudioPolicy.speechSdp(sdp);assertTrue(tuned.contains("maxaveragebitrate=8000"));assertTrue(tuned.contains("stereo=0"));assertFalse(tuned.contains("stereo=1"));assertFalse(tuned.contains("64000"))}
    @Test fun requestsLossProtectionAndSilenceSuppression(){val tuned=CallAudioPolicy.speechSdp(sdp);assertTrue(tuned.contains("useinbandfec=1"));assertTrue(tuned.contains("usedtx=1"))}
    @Test fun keepsTransportAndMessageChannel(){val tuned=CallAudioPolicy.speechSdp(sdp);assertTrue(tuned.contains("a=ice-ufrag:example"));assertEquals(sdp.substringAfter("m=application"),tuned.substringAfter("m=application"))}
    @Test fun packetDurationAppearsOnlyInAudio(){val tuned=CallAudioPolicy.speechSdp(sdp);assertTrue(tuned.substringBefore("m=application").contains("a=ptime:40"));assertFalse(tuned.substringAfter("m=application").contains("a=ptime:"))}
    @Test fun repeatedTuningIsStable(){val first=CallAudioPolicy.speechSdp(sdp);assertEquals(first,CallAudioPolicy.speechSdp(first))}
    @Test fun missingFmtpIsAdded(){val result=CallAudioPolicy.speechSdp("v=0\nm=audio 9 RTP/SAVPF 111\na=rtpmap:111 opus/48000/2\n");assertTrue(result.contains("a=fmtp:111 "));assertTrue(result.endsWith("\r\n"))}
    @Test fun nonOpusDescriptionsStayUntouched(){val original="v=0\r\nm=audio 9 RTP/SAVPF 0\r\na=rtpmap:0 PCMU/8000\r\n";assertEquals(original,CallAudioPolicy.speechSdp(original))}
    @Test fun congestedNetworkGetsLowerCap(){assertEquals(6000,CallAudioPolicy.bitrateFor(0.09,0.1));assertEquals(6000,CallAudioPolicy.bitrateFor(0.0,0.9))}
    @Test fun healthyNetworkUsesSpeechCap(){assertEquals(8000,CallAudioPolicy.bitrateFor(0.01,0.1))}
}
