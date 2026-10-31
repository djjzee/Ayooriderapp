package com.jcdevstudio.ayooriderapp.ui

/**
 * View-only amount. The backend rechecks the order, prepaid ledger and exact
 * collection during delivery; Android must never authorize or infer a payment.
 */
internal fun securePabiliCodDueCents(
    finalCents: Long,
    verifiedNetPrepaidCents: Long,
    serverDueCents: Long?
): Long {
    val calculatedDue = (finalCents.coerceAtLeast(0L) -
        verifiedNetPrepaidCents.coerceAtLeast(0L)).coerceAtLeast(0L)
    return (serverDueCents ?: calculatedDue).coerceAtLeast(0L)
}

/**
 * Shop & Deliver drop-off action label only; does not confirm a payment.
 * The remaining amount must come from backend-verified payment records.
 */
internal fun securePabiliDropoffButtonLabel(codDueCents: Long): String =
    if (codDueCents <= 0L) "Delivered"
    else "Customer Collect: " +
        String.format(java.util.Locale.US, "₱%,.2f", codDueCents / 100.0)
