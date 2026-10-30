package com.jcdevstudio.ayooriderapp.ui

/** Formats the public four-digit order number consistently on Rider actions. */
internal fun String.ayooOrderReference(): String {
    val number = trim().removePrefix("Order").trim().removePrefix("#").trim()
    return if (number.isBlank()) "#----" else "#$number"
}
