package ir.pxcommunity.scaniadtc

import android.os.Bundle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.Instant
import java.util.Date
import java.util.Locale

private val tabs = listOf("catalog","categories","assistant","saved","settings")
private val icons = listOf(Icons.Default.Search,Icons.Default.GridView,Icons.Default.Psychology,Icons.Default.Bookmark,Icons.Default.Settings)
private val screen = Modifier.widthIn(max=880.dp).fillMaxWidth().padding(horizontal=16.dp)
private val gaps = Arrangement.spacedBy(12.dp)
private val wide = Modifier.fillMaxWidth()
private fun Workshop.t(key: String) = label(lang,key)

class MainActivity: ComponentActivity() {
    private val vm by viewModels<Workshop>()
    override fun onResume() { super.onResume(); vm.refresh() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GarageTheme(vm) {
                CompositionLocalProvider(LocalLayoutDirection provides if(vm.lang==0) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    Reference(vm)
                }
            }
        }
    }
}

@Composable
private fun Reference(vm: Workshop) {
    val context = LocalContext.current
    val current = vm.selected
    val logged = vm.session != null
    val rail = LocalConfiguration.current.screenWidthDp >= 720
    BackHandler(current != null || vm.tab != 0) {
        if (current != null) vm.selected = null else vm.tab = 0
    }
    Scaffold(bottomBar={
        if (logged && current == null && !rail) NavigationBar(containerColor=steel) {
            tabs.forEachIndexed { i,name ->
                NavigationBarItem(colors=NavigationBarItemDefaults.colors(indicatorColor=amber.copy(alpha=.14f),selectedIconColor=amber,selectedTextColor=amber),selected=vm.tab==i,onClick={ vm.tab=i },
                    icon={ Icon(icons[i],vm.t(name)) },label={ Text(vm.t(name),maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=10.sp) })
            }
        }
    }) { inset ->
        Row(Modifier.fillMaxSize().padding(inset).imePadding()) {
            if (logged && current == null && rail) NavigationRail(containerColor=steel) {
                tabs.forEachIndexed { i,name ->
                    NavigationRailItem(selected=vm.tab==i,onClick={vm.tab=i},icon={Icon(icons[i],null)},label={Text(vm.t(name))})
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally) {
                Row(Modifier.widthIn(max=900.dp).fillMaxWidth().padding(16.dp,10.dp),verticalAlignment=Alignment.CenterVertically) {
                    if (current!=null) IconButton(onClick={vm.selected=null}) { Icon(Icons.AutoMirrored.Filled.ArrowBack,vm.t("back")) }
                    Image(painterResource(R.drawable.truck_logo),null,Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)))
                    Text(" SCANIA DTC ",fontWeight=FontWeight.Black,letterSpacing=1.sp,modifier=Modifier.weight(1f))
                    Languages(vm)
                }
                if (vm.busy) {
                    if (vm.progress<0) LinearProgressIndicator(wide)
                    else {
                        LinearProgressIndicator(progress={ vm.progress/100f },modifier=wide)
                        Text(vm.t("downloading")+" "+vm.progress+"%")
                    }
                }
                if (vm.message.isNotEmpty()) TextButton(onClick={vm.message=""}) { Text(vm.t(vm.message)) }
                val data = vm.library
                when {
                    !logged -> Login(vm)
                    current!=null -> Details(vm,current)
                    vm.tab==4 -> Preferences(vm)
                    !vm.active && BuildConfig.FLAVOR=="play" -> Text(vm.t("expired"),color=amber)
                    !vm.active -> Prompt(vm,"expired","subscription_required","renew") { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("$site/plans"))) }
                    vm.tab==1 && data==null -> Column(screen,verticalArrangement=gaps) { Systems(vm,Library("",emptyList(),emptyList(),null)) }
                    data==null -> Prompt(vm,"downloadTitle","downloadHelp","download") { vm.download("catalog") }
                    else -> Browser(vm,data)
                }
            }
        }
    }
    vm.release?.let { release ->
        AlertDialog(onDismissRequest={if(!vm.busy) vm.release=null},
            title={Text(vm.t("updateAvailable")+" "+release.tag)},
            text={Column(verticalArrangement=gaps) {
                Text(vm.t(if(vm.message=="updatePerm") "updatePerm" else "updateHelp"))
                Text("${release.size/1024/1024} MB")
                if(vm.progress>=0) LinearProgressIndicator(progress={vm.progress/100f})
            }},
            confirmButton={Button(enabled=!vm.busy,onClick={vm.update { context.startActivity(it) }}) {Text(vm.t("downloadUpdate"))}},
            dismissButton={TextButton(enabled=!vm.busy,onClick={vm.release=null}) {Text(vm.t("later"))}})
    }
}

@Composable
private fun Languages(vm: Workshop) {
    var open by remember { mutableStateOf(false) }
    val names = listOf("فارسی","English","Русский")
    Box {
        TextButton(onClick={open=true},enabled=!vm.busy) {
            Icon(Icons.Default.Language,null,Modifier.size(18.dp))
            Text(" "+names[vm.lang])
        }
        DropdownMenu(expanded=open,onDismissRequest={open=false}) {
            names.forEachIndexed { i,name -> DropdownMenuItem(text={Text(name)},onClick={open=false;vm.language(i)}) }
        }
    }
}

@Composable
private fun Banner(title: String,subtitle: String) {
    Box(wide.clip(RoundedCornerShape(24.dp)).background(steel)) {
        Image(painterResource(R.drawable.workshop),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        Column(wide.background(Brush.verticalGradient(listOf(Color.Transparent,Color(0xAA071524),Color(0xFC071524)))).padding(20.dp),
            verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Spacer(Modifier.height(95.dp))
            Text(title,color=Color.White,fontSize=23.sp,fontWeight=FontWeight.Black,lineHeight=32.sp)
            Text(subtitle,color=Color(0xFFD8E5EF),lineHeight=23.sp,fontSize=14.sp)
        }
    }
}

@Composable
private fun Login(vm: Workshop) {
    var email by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var register by rememberSaveable { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    Column(Modifier.widthIn(max=510.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=gaps) {
        Banner(vm.t("homeTitle"),vm.t(if(register) "trial" else "intro"))
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Icon(Icons.Default.Lock,null,Modifier.background(amber.copy(alpha=.14f),RoundedCornerShape(14.dp)).padding(11.dp),tint=amber)
            Column {
                Text(vm.t(if(register) "registerTitle" else "authTitle"),fontSize=21.sp,fontWeight=FontWeight.Bold)
                Text(vm.tr("حساب کاربری اسکانیا","Scania DTC account","Аккаунт Scania DTC"),color=muted,fontSize=13.sp)
            }
        }
        OutlinedTextField(email,{email=it},wide,shape=RoundedCornerShape(16.dp),leadingIcon={Icon(Icons.Default.Email,null,tint=cyan)},label={Text(vm.t("email"))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),singleLine=true)
        OutlinedTextField(pass,{pass=it},wide,shape=RoundedCornerShape(16.dp),leadingIcon={Icon(Icons.Default.Lock,null,tint=cyan)},label={Text(vm.t("password"))},singleLine=true,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
            visualTransformation=if(visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon={IconToggleButton(visible,{visible=it}) {Icon(if(visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,vm.t("password"))}})
        Button(onClick={vm.auth(email,pass,register)},enabled=!vm.busy && email.isNotBlank() && pass.isNotEmpty(),modifier=wide.heightIn(min=50.dp)) {
            Text(vm.t(if(register) "register" else "login"))
        }
        OutlinedButton(onClick={register=!register;vm.message=""},modifier=wide) {Text(vm.t(if(register) "login" else "register"))}
    }
}

@Composable
private fun Prompt(vm: Workshop,title: String,help: String,action: String,click: ()->Unit) {
    Column(Modifier.widthIn(max=560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=gaps) {
        Banner(vm.t(title),vm.t(help))
        Button(onClick=click,enabled=!vm.busy,modifier=wide.heightIn(min=50.dp)) {Text(vm.t(action))}
    }
}

@Composable
private fun Browser(vm: Workshop,data: Library) {
    val filter = vm.filter
    val query = vm.query
    val symptom=vm.symptom
    val submitted=vm.submitted
    var section by rememberSaveable { mutableIntStateOf(0) }
    var scope by rememberSaveable { mutableStateOf("") }
    BackHandler(vm.tab==0 && filter.isNotEmpty()) { vm.filter=""; vm.tab=1 }
    val assistant = vm.tab==2
    val text = if(assistant) submitted else query
    var rows by remember(data,assistant) { mutableStateOf(if(assistant) emptyList() else data.entries) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(text,data,assistant,vm.options,scope,vm.tab,vm.feedback) {
        searching=true
        try {
            if(text.isNotBlank()) delay(220)
            rows = when {
                assistant && scope.isNotEmpty() -> vm.search(scope+" "+text,true).filter { it.system==scope }
                vm.tab==0 || assistant -> vm.search(text,assistant)
                else -> emptyList()
            }
        } finally { searching=false }
    }
    Column(Modifier.widthIn(max=1100.dp).fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(wide.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(vm.t(tabs[vm.tab]),Modifier.weight(1f),fontWeight=FontWeight.Black,fontSize=24.sp)
            if(vm.tab==0 && filter.isNotEmpty()) {
                TextButton(onClick={vm.tab=1}) {
                    Icon(Icons.Default.GridView,null,Modifier.size(18.dp))
                    Text(" "+data.systems.firstOrNull { it.id==filter }?.system.orEmpty())
                }
            }
        }
        when(vm.tab) {
            1 -> {
                Systems(vm,data)
                return@Column
            }
            2 -> {
                if(data.model==null) {
                    Prompt(vm,"model",if(vm.available!=null) "modelOld" else "modelHelp",if(vm.available!=null) "download" else "modelDownload") {
                        vm.download(if(vm.available!=null) "catalog" else "model")
                    }
                    return@Column
                }
                val short=LocalConfiguration.current.screenHeightDp<620
                if(submitted.isBlank() && !short && symptom.isBlank()){
                    Panel(vm.tr("تحلیل علائم","Symptom analysis","Анализ симптомов"),Icons.Default.Psychology){
                        Text(vm.t("assistantIntro"),color=muted,fontSize=14.sp)
                    }
                }
                OutlinedTextField(symptom,{vm.symptom=it.take(350);vm.submitted=""},wide,
                    shape=RoundedCornerShape(18.dp),placeholder={Text(vm.t("symptom"))},maxLines=2,
                    trailingIcon={if(symptom.isNotBlank())IconButton(onClick={vm.symptom="";vm.submitted=""}){Icon(Icons.Default.Close,vm.t("close"))}})
                if(submitted.isBlank()){
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        items(listOf(vm.tr("افت فشار سوخت","Low fuel pressure","Низкое давление топлива"),vm.tr("دمای بالای موتور","High engine temperature","Высокая температура двигателя"),vm.tr("ولتاژ باتری","Battery voltage","Напряжение аккумулятора"))){sample->
                            SuggestionChip(onClick={vm.symptom=sample},label={Text(sample)})
                        }
                    }
                }
                LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    item{ FilterChip(scope=="",{scope=""},{Text(vm.t("any"))}) }
                    items(data.systems,key={it.id}){s->FilterChip(scope==s.system,{scope=s.system},{Text(s.system)})}
                }
                if(submitted.isEmpty()){
                    Button(onClick={vm.submitted=symptom.trim()},enabled=symptom.isNotBlank(),modifier=wide){Text(vm.t("analyze"))}
                    return@Column
                }
                Text(vm.tr("نتایج احتمالی‌اند؛ با مستندات سازنده تطبیق دهید.","Possible matches. Check manufacturer guidance.","Сверьте совпадения с документацией производителя."),color=muted,fontSize=13.sp)
            }
            3 -> LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                item { FilterChip(section==0,{section=0},{Text(vm.t("saved"))}) }
                item { FilterChip(section==1,{section=1},{Text(vm.t("recent"))}) }
                item { FilterChip(section==2,{section=2},{Text(vm.tr("یادداشت‌ها","Notes","Заметки"))}) }
            }
            else -> {
                if(query.isEmpty() && filter.isEmpty() && LocalConfiguration.current.screenHeightDp>650 && !vm.options.compact) Shelf(vm,data)
                OutlinedTextField(query,{vm.query=it.take(120)},wide,placeholder={Text(vm.t("search"))},singleLine=true,
                    leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(query.isNotEmpty()) IconButton(onClick={vm.query=""}) {Icon(Icons.Default.Close,vm.t("close"))}})
                LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(filter=="",{vm.filter=""},{Text(vm.t("any"))}) }
                    items(data.systems,key={it.id}) { s -> FilterChip(filter==s.id,{vm.filter=s.id},{Text(s.system)}) }
                }
            }
        }
        val visible = remember(rows,vm.tab,filter,section,vm.saved,vm.history,vm.notes,data) {
            when(vm.tab) {
                3 -> {
                    val lookup = data.entries.associateBy { it.id }
                    (when(section){1->vm.history;2->vm.notes.filterValues { it.isNotBlank() }.keys.toList();else->vm.saved.toList()}).mapNotNull { lookup[it] }
                }
                0 -> rows.filter { filter.isEmpty() || it.category==filter }
                else -> rows
            }
        }
        if(searching) LinearProgressIndicator(wide)
        else if(visible.isEmpty()) Text(vm.t(if(vm.tab==3) if(section==1) "noRecent" else "noSaved" else if(assistant) "noSuggestion" else "noMatches"),color=muted)
        else Text("${visible.size} "+vm.t("results"),color=muted)
        key(vm.tab,text,filter,section,scope) {
            LazyVerticalGrid(GridCells.Adaptive(316.dp),horizontalArrangement=gaps,verticalArrangement=gaps,contentPadding=PaddingValues(bottom=16.dp)) {
                items(visible,key={it.id}) { item ->
                    Card(onClick={vm.open(item)},shape=RoundedCornerShape(18.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),colors=CardDefaults.cardColors(containerColor=steel)) {
                        Column(wide.padding(if(vm.options.compact)10.dp else 16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            Row(wide,horizontalArrangement=Arrangement.SpaceBetween) {
                                Text("${item.system} ${item.code}",modifier=Modifier.background(cyan.copy(alpha=.12f),RoundedCornerShape(9.dp)).padding(10.dp,5.dp),color=cyan,fontWeight=FontWeight.ExtraBold,style=LocalTextStyle.current.copy(textDirection=TextDirection.Ltr))
                                if(item.id in vm.saved) Icon(Icons.Default.Bookmark,null,tint=amber)
                            }
                            Text(item.title,maxLines=if(vm.options.compact)1 else 2,overflow=TextOverflow.Ellipsis,lineHeight=23.sp,fontWeight=FontWeight.Medium)
                            if(assistant && vm.options.explain && item.evidence.isNotEmpty()){
                                Text(vm.tr("تطبیق","Matched","Совпадения")+" · "+item.evidence.joinToString(" / "),color=amber,fontSize=13.sp)
                            }
                            if(vm.options.showNotes || vm.tab==3 && section==2) vm.notes[item.id]?.takeIf{it.isNotBlank()}?.let{
                                Text(it,color=muted,maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Details(vm: Workshop,item: Entry) {
    val fault = vm.detail ?: return
    val clipboard = LocalClipboardManager.current
    val uri = LocalUriHandler.current
    var note by rememberSaveable(item.id) { mutableStateOf(vm.notes[item.id].orEmpty()) }
    val marked = item.id in vm.saved
    Column(screen.verticalScroll(rememberScrollState()).padding(bottom=24.dp),verticalArrangement=gaps) {
        Row(wide,verticalAlignment=Alignment.CenterVertically) {
            Text("${item.system} ${item.code}",Modifier.weight(1f),fontSize=24.sp,color=cyan,fontWeight=FontWeight.Black)
            IconButton(onClick={clipboard.setText(AnnotatedString("${item.system} ${item.code}"))}) {Icon(Icons.Default.ContentCopy,vm.t("noteCopy"))}
            IconToggleButton(marked,{vm.save(item.id,it,note)}) {Icon(if(marked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,vm.t("save"),tint=amber)}
        }
        var viewLang by rememberSaveable(item.id,vm.lang) { mutableIntStateOf(vm.lang) }
        if(item.evidence.isNotEmpty()){
            val learned=vm.feedback[item.id]==item.evidence.toSet()
            Panel(vm.tr("یادگیری روی دستگاه","Device learning","Обучение на устройстве"),Icons.Default.Psychology){
                Text(item.evidence.joinToString(" · "),color=cyan)
                Text(vm.tr("تأیید شما این کد را در جست‌وجوهای مشابه بالاتر می‌آورد.","Confirmation boosts this code in similar searches.","Подтверждение повышает позицию кода в похожих запросах."),color=muted,fontSize=14.sp)
                OutlinedButton(onClick={vm.teach(item)},enabled=!vm.busy){
                    Text(if(learned)vm.tr("لغو تأیید","Undo confirmation","Отменить подтверждение") else vm.tr("این پیشنهاد مفید بود","Helpful match","Полезный результат"))
                }
            }
        }
        val ctx=LocalContext.current
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
            listOf("فارسی","English","Русский").forEachIndexed{i,name->
                FilterChip(viewLang==i,{viewLang=i},{Text(name)})
            }
            IconButton(onClick={
                val share=android.content.Intent(android.content.Intent.ACTION_SEND).apply{
                    type="text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT,"${item.system} ${item.code}\n${fault.text[viewLang]}\n${fault.url}")
                }
                ctx.startActivity(android.content.Intent.createChooser(share,null))
            }){Icon(Icons.Default.Share,vm.tr("اشتراک‌گذاری","Share","Поделиться"))}
        }
        CompositionLocalProvider(LocalLayoutDirection provides if(viewLang!=0) LayoutDirection.Ltr else LayoutDirection.Rtl){
        SelectionContainer {
            Column(wide,verticalArrangement=gaps) {
                fault.text[viewLang].split('\n').filter { it.isNotBlank() }.forEachIndexed { index,line ->
                    val heading = index==0 || line.trimEnd(':') in diagnosticHeadings
                    Text(line,color=if(heading) amber else MaterialTheme.colorScheme.onSurface,
                        fontWeight=if(heading) FontWeight.Bold else FontWeight.Normal,
                        fontSize=if(index==0) 21.sp else 16.sp,lineHeight=27.sp)
                }
            }
        }
        }
        TextButton(onClick={uri.openUri(fault.url)}) {Text(vm.t("source"))}
        OutlinedTextField(note,{note=it.take(3000)},wide,minLines=3,label={Text(vm.t("notes"))})
        Button(onClick={vm.save(item.id,marked,note)},enabled=!vm.busy) {Text(vm.t("save"))}
    }
}

@Composable
private fun Preferences(vm: Workshop) {
    val account = vm.session?.account ?: return
    val uri = LocalUriHandler.current
    val date = android.icu.text.DateFormat.getDateInstance(android.icu.text.DateFormat.LONG,
        Locale.forLanguageTag(listOf("fa-IR-u-ca-persian","en-GB","ru-RU")[vm.lang])).format(Date.from(Instant.parse(account.accessUntil)))
    Column(Modifier.widthIn(max=650.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=gaps) {
        Banner(account.email,vm.t(if(vm.active) "expiry" else "expired")+" "+date)
        if(BuildConfig.FLAVOR=="direct") OutlinedButton(onClick={uri.openUri("$site/dashboard")},modifier=wide) {Text(vm.t("manage"))}
        Controls(vm)
        if(vm.active) {
            Text(vm.t("sync"),fontWeight=FontWeight.Bold)
            if(vm.translated>=0){
                val total = vm.directory.sumOf { it.count }
                val ready = vm.translated
                val local = vm.library?.entries?.size ?: 0
                Card(colors=CardDefaults.cardColors(containerColor=steel)) {
                    Column(wide.padding(16.dp),verticalArrangement=gaps){
                        Text(listOf("$ready از $total کد ترجمه شده","$ready of $total codes translated","Переведено $ready из $total кодов")[vm.lang],color=cyan)
                        LinearProgressIndicator(progress={ (ready.toFloat()/total.coerceAtLeast(1)).coerceIn(0f,1f) },modifier=wide)
                        Text(listOf("$local کد روی گوشی · انتشار بسته هر دقیقه","$local offline · package refreshed every minute","На устройстве $local · обновление раз в минуту")[vm.lang],color=muted)
                    }
                }
            }
            Button(onClick={vm.download("check")},enabled=!vm.busy) {Text(vm.t("refresh"))}
            vm.available?.let {
                Text(vm.t("size")+" "+it.getJSONObject("catalog").getLong("downloadBytes")/1024+" KB")
                Button(onClick={vm.download("catalog")},enabled=!vm.busy) {Text(vm.t("download"))}
            }
            if(vm.library!=null && vm.library?.model==null) OutlinedButton(onClick={vm.download("model")},enabled=!vm.busy) {Text(vm.t("modelDownload"))}
        }
        HorizontalDivider()
        Text("Scania DTC "+BuildConfig.VERSION_NAME,color=muted)
        if(BuildConfig.FLAVOR=="direct") OutlinedButton(onClick={vm.checkRelease()},enabled=!vm.busy) {Text(vm.t("checkUpdate"))}
        TextButton(onClick=vm::logout,enabled=!vm.busy) {Text(vm.t("logout"))}
    }
}

private val diagnosticHeadings = setOf(
    "علت","اقدام","اقدام لازم","شناسایی خطا","نشانه خرابی","واکنش سیستم","علائم","علائم خرابی",
    "Cause","Action","Fault identification","System response","Symptoms","Symptom",
    "Причина","Действие","Идентификация ошибки","Отклик системы","Признак неисправности"
)

@Composable
private fun Systems(vm: Workshop, data: Library) {
    var search by rememberSaveable { mutableStateOf("") }
    var online by rememberSaveable { mutableStateOf("") }
    val systems = remember(data,vm.directory) { (vm.directory + data.systems).distinctBy { it.id } }
    val counts = remember(data) { data.entries.groupingBy { it.category }.eachCount() }
    val current = systems.find { it.id==online }
    if(current!=null) {
        BackHandler { online="" }
        OnlineCodes(vm,current,data) { online="" }
        return
    }
    OutlinedTextField(search,{search=it.take(80)},wide,singleLine=true,shape=RoundedCornerShape(18.dp),
        leadingIcon={Icon(Icons.Default.Search,null,tint=cyan)},
        placeholder={Text(listOf("جستجوی سامانه یا نام اختصاری","Find a system or acronym","Поиск системы или аббревиатуры")[vm.lang])})
    val shown = systems.filter { s -> listOf(s.system,s.name.fa,s.name.en,s.name.ru).any { it.contains(search.trim(),true) } }
    if(shown.isEmpty()) Text(vm.t(if(systems.isEmpty()) "network" else "noMatches"),color=muted)
    LazyVerticalGrid(GridCells.Adaptive(154.dp),horizontalArrangement=gaps,verticalArrangement=gaps,contentPadding=PaddingValues(bottom=16.dp)) {
        items(shown,key={it.id}) { sys ->
            val n = counts[sys.id] ?: 0
            Card(onClick={
                if(n==0) online=sys.id else { vm.filter=sys.id; vm.query=""; vm.tab=0 }
            },shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=steel)) {
                Column(wide.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        val symbol = when(sys.system.uppercase()) {
                            "EMS","EDC" -> Icons.Default.Speed
                            "APS" -> Icons.Default.Air
                            "BMS","ABS","RET" -> Icons.Default.Warning
                            "ATA","WTA" -> Icons.Default.Thermostat
                            "TCO","ICL" -> Icons.Default.Schedule
                            else -> Icons.Default.Memory
                        }
                        Icon(symbol,null,tint=amber)
                        Text(sys.system,fontSize=19.sp,fontWeight=FontWeight.Black)
                    }
                    Text(sys.name[vm.lang],minLines=2,maxLines=2,overflow=TextOverflow.Ellipsis,lineHeight=22.sp)
                    Text(listOf("$n آفلاین","$n offline","$n офлайн")[vm.lang],color=muted,fontSize=13.sp)
                    if(vm.directory.any { it.id==sys.id }) {
                        HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                        TextButton(onClick={online=sys.id},contentPadding=PaddingValues(0.dp)) {
                            Icon(Icons.Default.Cloud,null,tint=cyan,modifier=Modifier.size(18.dp))
                            Text(" ${sys.count} "+vm.t("results"),color=cyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineCodes(vm: Workshop,sys: SystemInfo,data: Library,back: ()->Unit) {
    var page by rememberSaveable(sys.id) { mutableIntStateOf(1) }
    var retry by remember { mutableIntStateOf(0) }
    var result by remember(page,vm.lang,retry) { mutableStateOf<org.json.JSONObject?>(null) }
    var failed by remember(page,vm.lang,retry) { mutableStateOf(false) }
    val lang = listOf("fa","en","ru")[vm.lang]
    LaunchedEffect(sys.id,page,lang,retry) {
        val path="catalog/codes?category="+android.net.Uri.encode(sys.id)+"&lang=$lang&page=$page"
        try { result=withContext(Dispatchers.IO) { api(path) } }
        catch(e: kotlinx.coroutines.CancellationException) { throw e }
        catch(_: Exception) { failed=true }
    }
    Row(verticalAlignment=Alignment.CenterVertically) {
        IconButton(onClick=back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,vm.t("back")) }
        Text(sys.system+" · "+sys.name[vm.lang],fontWeight=FontWeight.Bold)
    }
    if(failed) { TextButton(onClick={retry++}) { Text(vm.t("network")+" "+vm.t("refresh")) }; return }
    val response=result
    if(response==null) { LinearProgressIndicator(wide); return }
    val codes=response.optJSONArray("faults")
    val total=response.optInt("total")
    if(codes==null || codes.length()==0) { Text(vm.t("noMatches")); return }
    val lookup=remember(data) { data.entries.associateBy { it.id } }
    Row(wide,horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        TextButton(onClick={page--},enabled=page>1) { Text(vm.t("back")) }
        Text("$page / ${(total+23)/24}",color=cyan)
        TextButton(onClick={page++},enabled=page*24<total) { Text(listOf("بعدی","Next","Далее")[vm.lang]) }
    }
    key(page) {
        LazyColumn(verticalArrangement=gaps,contentPadding=PaddingValues(bottom=16.dp)) {
            items(codes.length()) { index ->
                val row=codes.getJSONObject(index)
                val entry=lookup[row.optString("id")]
                Card(colors=CardDefaults.cardColors(containerColor=steel)) {
                    Column(wide.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text(sys.system+" "+row.optString("code"),color=cyan,fontWeight=FontWeight.Black)
                        Text(row.optString("summary",entry?.title.orEmpty()))
                        if(entry!=null) TextButton(onClick={vm.open(entry)}) { Text(listOf("جزئیات","Details","Подробнее")[vm.lang]) }
                        else if(row.optBoolean("ready")) TextButton(onClick={vm.download("catalog")},enabled=!vm.busy) { Text(vm.t("download")) }
                        else Text(listOf("در صف آماده‌سازی","Processing","В обработке")[vm.lang],color=amber)
                    }
                }
            }
        }
    }
}
