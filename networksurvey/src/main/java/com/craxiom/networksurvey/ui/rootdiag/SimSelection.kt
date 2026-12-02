package com.craxiom.networksurvey.ui.rootdiag

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import android.telephony.SubscriptionManager
import kotlinx.coroutines.flow.asStateFlow

internal data class SimTarget(
    val slot: Int = 0,
    val subscriptionId: Int? = null,
    val count: Int = 0,
    val topology: String = "",
) {
    fun isActive(context: Context): Boolean = subscriptionId != null && slot in 1..2 && runCatching {
        val active = context.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList.orEmpty()
        val currentTopology = active.map { "${it.simSlotIndex}:${it.subscriptionId}" }.sorted().joinToString(",")
        active.count { it.simSlotIndex == slot - 1 } == 1 &&
            (topology.isEmpty() || topology == currentTopology) &&
            active.any { it.subscriptionId == subscriptionId && it.simSlotIndex == slot - 1 }
    }.getOrDefault(false)
}

internal data class ModemSimBindings(val primarySlot: Int, val secondarySlot: Int) {
    fun subscription(slot: Int): Int? = when {
        slot !in 1..2 -> null
        slot == primarySlot -> 1
        slot == secondarySlot -> 2
        else -> null
    }

    companion object {
        private val line = Regex("^SIM_MAP primary_slot=([0-2]) secondary_slot=([0-2])$")

        fun parse(output: String): ModemSimBindings? {
            val rows = output.lineSequence().mapNotNull { line.matchEntire(it.trim()) }.toList()
            if (rows.size != 1) return null
            val primary = rows[0].groupValues[1].toInt()
            val secondary = rows[0].groupValues[2].toInt()
            if (primary == secondary) return null
            return ModemSimBindings(primary, secondary)
        }
    }
}

/** All live pages follow the signal page's Android subscription selection. */
internal object SimSelection {
    private const val PREFS = "diag_sim_selection"
    private const val KEY = "slot"
    private val state = MutableStateFlow(SimTarget())
    val target = state.asStateFlow()
    private val modem = MutableStateFlow<ModemSimBindings?>(null)
    val bindings = modem.asStateFlow()
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val saved = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, 0)
        state.value = SimTarget(slot = saved.takeIf { it in 1..2 } ?: 0)
    }

    @JvmStatic
    fun savedSlot(context: Context): Int {
        init(context)
        return state.value.slot
    }

    fun set(context: Context, slot: Int, subscriptionId: Int?, count: Int, topology: String) {
        val next = SimTarget(slot.takeIf { it in 1..2 } ?: 0, subscriptionId?.takeIf { it >= 0 }, count, topology)
        if (state.value == next) return
        if (state.value.count != count || state.value.topology != topology) modem.value = null
        state.value = next
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY, next.slot).apply()
    }

    fun updateBindings(value: ModemSimBindings?) { modem.value = value }

    fun diagnosticSim(tagged: Boolean): Int {
        val selected = state.value
        if (!tagged) return if (selected.count > 1) -1 else 0
        return modem.value?.subscription(selected.slot) ?: if (selected.count > 1) -1 else 0
    }

    /** A pinned or unresolved subscription must never fall back to the other card. */
    fun resolve(simTagged: Boolean, selected: Int, autoSim: Int): Int = when {
        selected == -1 -> -1
        simTagged && selected in 1..2 -> selected
        else -> autoSim
    }
}
