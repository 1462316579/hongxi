package com.example.myandroidapp.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { UserRepository() }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var current by remember { mutableStateOf<JsonObject?>(null) }
    var levels by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var actionMsg by remember { mutableStateOf<String?>(null) }

    fun asInt(obj: JsonObject?, key: String): Int = runCatching { obj?.get(key)?.takeIf { !it.isJsonNull }?.asInt ?: 0 }.getOrDefault(0)
    fun asStr(obj: JsonObject?, key: String, def: String = ""): String = runCatching { obj?.get(key)?.takeIf { !it.isJsonNull }?.asString ?: def }.getOrDefault(def)
    fun asBool(obj: JsonObject?, key: String): Boolean = runCatching {
        val e = obj?.get(key) ?: return@runCatching false
        if (e.isJsonPrimitive && e.asJsonPrimitive.isBoolean) e.asBoolean else e.asInt != 0
    }.getOrDefault(false)

    fun load() {
        if (!SessionManager.isLoggedIn) { loading = false; error = "请先登录后查看会员信息"; return }
        loading = true; error = null
        scope.launch {
            runCatching { repo.fetchMemberInfo() }
                .onSuccess { res ->
                    val data = if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
                    current = if (data.has("current") && data.get("current").isJsonObject) data.getAsJsonObject("current") else data
                    val arr = when {
                        data.has("levels") && data.get("levels").isJsonArray -> data.getAsJsonArray("levels")
                        res.has("levels") && res.get("levels").isJsonArray -> res.getAsJsonArray("levels")
                        else -> com.google.gson.JsonArray()
                    }
                    levels = arr.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
                    loading = false
                }
                .onFailure { error = it.message; loading = false }
        }
    }

    LaunchedEffect(Unit) { load() }

    val isVip = asBool(current, "is_vip") || (asInt(current, "end_time") > (System.currentTimeMillis() / 1000L).toInt())
    val groupName = asStr(current, "group_name", SessionManager.user?.groupLabel?.takeIf { it.isNotBlank() } ?: "普通用户")
    val endTime = asInt(current, "end_time")
    val expireText = if (endTime > 0) {
        val d = Date(endTime * 1000L)
        "有效期至 " + SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(d)
    } else "尚未开通会员"

    var showRedeem by remember { mutableStateOf(false) }
    var redeemCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    // buy/payment states
    var pendingGoods by remember { mutableStateOf<JsonObject?>(null) }
    var showBuyChoice by remember { mutableStateOf(false) }
    var showPayMethod by remember { mutableStateOf(false) }
    var payOrderCode by remember { mutableStateOf("") }
    var payAmount by remember { mutableStateOf(0.0) }
    var paymentConfig by remember { mutableStateOf<JsonObject?>(null) }
    var selectedMethod by remember { mutableStateOf("") }
    var selectedPayType by remember { mutableStateOf("") }
    var showPayResult by remember { mutableStateOf(false) }
    var payUrl by remember { mutableStateOf("") }
    var qrCode by remember { mutableStateOf("") }

    fun openPayLink(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure { actionMsg = "无法打开支付链接" }
    }

    fun startBuy(goods: JsonObject) {
        pendingGoods = goods
        val points = asInt(goods, "points")
        val price = asStr(goods, "price")
        val canPoints = points > 0
        val canMoney = price.isNotBlank() && price != "0" && price != "0.0"
        if (!canPoints && !canMoney) { actionMsg = "该套餐未配置价格"; return }
        if (canPoints && canMoney) {
            showBuyChoice = true
        } else {
            val payType = if (canPoints) "points" else "money"
            // direct confirm
            scope.launch {
                busy = true
                runCatching {
                    val res = repo.buyMallGoods(asInt(goods, "goods_id").takeIf { it > 0 } ?: asInt(goods, "id"), payType)
                    if (payType == "money") {
                        payOrderCode = asStr(res, "order_code", asStr(res, "order_id"))
                        payAmount = asStr(res, "price", price).toDoubleOrNull() ?: (price.toDoubleOrNull() ?: 0.0)
                        val cfg = repo.fetchPaymentConfig()
                        val cfgData = if (cfg.has("data") && cfg.get("data").isJsonObject) cfg.getAsJsonObject("data") else cfg
                        paymentConfig = cfgData
                        val methods = if (cfgData.has("methods") && cfgData.get("methods").isJsonArray) cfgData.getAsJsonArray("methods") else com.google.gson.JsonArray()
                        val first = methods.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                        selectedMethod = asStr(first, "type")
                        val pts = first?.get("paytypes")?.takeIf { it.isJsonArray }?.asJsonArray
                        selectedPayType = pts?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject?.let { asStr(it, "type") }.orEmpty()
                        showPayMethod = true
                    } else {
                        actionMsg = asStr(res, "msg", "购买成功")
                        load()
                    }
                }.onFailure { actionMsg = "购买失败：${it.message}" }
                busy = false
            }
        }
    }

    Scaffold(containerColor = Color.Transparent, topBar = {
        TopAppBar(
            title = { Text("会员中心", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
            actions = { IconButton(onClick = { load() }) { AppIcon("refresh_rounded", contentDescription = "刷新") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )
    }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error ?: "加载失败", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp)); Button(onClick = { load() }) { Text("重试") }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    // 当前会员卡片（对齐 maccms10-app）
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 1.dp,
                        shadowElevation = 1.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF2C76B).copy(alpha = 0.35f))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(50.dp).clip(CircleShape).background(
                                        Brush.linearGradient(listOf(Color(0xFFFFD88A), Color(0xFFF2A93B)))
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppIcon("workspace_premium_rounded", contentDescription = null, tint = Color(0xFF291706), size = 27.sp)
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(groupName, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Spacer(Modifier.height(4.dp))
                                    Text(if (isVip) expireText else "当前未开通会员", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Box(
                                    Modifier.background(
                                        if (isVip) Color(0xFFF2A93B).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(999.dp)
                                    ).padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(if (isVip) "会员有效" else "普通用户", fontSize = 12.sp, color = if (isVip) Color(0xFFB26A00) else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("当前积分 ${SessionManager.user?.points ?: 0}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                Surface(
                                    onClick = { showRedeem = true },
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFF2A93B).copy(alpha = 0.14f)
                                ) {
                                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AppIcon("confirmation_number", contentDescription = null, tint = Color(0xFFB26A00), size = 16.sp)
                                        Spacer(Modifier.width(6.dp))
                                        Text("充值卡兑换", fontSize = 12.sp, color = Color(0xFFB26A00), fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Text("会员套餐", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text("选择适合你的会员套餐", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (levels.isEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                AppIcon("workspace_premium_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 36.sp)
                                Spacer(Modifier.height(8.dp))
                                Text("暂无会员套餐", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(levels) { level ->
                        val name = asStr(level, "name", "会员套餐")
                        val group = asStr(level, "group_name")
                        val days = asInt(level, "days")
                        val points = asInt(level, "points")
                        val price = asStr(level, "price")
                        val hasPrice = price.isNotBlank() && price != "0" && price != "0.0"
                        val hasPoints = points > 0
                        val priceText = listOfNotNull(if (hasPoints) "$points 积分" else null, if (hasPrice) "¥$price" else null).joinToString(" / ")
                        val details = listOfNotNull(if (group.isNotBlank()) "VIP会员组：$group" else null, if (days > 0) "VIP天数：$days 天" else null).joinToString(" · ")

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 1.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { startBuy(level) }
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                AppIcon("stars_rounded", contentDescription = null, tint = Color(0xFFF2A93B), size = 25.sp)
                                Spacer(Modifier.width(13.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    if (details.isNotBlank()) {
                                        Spacer(Modifier.height(5.dp))
                                        Text(details, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(priceText.ifBlank { "-" }, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF2A93B))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRedeem) {
        AlertDialog(
            onDismissRequest = { showRedeem = false },
            title = { Text("充值卡兑换") },
            text = { OutlinedTextField(value = redeemCode, onValueChange = { redeemCode = it }, label = { Text("请输入充值卡卡密") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val code = redeemCode.trim()
                    if (code.isBlank()) return@TextButton
                    busy = true
                    scope.launch {
                        runCatching { repo.redeemCard(code) }
                            .onSuccess { actionMsg = "兑换成功"; showRedeem = false; redeemCode = ""; load() }
                            .onFailure { actionMsg = "兑换失败：${it.message}" }
                        busy = false
                    }
                }) { Text("兑换") }
            },
            dismissButton = { TextButton(onClick = { showRedeem = false }) { Text("取消") } }
        )
    }

    if (showBuyChoice && pendingGoods != null) {
        val g = pendingGoods!!
        val name = asStr(g, "name", "会员套餐")
        val points = asInt(g, "points")
        val price = asStr(g, "price")
        AlertDialog(
            onDismissRequest = { showBuyChoice = false },
            title = { Text(name) },
            text = {
                Column {
                    Text("请选择购买方式", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    if (points > 0) {
                        FilledTonalButton(onClick = {
                            showBuyChoice = false
                            busy = true
                            scope.launch {
                                runCatching { repo.buyMallGoods(asInt(g, "goods_id").takeIf { it > 0 } ?: asInt(g, "id"), "points") }
                                    .onSuccess { res -> actionMsg = asStr(res, "msg", "购买成功"); load() }
                                    .onFailure { actionMsg = "购买失败：${it.message}" }
                                busy = false
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("积分购买（$points 积分）") }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (price.isNotBlank() && price != "0" && price != "0.0") {
                        Button(onClick = {
                            showBuyChoice = false
                            busy = true
                            scope.launch {
                                runCatching {
                                    val res = repo.buyMallGoods(asInt(g, "goods_id").takeIf { it > 0 } ?: asInt(g, "id"), "money")
                                    payOrderCode = asStr(res, "order_code", asStr(res, "order_id"))
                                    payAmount = asStr(res, "price", price).toDoubleOrNull() ?: (price.toDoubleOrNull() ?: 0.0)
                                    val cfg = repo.fetchPaymentConfig()
                                    val cfgData = if (cfg.has("data") && cfg.get("data").isJsonObject) cfg.getAsJsonObject("data") else cfg
                                    paymentConfig = cfgData
                                    val methods = if (cfgData.has("methods") && cfgData.get("methods").isJsonArray) cfgData.getAsJsonArray("methods") else com.google.gson.JsonArray()
                                    val first = methods.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                                    selectedMethod = asStr(first, "type")
                                    val pts = first?.get("paytypes")?.takeIf { it.isJsonArray }?.asJsonArray
                                    selectedPayType = pts?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject?.let { asStr(it, "type") }.orEmpty()
                                    if (selectedMethod.isBlank()) error("后台未配置支付方式")
                                    showPayMethod = true
                                }.onFailure { actionMsg = "购买失败：${it.message}" }
                                busy = false
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("金额购买（¥$price）") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showBuyChoice = false }) { Text("取消") } }
        )
    }

    if (showPayMethod && paymentConfig != null) {
        val methods = if (paymentConfig!!.has("methods") && paymentConfig!!.get("methods").isJsonArray) paymentConfig!!.getAsJsonArray("methods").mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject } else emptyList()
        val currentMethodObj = methods.firstOrNull { asStr(it, "type") == selectedMethod } ?: methods.firstOrNull()
        val payTypes = currentMethodObj?.get("paytypes")?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }.orEmpty()
        AlertDialog(
            onDismissRequest = { showPayMethod = false },
            title = { Text("选择支付方式") },
            text = {
                Column {
                    Text("订单金额：¥${String.format("%.2f", payAmount)}")
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        methods.forEach { m ->
                            val t = asStr(m, "type")
                            FilterChip(selected = selectedMethod == t, onClick = {
                                selectedMethod = t
                                val pts = m.get("paytypes")?.takeIf { it.isJsonArray }?.asJsonArray
                                selectedPayType = pts?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject?.let { asStr(it, "type") }.orEmpty()
                            }, label = { Text(asStr(m, "name", t)) })
                        }
                    }
                    if (payTypes.size > 1) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            payTypes.forEach { p ->
                                val t = asStr(p, "type")
                                FilterChip(selected = selectedPayType == t, onClick = { selectedPayType = t }, label = { Text(asStr(p, "name", t)) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    busy = true
                    scope.launch {
                        runCatching { repo.goPay(payOrderCode, selectedMethod, selectedPayType) }
                            .onSuccess { payRes ->
                                payUrl = asStr(payRes, "pay_url")
                                qrCode = asStr(payRes, "code_url", asStr(payRes, "qr_code"))
                                if (payUrl.isBlank() && qrCode.isBlank()) {
                                    actionMsg = "未获取到支付链接"
                                } else {
                                    showPayMethod = false
                                    showPayResult = true
                                }
                            }
                            .onFailure { actionMsg = it.message ?: "获取支付信息失败" }
                        busy = false
                    }
                }) { Text("去支付") }
            },
            dismissButton = { TextButton(onClick = { showPayMethod = false }) { Text("取消") } }
        )
    }

    if (showPayResult) {
        AlertDialog(
            onDismissRequest = { showPayResult = false },
            title = { Text("完成支付") },
            text = {
                Column {
                    Text("订单号：$payOrderCode")
                    if (qrCode.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(qrCode, fontSize = 12.sp) }
                    if (payUrl.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(payUrl, fontSize = 12.sp) }
                    Spacer(Modifier.height(8.dp))
                    Text("支付完成后点击“我已支付”刷新会员状态。")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { repo.queryPaymentOrder(payOrderCode) }
                            .onSuccess { status ->
                                val st = asInt(status, "order_status")
                                if (st == 1) {
                                    showPayResult = false
                                    actionMsg = "支付成功"
                                    load()
                                } else {
                                    actionMsg = "尚未收到支付结果，请稍后再试"
                                }
                            }
                            .onFailure { actionMsg = "查询失败：${it.message}" }
                    }
                }) { Text("我已支付") }
            },
            dismissButton = {
                Row {
                    val link = payUrl.ifBlank { qrCode }
                    if (link.isNotBlank()) TextButton(onClick = { openPayLink(link) }) { Text("打开支付") }
                    TextButton(onClick = { showPayResult = false }) { Text("关闭") }
                }
            }
        )
    }

    actionMsg?.let { msg ->
        AlertDialog(onDismissRequest = { actionMsg = null }, confirmButton = { TextButton(onClick = { actionMsg = null }) { Text("知道了") } }, text = { Text(msg) })
    }
}
