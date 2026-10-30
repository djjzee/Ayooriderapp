package com.jcdevstudio.ayooriderapp.ui

/** Accept only signed-in server/provider responses, never an arbitrary payment deep link. */
internal fun paymentAuthorizationUrl(raw:String):Boolean = runCatching {
    if(raw.any { it <= ' ' || it=='\\' })return@runCatching false
    val uri=java.net.URI(raw);val scheme=uri.scheme?.lowercase();val host=uri.host?.lowercase() ?: return@runCatching false
    if(uri.userInfo!=null)return@runCatching false
    if(scheme=="gcash")return@runCatching true
    scheme=="https" && (uri.port==-1 || uri.port==443) && listOf("paymongo.com","gcash.com","mynt.xyz","maya.ph","paymaya.com","shopee.ph","shopeepay.com","grab.com").any { host==it || host.endsWith(".$it") }
}.getOrDefault(false)
