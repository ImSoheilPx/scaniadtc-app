package ir.pxcommunity.scaniadtc

data class Options(
    val theme:Int=0, val tint:Int=0, val scale:Int=1, val compact:Boolean=false,
    val strict:Boolean=false, val synonyms:Boolean=true, val limit:Int=12,
    val explain:Boolean=true, val keepAwake:Boolean=false, val showNotes:Boolean=true
)
