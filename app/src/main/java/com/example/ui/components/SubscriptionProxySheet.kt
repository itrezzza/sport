package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.Crm
import com.example.auth.SessionStore
import com.example.data.model.SubscriptionProxyConfig
import com.example.rows
import com.example.s
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

private fun networkName(id: String) = when(id) {
    "trc20" -> "TRON · TRC20"
    "bep20" -> "BNB Smart Chain · BEP20"
    else -> id
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionProxySheet(config: SubscriptionProxyConfig, onSignIn: () -> Unit, onDismiss: () -> Unit) {
    val account by SessionStore.user.collectAsStateWithLifecycle()
    val data by Crm.shop.collectAsStateWithLifecycle()
    val error by Crm.shopError.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var busy by remember { mutableStateOf(false) }
    var feedback by remember(account) { mutableStateOf("") }
    val order = data?.optJSONObject("order")
    val plans = data?.rows("plans").orEmpty()
    val networks = data?.optJSONArray("networks")?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()
    var plan by remember(account, plans.map { it.s("id") }) { mutableStateOf(plans.firstOrNull()?.s("id")) }
    var chain by remember(account, networks) { mutableStateOf(networks.firstOrNull()) }
    val last = data?.optJSONObject("last")
    LaunchedEffect(account) { Crm.refreshShop() }
    LaunchedEffect(order?.s("id")) { feedback = "" }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(38.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (config.isSubscriptionActive) "اشتراک ویژه فعال است" else "اشتراک ویژه خط بازی",
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(if (config.isBroadcastProxyActive) "بدون تبلیغات · پخش ویژه فعال" else "تماشای بدون تبلیغات",
                                style = MaterialTheme.typography.bodyMedium)
                            if (config.isSubscriptionActive) Text("پایان اعتبار به وقت تهران · " +
                                data?.s("expires").orEmpty().replace('T', ' '), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                account?.email?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                when {
                    account == null -> {
                        Text("برای خرید و پیگیری اشتراک با حساب گوگل وارد شوید.")
                        Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) { Text("ورود با گوگل") }
                    }
                    error.isNotEmpty() -> Text(error, color = MaterialTheme.colorScheme.error)
                    data == null -> CircularProgressIndicator()
                    order != null -> {
                        var tick by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
                        LaunchedEffect(order.s("id")) {
                            while (true) { tick = SystemClock.elapsedRealtime(); delay(1000L) }
                        }
                        val left = (order.getLong("deadline") - data!!.getLong("now") -
                            (tick - data!!.getLong("receivedAt")).coerceAtLeast(0L) / 1000).coerceAtLeast(0)
                        Text(networkName(order.s("network")) + " · " +
                            when (order.s("plan")) { "monthly" -> "۳۰ روز"; "quarterly" -> "۹۰ روز"; else -> "۳۶۵ روز" },
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (left > 0) {
                            Text("مهلت واریز " + String.format(Locale.US,"%02d:%02d",left/60,left%60))
                            Text("در کیف پول خود فقط روی شبکه انتخاب‌شده تتر بفرستید. مبلغ دریافتی باید دقیقاً با فاکتور برابر باشد. کارمزد را جداگانه بپردازید.")
                            for ((label, key) in listOf("مبلغ دقیق (USDT)" to "amount", "آدرس دریافت" to "wallet")) {
                                OutlinedCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(label, Modifier.weight(1f))
                                            TextButton(onClick = {
                                                clipboard.setText(AnnotatedString(order.getString(key)))
                                                feedback = "کپی شد"
                                            }) { Text("کپی") }
                                        }
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(order.getString(key), fontWeight = FontWeight.Bold,
                                                style = if (key == "amount") MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                            Text("در انتظار تأیید شبکه · اشتراک پس از تأیید خودکار فعال می‌شود. دوباره پرداخت نکنید.")
                        } else Text("مهلت تمام شد. اگر پرداخت کرده‌اید دوباره واریز نکنید و وضعیت را بررسی کنید.")
                        Text("شماره سفارش " + order.s("id"), style = MaterialTheme.typography.bodySmall)
                    }
                    else -> {
                        if (last != null) {
                            val paid = !last.isNull("paid")
                            Text(if (paid) "آخرین پرداخت تأیید شد · " + last.s("amount") + " USDT"
                                else "مهلت سفارش قبلی تمام شد. اگر واریز کرده‌اید، دوباره پرداخت نکنید. با شماره سفارش پیگیری کنید.",
                                color = if (paid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            Text(last.s("id"), style = MaterialTheme.typography.bodySmall)
                        }
                        if (plans.isEmpty() || networks.isEmpty()) Text("فروش اشتراک در حال حاضر غیرفعال است.")
                        else {
                            Text("مدت اشتراک", fontWeight = FontWeight.Bold)
                            plans.forEach { p ->
                                val selected = plan == p.s("id")
                                Surface(onClick = { plan = p.s("id") }, shape = RoundedCornerShape(15.dp),
                                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected, onClick = null)
                                        Text("  " + p.s("days") + " روز", Modifier.weight(1f))
                                        Text(p.s("price") + " USDT", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text("شبکه پرداخت", fontWeight = FontWeight.Bold)
                            networks.forEach { n ->
                                FilterChip(selected = n == chain, onClick = { chain = n },
                                    label = { Text(networkName(n)) }, modifier = Modifier.fillMaxWidth())
                            }
                            Text("فاکتور ۳۰ دقیقه اعتبار دارد. برای شناسایی واریز، مبلغ دقیق کمی کمتر از قیمت پلن است. بعد از صدور، شبکه تا پایان مهلت قابل تغییر نیست.",
                                style = MaterialTheme.typography.bodySmall)
                            Button(enabled = !busy && chain != null && plan != null, modifier = Modifier.fillMaxWidth(), onClick = {
                                val selected = plans.firstOrNull { it.s("id") == plan } ?: return@Button
                                val token = SessionStore.token ?: return@Button
                                val payload = JSONObject().put("plan", plan).put("network", chain).put("price",selected.s("price"))
                                busy = true
                                feedback = ""
                                scope.launch {
                                    try {
                                        Crm.post("/api/subscription/orders", payload, token)
                                        Crm.refreshShop()
                                        feedback = "در حال دریافت فاکتور…"
                                    } catch (e: CancellationException) { throw e }
                                    catch (e: Exception) { feedback = if (e is IllegalStateException) e.message.orEmpty() else "ارتباط برقرار نشد. وضعیت را بررسی کنید." }
                                    finally { busy = false }
                                }
                            }) { Text(if (config.isSubscriptionActive) "دریافت فاکتور تمدید" else "دریافت فاکتور خرید") }
                        }
                    }
                }
                if (feedback.isNotEmpty()) Text(feedback)
                if (account != null) OutlinedButton(onClick = { Crm.refreshShop() }, modifier = Modifier.fillMaxWidth()) { Text("بررسی وضعیت") }
            }
        }
    }
}
