package com.jcdevstudio.ayooriderapp.calling

/** An OEM/framework rejection of CallStyle must not terminate the messaging service. */
internal object IncomingCallDelivery {
    fun post(styled:()->Unit,basic:()->Unit,report:(String,Exception)->Unit):Boolean {
        try { styled();return true }
        catch(error:Exception){try{report("incoming_call_style",error)}catch(_:Exception){}}
        return try { basic();true }
        catch(error:Exception){try{report("incoming_call_fallback",error)}catch(_:Exception){};false}
    }
}
