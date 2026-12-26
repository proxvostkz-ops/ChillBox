package com.chill.box.city

import android.app.Activity
import java.util.Locale

enum class PayStatus { CONNECTING, READY, MISSING, OFFLINE, PENDING, CANCELLED, CHECKING, ERROR, ACTIVE, TEST }

enum class SubscriptionPlan { MONTHLY, YEARLY }

data class Access(
    val status: PayStatus,
    val monthlyPrice: String? = null,
    val yearlyPrice: String? = null,
    val price: String? = monthlyPrice
) {
    val unlocked get() = status == PayStatus.ACTIVE
}

object PremiumPlanPricing {
    // Configured Play Console regional tiers:
    // Monthly: 500 ₸ (KZ) | 100 ₽ (RU) | $1.99 (USD/Global)
    // Yearly:  4 500 ₸ (KZ) | 900 ₽ (RU) | $20 (USD/Global)
    fun fallbackPrice(plan: SubscriptionPlan): String {
        val country = Locale.getDefault().country.uppercase(Locale.ROOT)
        return when (country) {
            "KZ" -> if (plan == SubscriptionPlan.MONTHLY) "500 ₸" else "4 500 ₸"
            "RU" -> if (plan == SubscriptionPlan.MONTHLY) "100 ₽" else "900 ₽"
            else -> if (plan == SubscriptionPlan.MONTHLY) "$1.99" else "$20"
        }
    }
}

interface TownStore {
    val access: Access
    fun restore()
    fun buy(activity: Activity, plan: SubscriptionPlan = SubscriptionPlan.MONTHLY)
    fun close()
}
