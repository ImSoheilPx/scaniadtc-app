package ir.pxcommunity.scaniadtc

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

fun Workshop.tr(fa:String,en:String,ru:String)=when(lang){0->fa;1->en;else->ru}
val amber:Color @Composable get()=MaterialTheme.colorScheme.primary
val cyan:Color @Composable get()=MaterialTheme.colorScheme.secondary
val steel:Color @Composable get()=MaterialTheme.colorScheme.surface
val muted:Color @Composable get()=MaterialTheme.colorScheme.onSurfaceVariant

@Composable fun GarageTheme(vm:Workshop,content:@Composable ()->Unit){
    val o=vm.options
    val dark=when(o.theme){1->false;2->true;else->isSystemInDarkTheme()}
    val day=listOf(Color(0xFF995000),Color(0xFF006A65),Color(0xFF374CCA))
    val night=listOf(Color(0xFFFFBD59),Color(0xFF58E1C5),Color(0xFFA8B8FF))
    val scheme=if(dark) darkColorScheme(
        primary=night[o.tint],onPrimary=Color(0xFF101926),primaryContainer=Color(0xFF263B51),onPrimaryContainer=Color(0xFFE4F1FF),
        secondary=Color(0xFF78DAF8),secondaryContainer=Color(0xFF183D50),onSecondaryContainer=Color(0xFFBDEFFF),
        surface=Color(0xFF142436),background=Color(0xFF09131F),surfaceVariant=Color(0xFF203448),
        onSurfaceVariant=Color(0xFFB3C5D8),onBackground=Color(0xFFF2F7FC),onSurface=Color(0xFFF2F7FC),
        outline=Color(0xFF8095AA),outlineVariant=Color(0xFF30465A))
    else lightColorScheme(primary=day[o.tint],onPrimary=Color.White,primaryContainer=Color(0xFFE4EDFF),
        onPrimaryContainer=Color(0xFF0C314D),secondary=Color(0xFF046485),secondaryContainer=Color(0xFFD8F1FA),
        onSecondaryContainer=Color(0xFF003B54),background=Color(0xFFF0F4F9),surface=Color.White,
        surfaceVariant=Color(0xFFE6EDF5),onSurfaceVariant=Color(0xFF485F72),onBackground=Color(0xFF10283D),
        onSurface=Color(0xFF10283D),outlineVariant=Color(0xFFD4E1EA))
    val view=LocalView.current
    val awake=o.keepAwake && vm.selected!=null && vm.active
    DisposableEffect(view,awake){
        val initial=view.keepScreenOn
        view.keepScreenOn=awake
        onDispose {view.keepScreenOn=initial}
    }
    val density=LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density,density.fontScale*listOf(.9f,1f,1.14f,1.27f)[o.scale])){
        MaterialTheme(colorScheme=scheme,shapes=Shapes(medium=RoundedCornerShape(18.dp),large=RoundedCornerShape(24.dp)),content=content)
    }
}

@Composable fun Panel(name:String,icon:ImageVector,body:@Composable ColumnScope.()->Unit) {
    Surface(shape=RoundedCornerShape(22.dp),color=steel,modifier=Modifier.fillMaxWidth(),
        border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Icon(icon,null,tint=amber)
                Text(name,fontSize=18.sp,fontWeight=FontWeight.Bold)
            }
            body()
        }
    }
}

@Composable private fun OptionsRow(title:String,choices:List<String>,selected:Int,change:(Int)->Unit){
    Text(title,color=muted,fontSize=14.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        choices.forEachIndexed { index,name -> FilterChip(selected==index,{change(index)},{Text(name)}) }
    }
}
@Composable private fun Toggle(title:String,value:Boolean,change:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(title,Modifier.weight(1f).padding(end=10.dp),fontSize=15.sp)
        Switch(value,change)
    }
}

@Composable fun Controls(vm:Workshop)=with(vm) {
    val o=options
    var erase by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Panel(tr("ظاهر و خوانایی","Appearance","Оформление"),Icons.Default.Palette){
        OptionsRow(tr("حالت نمایش","Theme","Тема"),listOf(tr("خودکار","System","Системная"),tr("روشن","Light","Светлая"),tr("تاریک","Dark","Тёмная")),o.theme){configure(o.copy(theme=it))}
        OptionsRow(tr("رنگ اصلی","Accent","Цвет"),listOf(tr("کهربایی","Amber","Янтарь"),tr("یشمی","Jade","Нефрит"),tr("نیلی","Indigo","Индиго")),o.tint){configure(o.copy(tint=it))}
        OptionsRow(tr("اندازه متن","Text size","Размер текста"),listOf("90%","100%","114%","127%"),o.scale){configure(o.copy(scale=it))}
        Toggle(tr("کارت‌های فشرده","Compact cards","Компактные карточки"),o.compact){configure(o.copy(compact=it))}
        Toggle(tr("روشن ماندن صفحه هنگام مطالعه","Keep screen on while reading","Не гасить экран при чтении"),o.keepAwake){configure(o.copy(keepAwake=it))}
        Toggle(tr("پیش‌نمایش یادداشت‌ها","Note previews","Показывать заметки"),o.showNotes){configure(o.copy(showNotes=it))}
    }
    Panel(tr("دستیار آفلاین","Offline assistant","Офлайн-помощник"),Icons.Default.Psychology){
        val model=library?.model
        Text(if(model!=null) tr("آماده · واژگان مدل","Ready · vocabulary","Готово · словарь")+"  "+model.idf.size else label(lang,"modelHelp"),color=cyan)
        OptionsRow(tr("حداکثر پیشنهادها","Result limit","Лимит результатов"),listOf("5","12","25"),listOf(5,12,25).indexOf(o.limit)){configure(o.copy(limit=listOf(5,12,25)[it]))}
        Toggle(tr("گسترش جست‌وجو با مترادف‌های سه‌زبانه","Multilingual synonyms","Синонимы на трёх языках"),o.synonyms){configure(o.copy(synonyms=it))}
        Toggle(tr("تطبیق همهٔ واژه‌ها","Require every term","Требовать все слова"),o.strict){configure(o.copy(strict=it))}
        Toggle(tr("نمایش دلیل پیشنهاد","Show matched terms","Показывать совпадения"),o.explain){configure(o.copy(explain=it))}
        if(feedback.isNotEmpty()) TextButton(onClick={erase=true},enabled=!busy){
            Text(tr("پاک‌کردن یادگیری محلی","Clear learned matches","Очистить обучение")+" · "+feedback.size)
        }
        TextButton(onClick={configure(Options())}){Text(tr("بازنشانی تنظیمات","Reset preferences","Сброс настроек"))}
    }
    OutlinedButton(onClick={confirm=true},enabled=history.isNotEmpty()&&!busy,modifier=Modifier.fillMaxWidth()){
        Text(tr("پاک کردن تاریخچه","Clear history","Очистить историю"))
    }
    if(erase)AlertDialog(onDismissRequest={erase=false},
        title={Text(tr("تأییدهای دستیار پاک شوند؟","Forget learned matches?","Сбросить обучение?"))},
        confirmButton={TextButton(onClick={erase=false;teach(null)}){Text(tr("پاک کردن","Clear","Очистить"))}},
        dismissButton={TextButton(onClick={erase=false}){Text(label(lang,"back"))}})
    if(confirm)AlertDialog(onDismissRequest={confirm=false},
        title={Text(tr("تاریخچه پاک شود؟","Clear history?","Очистить историю?"))},
        text={Text(tr("یادداشت‌ها و نشان‌ها حفظ می‌شوند.","Notes and bookmarks will stay.","Заметки и закладки сохранятся."))},
        confirmButton={TextButton(onClick={confirm=false;clearHistory()}){Text(tr("پاک کردن","Clear","Очистить"))}},
        dismissButton={TextButton(onClick={confirm=false}){Text(label(lang,"back"))}})
}

@Composable fun Shelf(vm:Workshop,data:Library){
    Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF112B46),Color(0xFF11586A))),RoundedCornerShape(20.dp)).padding(12.dp),
        verticalAlignment=Alignment.CenterVertically){
        listOf(Triple(data.entries.size,"catalog",0),Triple(data.systems.size,"categories",1),Triple(vm.saved.size,"saved",3)).forEach{(amount,key,target)->
            Column(Modifier.weight(1f).clickable{vm.tab=target;vm.filter="";vm.query=""}.padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Text(amount.toString(),color=Color.White,fontWeight=FontWeight.Black,fontSize=21.sp)
                Text(label(vm.lang,key),color=Color(0xFFBCE6F1),fontSize=12.sp,maxLines=1)
            }
        }
    }
}
