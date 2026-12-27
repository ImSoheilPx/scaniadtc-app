package ir.pxcommunity.scaniadtc

import java.util.Locale
import kotlin.math.*

private val spaces = Regex("[^\\p{L}\\p{N}./-]+")
fun normalize(value: String) = value.lowercase(Locale.ROOT).map {
    when(it) {
        'ك' -> 'ک'
        'ي','ى' -> 'ی'
        'ё' -> 'е'
        in '۰'..'۹' -> '0' + (it-'۰')
        in '٠'..'٩' -> '0' + (it-'٠')
        else -> it
    }
}.joinToString("").replace(spaces," ").trim()

val stopWords = "و را به از در یک برای مشکل خطا کد اسکانیا می است برای دارم چرا ماشین کامیون با که شده میشود این یک and is on my truck a the of in error fault code scania и в на код ошибка".split(" ").toSet()
val synonyms = buildMap<String,List<String>> {
    for (line in listOf("سوخت fuel топлива топливо","سنسور حسگر sensor датчик","فشار pressure давление давления",
        "توربو بوست boost turbo наддува","ترمز brake brakes тормоз","گیربکس transmission gearbox коробка",
        "دما temperature температура","ولتاژ voltage напряжение","انژکتور injector форсунка","باتری battery аккумулятор",
        "روغن oil масла","پمپ pump насос","موتور engine двигатель","تایر لاستیک tire tyre","خرابی failure malfunction неисправность","دیزل گازوئیل گازوییل diesel топлива سوخت fuel топливо",
        "سیمکشی سیم کابل wiring harness проводка проводов","کلاچ clutch сцепление сцепления",
        "خنک coolant cooling охлаждения","کم پایین low низкое низкий","زیاد بالا high высокий высокое",
        "شارژ alternator генератор دینام","ارتباط شبکه network communication связь связи",
        "فن fan вентилятор","اوره ادبلو adblue reductant реагент","هوا air воздух воздуха",
        "اگزوز exhaust выхлопных","فرمان steering рулевого","کمپرسور compressor компрессора",
        "سرعت speed скорость","چرخ wheel колеса","گیربکس transmission gearbox коробка коробки")) {
        val words = line.split(' ')
        words.forEach { put(it,words) }
    }
}

data class Match(val score:Double, val evidence:List<String> = emptyList())

// Saturated term frequency with catalog IDF, system priors and query coverage.
fun rank(entry:Entry,text:String,terms:List<String>,groups:List<List<String>>,model:Model?,strict:Boolean=false):Match{
    val code=entry.code.lowercase(Locale.ROOT)
    val title=normalize(entry.title)
    val exact=code in terms
    val evidence=mutableListOf<String>()
    var total=0.0
    var first=Int.MAX_VALUE
    var last=-1
    val length=.45+.55*(text.length/900.0).coerceIn(.25,4.0)
    for((i,group) in groups.withIndex()){
        var best=0.0
        var position=-1
        for(word in group){
            if(word.isBlank())continue
            val numeric=word.all(Char::isDigit)
            val codeHit=word in code
            if(model!=null && numeric && terms.size==1 && !codeHit)continue
            var start=0
            var freq=0
            var pos=-1
            while(freq<5){
                val j=text.indexOf(word,start)
                if(j<0)break
                start=j+word.length
                if(model!=null && (numeric||word.length<=3) &&
                   ((j>0 && text[j-1].isLetterOrDigit()) || (start<text.length && text[start].isLetterOrDigit())))continue
                if(pos<0)pos=j
                freq++
            }
            if(freq==0&&!codeHit)continue
            val idf=(model?.idf?.get(word)?:1.0).coerceIn(.25,12.0)
            val prior=(model?.weights?.get(entry.category)?.get(word)?:0.0).coerceIn(0.0,12.0)
            val value=if(codeHit) (if(word==code) 1000.0 else 8.0) else
                (idf+.45*prior)*(2.2*freq/(freq+1.2*length))*
                (if(word==terms[i])1.0 else .7)*(if(word in title)2.2 else 1.0)
            if(value>best){best=value;position=pos}
        }
        if(best==0.0 && (model==null||strict))return Match(0.0)
        if(best>0){
            total+=best
            evidence.add(terms[i])
            if(position>=0){first=min(first,position);last=max(last,position)}
        }
    }
    if(evidence.isEmpty())return Match(0.0)
    val coverage=evidence.size.toDouble()/terms.size
    val close=if(last>first && last-first<100)1.3 else 1.0
    return Match((if(exact)10000.0 else 0.0)+total*coverage.pow(1.5)*close,evidence)
}

fun relevance(entry:Entry,text:String,terms:List<String>,groups:List<List<String>>,model:Model?)=
    rank(entry,text,terms,groups,model).score

// Feedback can only reorder relevant entries. Never add unsupported candidates.
fun Match.personalized(confirmed:Set<String>?): Match {
    if(confirmed.isNullOrEmpty() || evidence.isEmpty() || score>=10000.0)return this
    val overlap=evidence.count { it in confirmed }
    return copy(score=score*(1.0+.35*overlap/evidence.size))
}
