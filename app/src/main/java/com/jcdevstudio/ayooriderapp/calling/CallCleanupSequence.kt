package com.jcdevstudio.ayooriderapp.calling

/** One failed native/audio release must never skip the other resources. */
internal object CallCleanupSequence {
    fun run(actions:List<Pair<String,()->Unit>>,onFailure:(String,Exception)->Unit) {
        for((stage,release) in actions)try { release() }catch(error:Exception){try{onFailure(stage,error)}catch(_:Exception){ /* Reporting must not strand audio resources. */ }}
    }
}
