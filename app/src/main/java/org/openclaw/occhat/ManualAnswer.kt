package org.openclaw.occhat

internal object ManualAnswer {
    fun confirm(text: String): String? = text.takeIf { it.isNotBlank() }
}
