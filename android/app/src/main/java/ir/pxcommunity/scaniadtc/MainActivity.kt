package ir.pxcommunity.scaniadtc

import android.os.Bundle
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

private val amber = Color(0xFFFFB342)
private val cyan = Color(0xFF72D7F3)
private val night = Color(0xFF0C131D)
private val steel = Color(0xFF182532)
private val muted = Color(0xFFB3C4D5)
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
            MaterialTheme(colorScheme=darkColorScheme(primary=amber,onPrimary=night,secondary=cyan,
                background=night,surface=steel,surfaceVariant=steel,onSurface=Color.White)) {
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
                NavigationBarItem(selected=vm.tab==i,onClick={ vm.tab=i },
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
                    Icon(Icons.Default.MonitorHeart,null,tint=amber,modifier=Modifier.size(30.dp))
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
                    !vm.active -> Prompt(vm,"expired","subscription_required","renew") { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("$site/plans"))) }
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
    Column(wide.background(Brush.linearGradient(listOf(Color(0xFF20435B),Color(0xFF172432))),RoundedCornerShape(22.dp)).padding(22.dp),verticalArrangement=gaps) {
        Icon(Icons.Default.LocalShipping,null,Modifier.size(38.dp),tint=cyan)
        Text(title,fontSize=24.sp,fontWeight=FontWeight.Black,lineHeight=34.sp)
        Text(subtitle,color=muted,lineHeight=24.sp)
    }
}

@Composable
private fun Login(vm: Workshop) {
    var email by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var register by rememberSaveable { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    Column(Modifier.widthIn(max=480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=gaps) {
        Banner(vm.t("homeTitle"),vm.t(if(register) "trial" else "intro"))
        Text(vm.t(if(register) "registerTitle" else "authTitle"),fontSize=21.sp,fontWeight=FontWeight.Bold)
        OutlinedTextField(email,{email=it},wide,label={Text(vm.t("email"))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),singleLine=true)
        OutlinedTextField(pass,{pass=it},wide,label={Text(vm.t("password"))},singleLine=true,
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
    var filter by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var symptom by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var recent by rememberSaveable { mutableStateOf(false) }
    val assistant = vm.tab==2
    val text = if(assistant) submitted else query
    var rows by remember(data,assistant) { mutableStateOf(if(assistant) emptyList() else data.entries) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(text,data,assistant) {
        searching=true
        try {
            if(text.isNotBlank()) delay(220)
            rows = vm.search(text,assistant)
        } finally { searching=false }
    }
    Column(Modifier.widthIn(max=1100.dp).fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(vm.t(tabs[vm.tab]),fontWeight=FontWeight.Black,fontSize=24.sp)
        when(vm.tab) {
            1 -> {
                LazyVerticalGrid(GridCells.Adaptive(245.dp),horizontalArrangement=gaps,verticalArrangement=gaps,contentPadding=PaddingValues(bottom=20.dp)) {
                    items(data.systems,key={it.id}) { sys ->
                        Card(onClick={filter=sys.id;query="";vm.tab=0},colors=CardDefaults.cardColors(containerColor=steel)) {
                            Column(wide.padding(16.dp),verticalArrangement=gaps) {
                                Row(wide,horizontalArrangement=Arrangement.SpaceBetween) {
                                    Text(sys.system,color=cyan,fontWeight=FontWeight.Black)
                                    Text(sys.count.toString(),color=amber)
                                }
                                Text(sys.name[vm.lang],lineHeight=23.sp)
                            }
                        }
                    }
                }
                return@Column
            }
            2 -> {
                if(data.model==null) {
                    Prompt(vm,"model",if(vm.available!=null) "modelOld" else "modelHelp",if(vm.available!=null) "download" else "modelDownload") {
                        vm.download(if(vm.available!=null) "catalog" else "model")
                    }
                    return@Column
                }
                Text(vm.t("assistantIntro"),color=muted)
                OutlinedTextField(symptom,{symptom=it.take(350)},wide,placeholder={Text(vm.t("symptom"))},maxLines=3)
                Button(onClick={submitted=symptom},enabled=symptom.isNotBlank(),modifier=wide) {Text(vm.t("analyze"))}
                if(submitted.isEmpty()) return@Column
            }
            3 -> Row(horizontalArrangement=gaps) {
                FilterChip(!recent,{recent=false},{Text(vm.t("saved"))})
                FilterChip(recent,{recent=true},{Text(vm.t("recent"))})
            }
            else -> {
                OutlinedTextField(query,{query=it.take(120)},wide,placeholder={Text(vm.t("search"))},singleLine=true,
                    leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(query.isNotEmpty()) IconButton(onClick={query=""}) {Icon(Icons.Default.Close,vm.t("close"))}})
                LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(filter=="",{filter=""},{Text(vm.t("any"))}) }
                    items(data.systems,key={it.id}) { s -> FilterChip(filter==s.id,{filter=s.id},{Text(s.system)}) }
                }
            }
        }
        val visible = remember(rows,vm.tab,filter,recent,vm.saved,vm.history,data) {
            when(vm.tab) {
                3 -> {
                    val lookup = data.entries.associateBy { it.id }
                    (if(recent) vm.history else vm.saved.toList()).mapNotNull { lookup[it] }
                }
                0 -> rows.filter { filter.isEmpty() || it.category==filter }
                else -> rows
            }
        }
        if(searching) LinearProgressIndicator(wide)
        else if(visible.isEmpty()) Text(vm.t(if(vm.tab==3) if(recent) "noRecent" else "noSaved" else if(assistant) "noSuggestion" else "noMatches"),color=muted)
        else Text("${visible.size} "+vm.t("results"),color=muted)
        key(vm.tab,text,filter,recent) {
            LazyVerticalGrid(GridCells.Adaptive(316.dp),horizontalArrangement=gaps,verticalArrangement=gaps,contentPadding=PaddingValues(bottom=16.dp)) {
                items(visible,key={it.id}) { item ->
                    Card(onClick={vm.open(item)},colors=CardDefaults.cardColors(containerColor=steel)) {
                        Column(wide.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            Row(wide,horizontalArrangement=Arrangement.SpaceBetween) {
                                Text("${item.system} ${item.code}",color=cyan,fontWeight=FontWeight.ExtraBold,style=LocalTextStyle.current.copy(textDirection=TextDirection.Ltr))
                                if(item.id in vm.saved) Icon(Icons.Default.Bookmark,null,tint=amber)
                            }
                            Text(item.title,maxLines=2,overflow=TextOverflow.Ellipsis,lineHeight=23.sp)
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
        SelectionContainer { Text(fault.text[vm.lang],fontSize=17.sp,lineHeight=30.sp) }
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
        OutlinedButton(onClick={uri.openUri("$site/dashboard")},modifier=wide) {Text(vm.t("manage"))}
        if(vm.active) {
            Text(vm.t("sync"),fontWeight=FontWeight.Bold)
            Button(onClick={vm.download("check")},enabled=!vm.busy) {Text(vm.t("refresh"))}
            vm.available?.let {
                Text(vm.t("size")+" "+it.getJSONObject("catalog").getLong("downloadBytes")/1024+" KB")
                Button(onClick={vm.download("catalog")},enabled=!vm.busy) {Text(vm.t("download"))}
            }
            if(vm.library!=null && vm.library?.model==null) OutlinedButton(onClick={vm.download("model")},enabled=!vm.busy) {Text(vm.t("modelDownload"))}
        }
        HorizontalDivider()
        Text("Scania DTC "+BuildConfig.VERSION_NAME,color=muted)
        OutlinedButton(onClick={vm.checkRelease()},enabled=!vm.busy) {Text(vm.t("checkUpdate"))}
        TextButton(onClick=vm::logout,enabled=!vm.busy) {Text(vm.t("logout"))}
    }
}
