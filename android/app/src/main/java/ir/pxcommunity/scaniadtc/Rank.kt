package ir.pxcommunity.scaniadtc

import java.util.Locale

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

val stopWords = "و را به از در یک برای مشکل خطا کد اسکانیا می است a the of in error fault code scania и в на код ошибка".split(" ").toSet()
val synonyms = buildMap<String,List<String>> {
    for (line in listOf("سوخت fuel топлива топливо","سنسور حسگر sensor датчик","فشار pressure давление давления",
        "توربو بوست boost turbo наддува","ترمز brake brakes тормоз","گیربکس transmission gearbox коробка",
        "دما temperature температура","ولتاژ voltage напряжение","انژکتور injector форсунка","باتری battery аккумулятор",
        "روغن oil масла","پمپ pump насос","موتور engine двигатель","تایر لاستیک tire tyre шина")) {
        val words = line.split(' ')
        words.forEach { put(it,words) }
    }
}

fun relevance(entry: Entry, text: String, terms: List<String>, groups: List<List<String>>, model: Model?): Double {
    var score = if (entry.code in terms) 100.0 else 0.0
    for ((i,group) in groups.withIndex()) {
        val best = group.maxOf { word ->
            if (word in entry.code) 5.0
            else if (word !in text) 0.0
            else {
                val idf = model?.idf?.get(word) ?: 1.0
                val weight = model?.weights?.get(entry.category)?.get(word) ?: 0.0
                val boost = if (word == terms[i]) 1.0 else 0.65
                boost * (idf + 0.45 * weight) * (if (word in normalize(entry.title)) 1.8 else 1.0)
            }
        }
        if (best == 0.0 && model == null) return 0.0
        score += best
    }
    return score
}
