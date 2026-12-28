package com.cronch.wpkeyboard

fun main() {
    var assertions = 0
    fun checkIt(v: Boolean) { check(v); assertions++ }
    for(d in listOf(1f,1.5f,2f,3f)) for(w in 96..600 step 4) for(tab in ClipboardTab.values()) {
        for(confirm in listOf(null,when(tab) {
            ClipboardTab.TEXT -> ClipboardConfirmation.ClearText
            ClipboardTab.PHOTOS -> ClipboardConfirmation.ClearPhotos
            ClipboardTab.GIFS -> ClipboardConfirmation.ClearGifs
        })) {
            val g=clipboardHeaderGeometry(w*d,d,tab,confirm)
            checkIt(g.controls.map { it.first }.distinct().size==g.controls.size)
            checkIt(g.controls.all { (_,r) -> r.width>=48f*d-.01f && r.height>=48f*d-.01f && r.left>=0f && r.right<=w*d+.01f })
            for((i,pair) in g.controls.withIndex()) {
                val r=pair.second
                checkIt(g.controls.count { it.second.contains((r.left+r.right)/2,(r.top+r.bottom)/2) }==1)
                for((j,other) in g.controls.withIndex()) if(i!=j) checkIt(
                    r.right <= other.second.left || other.second.right <= r.left || r.bottom<=other.second.top || other.second.bottom<=r.top)
            }
        }
        val grid=ClipboardPhotoGrid(w*d,d)
        for(i in 0 until grid.columns) {
            val tile=grid.tile(i)
            checkIt(tile.width>=48*d-.01f)
            checkIt(grid.columnAt((tile.left+tile.right)/2,(tile.top+tile.bottom)/2,grid.columns)==i)
            checkIt(grid.columnAt((tile.left+tile.right)/2,(tile.top+tile.bottom)/2,i)==null)
        }
        checkIt(grid.columnAt(-1f,0f,grid.columns)==null)
        checkIt(grid.columnAt(grid.width,grid.rowHeight/2,grid.columns)==null)
    }
    for(pct in 80..130 step 5) {
        val row=56f*pct/100f
        val strip=40f; val pad=12f
        val total=strip+4*row+6+pad
        val header=strip+clipboardHeaderGeometry(300f,1f,ClipboardTab.PHOTOS,null).height
        val bottom=clipboardListBottom(total,header,row,pad,1f)
        checkIt(bottom<=total-pad-row*.92f-3f && bottom>=header)
    }
    val sc=ClipboardTabScroll()
    sc.save(ClipboardTab.TEXT,125f); sc.save(ClipboardTab.PHOTOS,45f)
    checkIt(sc.restore(ClipboardTab.TEXT)==125f && sc.restore(ClipboardTab.PHOTOS)==45f)
    sc.reset(ClipboardTab.PHOTOS)
    checkIt(sc.restore(ClipboardTab.TEXT)==125f && sc.restore(ClipboardTab.PHOTOS)==0f)
    sc.save(ClipboardTab.GIFS,90f)
    checkIt(sc.restore(ClipboardTab.GIFS)==90f && sc.restore(ClipboardTab.TEXT)==125f && sc.restore(ClipboardTab.PHOTOS)==0f)
    checkIt(clipboardHeaderGeometry(360f,1f,ClipboardTab.GIFS,null).controls.any { it.first==ClipboardControl.GALLERY })
    checkIt(clipboardHeaderGeometry(360f,1f,ClipboardTab.TEXT,null,showGifs=false).controls.none { it.first==ClipboardControl.GIFS })
    checkIt(ClipboardConfirmation.ClearGifs.validFor(ClipboardTab.GIFS) && !ClipboardConfirmation.ClearGifs.validFor(ClipboardTab.PHOTOS))
    checkIt(clipboardImageBelongs(ClipboardTab.GIFS,"image/GIF") && !clipboardImageBelongs(ClipboardTab.PHOTOS,"image/gif"))
    checkIt(!clipboardImageBelongs(ClipboardTab.GIFS,"image/png"))
    val p=ClipboardTapTarget(ClipboardTapAction.PASTE_TEXT,"hello")
    val q=ClipboardTapTarget(ClipboardTapAction.PASTE_TEXT,"other")
    checkIt(clipboardConfirmedTap(p,p,false)==p)
    checkIt(clipboardConfirmedTap(p,q,false)==null && clipboardConfirmedTap(p,p,true)==null)
    checkIt(clipboardListTapAction(false,false,150f,200f,1f)==ClipboardTapAction.PASTE_TEXT)
    checkIt(clipboardListTapAction(false,false,152f,200f,1f)==ClipboardTapAction.DELETE_TEXT)
    checkIt(clipboardListTapAction(false,true,199f,200f,1f)==ClipboardTapAction.PASTE_TEXT)
    checkIt(clipboardListTapAction(true,false,199f,200f,1f)==ClipboardTapAction.DELETE_PHOTO)
    checkIt(ClipboardConfirmation.ClearText.validFor(ClipboardTab.TEXT) && !ClipboardConfirmation.ClearText.validFor(ClipboardTab.PHOTOS))
    checkIt(ClipboardConfirmation.ClearPhotos.validFor(ClipboardTab.PHOTOS) && !ClipboardConfirmation.ClearPhotos.validFor(ClipboardTab.TEXT))
    val text=ClipboardHistory()
    text.add("pinned",1L); text.togglePin("pinned"); text.add("floating",2L)
    val photos=ImageHistory()
    photos.add(ClipImageEntry("one","image/png",1L,20L))
    photos.add(ClipImageEntry("two","image/jpeg",2L,30L))
    checkIt(clearClipboardTab(ClipboardTab.TEXT,text,photos).isEmpty())
    checkIt(text.ordered().map { it.text }==listOf("pinned") && photos.size==2)
    text.add("keep",3L)
    checkIt(clearClipboardTab(ClipboardTab.PHOTOS,text,photos).toSet()==setOf("one","two"))
    checkIt(text.size==2 && photos.size==0)
    photos.add(ClipImageEntry("animated","image/gif",10L,43L))
    photos.add(ClipImageEntry("still","image/png",11L,100L))
    checkIt(clearClipboardTab(ClipboardTab.GIFS,text,photos)==listOf("animated"))
    checkIt(photos.ordered().map { it.id }==listOf("still"))
    photos.add(ClipImageEntry("animated","image/gif",12L,43L))
    checkIt(clearClipboardTab(ClipboardTab.PHOTOS,text,photos)==listOf("still"))
    checkIt(photos.ordered().map { it.id }==listOf("animated"))
    checkIt(imagePasteDecision(arrayOf("image/gif"),"image/gif")==ImagePasteDecision.COMMIT)
    checkIt(imagePasteDecision(arrayOf("image/jpeg"),"image/gif")==ImagePasteDecision.COPY_FALLBACK)
    val gif = java.util.Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7")
    checkIt(validLocalGifHeader(gif))
    checkIt(!validLocalGifHeader(gif.copyOf(8)))
    checkIt(!validLocalGifHeader(gif.copyOf().apply { this[0]=0 }))
    checkIt(!validLocalGifHeader(gif.copyOf().apply { this[6]=0; this[7]=0 }))
    checkIt(!validLocalGifHeader(gif.copyOf().apply { this[6]=0; this[7]=16; this[8]=0; this[9]=16 }))
    val lines=clipboardPreviewLines("hello world again",8f){it.length.toFloat()}
    checkIt(lines.size==2 && lines.first()=="hello" && lines.last().startsWith("world"))
    val emoji=clipboardPreviewLines("👀 abc def",5f){it.length.toFloat()}
    checkIt(emoji.first().startsWith("👀"))
    val original=LanguageSelectionState(listOf(KbLanguage.EN),KbLanguage.EN)
    checkIt(original.toggle(KbLanguage.EN)==original)
    val french=original.activate(KbLanguage.FR)
    checkIt(french.enabled==listOf(KbLanguage.EN,KbLanguage.FR) && french.active==KbLanguage.FR)
    checkIt(french.toggle(KbLanguage.FR)==original)
    checkIt(original.toggle(KbLanguage.FR).active==KbLanguage.EN)
    for(w in MatureLexicon.words) {
        checkIt(!Profanity.predictionAllowed(w,false,false))
        checkIt(!Profanity.predictionAllowed(w,true,false))
        checkIt(!MatureLexicon.manualAllowed(w,"",true))
        checkIt(MatureLexicon.manualAllowed(w,w.take(2),true))
        checkIt(!MatureLexicon.manualAllowed(w,w.take(2),false))
    }
    checkIt(!MatureLexicon.containsToken("cumulative"))
    checkIt(!Profanity.predictionAllowed("cum!",false,false))
    val words=WordList(listOf("cup","cut","cute","cumulative","hello","world","the","cat","cum","orgasm","masturbation"))
    checkIt("cum" in words.suggest("cu",emptySet(),emptyList(),12,true))
    checkIt(words.suggest("cu",emptySet(),emptyList(),12,false).none(MatureLexicon::containsToken))
    checkIt(words.corrections("cum").isEmpty() && words.confidentCorrection("cum")==null)
    checkIt(words.corrections("cumm").none(MatureLexicon::containsToken))
    checkIt(swipeExtras(listOf("cum"),true,true,false,true,true,true).none{MatureLexicon.containsToken(it.first)})
    checkIt(phraseSuggestions("cum",true,true,true).none(MatureLexicon::containsToken))
    println("PASS: $assertions clipboard header/grid/list/tap/clear/pin/scroll/height/language and conservative lexical gating assertions")
}
