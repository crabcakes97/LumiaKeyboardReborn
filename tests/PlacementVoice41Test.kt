package com.cronch.wpkeyboard

fun main() {
    var checked = 0
    fun verify(v: Boolean) { check(v); checked++ }
    for (mode in listOf(KbUiMode.W10M1511,KbUiMode.LUMIA)) {
        val r=Archaeology.bottom(KbLanguage.EN,mode,false,true,false)
        verify(r.map { it.code } == listOf(Layouts.SYM,Layouts.EMOJI,Layouts.DOTCOM,Layouts.SPACE,".",Layouts.ENTER))
        verify(r.map { it.weight } == listOf(1.5f,1f,1.5f,3f,1.5f,1.5f))
        verify(r[2].longPress.orEmpty().contains(".org"))
    }
    for (kind in EnterKind.values()) {
        verify(nativeW10ActionFace(true,kind,null)==(kind==EnterKind.GO||kind==EnterKind.SEARCH))
        verify(!nativeW10ActionFace(false,kind,null))
        verify(!nativeW10ActionFace(true,kind,"custom"))
    }
    // Screen area and real parent bound must both be obeyed. Requested
    // excessive lift can never obscure part of the measured natural board.
    for (safe in listOf(320,600,1180,1850,2400))
        for (host in listOf(null,300,500,850,1800,2500))
            for (board in listOf(100,250,500,700,1200)) {
                val limit=w10FloatingMaxPx(safe,host,board,24)
                val usable=host?.let { minOf(it,safe) }?:safe
                verify(limit>=0)
                if(board+24<=usable) verify(board+24+limit==usable)
                else verify(limit==0)
            }
    verify(landscapeBoardScale(false,922f,600f,12f)==1f)
    val landscape=landscapeBoardScale(true,922f,600f,12f)
    verify(landscape<1f && 600f*landscape+12f<=922f*.56f+.1f)
    verify(w10NubUnit(180f,100f,true)==100f && w10NubUnit(90f,110f,false)==90f)
    verify(landscapeBoardScale(true,0f,500f,12f)==1f)
    verify(w10FloatingMaxPx(2400,1600,700,48)==852)
    verify(w10FloatingMaxPx(2400,null,700,48)==1652)
    verify(w10FloatingMaxPx(500,420,530,24)==0)
    verify(VoiceModels.all==listOf(VoiceModels.small))
    for (id in listOf("tiny","base")) {
        verify(VoiceModels.byId(id)==VoiceModels.small)
        verify(voiceModelMigration(id,true)=="small")
        verify(voiceModelMigration(id,false)=="small")
    }
    verify(voiceModelMigration("small",true)==null)
    verify(voiceModelMigration(null,false)==null)
    verify(!livePartialDue(32000,0,6000))
    verify(!livePartialDue(96000,48000,3500))
    verify(livePartialDue(96000,48000,4000))
    verify(featureToggleDefaults["live_transcription"]==false)
    println("Placement, action key and Small-only voice QA: $checked checks passed.")
}
