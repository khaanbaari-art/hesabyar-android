package com.hesabyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hesabyar.app.data.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HesabyarRoot(HesabyarDatabase.get(this).dao()) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HesabyarRoot(dao: HesabyarDao) {
    val scope = rememberCoroutineScope()
    val people by dao.observePeople().collectAsState(emptyList())
    val transactions by dao.observeTransactions().collectAsState(emptyList())
    val settings by dao.observeSettings().collectAsState(null)
    var page by remember { mutableStateOf("home") }
    var selected by remember { mutableStateOf<Person?>(null) }
    var showPerson by remember { mutableStateOf(false) }
    var showAmount by remember { mutableStateOf(false) }
    var amountType by remember { mutableStateOf("DEBT_GIVEN") }
    var dark by remember { mutableStateOf(false) }

    LaunchedEffect(settings) { dark = settings?.darkTheme ?: false }
    val emerald = Color(0xFF087F68)
    val lightScheme = lightColorScheme(
        primary = emerald, onPrimary = Color.White, secondary = Color(0xFFB18A3A),
        background = Color(0xFFF5F8F7), surface = Color.White, onBackground = Color(0xFF19332D),
        onSurface = Color(0xFF19332D), surfaceVariant = Color(0xFFEDF3F0), outline = Color(0xFFDCE6E1)
    )
    val darkScheme = darkColorScheme(
        primary = Color(0xFF72D7BC), secondary = Color(0xFFE6C477),
        background = Color(0xFF101B18), surface = Color(0xFF1A2924),
        onBackground = Color(0xFFE7F1EC), onSurface = Color(0xFFE7F1EC),
        surfaceVariant = Color(0xFF263832), outline = Color(0xFF3B5149)
    )
    MaterialTheme(colorScheme = if (dark) darkScheme else lightScheme) {
        if (settings?.userMode.isNullOrBlank()) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text("به حساب‌یار خوش آمدید", style = MaterialTheme.typography.headlineMedium)
                Text("نوع استفاده را انتخاب کنید")
                Spacer(Modifier.height(16.dp))
                Button(onClick = { scope.launch { dao.saveSettings(AppSettings(userMode = "SHOP", darkTheme = dark)) } }, modifier = Modifier.fillMaxWidth()) { Text("دوکاندار هستم") }
                OutlinedButton(onClick = { scope.launch { dao.saveSettings(AppSettings(userMode = "PERSONAL", darkTheme = dark)) } }, modifier = Modifier.fillMaxWidth()) { Text("استفاده شخصی دارم") }
            }
        } else {
            Scaffold(
                topBar = { TopAppBar(
                    title = { Text("حساب‌یار", fontWeight = FontWeight.Bold) },
                    actions = { TextButton(onClick = { page = "settings"; selected = null }) { Text("تنظیمات") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                ) },
                floatingActionButton = { if (page == "people" && selected == null) ExtendedFloatingActionButton(
                    onClick = { showPerson = true }, text = { Text("افزودن شخص") },
                    icon = { Text("+", fontWeight = FontWeight.Bold) },
                    containerColor = emerald, contentColor = Color.White
                ) },
                bottomBar = {
                    NavigationBar {
                        listOf("home" to "خانه", "people" to "افراد", "reports" to "گزارش‌ها").forEach { (key, label) ->
                            NavigationBarItem(selected = page == key, onClick = { page = key; selected = null }, icon = { Text(when(key) { "home" -> "⌂"; "people" -> "♙"; else -> "▤" }) }, label = { Text(label) })
                        }
                    }
                }
            ) { padding ->
                when {
                    page == "home" -> {
                        val balance = transactions.sumOf { when(it.type) { "DEBT_GIVEN" -> it.amount; "PAYMENT_RECEIVED" -> -it.amount; else -> 0L } }
                        Column(
                            Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background).padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text("داشبورد", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = emerald)) {
                                Column(Modifier.padding(22.dp)) {
                                    Text("مجموع طلب باقی‌مانده", color = Color.White.copy(alpha = 0.85f))
                                    Spacer(Modifier.height(10.dp))
                                    Text("$balance ؋", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                                    Text("وضعیت کلی حساب‌های ثبت‌شده", color = Color.White.copy(alpha = 0.75f))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Card(Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("افراد", color = MaterialTheme.colorScheme.primary)
                                        Text("${people.size}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                        Text("ثبت‌شده", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Card(Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("تراکنش‌ها", color = MaterialTheme.colorScheme.primary)
                                        Text("${transactions.size}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                        Text("ثبت‌شده", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    page == "people" && selected == null -> LazyColumn(Modifier.padding(padding).padding(12.dp)) {
                        item { Text("افراد و مشتریان", style = MaterialTheme.typography.headlineSmall) }
                        items(people, key = { it.id }) { p ->
                            val bal = transactions.filter { it.personId == p.id }.sumOf { if(it.type == "DEBT_GIVEN") it.amount else if(it.type == "PAYMENT_RECEIVED") -it.amount else 0L }
                            ListItem(headlineContent = { Text(p.name) }, supportingContent = { Text("مانده: $bal ؋") }, modifier = Modifier.fillMaxWidth().clickable { selected = p })
                            HorizontalDivider()
                        }
                    }
                    page == "people" && selected != null -> {
                        val p = selected!!
                        val tx = transactions.filter { it.personId == p.id }.sortedByDescending { it.createdAt }
                        val bal = tx.sumOf { if(it.type == "DEBT_GIVEN") it.amount else if(it.type == "PAYMENT_RECEIVED") -it.amount else 0L }
                        Column(Modifier.padding(padding).padding(16.dp)) {
                            TextButton(onClick = { selected = null }) { Text("بازگشت") }
                            Text(p.name, style = MaterialTheme.typography.headlineMedium)
                            Text("شماره: ${p.phone}")
                            Text("مانده حساب: $bal ؋", style = MaterialTheme.typography.titleLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { amountType = "DEBT_GIVEN"; showAmount = true }) { Text("افزودن طلب") }
                                OutlinedButton(onClick = { amountType = "PAYMENT_RECEIVED"; showAmount = true }) { Text("ثبت پرداخت") }
                            }
                            Text("تاریخچه", style = MaterialTheme.typography.titleMedium)
                            LazyColumn {
                                items(tx, key = { it.id }) { t ->
                                    ListItem(headlineContent = { Text(t.title) }, supportingContent = { Text(t.details) }, trailingContent = { Text("${if(t.type == "PAYMENT_RECEIVED") "-" else "+"}${t.amount} ؋") })
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                    page == "reports" -> Column(Modifier.padding(padding).padding(16.dp)) {
                        Text("گزارش‌ها", style = MaterialTheme.typography.headlineMedium)
                        Text("تعداد تراکنش‌ها: ${transactions.size}")
                        Text("طلب‌های باقی‌مانده: ${transactions.sumOf { if(it.type == "DEBT_GIVEN") it.amount else if(it.type == "PAYMENT_RECEIVED") -it.amount else 0L }} ؋")
                    }
                    else -> Column(Modifier.padding(padding).padding(16.dp)) {
                        Text("تنظیمات", style = MaterialTheme.typography.headlineMedium)
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text("تم تیره", Modifier.weight(1f))
                            Switch(checked = dark, onCheckedChange = { dark = it; scope.launch { dao.saveSettings((settings ?: AppSettings(userMode = "PERSONAL")).copy(darkTheme = it)) } })
                        }
                        TextButton(onClick = { page = "home" }) { Text("بازگشت به خانه") }
                    }
                }
            }
        }
    }

    if (showPerson) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showPerson = false }, title = { Text("افزودن شخص") }, text = {
            Column { OutlinedTextField(name, { name = it }, label = { Text("نام") }); OutlinedTextField(phone, { phone = it }, label = { Text("شماره تلفن") }) }
        }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { scope.launch { dao.addPerson(Person(name = name.trim(), phone = phone.trim())) }; showPerson = false }) { Text("ذخیره") } }, dismissButton = { TextButton(onClick = { showPerson = false }) { Text("انصراف") } })
    }
    if (showAmount && selected != null) {
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showAmount = false }, title = { Text(if(amountType == "DEBT_GIVEN") "ثبت طلب" else "ثبت پرداخت") }, text = {
            Column { OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("مبلغ به ؋") }); OutlinedTextField(note, { note = it }, label = { Text("توضیحات") }) }
        }, confirmButton = { TextButton(enabled = (amount.toLongOrNull() ?: 0L) > 0, onClick = {
            scope.launch { dao.addTransaction(MoneyTransaction(personId = selected!!.id, type = amountType, amount = amount.toLong(), title = if(amountType == "DEBT_GIVEN") "ثبت طلب" else "دریافت پرداخت", details = note)) }
            showAmount = false
        }) { Text("ثبت") } }, dismissButton = { TextButton(onClick = { showAmount = false }) { Text("انصراف") } })
    }
}
