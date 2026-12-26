package com.chill.box.city

import android.app.Activity
import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import androidx.compose.runtime.*
import com.android.billingclient.api.*
import com.android.billingclient.api.BillingClient.BillingResponseCode as Code
import com.chill.box.BuildConfig
import java.io.File
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

// Supports EITHER a single Google Play subscription ("chillbox_premium") with two base plans ("monthly" P1M / "yearly" P1Y)
// OR two separate subscription IDs ("chillbox_premium_monthly" / "chillbox_premium_yearly"),
// plus legacy "chilltown_full" INAPP ownership recognition.
private const val SUB_MAIN_SKU = "chillbox_premium"
private const val SUB_MONTHLY_SKU = "chillbox_premium_monthly"
private const val SUB_YEARLY_SKU = "chillbox_premium_yearly"
private const val LEGACY_INAPP_SKU = "chilltown_full"

private val SUB_SKUS = listOf(SUB_MAIN_SKU, SUB_MONTHLY_SKU, SUB_YEARLY_SKU)
private val ALL_VALID_SKUS = SUB_SKUS.toSet() + LEGACY_INAPP_SKU

private const val SUBS = BillingClient.ProductType.SUBS
private const val INAPP = BillingClient.ProductType.INAPP

private data class SubOfferRef(
    val product: ProductDetails,
    val offerToken: String,
    val formattedPrice: String
)

class Store(context: Context) : TownStore, PurchasesUpdatedListener, BillingClientStateListener {
    private val app = context.applicationContext
    private val trialPrefs = app.getSharedPreferences("chillbox_premium_trial", Context.MODE_PRIVATE)
    private val proof = AtomicFile(File(app.noBackupFilesDir, "town.purchase"))
    private val key = runCatching {
        KeyFactory.getInstance("RSA").generatePublic(
            X509EncodedKeySpec(Base64.decode(BuildConfig.TOWN_PLAY_KEY, Base64.DEFAULT))
        )
    }.getOrNull()
    private val client = BillingClient.newBuilder(app).setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection().build()

    private var monthlyOffer: SubOfferRef? = null
    private var yearlyOffer: SubOfferRef? = null
    private var legacyDetails: ProductDetails? = null
    private var closed = false
    private var connecting = false
    private var revision = 0
    private var acknowledging: String? = null

    private fun valid(p: Purchase): Boolean = runCatching {
        p.packageName == app.packageName &&
            p.products.any { it in ALL_VALID_SKUS } &&
            p.purchaseToken.isNotBlank() &&
            p.purchaseState == Purchase.PurchaseState.PURCHASED &&
            key != null &&
            Signature.getInstance("SHA1withRSA").run {
                initVerify(key)
                update(p.originalJson.toByteArray())
                verify(Base64.decode(p.signature, Base64.DEFAULT))
            }
    }.getOrDefault(false)

    private fun cached() = runCatching {
        val (sig, json) = proof.readFully().decodeToString().split('\n', limit = 2)
        valid(Purchase(json, sig))
    }.getOrDefault(false)

    private fun isLocalTrialActive(): Boolean = key == null && trialPrefs.getBoolean("trial_active", false)

    override var access by mutableStateOf(
        Access(
            when {
                cached() || isLocalTrialActive() -> PayStatus.ACTIVE
                key == null -> PayStatus.TEST
                else -> PayStatus.CONNECTING
            }
        )
    )
        private set

    private fun currentMonthlyPrice(): String? =
        monthlyOffer?.formattedPrice

    private fun currentYearlyPrice(): String? = yearlyOffer?.formattedPrice

    private fun report(status: PayStatus) {
        if (!closed && !access.unlocked) {
            val mp = currentMonthlyPrice()
            val yp = currentYearlyPrice()
            access = Access(status = status, monthlyPrice = mp, yearlyPrice = yp, price = mp ?: yp ?: legacyDetails?.oneTimePurchaseOfferDetails?.formattedPrice)
        }
    }

    override fun restore() {
        if (closed || connecting) return
        if (key == null) {
            access = Access(if (isLocalTrialActive()) PayStatus.ACTIVE else PayStatus.TEST)
            return
        }
        if (client.isReady) return refresh()
        connecting = true
        report(PayStatus.CONNECTING)
        client.startConnection(this)
    }

    override fun onBillingSetupFinished(result: BillingResult) {
        connecting = false
        if (closed) return
        if (result.responseCode == Code.OK) refresh() else report(PayStatus.OFFLINE)
    }

    override fun onBillingServiceDisconnected() {
        connecting = false
        report(PayStatus.OFFLINE)
    }

    private fun refresh() {
        val request = ++revision
        // 1. Check active SUBS first
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(SUBS).build()) { subRes, subList ->
            if (closed || request != revision) return@queryPurchasesAsync
            if (subRes.responseCode != Code.OK) return@queryPurchasesAsync report(PayStatus.OFFLINE)
            val ownedSub = subList.firstOrNull { p -> p.products.any { it in ALL_VALID_SKUS } }
            if (ownedSub != null) return@queryPurchasesAsync handle(ownedSub)

            // 2. Fallback check for legacy INAPP ownership
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(INAPP).build()) { inappRes, inappList ->
                if (closed || request != revision) return@queryPurchasesAsync
                if (inappRes.responseCode != Code.OK) return@queryPurchasesAsync report(PayStatus.OFFLINE)
                val ownedLegacy = inappList.firstOrNull { LEGACY_INAPP_SKU in it.products }
                if (ownedLegacy != null) return@queryPurchasesAsync handle(ownedLegacy)

                proof.delete()
                access = Access(PayStatus.CONNECTING)
                querySubscriptionCatalog(request)
            }
        }
    }

    private fun querySubscriptionCatalog(request: Int) {
        val subItems = SUB_SKUS.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductType(SUBS)
                .setProductId(id)
                .build()
        }
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(subItems).build()) { res, data ->
            if (closed || request != revision) return@queryProductDetailsAsync
            var foundMonthly: SubOfferRef? = null
            var foundYearly: SubOfferRef? = null

            if (res.responseCode == Code.OK) {
                for (pd in data.productDetailsList) {
                    val offers = pd.subscriptionOfferDetails.orEmpty()
                    for (offer in offers) {
                        val recurringPhase = offer.pricingPhases.pricingPhaseList.lastOrNull() ?: continue
                        val period = recurringPhase.billingPeriod.uppercase()
                        val planId = offer.basePlanId.lowercase()
                        val isYearly = period == "P1Y" || planId.contains("year") || planId.contains("annual") || pd.productId == SUB_YEARLY_SKU
                        val isMonthly = period == "P1M" || planId.contains("month") || pd.productId == SUB_MONTHLY_SKU
                        if (isYearly && foundYearly == null) {
                            foundYearly = SubOfferRef(pd, offer.offerToken, recurringPhase.formattedPrice)
                        } else if (isMonthly && foundMonthly == null) {
                            foundMonthly = SubOfferRef(pd, offer.offerToken, recurringPhase.formattedPrice)
                        }
                    }
                }
            }

            monthlyOffer = foundMonthly
            yearlyOffer = foundYearly

            if (foundMonthly != null || foundYearly != null) {
                report(PayStatus.READY)
            } else {
                // Fallback to legacy INAPP SKU if SUBS haven't been created in Play Console yet
                val legacyItem = QueryProductDetailsParams.Product.newBuilder()
                    .setProductType(INAPP)
                    .setProductId(LEGACY_INAPP_SKU)
                    .build()
                client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(legacyItem)).build()) { lRes, lData ->
                    if (closed || request != revision) return@queryProductDetailsAsync
                    legacyDetails = lData.productDetailsList.firstOrNull { it.productId == LEGACY_INAPP_SKU }
                    report(
                        if (lRes.responseCode == Code.OK && legacyDetails?.oneTimePurchaseOfferDetails != null) {
                            PayStatus.READY
                        } else {
                            PayStatus.OFFLINE
                        }
                    )
                }
            }
        }
    }

    override fun buy(activity: Activity, plan: SubscriptionPlan) {
        if (closed || access.unlocked) return
        if (key == null && access.status in listOf(PayStatus.TEST, PayStatus.MISSING)) {
            trialPrefs.edit().putBoolean("trial_active", true).apply()
            access = Access(PayStatus.ACTIVE)
            return
        }
        if (access.status !in listOf(PayStatus.READY, PayStatus.CANCELLED)) return

        val subOffer = when (plan) {
            SubscriptionPlan.YEARLY -> yearlyOffer
            SubscriptionPlan.MONTHLY -> monthlyOffer
        }

        val paramsBuilder = if (subOffer != null) {
            BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(subOffer.product)
                .setOfferToken(subOffer.offerToken)
        } else {
            if (monthlyOffer != null || yearlyOffer != null || plan != SubscriptionPlan.MONTHLY) return
            val legacy = legacyDetails ?: return restore()
            BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(legacy)
                .also { b ->
                    legacy.oneTimePurchaseOfferDetails?.offerToken?.takeIf { it.isNotBlank() }?.let { b.setOfferToken(it) }
                }
        }

        report(PayStatus.CHECKING)
        val flow = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(paramsBuilder.build())).build()
        val res = client.launchBillingFlow(activity, flow)
        if (res.responseCode == Code.ITEM_ALREADY_OWNED) restore()
        else if (res.responseCode != Code.OK) report(PayStatus.ERROR)
    }

    override fun onPurchasesUpdated(result: BillingResult, list: MutableList<Purchase>?) {
        if (closed) return
        ++revision
        when (result.responseCode) {
            Code.OK -> list?.firstOrNull { p -> p.products.any { it in ALL_VALID_SKUS } }?.let(::handle) ?: restore()
            Code.USER_CANCELED -> report(PayStatus.CANCELLED)
            Code.ITEM_ALREADY_OWNED -> restore()
            else -> report(PayStatus.ERROR)
        }
    }

    private fun handle(p: Purchase) {
        if (p.purchaseState == Purchase.PurchaseState.PENDING) return report(PayStatus.PENDING)
        if (!valid(p)) return report(PayStatus.ERROR)
        runCatching {
            val out = proof.startWrite()
            try {
                out.write((p.signature + "\n" + p.originalJson).toByteArray())
                proof.finishWrite(out)
            } catch (e: Exception) {
                proof.failWrite(out)
                throw e
            }
        }.onFailure { report(PayStatus.ERROR); return }
        access = Access(PayStatus.ACTIVE)
        if (!p.isAcknowledged && acknowledging != p.purchaseToken) {
            acknowledging = p.purchaseToken
            client.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
            ) { acknowledging = null }
        }
    }

    override fun close() {
        closed = true
        client.endConnection()
    }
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
            "Тестовый режим: выберите любой тариф, чтобы бесплатно опробовать Premium прямо сейчас.",
            "Test mode: pick either plan to try Premium for free right now."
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
