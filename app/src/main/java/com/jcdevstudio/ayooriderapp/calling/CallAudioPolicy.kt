package com.jcdevstudio.ayooriderapp.calling

/** Speech-first Opus: codec bitrate excludes RTP/UDP/IP, TURN and HTTPS overhead. */
object CallAudioPolicy {
    const val NORMAL_BPS = 8000
    const val WEAK_BPS = 6000
    const val PACKET_MS = 40
    fun bitrateFor(loss: Double, roundTripSeconds: Double): Int =
        if (loss >= 0.08 || roundTripSeconds >= 0.8) WEAK_BPS else NORMAL_BPS

    fun speechSdp(sdp: String): String {
        val lines = sdp.replace("\r\n", "\n").trimEnd().split('\n').toMutableList()
        val opus = lines.mapNotNull { Regex("a=rtpmap:(\\d+) opus/48000(?:/2)?", RegexOption.IGNORE_CASE).matchEntire(it)?.groupValues?.get(1) }.toSet()
        if (opus.isEmpty()) return sdp
        val keys = setOf("maxaveragebitrate", "maxplaybackrate", "sprop-maxcapturerate", "stereo", "sprop-stereo", "useinbandfec", "usedtx")
        for (pt in opus) {
            val prefix = "a=fmtp:$pt "
            val index = lines.indexOfFirst { it.startsWith(prefix) }
            val old = if (index >= 0) lines[index].removePrefix(prefix).split(';').map { it.trim() }.filter { it.isNotBlank() && it.substringBefore('=').lowercase() !in keys } else emptyList()
            val params = old + listOf("maxaveragebitrate=$NORMAL_BPS", "maxplaybackrate=16000", "sprop-maxcapturerate=16000", "stereo=0", "sprop-stereo=0", "useinbandfec=1", "usedtx=1")
            val updated = prefix + params.joinToString(";")
            if (index >= 0) lines[index] = updated else lines.add(lines.indexOfFirst { it.startsWith("a=rtpmap:$pt ") } + 1, updated)
        }
        // Change packet duration only inside the audio media section, never SCTP/video sections.
        var audio = false
        val result = mutableListOf<String>()
        for (line in lines) {
            if (line.startsWith("m=")) {
                if (audio) result.add("a=ptime:$PACKET_MS")
                audio = line.startsWith("m=audio ")
            }
            if (!(audio && (line.startsWith("a=ptime:") || line.startsWith("a=maxptime:")))) result.add(line)
        }
        if (audio) result.add("a=ptime:$PACKET_MS")
        return result.joinToString("\r\n", postfix = "\r\n")
    }
}
