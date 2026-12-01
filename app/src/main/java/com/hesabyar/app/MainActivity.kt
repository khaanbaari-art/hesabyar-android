package com.hesabyar.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hesabyar.app.data.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HesabyarRoot(HesabyarDatabase.get(this).dao()) }
    }
}
private fun cash(n: Long) = NumberFormat.getNumberInstance(Locale.US).format(n) + " ؋"
private fun dateTime(n: Long) = SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()).format(Date(n))
private fun kind(s: String) = when(s) {
    "DEBT_GIVEN" -> "ثبت طلب"; "PAYMENT_RECEIVED" -> "دریافت پرداخت"
    "INCOME" -> "درآمد"; "EXPENSE" -> "هزینه"; "SALE" -> "فروش"; "PURCHASE" -> "خرید"; else -> s
}
private fun balance(list: List<MoneyTransaction>, person: Long? = null) = list.filter { person == null || it.personId == person }.sumOf {
    when(it.type) { "DEBT_GIVEN" -> it.amount; "PAYMENT_RECEIVED" -> -it.amount; else -> 0L }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HesabyarRoot(dao: HesabyarDao) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val people by dao.observePeople().collectAsState(emptyList())
    val tx by dao.observeTransactions().collectAsState(emptyList())
    val products by dao.observeProducts().collectAsState(emptyList())
    val settings by dao.observeSettings().collectAsState(null)
    var page by remember { mutableStateOf("home") }
    var selected by remember { mutableStateOf<Person?>(null) }
    var dark by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf("") }
    var txType by remember { mutableStateOf("DEBT_GIVEN") }
    var personName by remember { mutableStateOf("") }
    var personPhone by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var productName by remember { mutableStateOf("") }
    var productQty by remember { mutableStateOf("1") }
    var productBuy by remember { mutableStateOf("") }
    var productSell by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    LaunchedEffect(settings) { dark = settings?.darkTheme ?: false }

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                val root = JSONObject().put("format","hesabyar-v1")
                root.put("people", JSONArray().apply { dao.allPeople().forEach { p -> put(JSONObject().put("id",p.id).put("name",p.name).put("phone",p.phone).put("note",p.note).put("avatarColor",p.avatarColor).put("createdAt",p.createdAt).put("isArchived",p.isArchived)) } })
                root.put("transactions", JSONArray().apply { dao.allTransactions().forEach { t -> put(JSONObject().put("id",t.id).put("personId",t.personId ?: JSONObject.NULL).put("type",t.type).put("amount",t.amount).put("title",t.title).put("details",t.details).put("createdAt",t.createdAt)) } })
                root.put("products", JSONArray().apply { dao.allProducts().forEach { p -> put(JSONObject().put("id",p.id).put("name",p.name).put("quantity",p.quantity).put("buyPrice",p.buyPrice).put("sellPrice",p.sellPrice)) } })
                val st=dao.getSettings()
                root.put("settings", JSONObject().put("userMode",st?.userMode ?: "PERSONAL").put("darkTheme",st?.darkTheme ?: false).put("shopName",st?.shopName ?: "").put("currencySymbol",st?.currencySymbol ?: "؋"))
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(root.toString(2)) } ?: error("فایل ساخته نشد")
            }.onSuccess { notice="نسخه پشتیبان ذخیره شد." }.onFailure { notice="خطا در پشتیبان‌گیری: " + it.message }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                val raw=context.contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()} ?: error("فایل خوانده نشد")
                val root=JSONObject(raw)
                require(root.optString("format")=="hesabyar-v1") { "فایل پشتیبان حساب‌یار نیست" }
                val ps=mutableListOf<Person>(); val a=root.getJSONArray("people")
                for(i in 0 until a.length()){val o=a.getJSONObject(i);ps.add(Person(o.getLong("id"),o.getString("name"),o.optString("phone"),o.optString("note"),o.optInt("avatarColor"),o.optLong("createdAt"),o.optBoolean("isArchived")))}
                val ts=mutableListOf<MoneyTransaction>(); val b=root.getJSONArray("transactions")
                for(i in 0 until b.length()){val o=b.getJSONObject(i);ts.add(MoneyTransaction(o.getLong("id"),if(o.isNull("personId"))null else o.getLong("personId"),o.getString("type"),o.getLong("amount"),o.getString("title"),o.optString("details"),o.optLong("createdAt")))}
                val prods=mutableListOf<Product>(); val c=root.optJSONArray("products") ?: JSONArray()
                for(i in 0 until c.length()){val o=c.getJSONObject(i);prods.add(Product(o.getLong("id"),o.getString("name"),o.getDouble("quantity"),o.getLong("buyPrice"),o.getLong("sellPrice")))}
                dao.clearTransactions();dao.clearPeople();dao.clearProducts()
                dao.restorePeople(ps);dao.restoreTransactions(ts);dao.restoreProducts(prods)
                val st=root.optJSONObject("settings")
                if(st!=null) dao.saveSettings(AppSettings(userMode=st.optString("userMode","PERSONAL"),darkTheme=st.optBoolean("darkTheme"),shopName=st.optString("shopName"),currencySymbol=st.optString("currencySymbol","؋")))
            }.onSuccess { notice="بازیابی کامل شد. اطلاعات قبلی با نسخه پشتیبان جایگزین شد." }.onFailure { notice="بازیابی انجام نشد: " + it.message }
        }
    }

    val emerald=Color(0xFF087F68)
    val scheme=if(dark) darkColorScheme(primary=Color(0xFF72D7BC),secondary=Color(0xFFE6C477),background=Color(0xFF101B18),surface=Color(0xFF1A2924),onSurface=Color(0xFFE7F1EC),onBackground=Color(0xFFE7F1EC))
    else lightColorScheme(primary=emerald,secondary=Color(0xFFD6A84F),background=Color(0xFFF3F7F5),surface=Color.White,onSurface=Color(0xFF19332D),onBackground=Color(0xFF19332D))
    MaterialTheme(colorScheme=scheme) {
        if(settings?.userMode.isNullOrBlank()) {
            Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                Text("حساب‌یار",style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Black,color=emerald)
                Text("حساب‌وکتاب دقیق، ساده و همیشه همراه شما")
                Spacer(Modifier.height(24.dp))
                Button(onClick={scope.launch{dao.saveSettings(AppSettings(userMode="SHOP"))}},modifier=Modifier.fillMaxWidth()){Text("استفاده برای دوکان")}
                OutlinedButton(onClick={scope.launch{dao.saveSettings(AppSettings(userMode="PERSONAL"))}},modifier=Modifier.fillMaxWidth()){Text("استفاده شخصی")}
            }
        } else {
            Scaffold(
                topBar={TopAppBar(title={Column{Text("حساب‌یار",fontWeight=FontWeight.ExtraBold);Text("مدیریت مالی هوشمند",style=MaterialTheme.typography.labelSmall)}},actions={TextButton(onClick={page="settings";selected=null}){Text("تنظیمات")}})},
                bottomBar={NavigationBar{listOf("home" to "خانه","people" to "اشخاص","ledger" to "دفتر کل","reports" to "گزارش").forEach{(k,l)->NavigationBarItem(selected=page==k,onClick={page=k;selected=null},icon={Text(when(k){"home"->"⌂";"people"->"♙";"ledger"->"↕";else->"▤"})},label={Text(l)})}}},
                floatingActionButton={if(page=="people"&&selected==null)ExtendedFloatingActionButton(onClick={dialog="person"},text={Text("شخص جدید")},icon={Text("+")}) else if(page=="ledger")ExtendedFloatingActionButton(onClick={dialog="transaction"},text={Text("تراکنش جدید")},icon={Text("+")}) else if(page=="products")ExtendedFloatingActionButton(onClick={dialog="product"},text={Text("کالای جدید")},icon={Text("+")})}
            ){ pad ->
                when {
                    page=="home" -> {
                        val debt=balance(tx.filter{it.personId!=null})
                        val income=tx.filter{it.type=="INCOME"||it.type=="SALE"||it.type=="PAYMENT_RECEIVED"}.sumOf{it.amount}
                        val expenses=tx.filter{it.type=="EXPENSE"||it.type=="PURCHASE"}.sumOf{it.amount}
                        LazyColumn(Modifier.fillMaxSize().padding(pad).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            item{Text("داشبورد مالی",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold);Text(dateTime(System.currentTimeMillis()),color=MaterialTheme.colorScheme.onSurface.copy(alpha=.65f))}
                            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=emerald)){Column(Modifier.padding(22.dp)){Text("مجموع طلب باقی‌مانده",color=Color.White.copy(alpha=.8f));Text(cash(debt),style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Black,color=Color.White);Text("حساب‌های ثبت‌شده اشخاص",color=Color.White.copy(alpha=.8f))}}}
                            item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("درآمد و دریافت",cash(income),Modifier.weight(1f));Metric("هزینه و خرید",cash(expenses),Modifier.weight(1f))}}
                            item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("اشخاص",people.size.toString(),Modifier.weight(1f));Metric("تراکنش‌ها",tx.size.toString(),Modifier.weight(1f))}}
                            item{Text("دسترسی سریع",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
                            item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={page="people"},modifier=Modifier.weight(1f)){Text("اشخاص")};OutlinedButton(onClick={txType="EXPENSE";dialog="transaction"},modifier=Modifier.weight(1f)){Text("ثبت هزینه")}}}
                            item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={page="products"},modifier=Modifier.weight(1f)){Text("کالا و موجودی")};OutlinedButton(onClick={page="reports"},modifier=Modifier.weight(1f)){Text("گزارش مالی")}}}
                            item{Text("آخرین تراکنش‌ها",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
                            items(tx.take(5),key={it.id}){t->TxCard(t,people.firstOrNull{p->p.id==t.personId},tx){share(context,t,people.firstOrNull{p->p.id==t.personId},tx)}}
                        }
                    }
                    page=="people"&&selected==null -> Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)){
                        Text("اشخاص و مشتریان",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        OutlinedTextField(search,{search=it},modifier=Modifier.fillMaxWidth(),label={Text("جستجوی نام یا شماره")},singleLine=true)
                        LazyColumn{items(people.filter{it.name.contains(search,true)||it.phone.contains(search)},key={it.id}){p->Card(Modifier.fillMaxWidth().padding(vertical=5.dp).clickable{selected=p}){Row(Modifier.padding(15.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.name,fontWeight=FontWeight.Bold);Text(p.phone.ifBlank{"بدون شماره"})};Text(cash(balance(tx,p.id)),fontWeight=FontWeight.Bold,color=emerald)}}}}
                    }
                    page=="people"&&selected!=null -> {
                        val p=selected!!
                        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)){
                            TextButton(onClick={selected=null}){Text("بازگشت به اشخاص")}
                            Text(p.name,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                            Text("شماره تماس: "+p.phone)
                            Card(Modifier.fillMaxWidth().padding(vertical=10.dp),colors=CardDefaults.cardColors(containerColor=emerald)){Column(Modifier.padding(18.dp)){Text("مانده حساب",color=Color.White);Text(cash(balance(tx,p.id)),style=MaterialTheme.typography.headlineMedium,color=Color.White,fontWeight=FontWeight.Bold)}}
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={txType="DEBT_GIVEN";dialog="transaction"},modifier=Modifier.weight(1f)){Text("ثبت طلب")};OutlinedButton(onClick={txType="PAYMENT_RECEIVED";dialog="transaction"},modifier=Modifier.weight(1f)){Text("دریافت پرداخت")}}
                            Text("تاریخچه حساب",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp))
                            LazyColumn{items(tx.filter{it.personId==p.id}.sortedByDescending{it.createdAt},key={it.id}){t->TxCard(t,p,tx){share(context,t,p,tx)}}}
                        }
                    }
                    page=="ledger" -> Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)){
                        Text("دفتر کل تراکنش‌ها",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        OutlinedTextField(search,{search=it},modifier=Modifier.fillMaxWidth(),label={Text("جستجوی تراکنش")})
                        LazyColumn{items(tx.filter{it.title.contains(search,true)||it.details.contains(search,true)||kind(it.type).contains(search,true)},key={it.id}){t->TxCard(t,people.firstOrNull{p->p.id==t.personId},tx){share(context,t,people.firstOrNull{p->p.id==t.personId},tx)}}}
                    }
                    page=="reports" -> {
                        val rec=balance(tx.filter{it.personId!=null})
                        val given=tx.filter{it.type=="DEBT_GIVEN"}.sumOf{it.amount}
                        val received=tx.filter{it.type=="PAYMENT_RECEIVED"}.sumOf{it.amount}
                        val inc=tx.filter{it.type=="INCOME"||it.type=="SALE"}.sumOf{it.amount}
                        val exp=tx.filter{it.type=="EXPENSE"||it.type=="PURCHASE"}.sumOf{it.amount}
                        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)){
                            Text("گزارش مالی",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                            listOf("طلب ثبت‌شده" to given,"پرداخت دریافتی" to received,"طلب باقی‌مانده" to rec,"درآمد و فروش" to inc,"هزینه و خرید" to exp,"سود/زیان عملیاتی" to (inc-exp)).forEach{(label,value)->Card(Modifier.fillMaxWidth().padding(vertical=4.dp)){Row(Modifier.padding(16.dp)){Text(label,Modifier.weight(1f));Text(cash(value),fontWeight=FontWeight.Bold)}}}
                            Text("این گزارش بر اساس همه تراکنش‌های ثبت‌شده است.",style=MaterialTheme.typography.bodySmall)
                        }
                    }
                    page=="products" -> Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)){
                        Text("کالا و موجودی",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        LazyColumn{items(products,key={it.id}){p->Card(Modifier.fillMaxWidth().padding(vertical=5.dp)){Column(Modifier.padding(14.dp)){Text(p.name,fontWeight=FontWeight.Bold);Text("موجودی: "+p.quantity+" | خرید: "+cash(p.buyPrice)+" | فروش: "+cash(p.sellPrice));Text("سود هر واحد: "+cash(p.sellPrice-p.buyPrice),color=emerald)}}}}
                    }
                    page=="settings" -> Column(Modifier.fillMaxSize().padding(pad).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                        Text("تنظیمات و پشتیبان‌گیری",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        Card(Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Text("حالت تیره",Modifier.weight(1f));Switch(dark,{dark=it;scope.launch{dao.saveSettings((settings?:AppSettings(userMode="PERSONAL")).copy(darkTheme=it))}})}}
                        Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text("پشتیبان‌گیری و بازیابی",fontWeight=FontWeight.Bold);Text("از اشخاص، تراکنش‌ها، کالاها و تنظیمات فایل پشتیبان بسازید.");Button(onClick={backup.launch("hesabyar-backup.json")},modifier=Modifier.fillMaxWidth()){Text("ساخت نسخه پشتیبان")};OutlinedButton(onClick={restore.launch(arrayOf("application/json","text/*"))},modifier=Modifier.fillMaxWidth()){Text("بازیابی از فایل")};Text("هشدار: بازیابی، اطلاعات فعلی را با نسخه پشتیبان جایگزین می‌کند.",color=Color(0xFFB45A48),style=MaterialTheme.typography.bodySmall)}}
                        Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text("ارتباط با سازنده",fontWeight=FontWeight.Bold);Text("پشتیبانی و پیشنهادها از طریق واتساپ");Button(onClick={runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://wa.me/93791884210?text=سلام، درباره برنامه حساب‌یار پیام دارم.")))}},modifier=Modifier.fillMaxWidth()){Text("تماس با سازنده در واتساپ")}}}
                        Text("حساب‌یار 1.1 | اطلاعات روی دستگاه شما ذخیره می‌شود.",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if(notice.isNotBlank())AlertDialog(onDismissRequest={notice=""},title={Text("حساب‌یار")},text={Text(notice)},confirmButton={TextButton(onClick={notice=""}){Text("باشه")}})
    if (dialog == "person") {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("شخص جدید") },
            text = {
                Column {
                    OutlinedTextField(personName, { personName = it }, label = { Text("نام") })
                    OutlinedTextField(personPhone, { personPhone = it }, label = { Text("شماره تماس") })
                }
            },
            confirmButton = {
                TextButton(
                    enabled = personName.isNotBlank(),
                    onClick = {
                        scope.launch {
                            dao.addPerson(Person(name = personName.trim(), phone = personPhone.trim()))
                            personName = ""
                            personPhone = ""
                            dialog = ""
                        }
                    }
                ) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("لغو") } }
        )
    }
    if (dialog == "transaction") {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("ثبت تراکنش") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(kind(txType), {}, readOnly = true, label = { Text("نوع تراکنش") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            listOf("DEBT_GIVEN", "PAYMENT_RECEIVED", "INCOME", "EXPENSE", "SALE", "PURCHASE").forEach { item ->
                                DropdownMenuItem(text = { Text(kind(item)) }, onClick = { txType = item; expanded = false })
                            }
                        }
                    }
                    OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("مبلغ به افغانی") })
                    OutlinedTextField(note, { note = it }, label = { Text("توضیحات") })
                    if (selected == null && (txType == "DEBT_GIVEN" || txType == "PAYMENT_RECEIVED")) {
                        Text("برای ثبت طلب یا پرداخت، ابتدا از بخش اشخاص وارد حساب شخص شوید.")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = (amount.toLongOrNull() ?: 0L) > 0L && (txType != "DEBT_GIVEN" && txType != "PAYMENT_RECEIVED" || selected != null),
                    onClick = {
                        scope.launch {
                            dao.addTransaction(
                                MoneyTransaction(
                                    personId = if (txType == "DEBT_GIVEN" || txType == "PAYMENT_RECEIVED") selected?.id else null,
                                    type = txType,
                                    amount = amount.toLong(),
                                    title = kind(txType),
                                    details = note
                                )
                            )
                            amount = ""
                            note = ""
                            dialog = ""
                        }
                    }
                ) { Text("ثبت") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("لغو") } }
        )
    }
    if (dialog == "product") {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("کالای جدید") },
            text = {
                Column {
                    OutlinedTextField(productName, { productName = it }, label = { Text("نام کالا") })
                    OutlinedTextField(productQty, { productQty = it }, label = { Text("موجودی") })
                    OutlinedTextField(productBuy, { productBuy = it.filter(Char::isDigit) }, label = { Text("قیمت خرید") })
                    OutlinedTextField(productSell, { productSell = it.filter(Char::isDigit) }, label = { Text("قیمت فروش") })
                }
            },
            confirmButton = {
                TextButton(
                    enabled = productName.isNotBlank() && (productQty.toDoubleOrNull() ?: 0.0) >= 0.0 && (productBuy.toLongOrNull() ?: -1L) >= 0L && (productSell.toLongOrNull() ?: -1L) >= 0L,
                    onClick = {
                        scope.launch {
                            dao.addProduct(Product(name = productName.trim(), quantity = productQty.toDouble(), buyPrice = productBuy.toLong(), sellPrice = productSell.toLong()))
                            productName = ""
                            productQty = "1"
                            productBuy = ""
                            productSell = ""
                            dialog = ""
                        }
                    }
                ) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("لغو") } }
        )
    }
}

@Composable
private fun Metric(label:String,value:String,modifier:Modifier){Card(modifier,shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(14.dp)){Text(label,color=MaterialTheme.colorScheme.primary);Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)}}}
@Composable
private fun TxCard(t:MoneyTransaction,p:Person?,all:List<MoneyTransaction>,onShare:()->Unit){
    val plus=t.type=="DEBT_GIVEN"||t.type=="INCOME"||t.type=="SALE"
    Card(Modifier.fillMaxWidth().padding(vertical=4.dp),shape=RoundedCornerShape(14.dp)){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(t.title.ifBlank{kind(t.type)},fontWeight=FontWeight.Bold);Text(p?.name?:"حساب عمومی",style=MaterialTheme.typography.bodySmall);Text(dateTime(t.createdAt),style=MaterialTheme.typography.labelSmall);if(t.details.isNotBlank())Text(t.details,style=MaterialTheme.typography.bodySmall)};Column(horizontalAlignment=Alignment.End){Text((if(plus)"+" else "−")+cash(t.amount),fontWeight=FontWeight.Bold,color=if(plus)Color(0xFF087F68) else Color(0xFFB45A48));TextButton(onClick=onShare,contentPadding=PaddingValues(0.dp)){Text("اشتراک")}}}}
}
private fun share(context:android.content.Context,t:MoneyTransaction,p:Person?,all:List<MoneyTransaction>){
    val text="رسید تراکنش حساب‌یار\nشخص: "+(p?.name?:"عمومی")+"\nنوع: "+kind(t.type)+"\nمبلغ: "+cash(t.amount)+"\nتاریخ و ساعت: "+dateTime(t.createdAt)+"\nتوضیحات: "+t.details+"\n"+(if(p!=null)"مانده حساب: "+cash(balance(all,p.id))+"\n" else "")+"حساب‌یار"
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"اشتراک رسید"))
}
