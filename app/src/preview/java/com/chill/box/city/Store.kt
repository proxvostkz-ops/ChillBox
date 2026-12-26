package com.chill.box.city

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.*

// Compiled only for com.coldstar.chillbox.preview. No store or money involved.
class Store(context: Context) : TownStore {
    private val prefs = context.applicationContext.getSharedPreferences("preview_only", Context.MODE_PRIVATE)
    override var access by mutableStateOf(Access(if (prefs.getBoolean("demo", false)) PayStatus.ACTIVE else PayStatus.TEST))
        private set
    override fun restore() {}
    override fun buy(activity: Activity, plan: SubscriptionPlan) {
        prefs.edit().putBoolean("demo", true).apply()
        access = Access(PayStatus.ACTIVE)
    }
    override fun close() {}
}

@Composable internal fun TestEntry(store: TownStore) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val monthlyLabel = PremiumPlanPricing.fallbackPrice(SubscriptionPlan.MONTHLY)
    val yearlyLabel = PremiumPlanPricing.fallbackPrice(SubscriptionPlan.YEARLY)
    val act = generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }
        .filterIsInstance<Activity>()
        .firstOrNull()

    Label(
        com.chill.box.core.tr(
            "Тестовая сборка: выберите любой тариф — платежи не списываются.",
            "Preview build: pick either plan — no charges are made."
        )
    )
    Action(
        com.chill.box.core.tr("⭐ Годовая • $yearlyLabel / год", "⭐ Yearly • $yearlyLabel / yr"),
        primary = true
    ) {
        act?.let { store.buy(it, SubscriptionPlan.YEARLY) }
    }
    Action(
        com.chill.box.core.tr("Месячная • $monthlyLabel / мес", "Monthly • $monthlyLabel / mo"),
        primary = false
    ) {
        act?.let { store.buy(it, SubscriptionPlan.MONTHLY) }
    }
}
