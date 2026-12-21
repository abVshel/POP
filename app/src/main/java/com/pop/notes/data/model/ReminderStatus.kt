package com.pop.notes.data.model

enum class ReminderStatus(val label: String) {
    PENDING("TERJADWAL"),
    SNOOZED("DITUNDA"),
    DONE("SELESAI");

    fun isActive(): Boolean = this == PENDING || this == SNOOZED

    companion object {
        fun fromName(raw: String?): ReminderStatus {
            if (raw.isNullOrBlank()) return PENDING
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
        }
    }
}
