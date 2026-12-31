package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProxyConnectionTestState
import com.example.data.model.ProxyProtocol
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionProxyConfig
import com.example.data.network.BroadcastProxyNetwork
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SolarGold

private val EmeraldSuccess = Color(0xFF10B981)

/**
 * Subscription & Live Broadcast Proxy Configuration Sheet.
 * When subscription is active and an HTTP or SOCKS5 proxy is provided, all Live Broadcast
 * streams (and optionally channel API calls) route through the configured proxy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionProxySheet(
    config: SubscriptionProxyConfig,
    testState: ProxyConnectionTestState,
    onSaveConfig: (SubscriptionProxyConfig) -> Unit,
    onTestConnection: (ProxyProtocol, String, Int, String, String) -> Unit,
    onClearTestState: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isSubscriptionActive by remember(config) { mutableStateOf(config.isSubscriptionActive) }
    var selectedPlan by remember(config) { mutableStateOf(config.plan) }
    var selectedProtocol by remember(config) { mutableStateOf(config.protocol) }
    var hostInput by remember(config) { mutableStateOf(config.host) }
    var portInput by remember(config) { mutableStateOf(if (config.port in 1..65535) config.port.toString() else "8080") }
    var usernameInput by remember(config) { mutableStateOf(config.username) }
    var passwordInput by remember(config) { mutableStateOf(config.password) }
    var proxyApiRequests by remember(config) { mutableStateOf(config.proxyApiRequests) }
    var showPassword by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { onClearTestState() }
    }

    fun applyParsedProxy(raw: String): Boolean {
        val parsed = BroadcastProxyNetwork.parseProxyString(raw) ?: return false
        parsed.protocol?.let { selectedProtocol = it }
        hostInput = parsed.host
        portInput = parsed.port.toString()
        if (parsed.username.isNotBlank() || parsed.password.isNotBlank()) {
            usernameInput = parsed.username
            passwordInput = parsed.password
        }
        formError = null
        onClearTestState()
        return true
    }

    val cleanHost = BroadcastProxyNetwork.sanitizeHost(hostInput)
    val parsedPort = portInput.trim().toIntOrNull()
    val isEndpointReady = cleanHost.isNotBlank() && BroadcastProxyNetwork.isValidPort(parsedPort)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) Color(0xFF110D1F) else MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
                .testTag("subscription_proxy_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. VIP Subscription Hero Card
            StadiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                accentColor = if (isSubscriptionActive) SolarGold else MaterialTheme.colorScheme.primary
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    if (isSubscriptionActive) {
                                        listOf(SolarGold, BeinVioletBright, BroadcastCyan)
                                    } else {
                                        listOf(BeinVioletDeep, BeinVioletBright, BroadcastCyan)
                                    }
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(
                                            if (isSubscriptionActive) {
                                                listOf(
                                                    SolarGold.copy(alpha = 0.26f),
                                                    BroadcastCyan.copy(alpha = 0.16f)
                                                )
                                            } else {
                                                listOf(
                                                    BeinViolet.copy(alpha = 0.24f),
                                                    BeinVioletDeep.copy(alpha = 0.30f)
                                                )
                                            }
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSubscriptionActive) SolarGold.copy(alpha = 0.55f)
                                        else Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (isSubscriptionActive) SolarGold else BroadcastCyan,
                                    modifier = Modifier.size(25.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "VIP STREAM PASS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.1.sp,
                                        fontSize = 10.sp
                                    ),
                                    fontWeight = FontWeight.Black,
                                    color = if (isSubscriptionActive) SolarGold else BroadcastCyan
                                )
                                Text(
                                    text = "اشتراک ویژه و پروکسی پخش زنده",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Switch(
                                checked = isSubscriptionActive,
                                onCheckedChange = { checked ->
                                    isSubscriptionActive = checked
                                    formError = null
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF0A0814),
                                    checkedTrackColor = SolarGold,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier.testTag("subscription_master_switch")
                            )
                        }

                        // Status summary pill
                        val statusColor = when {
                            isSubscriptionActive && isEndpointReady -> EmeraldSuccess
                            isSubscriptionActive -> SolarGold
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val statusText = when {
                            isSubscriptionActive && isEndpointReady ->
                                "اشتراک فعال · پخش زنده از ${selectedProtocol.shortLabel} ($cleanHost:$parsedPort)"
                            isSubscriptionActive ->
                                "اشتراک فعال است · آدرس و پورت پروکسی را پایین وارد کن"
                            else ->
                                "اشتراک غیرفعال است · پخش زنده به‌صورت مستقیم اجرا می‌شود"
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(statusColor.copy(alpha = if (isDark) 0.14f else 0.10f))
                                .border(
                                    width = 0.8.dp,
                                    color = statusColor.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isSubscriptionActive && isEndpointReady) {
                                    Icons.Rounded.Shield
                                } else {
                                    Icons.Rounded.Public
                                },
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color.White.copy(alpha = 0.92f)
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Plan selection chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SubscriptionPlan.entries.forEach { plan ->
                                val selected = selectedPlan == plan
                                SubscriptionPlanChip(
                                    plan = plan,
                                    selected = selected,
                                    isActivePass = isSubscriptionActive,
                                    onClick = {
                                        selectedPlan = plan
                                        if (!isSubscriptionActive) {
                                            isSubscriptionActive = true
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("subscription_plan_${plan.id}")
                                )
                            }
                        }
                    }
                }
            }

            // 2. Proxy Configuration Card (HTTP / SOCKS5)
            StadiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                accentColor = if (isSubscriptionActive) BroadcastCyan else null,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تنظیمات پروکسی پخش زنده",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "فقط ترافیک بخش پخش زنده از این پروکسی عبور می‌کند",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = {
                                val clipText = clipboard.getText()?.text.orEmpty()
                                if (clipText.isBlank()) {
                                    formError = "متنی در کلیپ‌بورد برای جای‌گذاری پیدا نشد."
                                } else if (!applyParsedProxy(clipText)) {
                                    formError = "فرمت کلیپ‌بورد معتبر نبود (مثال: socks5://host:1080 یا host:8080)."
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = BroadcastCyan.copy(alpha = if (isDark) 0.16f else 0.12f),
                            border = BorderStroke(0.9.dp, BroadcastCyan.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("proxy_paste_clipboard_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = "جای‌گذاری هوشمند پروکسی",
                                    tint = if (isDark) BroadcastCyan else BeinViolet,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "جای‌گذاری",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) BroadcastCyan else BeinViolet
                                )
                            }
                        }
                    }

                    // Protocol Switcher (HTTP vs SOCKS5)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isDark) Color.White.copy(alpha = 0.06f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            )
                            .border(
                                width = 0.8.dp,
                                color = if (isDark) Color.White.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ProxyProtocolPill(
                            label = "HTTP",
                            subtitle = "پروکسی وب",
                            icon = Icons.Rounded.Http,
                            selected = selectedProtocol == ProxyProtocol.HTTP,
                            onClick = {
                                selectedProtocol = ProxyProtocol.HTTP
                                formError = null
                                onClearTestState()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("proxy_protocol_http")
                        )
                        ProxyProtocolPill(
                            label = "SOCKS5",
                            subtitle = "تونل ساکس",
                            icon = Icons.Rounded.Hub,
                            selected = selectedProtocol == ProxyProtocol.SOCKS,
                            onClick = {
                                selectedProtocol = ProxyProtocol.SOCKS
                                formError = null
                                onClearTestState()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("proxy_protocol_socks")
                        )
                    }

                    // Host & Port (LTR layout so IP/hostname and port read naturally)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedTextField(
                                value = hostInput,
                                onValueChange = { incoming ->
                                    if ((incoming.contains("://") || incoming.count { it == ':' } >= 1) &&
                                        applyParsedProxy(incoming)
                                    ) {
                                        return@OutlinedTextField
                                    }
                                    hostInput = incoming.trimStart()
                                    formError = null
                                    onClearTestState()
                                },
                                singleLine = true,
                                label = { Text("Host / IP") },
                                placeholder = { Text("185.10.20.30") },
                                shape = RoundedCornerShape(14.dp),
                                colors = proxyTextFieldColors(isDark),
                                modifier = Modifier
                                    .weight(1.65f)
                                    .testTag("proxy_host_input")
                            )

                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { incoming ->
                                    val digitsOnly = incoming.filter { it.isDigit() }.take(5)
                                    portInput = digitsOnly
                                    formError = null
                                    onClearTestState()
                                },
                                singleLine = true,
                                label = { Text("Port") },
                                placeholder = {
                                    Text(if (selectedProtocol == ProxyProtocol.SOCKS) "1080" else "8080")
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                colors = proxyTextFieldColors(isDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("proxy_port_input")
                            )
                        }

                        // Optional Credentials (Username & Password)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedTextField(
                                value = usernameInput,
                                onValueChange = {
                                    usernameInput = it
                                    formError = null
                                    onClearTestState()
                                },
                                singleLine = true,
                                label = { Text("Username") },
                                placeholder = { Text("اختیاری") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = proxyTextFieldColors(isDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("proxy_username_input")
                            )

                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = {
                                    passwordInput = it
                                    formError = null
                                    onClearTestState()
                                },
                                singleLine = true,
                                label = { Text("Password") },
                                placeholder = { Text("اختیاری") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPassword = !showPassword },
                                        modifier = Modifier.testTag("proxy_toggle_password_visibility")
                                    ) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff
                                            else Icons.Rounded.Visibility,
                                            contentDescription = if (showPassword) "مخفی کردن رمز عبور" else "نمایش رمز عبور",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = proxyTextFieldColors(isDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("proxy_password_input")
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "عبور دریافت لیست و لینک پخش از پروکسی",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "در کنار استریم ویدیو، دریافت شبکه‌های زنده نیز از پروکسی رد می‌شود",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = proxyApiRequests,
                            onCheckedChange = { proxyApiRequests = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = BeinViolet
                            ),
                            modifier = Modifier.testTag("proxy_api_requests_switch")
                        )
                    }
                }
            }

            // Form validation error
            AnimatedVisibility(
                visible = !formError.isNullOrBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                formError?.let { errorText ->
                    ProxyFeedbackBanner(
                        isLoading = false,
                        isSuccess = false,
                        message = errorText
                    )
                }
            }

            // Live connection test feedback
            AnimatedVisibility(
                visible = testState.isTesting || !testState.message.isNullOrBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                ProxyFeedbackBanner(
                    isLoading = testState.isTesting,
                    isSuccess = testState.isSuccess,
                    message = testState.message.orEmpty()
                )
            }

            // Action Buttons: Test Connection + Save & Apply
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val port = portInput.trim().toIntOrNull()
                        if (cleanHost.isBlank()) {
                            formError = "ابتدا آدرس سرور (Host یا IP) را وارد کن."
                        } else if (!BroadcastProxyNetwork.isValidPort(port)) {
                            formError = "پورت معتبر (۱ تا ۶۵۵۳۵) وارد کن."
                        } else {
                            formError = null
                            onTestConnection(
                                selectedProtocol,
                                cleanHost,
                                port!!,
                                usernameInput.trim(),
                                passwordInput
                            )
                        }
                    },
                    enabled = !testState.isTesting,
                    shape = RoundedCornerShape(15.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isDark) BroadcastCyan.copy(alpha = 0.50f)
                        else BeinViolet.copy(alpha = 0.50f)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(50.dp)
                        .testTag("proxy_test_connection_button")
                ) {
                    if (testState.isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = if (isDark) BroadcastCyan else BeinViolet
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.NetworkCheck,
                            contentDescription = null,
                            tint = if (isDark) BroadcastCyan else BeinViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تست اتصال",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) BroadcastCyan else BeinViolet,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = {
                        val port = portInput.trim().toIntOrNull()
                        if (isSubscriptionActive) {
                            if (cleanHost.isBlank()) {
                                formError = "برای فعال‌سازی پروکسی پخش زنده، آدرس سرور (Host/IP) را وارد کن."
                                return@Button
                            }
                            if (!BroadcastProxyNetwork.isValidPort(port)) {
                                formError = "شماره پورت باید بین ۱ تا ۶۵۵۳۵ باشد."
                                return@Button
                            }
                        }
                        val safePort = if (BroadcastProxyNetwork.isValidPort(port)) port!! else 8080
                        formError = null
                        onSaveConfig(
                            SubscriptionProxyConfig(
                                isSubscriptionActive = isSubscriptionActive,
                                plan = selectedPlan,
                                activatedAtMs = if (isSubscriptionActive) {
                                    config.activatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                                } else {
                                    0L
                                },
                                protocol = selectedProtocol,
                                host = cleanHost,
                                port = safePort,
                                username = usernameInput.trim(),
                                password = passwordInput,
                                proxyApiRequests = proxyApiRequests
                            )
                        )
                        onDismiss()
                    },
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSubscriptionActive) BeinViolet else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isSubscriptionActive) Color.White else MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(50.dp)
                        .testTag("proxy_save_apply_button")
                ) {
                    Icon(
                        imageVector = if (isSubscriptionActive) Icons.Rounded.Shield else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (isSubscriptionActive) BroadcastCyan else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSubscriptionActive) "ذخیره و اعمال پروکسی" else "ذخیره (حالت مستقیم)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscriptionPlanChip(
    plan: SubscriptionPlan,
    selected: Boolean,
    isActivePass: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && isActivePass -> SolarGold.copy(alpha = 0.78f)
            selected -> BeinVioletBright.copy(alpha = 0.70f)
            isDark -> Color.White.copy(alpha = 0.14f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        },
        animationSpec = tween(160),
        label = "planBorder"
    )

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) {
                    Brush.verticalGradient(
                        if (isActivePass) {
                            listOf(SolarGold.copy(alpha = 0.22f), BeinViolet.copy(alpha = 0.14f))
                        } else {
                            listOf(BeinViolet.copy(alpha = 0.22f), BeinVioletDeep.copy(alpha = 0.12f))
                        }
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.42f else 0.55f),
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.26f else 0.40f)
                        )
                    )
                }
            )
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = plan.titleFa,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            color = if (selected) {
                if (isActivePass && isDark) SolarGold else MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1
        )
        Text(
            text = plan.badgeFa,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.SemiBold,
            color = if (selected) BroadcastCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            maxLines = 1
        )
    }
}

@Composable
private fun ProxyProtocolPill(
    label: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(11.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(BeinVioletDeep, BeinViolet)
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.48f),
                                    BroadcastCyan.copy(alpha = 0.30f)
                                )
                            ),
                            shape = RoundedCornerShape(11.dp)
                        )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BroadcastCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) Color.White.copy(alpha = 0.80f)
                    else if (isDark) Color.White.copy(alpha = 0.56f)
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProxyFeedbackBanner(
    isLoading: Boolean,
    isSuccess: Boolean?,
    message: String
) {
    val isDark = LocalIsDarkTheme.current
    val accent = when {
        isLoading -> BroadcastCyan
        isSuccess == true -> EmeraldSuccess
        else -> LiveCrimson
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = if (isDark) 0.14f else 0.10f))
            .border(0.9.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("proxy_test_result_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(17.dp),
                strokeWidth = 2.dp,
                color = BroadcastCyan
            )
        } else {
            Icon(
                imageVector = if (isSuccess == true) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (isDark) Color.White.copy(alpha = 0.94f) else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun proxyTextFieldColors(isDark: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = if (isDark) BroadcastCyan else BeinViolet,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.45f else 0.60f),
    focusedLabelColor = if (isDark) BroadcastCyan else BeinViolet,
    focusedContainerColor = if (isDark) Color.White.copy(alpha = 0.04f) else MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = if (isDark) Color.White.copy(alpha = 0.02f) else MaterialTheme.colorScheme.surface
)
