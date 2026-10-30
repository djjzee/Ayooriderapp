package com.jcdevstudio.ayooriderapp.ui

fun normalizeRiderMobile(value: String): String {
    var digits = value.filter { it in '0'..'9' }
    if (digits.startsWith("63") && digits.length > 10) digits = digits.drop(2)
    if (digits.startsWith("0")) digits = digits.drop(1)
    return digits.take(10)
}

// Advisory strength indicator; the registration minimum remains eight characters.
fun riderPasswordStrength(password: String): Int {
    if (password.isEmpty()) return 0
    if (password.length < 8) return 1
    val types = listOf(
        password.any { it in 'a'..'z' },
        password.any { it in 'A'..'Z' },
        password.any { it in '0'..'9' },
        password.any { !it.isLetterOrDigit() }
    ).count { it }
    return when {
        password.length >= 12 && types >= 3 -> 4
        types >= 3 -> 3
        types >= 2 -> 2
        else -> 1
    }
}
