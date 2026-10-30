package com.jcdevstudio.ayooriderapp.ui

/** Payment bookkeeping stays in the record; show only useful delivery instructions. */
internal fun riderDeliveryNote(note:String?):String? = note
    ?.replace(Regex("Browser (?:multi-store )?PayMongo checkout [^\\r\\n]+?\\. Payment confirmed before vendor notification\\."), "")
    ?.trim()?.takeIf { it.isNotBlank() }
