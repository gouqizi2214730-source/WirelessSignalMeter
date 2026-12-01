package com.craxiom.networksurvey.ui.rootdiag

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The SIM slot every page shows. 0 follows the live serving cell; 1/2 pins the
 * chosen subscription. The signal page's top-right SIM button cycles it (the
 * same control the Android telephony view uses), the signal page filters its
 * DIAG records by it, and the band-lock page reads the same selection so a lock
 * is written to the SIM the user is looking at.
 */
internal object SimSelection {
    private const val PREFS = "diag_sim_selection"
    private const val KEY = "slot"
    private val state = MutableStateFlow(0)
    val slot: StateFlow<Int> = state

    fun init(context: Context) {
        val saved = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, 0)
        if (saved in 0..2) state.value = saved
    }

    /**
     * The subscription a page renders: the pinned slot when records are
     * SIM-tagged and that slot has a serving cell, otherwise [autoSim] so an
     * idle or out-of-service card never blanks the page.
     */
    fun resolve(simTagged: Boolean, selected: Int, autoSim: Int, hasServing: (Int) -> Boolean): Int =
        if (simTagged && selected in 1..2 && hasServing(selected)) selected else autoSim

    fun set(context: Context, slot: Int) {
        val value = slot.coerceIn(0, 2)
        state.value = value
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY, value).apply()
    }
}
