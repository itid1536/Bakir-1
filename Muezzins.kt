package com.bakir.adhan

data class Muezzin(val id: String, val name: String, val normalRes: Int, val fajrRes: Int?)

object Muezzins {
    val all: List<Muezzin> = listOf(
        Muezzin("ali_mulla", "علي أحمد ملا", R.raw.adhan_ali_mulla, R.raw.adhan_ali_mulla_fajr),
        Muezzin("rabeh", "رابح بن دراح", R.raw.adhan_rabeh_bin_darrah, null)
    )

    private val fallbackFajr: Int = R.raw.adhan_ali_mulla_fajr

    fun byId(id: String): Muezzin = all.firstOrNull { it.id == id } ?: all[0]

    /** Fajr falls back to Ali Mulla's Fajr adhan when the muezzin has none. */
    fun resFor(m: Muezzin, prayer: Prayer): Int =
        if (prayer == Prayer.FAJR) (m.fajrRes ?: fallbackFajr) else m.normalRes
}
