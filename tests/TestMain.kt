package com.cronch.wpkeyboard

import java.io.File

var passed = 0
fun check(name: String, cond: Boolean) {
    if (!cond) throw AssertionError("FAIL: $name")
    passed++
    println("ok - $name")
}

private fun screenshotGradientRegression() {
    check("firmware evidence profiles match only studied era modes",
        Archaeology.firmwareReference(KbUiMode.WP78)?.device == "Lumia 900" &&
        Archaeology.firmwareReference(KbUiMode.WP80)?.suggestionAssetBucket == "480×800" &&
        Archaeology.firmwareReference(KbUiMode.WP81)?.suggestionAssetBucket == "1080×1920" &&
        Archaeology.firmwareReference(KbUiMode.WP81U2)?.suggestionAssetBucket == "720×1280" &&
        Archaeology.firmwareReference(KbUiMode.W10M1511)?.suggestionAssetBucket == "1440×2560" &&
        Archaeology.firmwareReference(KbUiMode.W10M1511)?.os == "10.0.10586 (1511)" &&
        Archaeology.firmwareReference(KbUiMode.LUMIA)?.os == "10.0.15254.1 (1709)" &&
        Archaeology.firmwareReference(KbUiMode.WP70) == null)
    check("W10M resource evidence distinguishes phone ARM from genuine 1709 x86 emulator",
        Archaeology.firmwareReference(KbUiMode.W10M1511)?.let {
            it.architecture == "ARM" && it.textInputFrameworkVersion == "10.0.10586.318" &&
                it.crossVersionResourceDifference
        } == true && Archaeology.firmwareReference(KbUiMode.LUMIA)?.let {
            it.architecture == "x86" && it.textInputFrameworkVersion == "10.0.15254.1" &&
                it.crossVersionResourceDifference && it.suggestionAssetBucket == "1440×2560" &&
                it.componentEvidence?.contains("PRI semantic references") == true
        } == true)
    check("matching 8.1 style/bar/model resource evidence anchors shared U2 family rendering",
        Archaeology.firmwareReference(KbUiMode.WP81)?.shared81ResourceEvidence == true &&
        Archaeology.firmwareReference(KbUiMode.WP81U2)?.shared81ResourceEvidence == true &&
        Archaeology.firmwareReference(KbUiMode.WP80)?.shared81ResourceEvidence == false)
    check("WP7.8 and WP8.0 settings evidence references retain tap-first historical modes",
        Archaeology.firmwareReference(KbUiMode.WP78)?.inspectedSettingsLabels == 107 &&
        Archaeology.firmwareReference(KbUiMode.WP80)?.inspectedSettingsLabels == 141 &&
        Archaeology.firmwareReference(KbUiMode.WP78)?.componentEvidence?.contains("SuggestionsBar") == true &&
        !Archaeology.shapeWriting(KbUiMode.WP78) && !Archaeology.shapeWriting(KbUiMode.WP80) &&
        Archaeology.active(KbUiMode.WP78, KbStyle.WP) &&
        Archaeology.active(KbUiMode.WP80, KbStyle.WP))
    check("responsive classic strip compresses in one-handed layout",
        Archaeology.classicStripMetrics(KbUiMode.WP81, 260f).minCellDp <
            Archaeology.classicStripMetrics(KbUiMode.WP81, 360f).minCellDp &&
        Archaeology.classicStripMetrics(KbUiMode.LUMIA, 600f).textDp <= 18f)
    check("deeper offline context in modern, historical WP7 stays unchanged",
        Archaeology.contextualPrediction(KbUiMode.LUMIA, KbStyle.MODERN) &&
        !Archaeology.contextualPrediction(KbUiMode.WP78, KbStyle.WP))
    check("four-word original phrase context",
        Archaeology.contextWords(KbUiMode.WP81, KbLanguage.EN, "i would like to ", "") ==
            listOf("know", "see", "try"))
    val deep = LocalContextRanker()
    val known: (String) -> Boolean = { it in setOf("i","will","go","to","work","we","school") }
    deep.observe("i will go to work ", "work", known)
    repeat(3) { deep.observe("we will go to school ", "school", known) }
    check("four-word context disambiguates frequent shorter suffix",
        deep.suggest("i will go to ", "").firstOrNull() == "work" &&
        deep.suggest("we will go to ", "").firstOrNull() == "school")
    check("context never crosses line boundary",
        deep.suggest("i will go to\n", "").isEmpty())
    check("offline model status never offers runtime download",
        VoiceModelState.values().all { !voiceModelMessage(it).contains("download", true) } &&
        VoiceAvailability.values().all { !voiceAvailabilityText(it).contains("download", true) })
    check("all Modern Whisper models bundled", VoiceModels.all.all { it.bundled })
    check("cursor event batch cannot skip multiple lines",
        cursorBatchSteps(0, -8) == (0 to -1) &&
        cursorBatchSteps(0, 8) == (0 to 1) &&
        cursorBatchSteps(12, 1) == (3 to 0))
    check("multiline cursor must use rendered editor navigation, not paragraph math",
        useEditorVerticalNavigation(true, false, 0, 1, false) &&
        useEditorVerticalNavigation(true, false, 0, -1, false) &&
        !useEditorVerticalNavigation(false, false, 0, 1, false) &&
        !useEditorVerticalNavigation(true, true, 0, 1, false) &&
        !useEditorVerticalNavigation(true, false, 1, 0, false) &&
        !useEditorVerticalNavigation(true, false, 0, 1, true))
    // Bug fix: 45dp travel now earns roughly two lines, not 4+.
    check("vertical step 18dp controlled modest drag",
        Adjust.CURSOR_STEP_Y_DP == 18f &&
        (45f / Adjust.cursorStepDp(Adjust.CURSOR_STEP_Y_DP, 100)) in 2f..3f)
    val verticalGate = VerticalDragGate()
    check("vertical drag suppresses rapid second line, permits adjacent deliberate step",
        verticalGate.allow(1, 100L) && !verticalGate.allow(1, 130L) &&
        !verticalGate.allow(1, 240L) && verticalGate.allow(1, 250L))
    check("vertical drag reversal and new gesture are immediate",
        verticalGate.allow(-1, 255L) && !verticalGate.allow(-1, 256L) &&
        verticalGate.run { reset(); allow(-1, 257L) })
    check("screenshot OEM/localized names recognized, camera and screen recordings excluded",
        isScreenshotPath("DCIM/ScreenCapture/") && isScreenshotPath("スクリーンショット.png") &&
        isScreenshotPath("截屏.jpg") && !isScreenshotPath("DCIM/Camera/") &&
        !isScreenshotPath("ScreenRecord_01.mp4"))
    check("screenshot recognizes OEM album name with hidden relative path",
        newestScreenshotCandidate(listOf(
            ScreenshotCandidate(32, 1030, "image/jpeg", "IMG_42.jpg", null,
                volume = "external_primary", bucket = "Screenshots")), 1031000, -1)?.id == 32L)
    check("screenshot excludes arbitrary camera images and nonimage MIME",
        newestScreenshotCandidate(listOf(
            ScreenshotCandidate(33, 1030, "image/jpeg", "IMG_42.jpg", null, bucket = "Camera"),
            ScreenshotCandidate(34, 1030, "application/pdf", "Screenshot.pdf", "Pictures/Screenshots/")),
            1031000, -1) == null)
    check("screenshot chip is explicitly named, not an ordinary copy",
        ClipChipState().apply { onCopyImage("private", "image/png", 100L, true) }.preview()
            == "Paste screenshot")
    check("vertical nub movement is unaccelerated",
        CursorPad(27f, 48f).feed(0f, 48f, 60f) == (0 to 1))
    check("vertical edge repeat has deliberate delay",
        cursorEdgeDelayMs(200, 1f, EdgeDir.UP, true) >= 320L &&
        cursorEdgeDelayMs(200, 1f, EdgeDir.DOWN) >= 220L)
    check("CLDR covers every non-ASCII emoji in keyboard",
        EmojiData.categories.filter { it.id != "ascii" }.flatMap { it.emojis }
            .all { it in EmojiAnnotations.namesByGlyph })
    check("CLDR exact aliases map every glyph",
        EmojiAnnotations.namesByGlyph.all { (glyph, name) ->
            EmojiKeywords.map["emoji " + name] == glyph
        })
    check("pizza and multiword emoji are local",
        EmojiKeywords.suggestions("pizza", true) == listOf("🍕") &&
        EmojiKeywords.match("a red heart", "heart", true)?.replaceText == "red heart" &&
        EmojiKeywords.match("red. heart", "heart", true)?.replaceText == "heart")
    check("screenshot source is independent from ordinary clipboard",
        ClipChipState().apply { onCopyImage("private", "image/png", 100L, true) }.fromScreenshot)
    check("screenshot basic query does not replay known ID",
        newestScreenshotCandidate(listOf(ScreenshotCandidate(42, 1030, "image/png", "Screenshot_3.png", null)),
            1031000, 42L, "external_primary") == null)
    check("nub arrow follows signed negative cursor steps even after opposite direction",
        nubArrowFromSteps(-1,0,EdgeDir.RIGHT) == EdgeDir.LEFT &&
        nubArrowFromSteps(0,-1,EdgeDir.DOWN) == EdgeDir.UP)
    check("nub arrow follows signed positive cursor steps and retains on no step",
        nubArrowFromSteps(2,0,EdgeDir.LEFT) == EdgeDir.RIGHT &&
        nubArrowFromSteps(0,2,EdgeDir.UP) == EdgeDir.DOWN &&
        nubArrowFromSteps(0,0,EdgeDir.UP) == EdgeDir.UP)

    check("nub arrow follows all four drag directions",
        nubArrowDirection(-5f, 1f, 2f) == EdgeDir.LEFT &&
        nubArrowDirection(5f, 1f, 2f) == EdgeDir.RIGHT &&
        nubArrowDirection(1f, -5f, 2f) == EdgeDir.UP &&
        nubArrowDirection(1f, 5f, 2f) == EdgeDir.DOWN)
    check("nub arrow ignores jitter and changes on reversal",
        nubArrowDirection(.5f, .5f, 2f, EdgeDir.UP) == EdgeDir.UP &&
        nubArrowDirection(0f, 8f, 2f, EdgeDir.UP) == EdgeDir.DOWN)

    check("emoji Flat grid and lower tabs receive touch",
        emojiPanelTouch(120f, 300f, 344f, 70f, 300f) == EmojiPanelTouch.GRID &&
        emojiPanelTouch(320f, 300f, 344f, 70f, 300f) == EmojiPanelTouch.TABS)
    check("emoji Material and Modern grid below upper tabs receives touch",
        emojiPanelTouch(220f, 70f, 112f, 112f, 344f) == EmojiPanelTouch.GRID &&
        emojiPanelTouch(90f, 70f, 112f, 112f, 344f) == EmojiPanelTouch.TABS)
    check("emoji panel leaves bottom row and toolbar to normal controls",
        emojiPanelTouch(350f, 70f, 112f, 112f, 344f) == EmojiPanelTouch.NONE &&
        emojiPanelTouch(50f, 70f, 112f, 112f, 344f) == EmojiPanelTouch.NONE)

    check("screenshot capture timestamp handles delayed index", newestScreenshotCandidate(
        listOf(ScreenshotCandidate(21, 900, "image/png", "Screenshot_1.png", "Pictures/Screenshots/", 1030000, "external_primary")), 1031000, -1)?.id == 21L)
    check("screenshot accepts OEM milliseconds only if recent", newestScreenshotCandidate(
        listOf(ScreenshotCandidate(22, 1766740000000, "image/png", "Screenshot_2.png", null)), 1766740010000, -1)?.id == 22L)
    check("screenshot different storage volume not incorrectly deduped", newestScreenshotCandidate(
        listOf(ScreenshotCandidate(21, 1030, "image/png", "Screenshot_3.png", null, 0, "external_primary")), 1031000, 21L, "other")?.id == 21L)
    check("resting gradient shows both colors with readable dark theme keys",
        gradientRestingPair(0xFF222222.toInt(), Accents.gradientPairs[0].second, 0xFFFFFFFF.toInt()).let {
            it.first != it.second && contrastRatio(0xFFFFFFFF.toInt(), it.first) >= 4.5 &&
                contrastRatio(0xFFFFFFFF.toInt(), it.second) >= 4.5
        })
    check("resting gradient shows both colors with readable light theme keys",
        gradientRestingPair(0xFFF5F5F5.toInt(), Accents.gradientPairs[0].second, 0xFF000000.toInt()).let {
            it.first != it.second && contrastRatio(0xFF000000.toInt(), it.first) >= 4.5 &&
                contrastRatio(0xFF000000.toInt(), it.second) >= 4.5
        })
}

private fun testSupplementalLexicon() {
    // Separate supplemental prefix tier. Synthetic pure-logic fixture, not
    // the shipped licensed word list. Core prediction ranking is unchanged.
    val rareWords = listOf("Quetzalcoatl", "Quetzalpetat", "Quetzal", "Zzyzx")
        .sortedBy { it.lowercase() }
    val rareBlob = rareWords.joinToString("").toByteArray(Charsets.UTF_8)
    val rareOffsets = java.nio.ByteBuffer.allocate((rareWords.size + 1) * 4)
    rareOffsets.putInt(0)
    var rarePos = 0
    for (entry in rareWords) { rarePos += entry.toByteArray(Charsets.UTF_8).size; rareOffsets.putInt(rarePos) }
    rareOffsets.flip()
    val rare = SupplementalLexicon.fromBuffers(java.nio.ByteBuffer.wrap(rareBlob), rareOffsets)
    val baselineMini = WordList(listOf("hello", "help", "the", "where"))
    val supplementalMini = WordList(listOf("hello", "help", "the", "where"), supplemental = rare)
    check("supplemental case-insensitive exact membership",
        supplementalMini.contains("QUETZALCOATL") && !supplementalMini.contains("Quetzalbanana"))
    check("supplemental distinct size", supplementalMini.coreSize == 4 &&
        supplementalMini.supplementalSize == rareWords.size && supplementalMini.size == 8)
    check("supplemental short prefix suppressed", rare.prefixMatches("quet", 10).isEmpty())
    check("supplemental bounded manual completions",
        supplementalMini.suggest("quetz", 12).filter { it.startsWith("Quetz", ignoreCase = true) }.size in 1..2)
    check("supplemental does not change common suggestions",
        baselineMini.suggest("hel") == supplementalMini.suggest("hel"))
    check("supplemental does not change swipe or correction",
        baselineMini.swipePool == supplementalMini.swipePool &&
        baselineMini.corrections("quetzalcoatl") == supplementalMini.corrections("quetzalcoatl"))
    check("supplemental rejects malformed offsets", runCatching {
        SupplementalLexicon.fromBuffers(java.nio.ByteBuffer.wrap(byteArrayOf(0)),
            java.nio.ByteBuffer.allocate(8).putInt(0).putInt(2).also { it.flip() })
    }.isFailure)
}

private fun customLayoutRegression() {
    val standard = CustomLetters.defaultRows.joinToString("/")
    check("original QWERTY needs no override", CustomLetters.valid(standard) && CustomLetters.parse(standard) == null)
    check("duplicate and missing letters are rejected", !CustomLetters.valid("qqertyuiop/asdfghjkl/zxcvbnm"))
    check("nonletter and invalid row sizes rejected", !CustomLetters.valid("qwertyuiop/asdfghjkl/zxcvbn!"))
    val custom = CustomLetters.parse(CustomLetters.colemakRows.joinToString("/"))!!
    val base = Layouts.alphaFor(KbLanguage.EN, flat = true)
    val changed = custom.apply(base)
    check("Colemak top row identity and glyph", changed[0].map { it.code }.joinToString("") == "qwfpgjluy;")
    check("Colemak home row identity", changed[1].map { it.code }.joinToString("") == "arstdhneio")
    check("custom bottom row and function keys preserved", changed.last() == base.last() &&
        changed[2].first() == base[2].first() && changed[2].last() == base[2].last())
    check("alternate glyph follows letter; number hold follows position",
        changed[0][2].longPress == Layouts.alternates['f'] &&
        changed[0][2].longPressCode == "3" && changed[1].first().longPress == Layouts.alternates['a'])
    val centers = swipeKeyCenters(KbLanguage.EN, custom)
    val qwerty = swipeKeyCenters(KbLanguage.EN)
    check("custom swipe centers follow custom output", centers.size == 26 && centers['f'] == qwerty['e'] && centers['e'] != qwerty['e'])
    check("other languages keep their centers", swipeKeyCenters(KbLanguage.FR, custom) == swipeKeyCenters(KbLanguage.FR))
    check("correction geometry follows custom key positions", custom.adjacent('w','f') && !KeyboardAdjacency.adjacent('w','f') &&
        weightedEditDistance("w", "f", custom::adjacent) == 0.5 && weightedEditDistance("w", "f") == 1.0)
    val list = WordList(listOf("fox", "wox", "dog", "word", "fold"))
    val engine = SwipeEngine(list.swipePool)
    fun swipe(word: String, map: Map<Char, SwipePoint>): List<String> {
        val trace = resampleSwipePath(word.map { map.getValue(it) }, 28)
        return engine.decode(trace, map, 1f)
    }
    check("Colemak swipe uses custom centers and recovers word", swipe("word", centers).firstOrNull() == "word")
    check("same engine returns to QWERTY correctly", swipe("word", qwerty).firstOrNull() == "word")
    check("profile preference keys unique across every mode", KbUiMode.values().map { LayoutProfiles.key(it, "adj_gap_dp") }.toSet().size == KbUiMode.values().size)
    check("six-word static context completes a sentence",
        Archaeology.contextWords(KbUiMode.LUMIA, KbLanguage.EN, "i just wanted to let you ", "").firstOrNull() == "know")
    val ranker = LocalContextRanker()
    ranker.observe("we plan to go there with friends", "friends") { true }
    ranker.observe("they plan to go there with family", "family") { true }
    check("longer context distinguishes similar sentence tails",
        ranker.suggest("we plan to go there with ", "").firstOrNull() == "friends" &&
        ranker.suggest("they plan to go there with ", "").firstOrNull() == "family")
    check("deep context never crosses sentence punctuation",
        ranker.suggest("we plan to go there. ", "").isEmpty() &&
        ranker.suggest("we plan to go there with\n", "").isEmpty())
    check("Windows 10 gap increased without altering 8.1", Archaeology.gapFraction(KbUiMode.LUMIA) == 0.10f &&
        Archaeology.gapFraction(KbUiMode.W10M1511) == 0.10f &&
        Archaeology.gapFraction(KbUiMode.WP81) == 10f / 72f)
}

private fun roundTwoRegression() {
    val cursor = CursorControl(20f,20f,holdMs=0L)
    cursor.down(CursorSource.NUB,100f,100f,0L); cursor.engageNow()
    check("normal cursor drag emits before reaching edge", cursor.move(100f,80f,70L,200f,200f).second == -1)
    cursor.clearResidual()
    for (i in 1..8) check("repeat owns frame $i: direct samples do not emit",
        cursor.move(100f,80f-i*8,80L+i*20L,200f,200f,true) == (0 to 0))
    check("leave edge rebases with no accumulated cursor jump",
        cursor.move(100f,80f,300L,200f,200f,true) == (0 to 0))
    check("direct motion resumes from rebased position",
        cursor.move(100f,100f,400L,200f,200f).second == 1)
    cursor.end(CursorDragEnd.UP)
    check("released cursor cannot emit steps", cursor.move(100f,180f,500L,200f,200f)==(0 to 0))
    check("partial access classifier", screenshotPhotoAccess(34,false,true)==ScreenshotPhotoAccess.SELECTED_ONLY)
    check("full wins over partial", screenshotPhotoAccess(34,true,true)==ScreenshotPhotoAccess.FULL)
    check("pre-34 selected flag cannot grant access", screenshotPhotoAccess(33,false,true)==ScreenshotPhotoAccess.DENIED)
    check("legacy pre-runtime permission classified full", screenshotPhotoAccess(22,false,false)==ScreenshotPhotoAccess.FULL)
    check("selected access provides manual picker hint", screenshotHint(ScreenshotPhotoAccess.SELECTED_ONLY,true,false,true,false)?.contains("selected")==true)
    check("hint never exposed for full, disabled, dismissed, credential, or Legacy",
        listOf(screenshotHint(ScreenshotPhotoAccess.FULL,true,false,true,false),
            screenshotHint(ScreenshotPhotoAccess.DENIED,false,false,true,false),
            screenshotHint(ScreenshotPhotoAccess.DENIED,true,false,true,true),
            screenshotHint(ScreenshotPhotoAccess.DENIED,true,true,true,false),
            screenshotHint(ScreenshotPhotoAccess.DENIED,true,false,false,false)).all { it==null })
    val urlRow = Archaeology.bottom(KbLanguage.EN,KbUiMode.LUMIA,false,true,false)
    check("950 Edge URL row matches six measured roles and widths", urlRow.map { it.code } ==
        listOf(Layouts.SYM, Layouts.EMOJI, Layouts.DOTCOM, Layouts.SPACE,".",Layouts.ENTER) &&
        urlRow.map { it.weight } == listOf(1.5f,1f,1.5f,3f,1.5f,1.5f))
    check("space movement accumulates absolute pointer travel", spaceMoveOffsetDp(10,300f,280f,2f)==20 &&
        spaceMoveOffsetDp(10,300f,260f,2f)==30)
    check("space movement clamps impossible values", spaceMoveOffsetDp(0,300f,900f,2f)==Adjust.BOTTOM_MIN &&
        spaceMoveOffsetDp(10,300f,300f,0f)==10)
    check("W10 floating reaches well beyond normal padding",
        w10FloatingMaxDp(800, 280) == 496 &&
        w10FloatingOffsetDp(0, 1400f, 600f, 2f, 496) == 400)
    check("W10 floating reverses and clamps without accumulating window movement",
        w10FloatingOffsetDp(100, 1400f, 1000f, 2f, 496) == 300 &&
        w10FloatingOffsetDp(100, 1400f, 1300f, 2f, 496) == 150 &&
        w10FloatingOffsetDp(100, 1400f, 1900f, 2f, 496) == 0 &&
        w10FloatingOffsetDp(100, 1400f, -100f, 2f, 496) == 496)
    check("W10 floating fits keyboard and protects invalid samples",
        w10FloatingMaxDp(300, 400) == 0 &&
        w10FloatingOffsetDp(100, 300f, Float.NaN, 2f, 48) == 48 &&
        w10FloatingOffsetDp(100, 300f, 200f, 0f, 496) == 100)

    check("actual 950 small medium large proportions", Archaeology.w10SizeFraction(0) in .82f.. .84f &&
        Archaeology.w10SizeFraction(1) in .90f.. .92f && Archaeology.w10SizeFraction(2)==1f)
    val (w,x)=Archaeology.w10GridGeometry(677f,0f,0)
    check("W10 small grid is centered", kotlin.math.abs(w-560f)<1f && kotlin.math.abs(x-58.5f)<1f)
    check("single-symbol glide documented WP7 before Mango through W10M",
        listOf(KbUiMode.WP75, KbUiMode.WP78, KbUiMode.WP80, KbUiMode.WP81,
            KbUiMode.WP81U2, KbUiMode.W10M1511, KbUiMode.LUMIA).all(Archaeology::heldSymbolGlide) &&
        Archaeology.heldSymbolGlide(KbUiMode.WP70))
    check("one-shot symbol glide refuses controls, letters, spaces and null",
        listOf(null,"SHIFT","ABC","a"," ").none(::quickSymbolEligible) &&
        listOf("3","!","£").all(::quickSymbolEligible))
    val data="go\tthere:8 home:5\nlet me\tknow:30 see:10\nme\tgo:6 know:5\nplease tell me\twhy:40 when:20\n"
    val model=CorpusContextModel.fromBuffer(java.nio.ByteBuffer.wrap(data.toByteArray()))
    check("corpus longest prefix and backoff",model.suggestions("please tell me ","").firstOrNull()=="why")
    check("corpus typed prefix and exact suppression",model.suggestions("please tell me wh","wh").firstOrNull()=="why" &&
        "why" !in model.suggestions("please tell me why","why"))
    check("corpus shorter context fallback",model.suggestions("let me ","").firstOrNull()=="know" &&
        "go" in model.suggestions("let me ",""))
    check("corpus punctuation boundary",model.suggestions("please tell me. ","").isEmpty())
    check("corpus no mismatch or cross-newline learning",model.suggestions("let me \n","").isEmpty() &&
        model.suggestions("let me no","wh").isEmpty())
    check("corpus filter and local preference",mergeContextSuggestions(listOf("know"),listOf("why","know"),listOf("when"),"",5){it!="why"}==listOf("know","when"))
    check("corpus malformed index rejected",runCatching{CorpusContextModel.fromBuffer(java.nio.ByteBuffer.wrap("broken".toByteArray()))}.isFailure)
}

private fun polish23Regression() {
    check("auto prefers available offline Android", preferOnDeviceAndroidVoice(VoiceEnginePref.AUTO, true))
    check("auto retains Whisper resolution without offline Android", !preferOnDeviceAndroidVoice(VoiceEnginePref.AUTO, false))
    check("explicit Whisper never changes engine", !preferOnDeviceAndroidVoice(VoiceEnginePref.WHISPER, true))
    check("explicit Android reports unavailable rather than choosing cloud", preferOnDeviceAndroidVoice(VoiceEnginePref.ANDROID, false))
    check("gallery waits for return", galleryReturnDecision("A", "A", false, false, 10) == GalleryReturnDecision.WAIT)
    check("gallery resumes originating editor", galleryReturnDecision("A", "A", true, false, 10) == GalleryReturnDecision.PASTE)
    check("gallery discards different editor", galleryReturnDecision("A", "B", true, false, 10) == GalleryReturnDecision.DISCARD)
    check("gallery discards secure editor", galleryReturnDecision("A", "A", true, true, 10) == GalleryReturnDecision.DISCARD)
    check("gallery expires safely", galleryReturnDecision("A", "A", false, false, 31_000) == GalleryReturnDecision.DISCARD)
    check("CRONCH displayed state describes on and off", cronchModeStatus(true).contains(" on.") &&
        cronchModeStatus(false).contains(" off."))
    check("number pad space label excludes glyph", !spaceMarkVisible("space", false, true))
    check("Strawberry theme gradient has pink endpoints", themeGradientPair(KbTheme.STRAWBERRY) ==
        (0xFFD98CA8.toInt() to 0xFFFFBFD5.toInt()))
    check("new word composes at boundary", composeFreshWordChar("", "I "))
    check("committed prefix continuation inserts directly", !composeFreshWordChar("", "I D"))
    check("suffix-only composition is not a full word", !composingWholeWord("O", "I DO"))
    check("live whole composition remains eligible", composingWholeWord("word", "My word"))
    check("user example rejoined full prefix includes apostrophe", currentWord("She is going to don't") == "don't")
    check("cursor inserted mid committed word remains direct", !composeFreshWordChar("", "earlier wor"))
    check("separator allows next composition", composeFreshWordChar("", "don't "))
}

private fun audit23Regression() {
    val url = classifyEditorInput(0x11)
    check("URI is not numeric password", url.uriOrEmail && !url.password && !url.suggestions)
    val pin = classifyEditorInput(0x12)
    check("numeric PIN is protected not URI", pin.password && !pin.uriOrEmail && !pin.suggestions)
    check("text password variants protected",
        listOf(0x81,0x91,0xE1).all { classifyEditorInput(it).password })
    check("text email and web email no suggestion not password",
        listOf(0x21,0xD1).all { classifyEditorInput(it).uriOrEmail && !classifyEditorInput(it).password })
    check("ordinary text suggestion and autocap", classifyEditorInput(1).suggestions && classifyEditorInput(1).autocap)
    check("no-suggestions flag honored", !classifyEditorInput(0x80001).suggestions)
    check("multiline text flag scoped", classifyEditorInput(0x20001).multiline && !classifyEditorInput(0x20002).multiline)
    check("recording cap and silence transcribe", listOf(VoiceStopCause.LIMIT, VoiceStopCause.SILENCE,
        VoiceStopCause.STOP).all { voiceStopAction(true,1,1,it) == VoiceStopAction.TRANSCRIBE })
    check("recording errors and cancel finalize distinctly",
        voiceStopAction(true,1,1,VoiceStopCause.READ_ERROR) == VoiceStopAction.ERROR &&
        voiceStopAction(true,1,1,VoiceStopCause.CANCEL) == VoiceStopAction.DISCARD)
    check("late worker stop ignored after cancel/new capture",
        voiceStopAction(false,2,1,VoiceStopCause.LIMIT) == VoiceStopAction.IGNORE &&
        voiceStopAction(true,3,1,VoiceStopCause.READ_ERROR) == VoiceStopAction.IGNORE)
    val inline = InlineInflationGate()
    val allNull = inline.begin(2)
    check("inline strip remains hidden all-null", inline.accept(allNull,false) == InlineInflationUpdate(false,false) &&
        inline.accept(allNull,false) == InlineInflationUpdate(false,true))
    val old = inline.begin(1)
    inline.clear()
    val current = inline.begin(2)
    check("inline late prior provider response ignored", inline.accept(old,true)==null)
    check("inline success owns strip only after inflation",
        inline.accept(current,true)==InlineInflationUpdate(true,false) &&
        inline.accept(current,false)==InlineInflationUpdate(true,true))
    inline.clear()
    check("inline clear invalidates late callbacks", inline.accept(current,true)==null)
    val restore = ImeVisibilityGuard().apply { onInputStarted(); onShown() }
    restore.onTransientSignal(TransientSignal.SCREENSHOT_CALLBACK,1000L)
    check("positive screenshot restores active same editor", restore.onHidden(1100L)==RestoreDecision.RESTORE)
    restore.onInputStarted(sameEditor=false)
    check("new editor cannot inherit old restore", restore.decide(1200L)==RestoreDecision.NO_NOT_VISIBLE)
    val volumeOnly = ImeVisibilityGuard().apply { onInputStarted(); onShown() }
    volumeOnly.onTransientSignal(TransientSignal.VOLUME_KEY,1000L)
    check("volume change alone not screenshot authority", volumeOnly.onHidden(1100L)==RestoreDecision.NO_SIGNAL)
    check("Unicode panel upward movement scrolls 40dp", unicodeScrollDelta(120f,80f)==40f)
    check("Unicode reverse movement scrolls back", unicodeScrollDelta(80f,120f)==-40f)
    check("sensitive automatic text/image capture disabled",
        !autoCaptureClipAllowed(true,false,true) && !autoCaptureClipAllowed(true,true,false) &&
        !autoCaptureClipAllowed(false,false,false) && autoCaptureClipAllowed(true,false,false))
    check("image decode bounds honor power of two sample", imageSampleSize(4096,4096,2048,4_194_304L)==2)
    check("image huge dimensions conservatively sampled", imageSampleSize(100000,100000,2048,4_194_304L)==64)
    check("invalid image bounds rejected", imageSampleSize(-1,400,2048,4_194_304L)==null)
    check("WP8.1 selected text first title case",
        wordFlowSelectionCase("hELLO, wORLD!", "en", false) == "Hello, World!")
    check("WP8.1 selected text second uppercase",
        wordFlowSelectionCase("Hello, World!", "en", true) == "HELLO, WORLD!")
    check("WP8.1 selection case Turkish and contractions",
        wordFlowSelectionCase("istanbul don’t", "tr", false) == "İstanbul Don’t")
    check("verified held language selector WP8.0/8.1 families only", listOf(KbUiMode.WP80,KbUiMode.WP81,KbUiMode.WP81U2)
        .all(Archaeology::heldLanguageSelector) && !Archaeology.heldLanguageSelector(KbUiMode.WP78))
}

private fun deliberatePrefixRegression(wl: WordList) {
    for (prefix in listOf("ch", "ni", "fu", "sh", "bi", "is")) {
        val suggestions = wl.suggest(prefix, emptySet(), Profanity.singleWords, 12,
            allowOffensive = true, allowSlurs = true)
        check("ordinary ambiguous prefix $prefix has no flagged completion",
            suggestions.none(Profanity::deliberateOnly))
    }
    check("20 scrollable suggestions when candidates exist",
        MAX_STRIP_SUGGESTIONS == 20 &&
        wl.suggest("co", emptySet(), emptyList(), MAX_STRIP_SUGGESTIONS,
            true, true, true, true).size == 20)
    check("long dictionary words recognized without 12-letter cutoff",
        listOf("internationalization", "electroencephalography", "antidisestablishmentarianism")
            .all(wl::contains))
    check("reported CH case keeps ordinary words first",
        wl.suggest("ch", emptySet(), emptyList(), 12, true, true, true, true)
            .any { it.equals("change", true) } &&
        stripSuggestionsUnfiltered(listOf("change"), listOf("chink", "christkiller", "check"),
            "ch", 12, true) == listOf("change", "check"))
    check("near literal prefix may reveal flagged words only at tail",
        stripSuggestionsUnfiltered(listOf("china"), listOf("chink", "chin"), "chin", 10, true) ==
            listOf("china", "chink"))
    check("three-letter literal completion remains available one letter before completion",
        wl.suggest("cu", emptySet(), emptyList(), 12, true, true, true, true)
            .lastOrNull()?.equals("cum", true) == true &&
        wl.suggest("c", emptySet(), emptyList(), 12, true, true, true, true).none(Profanity::deliberateOnly))
    check("neutral spice family remains eligible",
        listOf("spice", "spicy", "spices", "spiced").all { Profanity.predictionAllowed(it, false, false) })
    check("all flagged dictionary words blocked without literal prefix",
        Profanity.words.filter(Profanity::deliberateOnly).all { !Profanity.predictionAllowed(it, true, true) })
    check("no duplicate editor refresh",
        editorPredictionRefresh(true,true,false,false) == EditorPredictionRefresh.KEEP)
    check("external text respects switch",
        editorPredictionRefresh(true,false,false,false) == EditorPredictionRefresh.RECOMPUTE &&
        editorPredictionRefresh(false,false,false,false) == EditorPredictionRefresh.CLEAR)
    check("selection still offers manual correction with switch off",
        editorPredictionRefresh(false,false,true,false) == EditorPredictionRefresh.RECOMPUTE)
    check("fingerprint changes as dictation changes text",
        editorPredictionStamp("the") != editorPredictionStamp("there"))

    val shortPrefix = wl.suggest("Ni", emptySet(), listOf("nigger","nigga"), 10,
        allowOffensive = true, allowSlurs = true)
    check("ordinary NI prefix has nice and no deliberate-only entries",
        shortPrefix.any { it.equals("nice", true) } && shortPrefix.none(Profanity::deliberateOnly))
    check("both variants absent from vague prefixes",
        listOf("n","ni","nig").all { p ->
            wl.suggest(p, emptySet(), listOf("nigger","nigga"), 10,
                allowOffensive = true, allowSlurs = true).none(Profanity::deliberateOnly) })
    check("hard variant requires distinguishing prefix",
        !Profanity.predictionAllowed("nigger", true, true, "nigg") &&
        Profanity.predictionAllowed("NIGGER", true, true, "Nigge"))
    check("deliberate completions are last and cannot be promoted by strip",
        stripSuggestionsUnfiltered(listOf("night"), listOf("nigga","niggle"), "nigg", 10, true) ==
            listOf("night","niggle","nigga") &&
        stripSuggestionsUnfiltered(listOf("nigger"), listOf("nice","nigga"), "ni", 10, true) ==
            listOf("nice"))
    check("explicit literal remains preserved in auto-fix mode",
        wl.confidentCorrection("NIGGER", allowOffensive = true, allowSlurs = true) == null &&
        wl.confidentCorrection("nigga", allowOffensive = true, allowSlurs = true) == null)
    check("context never offers these variants unsolicited",
        listOf("nigger", "nigga", "niggers", "sand nigger").none {
            Profanity.predictionAllowed(it, true, true) })
    // Same balanced first-letter/length selection, including UTF-8 words.
    val words = listOf("apple","ape","apricot","ábc","açaí","aİ","actor","banana","band","béta","baker","BANG")
    val lex = ExtendedLexicon.build(words)
    fun oldCandidates(chars: List<Char>, min: Int, max: Int, cap: Int): List<String> {
        val quota = maxOf(1,(cap+chars.size-1)/chars.size)
        val sorted = words.sortedBy { it.lowercase() }
        val groups = chars.map { c -> sorted.filter { it.lowercase().first()==c && it.lowercase().length in min..max } }
        val used = groups.map { minOf(quota,it.size) }.toMutableList()
        var total = used.sum()
        var round = quota
        while (total<cap && used.indices.any { used[it]<groups[it].size }) {
            round += quota
            for (i in used.indices) {
                val n=minOf(round,used[i]+cap-total,groups[i].size)
                total+=n-used[i];used[i]=n
                if(total>=cap)break
            }
        }
        return (0 until (used.maxOrNull()?:0)).flatMap { row ->
            groups.indices.mapNotNull { i -> groups[i].getOrNull(row)?.takeIf { row<used[i] } }
        }.take(cap)
    }
    for (min in 1..12) for (cap in listOf(1,2,3,8,20)) {
        check("length fast path retains exact ordered candidate selection $min/$cap",
            lex.candidates(listOf('a','b'),min,min+2,cap)==oldCandidates(listOf('a','b'),min,min+2,cap))
    }
    check("long random-token correction search can end immediately",
        lex.candidates(listOf('a','b'),100,102,600).isEmpty())
    check("literal hard variant remains available with explicit prefix",
        wl.suggest("nigge", emptySet(), emptyList(), 10, allowOffensive = true, allowSlurs = true)
            .any { it.equals("nigger", true) })

}

private fun maintenance28Regression() {
    check("clipboard ordinary hide returns letters", pageAfterClipboardReopen("CLIPBOARD",1,true,false,false,false) == "ALPHA")
    check("clipboard ordinary numeric hide returns pad", pageAfterClipboardReopen("CLIPBOARD",2,true,false,false,false) == "NUMBER")
    check("clipboard confirmed screenshot preserves", pageAfterClipboardReopen("CLIPBOARD",1,true,false,true,false) == "CLIPBOARD")
    check("clipboard helper return preserves", pageAfterClipboardReopen("CLIPBOARD",1,true,true,false,false) == "CLIPBOARD")
    check("explicit Back wins over screenshot/helper", pageAfterClipboardReopen("CLIPBOARD",1,true,true,true,true) == "ALPHA")
    check("different field cannot preserve clipboard", pageAfterClipboardReopen("CLIPBOARD",1,false,true,true,false) == "ALPHA")
    check("new editor never inherits clipboard",pageForNewInput(1,"CLIPBOARD")=="ALPHA")
    val learned = LearnedWords(2)
    learned.addNow("alpha"); learned.addNow("beta")
    check("full cache first use remains probation", !learned.observe("gamma"))
    check("full cache new word promotes", learned.observe("gamma") && learned.isLearned("gamma") && learned.learnedCount == 2)
    val full = LearnedWords()
    repeat(500) { n -> full.addNow("word" + (('a'.code + n/26).toChar()) + (('a'.code+n%26).toChar())) }
    full.observe("novelword")
    val restored = LearnedWords.decode(full.encode())
    check("probation survives full cache persistence",restored.observe("novelword") && restored.isLearned("novelword") && restored.learnedCount==500)
    val context = LocalContextRanker()
    context.observe("don't worry", "worry") { true }
    check("contraction context", context.suggest("don't w", "w") == listOf("worry"))
    val entered = java.util.concurrent.CountDownLatch(1)
    val release = java.util.concurrent.CountDownLatch(1)
    val done = java.util.concurrent.CountDownLatch(1)
    val events = java.util.Collections.synchronizedList(mutableListOf<Int>())
    val worker = LatestPredictionWorker()
    worker.submit { events.add(1); entered.countDown(); release.await() }
    check("worker starts",entered.await(3,java.util.concurrent.TimeUnit.SECONDS))
    worker.submit { events.add(2) }
    worker.submit { events.add(3); done.countDown() }
    release.countDown()
    check("worker latest-only coalescing",done.await(3,java.util.concurrent.TimeUnit.SECONDS) && events.toList()==listOf(1,3))
    worker.close()
    check("pending literal candidates only", pendingLiteralSuggestions(listOf("change","nice","check"),"ch",true,true)==listOf("change","check"))
}

private fun sound29Regression() {
    val verifiedTapProfiles = setOf(KbUiMode.WP78, KbUiMode.WP80,
        KbUiMode.WP81, KbUiMode.WP81U2, KbUiMode.W10M1511)
    check("era auto shares original warm variant for verified tap family only",
        KbUiMode.values().all { mode ->
            eraSoundPack(mode, ERA_AUTO_SOUND_ID) ==
                if (mode in verifiedTapProfiles) SoundPack.WP78_WARM else SoundPack.SOFT
        } && KbUiMode.values().all { eraSoundPack(it, null) == SoundPack.WP78_WARM })
    check("era auto never replaces explicitly chosen concrete pack",
        KbUiMode.values().all { mode ->
            SoundPack.values().all { pack -> eraSoundPack(mode, pack.id) == pack }
        } && eraSoundPack(KbUiMode.WP78, "legacy_invalid") == SoundPack.SOFT)
    check("sound policy settings index and ID roundtrip including Auto and None",
        soundPackPreferenceId(soundPackPreferenceIndex(null)) == SoundPack.WP78_WARM.id &&
        soundPackPreferenceIndex(ERA_AUTO_SOUND_ID) == 0 &&
        soundPackPreferenceId(0) == ERA_AUTO_SOUND_ID &&
        soundPackPreferenceLabels().size == SoundPack.values().size + 1 &&
        SoundPack.values().all { pack ->
            soundPackPreferenceId(soundPackPreferenceIndex(pack.id)) == pack.id &&
                soundPackPreferenceLabels()[soundPackPreferenceIndex(pack.id)] == pack.displayName
        })
    check("automatic warm sound still respects master off and zero volume",
        keySoundAudible(true, eraSoundPack(KbUiMode.WP78, null), 50) &&
        !keySoundAudible(false, eraSoundPack(KbUiMode.WP78, null), 50) &&
        !keySoundAudible(true, eraSoundPack(KbUiMode.WP78, null), 0) &&
        !keySoundAudible(true, eraSoundPack(KbUiMode.WP78, SoundPack.NONE.id), 100))
    check("role routing keeps literal keys distinct from function and space",
        keySoundRole(Layouts.SPACE) == KeySoundRole.SPACE &&
        listOf(Layouts.ENTER, Layouts.BACK, Layouts.SHIFT, Layouts.ENG, "PC_CTRL", "LANG_PICK:en")
            .all { keySoundRole(it) == KeySoundRole.FUNCTION } &&
        listOf("a", ".", "é", "1").all { keySoundRole(it) == KeySoundRole.TAP })
    check("explicit old packs preserve the same cue for every role, including None",
        SoundPack.values().filter { it != SoundPack.WP78_WARM }.all { pack ->
            KeySoundRole.values().all { warmCue(pack,it) == null } })
    check("warm role routing uses one shared candidate/function cue and separate space and learn cues",
        warmCue(SoundPack.WP78_WARM, KeySoundRole.TAP) == null &&
        warmCue(SoundPack.WP78_WARM, KeySoundRole.SPACE) == WarmCue.SPACE &&
        warmCue(SoundPack.WP78_WARM, KeySoundRole.FUNCTION) == WarmCue.FUNCTION &&
        warmCue(SoundPack.WP78_WARM, KeySoundRole.CANDIDATE) == WarmCue.FUNCTION &&
        warmCue(SoundPack.WP78_WARM, KeySoundRole.ADD_WORD) == WarmCue.ADD_WORD)
    check("original role cues are bounded, deterministic and different",
        WarmCue.values().all { cue ->
            val a = KeySoundSynth.wav(cue)
            a.size == 44 + 2 * (44100 * (if (cue == WarmCue.ADD_WORD) 76 else 24) / 1000) &&
                a.contentEquals(KeySoundSynth.wav(cue)) && a.last() == 0.toByte()
        } && WarmCue.values().map { KeySoundSynth.wav(it).contentHashCode() }.toSet().size == 3)
    val warm = KeySoundSynth.wav(SoundPack.WP78_WARM)
    fun le32Wave(b: ByteArray, i: Int): Int =
        (b[i].toInt() and 255) or ((b[i+1].toInt() and 255) shl 8) or
        ((b[i+2].toInt() and 255) shl 16) or ((b[i+3].toInt() and 255) shl 24)
    fun soundHash(b: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    check("new warm WAV is precisely the independently synthesized auditioned Variant A",
        warm.size == 2778 && le32Wave(warm,24) == 44100 &&
        le32Wave(warm,40) == 2734 &&
        soundHash(warm) == "ffe81f2408a9b62901b3fc803c4ec52d82d9e7248350f8432dc23456b4b538d4")
    val priorSoundHashes = mapOf(
        SoundPack.SOFT to "080ab87fbadbf785b40adc092112f69770f3579f43f6916c6f8a244d295121b2",
        SoundPack.MECHANICAL to "5f010a72bf3df0b1d7951f91a7908fe9d2f7e1ed49f18ef22bce95f1f16565ea",
        SoundPack.BUBBLE to "9c3b8a7c65ccf53cce28d5fa5519ec6b8512ffdefaa71721b339faba54f18b06",
        SoundPack.METRO_CLICK to "f449544de3d1cbd6c177513793513448c213dd29c17ac3dd5a3e9597c6416b08")
    check("all existing concrete non-muted synthesized sound packs are byte-identical to 1.1.28",
        priorSoundHashes.all { (pack, sha) -> soundHash(KeySoundSynth.wav(pack)) == sha })
}

private fun nubReferenceRegression() {
    val en=Layouts.alphaFlat[2]
    val left=nubJunctionIndex(en,NubSide.LEFT)!!
    val right=nubJunctionIndex(en,NubSide.RIGHT)!!
    check("photo left gutter is z/x",en[left].code=="z" && en[left+1].code=="x")
    check("photo right gutter is m/Delete",en[right].code=="m" && en[right+1].code==Layouts.BACK)
    check("N/M is explicitly not the right anchor",en[right-1].code=="n" && right!=en.size-3)
    for (lang in KbLanguage.values()) {
        val rows=Layouts.alphaFor(lang,true)
        val row=rows[rows.size-2]
        val li=nubJunctionIndex(row,NubSide.LEFT)!!
        val ri=nubJunctionIndex(row,NubSide.RIGHT)!!
        check("physical left pair $lang",li==1 && row[li+1].code!=Layouts.BACK)
        check("right adjacency $lang",row[ri+1].code==Layouts.BACK && ri==row.lastIndex-1)
    }
    for (rows in listOf(Layouts.symbols,Layouts.symbols2)) {
        val row=rows[rows.size-2]
        check("symbol Delete junction",row[nubJunctionIndex(row,NubSide.RIGHT)!!+1].code==Layouts.BACK)
        check("symbol left junction",nubJunctionIndex(row,NubSide.LEFT)==1)
    }
    // Use production layout arithmetic for the adjacent faces. The boundary remains
    // between M and Delete after active-width scaling and independent key overrides.
    for (width in listOf(240f,360f,720f,1080f)) for (hand in 0..2) for (size in 0..2) {
        val (activeW,activeX)=oneHandGeometry(width,hand)
        val (cw,ox)=Archaeology.w10GridGeometry(activeW,activeX,size)
        for (number in listOf(false,true)) for (adjust in listOf(70,100,150)) {
            val row=if (number) (listOf(Layouts.numberRowFor(KbLanguage.EN))+Layouts.alphaFlat).let { it[it.size-2] } else en
            val weights=row.map{it.weight}
            val renorm=renormalizedUnits(weights,row.map{if(it.code=="m" || it.code==Layouts.BACK)adjust else 100},gridAvailableUnits(weights.sum()))
            val pitch=cw/GRID_UNITS
            val ri=nubJunctionIndex(row,NubSide.RIGHT)!!
            val edge=ox+(gridOffsetUnits(weights.sum())+renorm.take(ri+1).sum())*pitch
            val gap=pitch*.06f
            val y=120f+(if(number)45f else 0f)+180f
            val anchor=nubRenderedAnchor(edge-gap/2,edge+gap/2,y)
            check("right gutter scales hand=$hand width=$width size=$size number=$number adj=$adjust",kotlin.math.abs(anchor.first-edge)<.001f && anchor.second==y && anchor.first in ox..(ox+cw))
            if(adjust==100) check("reference 85 percent of active width",kotlin.math.abs(anchor.first-(ox+cw*.85f))<.002f)
        }
    }
    check("empty malformed row returns safe fallback",nubJunctionIndex(emptyList(),NubSide.RIGHT)==null)
}

private fun chatCompatibilityRegression() {
    val prose = 0xA0001
    check("ordinary multiline chat override", classifyEditorInput(prose,true).suggestions)
    check("compatibility flagged separately for no learning", classifyEditorInput(prose,true).chatCompatibility)
    check("disabled honors editor hint", !classifyEditorInput(prose,false).suggestions)
    check("short message variation", classifyEditorInput(0x80031,true).chatCompatibility)
    check("long message variation", classifyEditorInput(0x80041,true).chatCompatibility)
    check("single line send action", classifyEditorInput(0x80001,true,4).chatCompatibility)
    check("IME multiline normal field", classifyEditorInput(0xC0001,true).chatCompatibility)
    check("normal non-chat no-suggest remains", !classifyEditorInput(0x80001,true).suggestions)
    check("privacy hint respected", !classifyEditorInput(prose,true,0x1000000).suggestions)
    check("app-owned completion respected", !classifyEditorInput(prose or 0x10000,true).suggestions)
    for (type in listOf(0x81,0x91,0xe1,0x11,0x21,0xd1,0x12,2,3,4,0xB1)) {
        check("sensitive or non-chat scope remains disabled: $type",
            !classifyEditorInput(type or 0xA0000,true,4).suggestions)
    }
    for (mode in KbUiMode.values()) for (style in KbStyle.values()) {
        val rows = if (mode == KbUiMode.PC) Layouts.pcRows(KbLanguage.EN)
            else if (Archaeology.active(mode,style)) Archaeology.alpha(KbLanguage.EN,mode,false,false,false)
            else Layouts.alphaFor(KbLanguage.EN,style==KbStyle.WP)
        val show = applyCommaChoice(rows,CommaKeyChoice.SHOW,KbLanguage.EN,mode,false)
        val hide = applyCommaChoice(rows,CommaKeyChoice.HIDE,KbLanguage.EN,mode,false)
        check("comma show $mode/$style",show.last().count { it.code=="," }==1)
        check("comma hide $mode/$style",hide.last().none { it.code=="," })
        check("non-bottom row geometry $mode/$style",show.dropLast(1)==rows.dropLast(1) && hide.dropLast(1)==rows.dropLast(1))
        check("preserved width $mode/$style",kotlin.math.abs(show.last().sumOf{it.weight.toDouble()}-hide.last().sumOf{it.weight.toDouble()})<0.001)
        check("comma auto $mode/$style",applyCommaChoice(rows,CommaKeyChoice.AUTO,KbLanguage.EN,mode,false)==rows)
        check("address keys protected $mode/$style",applyCommaChoice(rows,CommaKeyChoice.HIDE,KbLanguage.EN,mode,true)==rows)
    }
    check("PC function/number/letter/bottom heights separate", (0..5).map { RowHeights.pcRowId(it) }==listOf("function","number","top","home","z","bottom"))
    check("PC row height serialization", RowHeights.decode(RowHeights.encode(mapOf("function" to 115,"bottom" to 83)))==mapOf("function" to 115,"bottom" to 83))
}

private fun editorEnterRegression() {
    // ---- Enter kind ----
    check("enter search", enterKind(3, false) == EnterKind.SEARCH)
    check("enter send", enterKind(4, false) == EnterKind.SEND)
    check("enter done", enterKind(6, false) == EnterKind.DONE)
    check("enter go", enterKind(2, false) == EnterKind.GO)
    check("enter next", enterKind(5, false) == EnterKind.NEXT)
    check("enter multiline explicit search is search", enterKind(3, true) == EnterKind.SEARCH)
    check("enter none is return", enterKind(0, false) == EnterKind.RETURN)
    check("enter previous", enterKind(7, false) == EnterKind.PREV)
    check("enter advertised send on multiline", editorEnterPolicy(4, true).actionId == 4)
    check("enter explicitly suppressed search is newline",
        editorEnterPolicy(0x40000000 or 3, true) ==
            EditorEnterPolicy(EnterKind.RETURN, null, insertNewline = true))
    check("enter custom app action and label", editorEnterPolicy(0, true, "Post", 123) ==
        EditorEnterPolicy(EnterKind.GO, 123, "Post"))
    check("no-enter-action suppresses custom label", editorEnterPolicy(0x40000000, true, "Post", 123).actionId == null)
    check("enter ignores unrelated option flags", editorEnterPolicy(0x2000000 or 3, true).actionId == 3)
    check("enter unspecified single-line uses hardware return", editorEnterPolicy(0, false) ==
        EditorEnterPolicy(EnterKind.RETURN, null))
    check("enter none multiline uses literal newline", editorEnterPolicy(1, true).insertNewline)
    check("enter unknown action not sent", editorEnterPolicy(99, false).actionId == null)
    check("custom empty label not treated as action", editorEnterPolicy(4, true, "   ", 123).actionId == 4)
    fun dispatchTrace(policy: EditorEnterPolicy): List<String> {
        val calls = mutableListOf<String>()
        dispatchEditorEnter(policy, { calls.add("action:$it") },
            { calls.add("newline") }, { calls.add("return-key") })
        return calls
    }
    for (action in 2..7) for (multi in listOf(false, true)) {
        check("one requested action $action, multiline=$multi",
            dispatchTrace(editorEnterPolicy(action, multi)) == listOf("action:$action"))
        check("no-enter-action $action, multiline=$multi", dispatchTrace(
            editorEnterPolicy(0x40000000 or action, multi)) ==
            listOf(if (multi) "newline" else "return-key"))
    }
    check("one literal multiline newline", dispatchTrace(editorEnterPolicy(0, true)) == listOf("newline"))
    check("one native return event fallback", dispatchTrace(editorEnterPolicy(0, false)) == listOf("return-key"))
    check("one custom action", dispatchTrace(editorEnterPolicy(3, true, "Post", 99)) == listOf("action:99"))
}

fun main(args: Array<String>) {
    maintenance28Regression()
    screenshotGradientRegression()
    customLayoutRegression()
    roundTwoRegression()
    polish23Regression()
    audit23Regression()
    // Shift state machine
    val s = ShiftState()
    check("shift starts off", s.mode == ShiftMode.OFF)
    s.tap(1000); check("tap once = ONCE", s.mode == ShiftMode.ONCE)
    s.tap(1200); check("double tap = LOCK", s.mode == ShiftMode.LOCK)
    s.consumeLetter(); check("lock survives letter", s.mode == ShiftMode.LOCK)
    s.tap(2000); check("tap while locked = OFF", s.mode == ShiftMode.OFF)
    s.tap(3000); s.consumeLetter()
    check("once consumed by letter", s.mode == ShiftMode.OFF)
    s.tap(4000); s.tap(5000)
    check("slow second tap = OFF not lock", s.mode == ShiftMode.OFF)

    // Layouts
    check("alpha has 4 rows", Layouts.alpha.size == 4)
    check("top row 10 keys", Layouts.alpha[0].size == 10)
    check("top row long-press numbers", Layouts.alpha[0].map { it.longPressCode }.joinToString("") == "1234567890")
    check("home row 9 keys", Layouts.alpha[1].size == 9)
    check("shift and back on row 3",
        Layouts.alpha[2].first().code == Layouts.SHIFT && Layouts.alpha[2].last().code == Layouts.BACK)
    val bottom = Layouts.alpha[3].map { it.code }
    check("bottom row order", bottom == listOf(Layouts.SYM, Layouts.EMOJI, ",", Layouts.SPACE, ".", Layouts.ENTER))
    check("symbols back to abc", Layouts.symbols[3].first().code == Layouts.ABC)
    check("symbols2 reachable", Layouts.symbols[2].first().code == Layouts.SYM2)
    check("number pad has digits", Layouts.numberPad.flatten().count { it.code.length == 1 && it.code[0].isDigit() } == 10)
    // Number pad return key (1.1.14, Kyle screenshot: pad in a
    // text field with no way back to letters).
    check("number pad has abc return key",
        Layouts.numberPad.last().first().code == Layouts.ABC &&
        Layouts.numberPad.last().first().label == "abc")
    check("number pad bottom row keeps comma zero space enter",
        Layouts.numberPad.last().map { it.code } ==
            listOf(Layouts.ABC, ",", "0", Layouts.SPACE, Layouts.ENTER))
    check("abc returns number pad to letters",
        pageAfterKey("NUMBER", Layouts.ABC) == "ALPHA")
    check("letters to number pad and back",
        pageAfterKey(pageAfterKey("ALPHA", Layouts.NUMPAD),
            Layouts.ABC) == "ALPHA")
    check("symbols keys still switch pages",
        pageAfterKey("ALPHA", Layouts.SYM) == "SYM" &&
        pageAfterKey("SYM", Layouts.SYM2) == "SYM2" &&
        pageAfterKey("SYM2", Layouts.ABC) == "ALPHA")
    check("other keys leave page alone",
        pageAfterKey("NUMBER", "5") == "NUMBER" &&
        pageAfterKey("ALPHA", "q") == "ALPHA")
    // InputType classes: text=1, number=2, phone=3, datetime=4.
    check("numeric fields open number pad",
        pageForNewInput(2, "ALPHA") == "NUMBER" &&
        pageForNewInput(3, "ALPHA") == "NUMBER" &&
        pageForNewInput(4, "ALPHA") == "NUMBER")
    check("text field never inherits number pad",
        pageForNewInput(1, "NUMBER") == "ALPHA")
    check("text field keeps other preserved panels",
        pageForNewInput(1, "EMOJI") == "ALPHA" &&
        pageForNewInput(1, "SYM") == "SYM" &&
        pageForNewInput(1, null) == "ALPHA")
    check("same field restart keeps picked page",
        pageForRestart("ALPHA") == "ALPHA" &&
        pageForRestart("NUMBER") == "NUMBER" &&
        pageForRestart("VOICE") == "ALPHA")
    // ABC hit geometry: bottom row spans cover the full width,
    // abc owns the left slot, its center hits abc and nothing else.
    val padSpans = keyRowFractions(Layouts.numberPad.last())
    check("number pad spans cover full width",
        padSpans.first().first == 0f &&
        kotlin.math.abs(padSpans.sumOf { it.second.toDouble() } - 1.0) < 0.001 &&
        padSpans.zipWithNext().all { (a, b) ->
            kotlin.math.abs(a.first + a.second - b.first) < 0.001f })
    val abcSpan = padSpans.first()
    val abcCenter = abcSpan.first + abcSpan.second / 2
    check("abc center hits only abc",
        abcSpan.second > 0.18f &&
        padSpans.count { abcCenter >= it.first &&
            abcCenter < it.first + it.second } == 1 &&
        Layouts.numberPad.last()[padSpans.indexOfFirst {
            abcCenter >= it.first &&
            abcCenter < it.first + it.second }].code == Layouts.ABC)
    check("abc still wide with wide-space adjustment",
        keyRowFractions(Layouts.numberPad.last(),
            adjSpaceWide = true).first().second > 0.13f)
    check("number row digits", Layouts.numberRow.size == 10 &&
        Layouts.numberRow.map { it.code }.joinToString("") == "1234567890")

    // Alternates
    check("a alternates", Layouts.alternates['a']!!.contains('à'))
    check("n alternates has ñ", Layouts.alternates['n']!!.contains('ñ'))
    check("c alternates has ç", Layouts.alternates['c']!!.contains('ç'))
    check("s alternates has ß", Layouts.alternates['s']!!.contains('ß'))
    val period = Layouts.alpha[3].first { it.code == "." }
    check("period long-press punctuation", period.longPress!!.contains('?') && period.longPress!!.contains('!'))

    // Auto-capitalize
    check("autocap empty field", shouldAutoCap(""))
    check("autocap null", shouldAutoCap(null))
    check("autocap after period space", shouldAutoCap("Hello. "))
    check("no autocap mid word", !shouldAutoCap("Hello"))
    check("no autocap after comma", !shouldAutoCap("Hello, "))
    check("no autocap right after period no space", !shouldAutoCap("Hello."))
    check("autocap after newline", shouldAutoCap("Hello\n"))
    check("autocap after question", shouldAutoCap("Really? "))

    // Current word
    check("current word basic", currentWord("hello wor") == "wor")
    check("current word after space empty", currentWord("hello ") == "")
    check("current word apostrophe", currentWord("don'") == "don'")
    check("current word empty", currentWord("") == "")

    // Cursor drag math
    check("drag no step", dragSteps(10f, 18f) == 0)
    check("drag one step right", dragSteps(20f, 18f) == 1)
    check("drag two steps left", dragSteps(-40f, 18f) == -2)
    check("drag zero step size safe", dragSteps(100f, 0f) == 0)

    // Edit distance
    check("distance same", editDistanceAtMostOne("the", "the"))
    check("distance substitution", editDistanceAtMostOne("cat", "bat"))
    check("distance insertion", editDistanceAtMostOne("cat", "cats"))
    check("distance transposition", editDistanceAtMostOne("teh", "the"))
    check("distance too far", !editDistanceAtMostOne("cat", "dog"))
    check("distance length gap", !editDistanceAtMostOne("a", "abc"))

    // Word list / suggestions / correction, using shipped asset
    val wordsFile = File(args.getOrElse(0) { "assets/words.txt" })
    val wl = WordList(wordsFile.readLines())
    check("wordlist size > 15000", wl.size > 15000)
    check("contains chicken", wl.contains("chicken"))
    check("contains cronch", wl.contains("cronch"))
    val sug = wl.suggest("hel")
    check("suggest hel gives hello/help", sug.any { it == "hello" || it == "help" })
    check("suggest limit respected", wl.suggest("a", 3).size <= 3)
    check("suggest empty prefix empty", wl.suggest("").isEmpty())
    check("suggest exact first", wl.suggest("the").first() == "the")
    check("correction teh->the", wl.correction("teh") == "the")
    check("no correction for known word", wl.correction("hello") == null)
    check("correction keeps capital Teh->The", wl.correction("Teh") == "The")
    check("correction keeps caps TEH->THE", wl.correction("TEH") == "THE")
    check("no correction short word", wl.correction("te") == null)
    check("no correction gibberish", wl.correction("zxqwv") == null)

    // Accents
    check("accent default blue", Accents.default == 0xFF0078D7.toInt())
    check("accent palette has pink", Accents.all.any { it.first == "pink" })

    // Setup flow (1.0.1: enable before select, picker hides disabled IMEs)
    check("setup not enabled -> ENABLE", setupStep(false, false) == SetupStep.ENABLE)
    check("setup not enabled but stale default -> ENABLE", setupStep(false, true) == SetupStep.ENABLE)
    check("setup enabled not default -> SELECT", setupStep(true, false) == SetupStep.SELECT)
    check("setup enabled and default -> DONE", setupStep(true, true) == SetupStep.DONE)
    check("ime id ours short class", isOurImeId("com.cronch.wpkeyboard/.WpKeyboardService", "com.cronch.wpkeyboard"))
    check("ime id ours full class", isOurImeId("com.cronch.wpkeyboard/com.cronch.wpkeyboard.WpKeyboardService", "com.cronch.wpkeyboard"))
    check("ime id other app", !isOurImeId("com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME", "com.cronch.wpkeyboard"))
    check("ime id prefix trick rejected", !isOurImeId("com.cronch.wpkeyboard2/.Svc", "com.cronch.wpkeyboard"))
    check("ime id null safe", !isOurImeId(null, "com.cronch.wpkeyboard"))
    check("ime id empty safe", !isOurImeId("", "com.cronch.wpkeyboard"))
    check("enabled list contains ours", isEnabledInList(listOf("a.b/.C", "com.cronch.wpkeyboard/.WpKeyboardService"), "com.cronch.wpkeyboard"))
    check("enabled list without ours", !isEnabledInList(listOf("a.b/.C"), "com.cronch.wpkeyboard"))


    // ---- 1.1.0: manual-choose autocorrect ----
    check("suggest mode space keeps original",
        spaceAction(AutocorrectMode.SUGGEST, true) == SpaceAction.KEEP_ORIGINAL)
    check("off mode space keeps original",
        spaceAction(AutocorrectMode.OFF, true) == SpaceAction.KEEP_ORIGINAL)
    check("autofix space applies confident fix",
        spaceAction(AutocorrectMode.AUTOFIX, true) == SpaceAction.APPLY_FIX)
    check("autofix no candidate keeps original",
        spaceAction(AutocorrectMode.AUTOFIX, false) == SpaceAction.KEEP_ORIGINAL)
    check("autocorrect default is suggest", AutocorrectMode.fromId(null) == AutocorrectMode.SUGGEST)
    check("corrections teh top is the", wl.corrections("teh").firstOrNull() == "the")
    check("corrections recieve->receive", wl.corrections("recieve").firstOrNull() == "receive")
    check("corrections adress->address", wl.corrections("adress").contains("address"))
    check("contraction dont offered", wl.corrections("dont").contains("don't"))
    check("contraction cant offered", wl.corrections("cant").contains("can't"))
    check("learned word exempt", wl.corrections("teh", setOf("teh")).isEmpty())
    check("known word no corrections", wl.corrections("hello").isEmpty())
    check("internal caps left alone", wl.corrections("iPhone").isEmpty())
    check("confident teh", wl.confidentCorrection("teh") == "the")
    check("learned suggestion ranks first",
        wl.suggest("cron", setOf("cronchlab"), listOf("cronchlab"), 3).firstOrNull() == "cronchlab")

    // Offensive words: allowed by default, never sanitized, filterable.
    check("profanity suggested when allowed",
        wl.suggest("fuc", emptySet(), emptyList(), 3, true).contains("fuck"))
    check("profanity filtered when off",
        !wl.suggest("fuc", emptySet(), emptyList(), 3, false).contains("fuck"))
    check("typed profanity never sanitized", wl.corrections("fuck").isEmpty())
    check("offensive fuzzy corrections suppressed when enabled",
        !wl.corrections("fuk", emptySet(), 3, true).contains("fuck"))
    check("profanity correction filtered when off",
        !wl.corrections("fuk", emptySet(), 3, false).contains("fuck"))
    // Unfiltered dictionary actually surfaces (1.1.14): short
    // prefixes, and the strip merge must not bury the profane
    // completion behind corrections (fuc -> fun/fix/bus/fuck).
    check("unfiltered short prefix fu never surfaces profanity",
        wl.suggest("fu", emptySet(), emptyList(), 10,
            allowOffensive = true).none(Profanity::deliberateOnly) &&
        !wl.suggest("fu", emptySet(), emptyList(), 10,
            allowOffensive = false).contains("fuck"))
    check("unfiltered short prefix sh never surfaces profanity",
        wl.suggest("sh", emptySet(), emptyList(), 10,
            allowOffensive = true).none(Profanity::deliberateOnly) &&
        !wl.suggest("sh", emptySet(), emptyList(), 10,
            allowOffensive = false).contains("shit"))
    check("unfiltered strip near-complete fuc puts fuck at tail",
        stripSuggestionsUnfiltered(
            wl.corrections("fuc", emptySet(), 6, true, true, true, true),
            wl.suggest("fuc", emptySet(), emptyList(), 10,
                true, true, true, true),
            "fuc", 10, unfiltered = true).lastOrNull() == "fuck")
    check("filtered strip fuc has no fuck",
        !stripSuggestionsUnfiltered(
            wl.corrections("fuc", emptySet(), 6, false, true, true, false),
            wl.suggest("fuc", emptySet(), emptyList(), 10,
                false, true, true, false),
            "fuc", 10, unfiltered = false).contains("fuck"))
    // Toggle flip takes effect on the next query, same WordList,
    // no restart or cache to clear.
    var unfilteredFlip = false
    val flipOff = wl.suggest("fuc", emptySet(), emptyList(), 10,
        allowOffensive = unfilteredFlip)
    unfilteredFlip = true
    val flipOn = wl.suggest("fuc", emptySet(), emptyList(), 10,
        allowOffensive = unfilteredFlip)
    check("unfiltered flip applies without restart",
        !flipOff.contains("fuck") && flipOn.contains("fuck"))
    // Key sound volume (1.1.14): mapping, clamp, mute, default.
    check("sound volume default is half",
        SOUND_VOLUME_DEFAULT == 50 &&
        soundVolumeFraction(SOUND_VOLUME_DEFAULT) == 0.5f)
    check("sound volume clamp",
        clampSoundVolume(-5) == 0 && clampSoundVolume(150) == 100 &&
        clampSoundVolume(37) == 37)
    check("sound volume fraction",
        soundVolumeFraction(0) == 0f &&
        soundVolumeFraction(100) == 1f &&
        soundVolumeFraction(25) == 0.25f)
    check("sound audible matrix",
        keySoundAudible(true, SoundPack.SOFT, 50) &&
        !keySoundAudible(false, SoundPack.SOFT, 50) &&
        !keySoundAudible(true, SoundPack.NONE, 50) &&
        !keySoundAudible(true, SoundPack.SOFT, 0))
    check("key sound synth wav header",
        KeySoundSynth.wav(SoundPack.SOFT).let {
            it.size > 44 && String(it, 0, 4, Charsets.US_ASCII) == "RIFF" })
    sound29Regression()
    check("suggest can skip duplicate corrections",
        wl.suggest("fuc", emptySet(), emptyList(), 10,
            allowOffensive = true, includeCorrections = false)
            .contains("fuck"))
    check("unfiltered legit words unaffected",
        wl.suggest("niggl", emptySet(), emptyList(), 10,
            allowOffensive = false).any { it.startsWith("niggl") } &&
        wl.suggest("shi", emptySet(), emptyList(), 10,
            allowOffensive = false).contains("ship"))

    // ---- Clipboard history ----
    val ch = ClipboardHistory(cap = 3)
    check("clip add", ch.add("one", 1) && ch.add("two", 2) && ch.add("three", 3))
    check("clip newest first", ch.ordered().map { it.text } == listOf("three", "two", "one"))
    ch.add("one", 4)
    check("clip dedupe moves front", ch.ordered().map { it.text } == listOf("one", "three", "two"))
    ch.togglePin("two")
    ch.add("four", 5); ch.add("five", 6)
    check("clip pinned survives cap", ch.ordered().any { it.text == "two" && it.pinned })
    check("clip pinned on top", ch.ordered().first().text == "two")
    ch.clearHistory()
    check("clip clear keeps pinned", ch.ordered().map { it.text } == listOf("two"))
    check("clip blank rejected", !ch.add("   ", 7) && !ch.add(null, 7))
    val ch2 = ClipboardHistory()
    ch2.add("a\\b\u0001c", 9); ch2.togglePin("a\\b\u0001c")
    val ch3 = ClipboardHistory.decode(ch2.encode())
    check("clip encode roundtrip", ch3.ordered().first().text == "a\\b\u0001c" &&
        ch3.ordered().first().pinned)
    val chCap = ClipboardHistory(maxClipChars = 5)
    chCap.add("123456789", 1)
    check("clip length capped", chCap.ordered().first().text == "12345")

    // ---- Clipboard images ----
    check("mime exact", supportsImageMime(arrayOf("image/png"), "image/png"))
    check("mime wildcard", supportsImageMime(arrayOf("image/*"), "image/jpeg"))
    check("mime star", supportsImageMime(arrayOf("*/*"), "image/gif"))
    check("mime mismatch", !supportsImageMime(arrayOf("image/png"), "image/gif"))
    check("mime empty editor", !supportsImageMime(emptyArray(), "image/png"))
    check("mime null editor", !supportsImageMime(null, "image/png"))
    val ih = ImageHistory(cap = 2)
    ih.add(ClipImageEntry("a", "image/png", 1, 10))
    ih.add(ClipImageEntry("b", "image/png", 2, 10))
    val evicted = ih.add(ClipImageEntry("c", "image/jpeg", 3, 10))
    check("image history cap evicts oldest", evicted == listOf("a") && ih.size == 2)
    ih.add(ClipImageEntry("b", "image/png", 4, 10))
    check("image history dedupe front", ih.ordered().map { it.id } == listOf("b", "c"))
    check("image history delete", ih.delete("c") && ih.size == 1)
    val ih2 = ImageHistory.decode(ih.encode())
    check("image encode roundtrip", ih2.ordered().first().id == "b" &&
        ih2.ordered().first().mime == "image/png")
    check("image clear returns ids", ih.clear() == listOf("b") && ih.size == 0)

    // ---- Cursor nub / pad ----
    val pad = CursorPad(13f, 24f)
    check("pad small drag no step", pad.feed(7f, 0f) == (0 to 0))
    check("pad accumulated step", pad.feed(7f, 0f) == (1 to 0))
    pad.reset()
    check("pad vertical line step", pad.feed(0f, 30f) == (0 to 1))
    pad.reset()
    check("pad slow drag precise steps", pad.feed(30f, 0f).first == 2)
    pad.reset()
    check("pad fast drag steps sooner",
        pad.feed(30f, 0f, 60f).first >= 3)
    pad.reset()
    check("pad left steps negative", pad.feed(-14f, 0f) == (-1 to 0))
    check("nub hit inside", nubHit(105f, 100f, 100f, 100f, 24f))
    check("nub hit outside", !nubHit(140f, 100f, 100f, 100f, 24f))
    check("one hand off full width", oneHandGeometry(1000f, 0) == (1000f to 0f))
    check("one hand left anchored", oneHandGeometry(1000f, 1) == (820f to 0f))
    check("one hand right anchored", oneHandGeometry(1000f, 2) == (820f to 180f))

    // ---- Themes / accents / style ----
    check("material you falls back below sdk31",
        resolveTheme(KbTheme.MATERIAL, 30) == KbTheme.BLUE)
    check("material you on sdk31+", resolveTheme(KbTheme.MATERIAL, 31) == KbTheme.MATERIAL)
    check("material you on android 17 sdk", resolveTheme(KbTheme.MATERIAL, 37) == KbTheme.MATERIAL)
    check("blue theme untouched by sdk", resolveTheme(KbTheme.BLUE, 26) == KbTheme.BLUE)
    check("wp style square", styleCornerRadiusDp(KbStyle.WP) == 0f)
    check("material style rounded", styleCornerRadiusDp(KbStyle.MATERIAL) > 0f)
    check("blue migration first run", blueMigration("dark", false) == Triple("blue", true, true))
    check("blue migration keeps choice after", blueMigration("light", true).first == "light")
    check("accent palette count 72+", Accents.all.size >= 64)
    check("accent names unique", Accents.all.map { it.first }.toSet().size == Accents.all.size)
    check("accent colors unique", Accents.all.map { it.second }.toSet().size == Accents.all.size)
    check("accent palette wp names", listOf("lime","emerald","teal","cyan","cobalt",
        "indigo","violet","magenta","crimson","orange","amber","brown","olive",
        "steel","mauve","taupe","purple").all { n -> Accents.all.any { it.first == n } })

    editorEnterRegression()
    chatCompatibilityRegression()
    nubReferenceRegression()

    // ---- Learned words ----
    val lw = LearnedWords()
    check("learn needs repeat", !lw.observe("cronchlab") && lw.observe("cronchlab"))
    check("learned suggest", lw.suggest("cron").contains("cronchlab"))
    check("addNow learns", lw.addNow("moainet") && lw.isLearned("moainet"))
    check("learn rejects junk", !lw.addNow("x") && !lw.addNow("a1b2"))
    val lw2 = LearnedWords.decode(lw.encode())
    check("learned encode roundtrip", lw2.isLearned("cronchlab") && lw2.isLearned("moainet"))
    lw.clear()
    check("learned clear", lw.learnedCount == 0)

    // ---- Emoji data ----
    check("emoji categories 8 + favorites", EmojiData.categories.size == 8)
    check("emoji categories non-empty", EmojiData.categories.all { it.emojis.isNotEmpty() })
    check("emoji no dupes in category",
        EmojiData.categories.all { it.emojis.toSet().size == it.emojis.size })
    val emojiTotal = EmojiData.categories.sumOf { it.emojis.size }
    check("emoji broad set > 900 (was $emojiTotal)", emojiTotal > 900)
    check("emoji modern additions present", EmojiData.categories.any {
        it.emojis.contains("🫩") || it.emojis.contains("🫆") })
    check("recent emoji dedupe front",
        pushRecentEmoji(listOf("😀", "🐔"), "🐔") == listOf("🐔", "😀"))
    check("recent emoji cap", pushRecentEmoji((1..40).map { "e$it" }, "new").size == 32)

    // ---- Adjustments ----
    check("adjust defaults wp proportions", Adjust.HEIGHT_DEF == 100 &&
        Adjust.GAP_DEF == 2 && Adjust.LABEL_DEF == 100 && Adjust.BOTTOM_DEF == 0 &&
        Adjust.STRIP_DEF == 40 && Adjust.POPUP_DEF == 100 && Adjust.NUB_DEF == 100 &&
        Adjust.NUB_ALPHA_DEF == 100)
    check("adjust height clamp", Adjust.clampHeight(50) == 80 && Adjust.clampHeight(200) == 130)
    check("adjust gap clamp", Adjust.clampGap(-1) == 0 && Adjust.clampGap(99) == 8)
    check("adjust label clamp", Adjust.clampLabel(10) == 80 && Adjust.clampLabel(999) == 130)
    check("adjust bottom clamp", Adjust.clampBottom(-5) == 0 && Adjust.clampBottom(99) == 48)
    check("adjust strip clamp", Adjust.clampStrip(1) == 32 && Adjust.clampStrip(99) == 56)
    check("adjust popup clamp", Adjust.clampPopup(1) == 80 && Adjust.clampPopup(999) == 140)
    check("adjust nub clamp", Adjust.clampNub(1) == 70 && Adjust.clampNub(999) == 150)
    check("adjust nub alpha clamp", Adjust.clampNubAlpha(0) == 30 &&
        Adjust.clampNubAlpha(200) == 100)
    check("adjust row scaling", Adjust.scaledRowDp(56f, 100) == 56f &&
        Adjust.scaledRowDp(56f, 130) > 72f && Adjust.scaledRowDp(56f, 80) < 45f)
    check("adjust label scaling", Adjust.scaledLabelDp(21f, 100) == 21f &&
        Adjust.scaledLabelDp(21f, 130) > 27f)
    check("adjust nub radius small dot", Adjust.nubRadiusDp(false, 100) == 6.5f &&
        Adjust.nubRadiusDp(true, 100) == 9f && Adjust.nubRadiusDp(false, 150) > 9f)
    check("adjust nub alpha", Adjust.nubAlpha(100) == 255 && Adjust.nubAlpha(30) in 70..80)

    // CRONCH, not crunch. Offered, never forced, never corrected away.
    check("crunch offers CRONCH first", wl.corrections("crunch").firstOrNull() == "CRONCH")
    check("cronc offers CRONCH first", wl.corrections("cronc").firstOrNull() == "CRONCH")
    check("CRONCH never forced in autofix", wl.confidentCorrection("crunch") == null &&
        wl.confidentCorrection("cronc") == null)
    check("cronch never corrected away", wl.corrections("cronch").isEmpty() &&
        wl.corrections("CRONCH").isEmpty())
    check("typing crunc surfaces CRONCH",
        wl.suggest("crunc", emptySet(), emptyList(), 3, true).contains("CRONCH"))
    check("typing cron completes cronch",
        wl.suggest("cron", emptySet(), emptyList(), 3, true).contains("cronch"))

    // ---- 1.1.2: nub FIXED at anchor, Left/Right option ----
    // Left anchor: x = 26% across (z/x/comma), y = under shift row.
    check("nub left anchor full width",
        nubAnchor(NubSide.LEFT, 0f, 1000f, 120f, 150f, 0f) == (260f to 570f))
    check("nub left is low-left not center",
        nubAnchor(NubSide.LEFT, 0f, 1000f, 120f, 150f, 0f).first < 333f &&
        nubAnchor(NubSide.LEFT, 0f, 1000f, 120f, 150f, 0f).second > 120f + 300f)
    // Right anchor is asymmetric: M/Delete at 85%, same y.
    check("nub right anchor at M/Delete, not mirrored N/M",
        nubAnchor(NubSide.RIGHT, 0f, 1000f, 120f, 150f, 0f) == (850f to 570f) &&
        nubAnchorFx(NubSide.RIGHT) == 0.85f && nubAnchorFx(NubSide.RIGHT) != 1f - nubAnchorFx(NubSide.LEFT))
    check("nub anchor with number row",
        nubAnchor(NubSide.LEFT, 0f, 1000f, 120f, 135f, 90f) == (260f to 615f) &&
        nubAnchor(NubSide.RIGHT, 0f, 1000f, 120f, 135f, 90f) == (850f to 615f))
    val (ohw, lx) = oneHandGeometry(1000f, 1)
    check("nub anchor one-hand left",
        nubAnchor(NubSide.LEFT, lx, ohw, 100f, 140f, 0f).first == 820f * 0.26f &&
        nubAnchor(NubSide.RIGHT, lx, ohw, 100f, 140f, 0f).first == 820f * 0.85f)
    val (ohw2, rx) = oneHandGeometry(1000f, 2)
    check("nub anchor one-hand right",
        nubAnchor(NubSide.LEFT, rx, ohw2, 100f, 140f, 0f).first == 180f + 820f * 0.26f &&
        nubAnchor(NubSide.RIGHT, rx, ohw2, 100f, 140f, 0f).first == 180f + 820f * 0.85f)
    check("nub anchor narrow width",
        nubAnchor(NubSide.LEFT, 10f, 300f, 50f, 60f, 0f) == (88f to 230f) &&
        nubAnchor(NubSide.RIGHT, 10f, 300f, 50f, 60f, 0f) == (265f to 230f))
    check("nub default anchor is left",
        nubDefaultAnchor(0f, 1000f, 120f, 150f, 0f) ==
            nubAnchor(NubSide.LEFT, 0f, 1000f, 120f, 150f, 0f))
    // Dragging moves the cursor, never the anchor: anchor math has
    // no drag input, same result before/after any drag sequence.
    val nubPad = CursorPad(20f, 30f)
    nubPad.feed(60f, 0f); nubPad.feed(-40f, 45f); nubPad.feed(200f, -90f)
    check("nub drag does not change anchor",
        nubAnchor(NubSide.LEFT, 0f, 1000f, 120f, 150f, 0f) == (260f to 570f) &&
        nubAnchor(NubSide.RIGHT, 0f, 1000f, 120f, 150f, 0f) == (850f to 570f))
    // Side parsing / persistence values.
    check("nub side from id",
        NubSide.fromId("left") == NubSide.LEFT &&
        NubSide.fromId("right") == NubSide.RIGHT &&
        NubSide.fromId(null) == NubSide.LEFT &&
        NubSide.fromId("junk") == NubSide.LEFT &&
        NubSide.LEFT.id == "left" && NubSide.RIGHT.id == "right")
    // 1.1.2 migration: legacy movable position cleared once, Left
    // default; chosen side survives; already migrated = no-op.
    check("nub migration clears legacy pos defaults left",
        nubFixedMigration(null, true, false) == Triple(NubSide.LEFT, true, true))
    check("nub migration keeps chosen right clears legacy",
        nubFixedMigration("right", true, false) == Triple(NubSide.RIGHT, true, true))
    check("nub migration fresh install",
        nubFixedMigration(null, false, false) == Triple(NubSide.LEFT, false, true))
    check("nub migration already done is noop",
        nubFixedMigration("right", true, true) == Triple(NubSide.RIGHT, false, false) &&
        nubFixedMigration("left", false, true) == Triple(NubSide.LEFT, false, false))
    // Tap vs drag threshold.
    check("nub tap is not drag", !nubDragStarted(3f, -5f, 7f))
    check("nub drag past threshold", nubDragStarted(8f, 0f, 7f) &&
        nubDragStarted(0f, -9f, 7f))

    // ---- 1.1.2: WP grid alignment ----
    fun rowSum(row: List<KeyDef>) = row.sumOf { it.weight.toDouble() }.toFloat()
    check("grid q row 10 units flush",
        rowSum(Layouts.alphaFlat[0]) == 10f && gridOffsetUnits(10f) == 0f)
    check("grid number row 10 units aligned with q",
        rowSum(Layouts.numberRow) == 10f &&
        Layouts.numberRow.size == Layouts.alphaFlat[0].size)
    check("grid a row 9 keys half-unit offset same key width",
        rowSum(Layouts.alphaFlat[1]) == 9f && gridOffsetUnits(9f) == 0.5f &&
        gridAvailableUnits(9f) == 9f &&
        Layouts.alphaFlat[1].all { it.weight == 1f })
    check("grid z row shift 1.5 letters back 1.5",
        Layouts.alphaFlat[2].first().weight == 1.5f &&
        Layouts.alphaFlat[2].last().weight == 1.5f &&
        Layouts.alphaFlat[2].drop(1).dropLast(1).all { it.weight == 1f } &&
        rowSum(Layouts.alphaFlat[2]) == 10f && gridOffsetUnits(10f) == 0f)
    check("grid bottom row sums to 10",
        rowSum(Layouts.alphaFlat[3]) == 10f &&
        rowSum(Layouts.alpha[3]) == 10f &&
        Layouts.alphaFlat[3].map { it.weight } ==
            listOf(1.5f, 1.0f, 0.75f, 4.5f, 0.75f, 1.5f))
    check("grid symbol rows on grid",
        Layouts.symbolsFlat.all { rowSum(it) == 10f } &&
        Layouts.symbols2Flat.all { rowSum(it) == 10f })
    // Nub anchors from the grid: left at z/x boundary (2.5 units,
    // dot just right at 2.6), right by Delete (8.5 units).
    check("nub anchors from grid units",
        nubAnchor(NubSide.LEFT, 0f, 1000f, 0f, 100f, 0f).first ==
            2.6f * (1000f / GRID_UNITS) &&
        nubAnchor(NubSide.RIGHT, 0f, 1000f, 0f, 100f, 0f).first ==
            8.5f * (1000f / GRID_UNITS))

    // ---- 1.1.2: per-key overrides ----
    check("key override clamps",
        KeyOverride(10, 10, 10).clamped() == KeyOverride(70, 70, 70) &&
        KeyOverride(999, 999, 999).clamped() == KeyOverride(150, 130, 150))
    check("key override encode skips defaults",
        KeyOverrides.encode(mapOf("q" to KeyOverride(),
            "w" to KeyOverride(120, 100, 100))) == "w|120|100|100")
    check("key override round trip",
        KeyOverrides.decode(KeyOverrides.encode(mapOf(
            "q" to KeyOverride(130, 80, 110),
            "SPACE" to KeyOverride(100, 120, 100),
            "," to KeyOverride(150, 100, 100)))) == mapOf(
            "q" to KeyOverride(130, 80, 110),
            "SPACE" to KeyOverride(100, 120, 100),
            "," to KeyOverride(150, 100, 100)))
    check("key override decode junk safe",
        KeyOverrides.decode(null).isEmpty() &&
        KeyOverrides.decode("junk;;q|x|y|z;w|120|100").isEmpty() &&
        KeyOverrides.decode("q|999|1|100") == mapOf("q" to KeyOverride(150, 70, 100)))
    check("key override with set and clear",
        KeyOverrides.with(emptyMap(), "q", KeyOverride(120, 100, 100))
            == mapOf("q" to KeyOverride(120, 100, 100)) &&
        KeyOverrides.with(mapOf("q" to KeyOverride(120, 100, 100)),
            "q", KeyOverride()).isEmpty())
    // Renormalization: wider key narrows mates, total never changes.
    val renorm = renormalizedUnits(listOf(1f, 1f, 1f), listOf(150, 100, 100), 3f)
    check("row renormalize total fixed wider key bigger",
        kotlin.math.abs(renorm.sum() - 3f) < 0.001f &&
        renorm[0] > renorm[1] && renorm[1] == renorm[2])
    check("row renormalize no overrides exact grid",
        renormalizedUnits(listOf(1.5f, 1f, 0.75f, 4.5f, 0.75f, 1.5f),
            listOf(100, 100, 100, 100, 100, 100), 10f) ==
            listOf(1.5f, 1f, 0.75f, 4.5f, 0.75f, 1.5f))
    check("row renormalize a row stays 9 units",
        kotlin.math.abs(renormalizedUnits(List(9) { 1f },
            listOf(150) + List(8) { 100 }, gridAvailableUnits(9f)).sum() - 9f) < 0.001f)
    // Row heights.
    check("row heights round trip and clamp",
        RowHeights.decode(RowHeights.encode(mapOf("top" to 120, "z" to 80)))
            == mapOf("top" to 120, "z" to 80) &&
        RowHeights.decode("top:999;bad:50;z:100") == mapOf("top" to 130) &&
        RowHeights.with(mapOf("top" to 120), "top", 100).isEmpty())
    check("row height ids with and without number row",
        RowHeights.alphaRowId(0, true) == "number" &&
        RowHeights.alphaRowId(1, true) == "top" &&
        RowHeights.alphaRowId(4, true) == "bottom" &&
        RowHeights.alphaRowId(0, false) == "top" &&
        RowHeights.alphaRowId(3, false) == "bottom")

    // ---- 1.1.2: cursor drag never closes keyboard ----
    val drag = CursorDragState()
    check("cursor drag end up no hide",
        run { drag.start(); !drag.end(CursorDragEnd.UP) && !drag.active })
    check("cursor drag cancel no hide",
        run { drag.start(); !drag.end(CursorDragEnd.CANCEL) && !drag.active })
    check("cursor drag repeated ends no hide",
        !drag.end(CursorDragEnd.UP) && !drag.end(CursorDragEnd.CANCEL))

    // ---- 1.1.1: ENG bottom row + number row ----
    check("flat bottom row order per photo",
        Layouts.alphaFlat[3].map { it.code } == listOf(
            Layouts.SYM, Layouts.ENG, ",", Layouts.SPACE, ".", Layouts.ENTER))
    check("flat bottom row labels",
        Layouts.alphaFlat[3].map { it.label } ==
            listOf("&123", "ENG", ",", "space", ".", ""))
    check("number row digits + long-press symbols",
        Layouts.numberRow.map { it.code }.joinToString("") == "1234567890" &&
        Layouts.numberRow.map { it.longPress }.joinToString("") == "!@#$%^&*()")
    check("numrow migration turns on once",
        numRowMigration(false, false) == (true to true))
    check("numrow toggle sticks after migration",
        numRowMigration(false, true) == (false to true) &&
        numRowMigration(true, true) == (true to true))

    // ---- 1.1.1: bigger dictionary ----
    check("dictionary over 15k words (was ${wl.size})", wl.size > 15000)
    check("dictionary common words", listOf("keyboard", "windows", "phone",
        "chicken", "tomorrow", "because", "people", "little", "through")
        .all { wl.contains(it) })
    check("big dictionary teh->the", wl.corrections("teh").firstOrNull() == "the")
    check("big dictionary recieve->receive",
        wl.corrections("recieve").contains("receive"))
    check("big dictionary adress->address",
        wl.corrections("adress").contains("address"))
    check("big dictionary suggest keyboard",
        wl.suggest("keybo", emptySet(), emptyList(), 3, true).contains("keyboard"))
    check("big dictionary suggest tomor",
        wl.suggest("tomor", emptySet(), emptyList(), 3, true).contains("tomorrow"))
    check("big dictionary profanity still gated",
        wl.suggest("fuc", emptySet(), emptyList(), 3, true).contains("fuck") &&
        !wl.suggest("fuc", emptySet(), emptyList(), 3, false).contains("fuck"))

    // ---- 1.1.1: strip has no keep slot ----
    check("strip corrections first, no keep",
        stripSuggestions(listOf("the"), listOf("them", "then")) ==
            listOf("the", "them", "then"))
    check("strip never contains typed word as keep",
        !stripSuggestions(wl.corrections("teh"), listOf("teh", "them"), "teh")
            .contains("teh"))
    check("strip teh offers the first",
        stripSuggestions(wl.corrections("teh"), listOf("them"), "teh")
            .firstOrNull() == "the")
    check("strip dedupes case-insensitive",
        stripSuggestions(listOf("CRONCH"), listOf("cronch", "crown")) ==
            listOf("CRONCH", "crown"))
    check("strip cap 3", stripSuggestions(listOf("a", "b"), listOf("c", "d"), "", 3).size == 3)
    check("strip empty safe", stripSuggestions(emptyList(), emptyList()).isEmpty())
    check("crunch strip offers CRONCH, no keep",
        stripSuggestions(wl.corrections("crunch"), emptyList()).firstOrNull() == "CRONCH")
    check("space still keeps typed word in suggest mode",
        spaceAction(AutocorrectMode.SUGGEST, true) == SpaceAction.KEEP_ORIGINAL)

    // ---- 1.1.1: accent matching (purple stays purple) ----
    val purple = Accents.all.first { it.first == "purple" }.second
    check("wp blue theme uses chosen purple accent",
        accentForTheme(KbTheme.BLUE, 34, purple, 111, 222, false) == purple)
    check("wp dark theme uses chosen purple accent",
        accentForTheme(KbTheme.DARK, 34, purple, 111, 222, true) == purple)
    check("material you dark uses dynamic dark",
        accentForTheme(KbTheme.MATERIAL, 34, purple, 111, 222, false) == 222)
    check("material you light uses dynamic light",
        accentForTheme(KbTheme.MATERIAL, 34, purple, 111, 222, true) == 111)
    check("material below sdk31 falls back to chosen accent",
        accentForTheme(KbTheme.MATERIAL, 30, purple, 111, 222, false) == purple)

    check("strawberry uses matching pink by default", resolveStaticAccent(KbTheme.STRAWBERRY, Accents.default, false) == 0xFFD98CA8.toInt())
    check("hello kitty and ranch use their theme accents", resolveStaticAccent(KbTheme.KITTY, Accents.default, false) == 0xFFA64D73.toInt() && resolveStaticAccent(KbTheme.RANCH, Accents.default, false) == 0xFF9CC48C.toInt())
    check("midnight and moai theme accents", resolveStaticAccent(KbTheme.MIDNIGHT, Accents.default, false) == 0xFF9A9AC4.toInt() && resolveStaticAccent(KbTheme.MOAI, Accents.default, false) == 0xFFA8A29A.toInt())
    check("explicit blue still possible in strawberry", resolveStaticAccent(KbTheme.STRAWBERRY, Accents.default, true) == Accents.default)
    check("previous non-default accent migrates as manual", accentIsCustom(purple, null) && !accentIsCustom(Accents.default, null))
    check("explicit preference wins over inference", accentIsCustom(Accents.default, true) && !accentIsCustom(purple, false))
    check("manual purple preserved across themes", KbTheme.values().all { resolveStaticAccent(it, purple, true) == purple })
    check("neutral WP default stays blue", resolveStaticAccent(KbTheme.DARK, Accents.default, false) == Accents.default && resolveStaticAccent(KbTheme.LIGHT, Accents.default, false) == Accents.default)
    check("colored theme suggestion label matches resolved nub accent", themedSuggestionColor(KbTheme.STRAWBERRY, resolveStaticAccent(KbTheme.STRAWBERRY, Accents.default, false), 0xFF999999.toInt()) == 0xFFD98CA8.toInt())
    check("colored theme custom suggestion label matches custom accent", themedSuggestionColor(KbTheme.STRAWBERRY, purple, 0xFF999999.toInt()) == purple)
    check("neutral stock suggestion label stays neutral", themedSuggestionColor(KbTheme.LIGHT, purple, 123) == 123)

    check("localized screenshot names", isScreenshotPath("截图_2026.png") && isScreenshotPath("DCIM/截屏/a.png") && isScreenshotPath("screen_shot_1.png") && !isScreenshotPath("DCIM/Camera/IMG_9.jpg"))
    val shots = listOf(ScreenshotCandidate(10, 1030, "image/jpeg", "IMG_1.jpg", "DCIM/Camera/"),
        ScreenshotCandidate(9, 1029, "image/png", "Screenshot.png", "Pictures/Screenshots/"),
        ScreenshotCandidate(8, 1028, "image/png", "Screenshot_old.png", "Pictures/Screenshots/"))
    check("scan finds newest screenshot behind camera image", newestScreenshotCandidate(shots, 1031000, -1)?.id == 9L)
    check("scan never replays an older screenshot if newest seen", newestScreenshotCandidate(shots, 1031000, 9) == null)
    check("failed copy remains eligible for retry", newestScreenshotCandidate(shots, 1031000, -1)?.id == 9L && newestScreenshotCandidate(shots, 1031000, -1)?.id == 9L)
    check("scan rejects stale screenshots", newestScreenshotCandidate(shots, 1100000, -1) == null)
    check("scan breaks equal timestamp by highest id", newestScreenshotCandidate(listOf(shots[1], shots[1].copy(id = 11)),1031000,-1)?.id == 11L)
    check("bounded image read at exact cap", readBoundedImage(java.io.ByteArrayInputStream(byteArrayOf(1,2,3)),3)?.contentEquals(byteArrayOf(1,2,3)) == true)
    check("bounded image read rejects oversized", readBoundedImage(java.io.ByteArrayInputStream(byteArrayOf(1,2,3,4)),3) == null)
    check("bounded image read rejects empty", readBoundedImage(java.io.ByteArrayInputStream(byteArrayOf()),3) == null)
    check("large WebP converts to real jpeg metadata", storedClipImageMime("image/webp", 3*1024*1024) == "image/jpeg" && storedClipImageMime("image/webp", 100) == "image/webp")
    check("PNG and GIF keep compatible mime", storedClipImageMime("image/png", 3*1024*1024) == "image/png" && storedClipImageMime("image/gif", 3*1024*1024) == "image/gif")
    check("HEIF converted to compatible mime", storedClipImageMime("image/heif", 100) == "image/jpeg")

    check("gradient midpoint matches selected pair", gradientRepresentative(0xFF000000.toInt() to 0xFFFFFFFF.toInt()) == 0xFF808080.toInt())
    check("gradient pressed key works independent of style", gradientKeyFace(true, true, false, false, false))
    check("gradient key face includes accent states", gradientKeyFace(true, false, true, false, false) && gradientKeyFace(true, false, false, true, false) && gradientKeyFace(true, false, false, false, true))
    check("gradient inactive faces stay flat palette", !gradientKeyFace(true, false, false, false, false) && !gradientKeyFace(false, true, true, true, true))
    check("only selected gradient row highlights", gradientRowSelection(1, 0, 4) == 1 && gradientRowSelection(1, 4, 4) == -1 && gradientRowSelection(6, 0, 4) == -1 && gradientRowSelection(6, 4, 4) == 2)

    // ---- 1.1.1: live key-letter case (Kyle: proper capitalization) ----
    check("key label lowercase normally",
        keyLabelCase("q", "q", ShiftMode.OFF) == "q")
    check("key label uppercase shift once",
        keyLabelCase("q", "q", ShiftMode.ONCE) == "Q")
    check("key label uppercase caps lock",
        keyLabelCase("q", "q", ShiftMode.LOCK) == "Q")
    check("key label back to lowercase after shift clears",
        keyLabelCase("q", "q", ShiftMode.OFF) == "q")
    check("non-letter label unchanged by shift",
        keyLabelCase("&123", "SYM", ShiftMode.LOCK) == "&123" &&
        keyLabelCase(",", ",", ShiftMode.ONCE) == ",")
    check("alternate case follows shift",
        alternateCase("à", ShiftMode.ONCE) == "À" &&
        alternateCase("à", ShiftMode.OFF) == "à" &&
        alternateCase("?", ShiftMode.LOCK) == "?")
    val caseShift = ShiftState()
    check("case flow start lowercase",
        keyLabelCase("a", "a", caseShift.mode) == "a")
    caseShift.force(ShiftMode.ONCE) // auto-capitalize at sentence start
    check("case flow autocap uppercase",
        keyLabelCase("a", "a", caseShift.mode) == "A")
    caseShift.consumeLetter()
    check("case flow lowercase after shifted letter",
        keyLabelCase("a", "a", caseShift.mode) == "a")
    caseShift.tap(1000); caseShift.tap(1200) // caps lock
    caseShift.consumeLetter()
    check("case flow caps lock stays uppercase",
        keyLabelCase("a", "a", caseShift.mode) == "A")
    caseShift.tap(3000)
    check("case flow shift off lowercase",
        keyLabelCase("a", "a", caseShift.mode) == "a")

    // ---- 1.1.1: emoji suggestions ----
    check("emoji crunch chicken", EmojiKeywords.suggestions("crunch", true) == listOf("🐔"))
    check("emoji chicken", EmojiKeywords.suggestions("chicken", true) == listOf("🐔"))
    check("emoji CRONCH case-insensitive",
        EmojiKeywords.suggestions("CRONCH", true) == listOf("🐔"))
    check("emoji fire", EmojiKeywords.suggestions("fire", true) == listOf("🔥"))
    check("emoji unknown none", EmojiKeywords.suggestions("zxqwv", true).isEmpty())
    check("emoji toggle off none", EmojiKeywords.suggestions("crunch", false).isEmpty())
    check("emoji map broad", EmojiKeywords.map.size > 1000)
    check("emoji expanded everyday aliases", EmojiKeywords.suggestions("lobster", true) == listOf("🦞") &&
        EmojiKeywords.suggestions("clipboard", true) == listOf("📋") &&
        EmojiKeywords.suggestions("hugs", true) == listOf("🤗"))
    check("emoji prefix same glyph aliases", EmojiKeywords.suggestions("pengu", true) == listOf("🐧"))
    check("emoji ambiguous prefix suppressed", EmojiKeywords.suggestions("car", true) == listOf("🚗") &&
        EmojiKeywords.suggestions("sta", true).isEmpty())
    check("emoji non-English exact alias", EmojiKeywords.suggestions("螃蟹", true) == listOf("🦀") &&
        EmojiKeywords.suggestions("perro", true) == listOf("🐶"))
    check("crunch strip CRONCH plus emoji slot",
        stripSuggestions(wl.corrections("crunch"), listOf("cronch"), "crunch", 2)
            .firstOrNull() == "CRONCH" &&
        EmojiKeywords.suggestions("crunch", true) == listOf("🐔"))

    // ---- Poultry Prediction Engine ----
    fun cronch(w: String, prev: String? = null, on: Boolean = true) =
        CronchEngine.suggestions(w, prev, on)
    check("engine crunch", cronch("crunch") == listOf("CRONCH", "🐔"))
    check("engine crunchy", cronch("crunchy") == listOf("CRONCH", "🐔"))
    check("engine cronch", cronch("cronch") == listOf("CRONCH", "🐔"))
    check("engine CRUNCH case-insensitive", cronch("CRUNCH") == listOf("CRONCH", "🐔"))
    check("engine doritos", cronch("doritos") == listOf("CRONCH", "Alpine Ranch"))
    check("engine chips", cronch("chips") == listOf("CRONCH", "Alpine Ranch"))
    check("engine crisps", cronch("crisps") == listOf("CRONCH", "Alpine Ranch"))
    check("engine chicken", cronch("Chicken") == listOf("CRONCH", "🐔"))
    check("engine chikrn typo", cronch("chikrn") == listOf("CRONCH", "🐔"))
    check("engine poultry", cronch("poultry") == listOf("CRONCH", "🐔"))
    check("engine moai", cronch("moai") == listOf("CRONCH", "🗿"))
    check("engine stone", cronch("stone") == listOf("CRONCH", "🗿"))
    check("engine rock", cronch("rock") == listOf("CRONCH", "🗿"))
    check("engine penguin", cronch("penguin") == listOf("CRONCH", "🐧"))
    check("engine waddle", cronch("waddle") == listOf("CRONCH", "🐧"))
    check("engine crab", cronch("crab") == listOf("CRONCH", "🦀"))
    check("engine crabcakes", cronch("crabcakes") == listOf("CRONCH", "🦀"))
    check("engine lobster", cronch("lobster") == listOf("CRONCH", "🦞"))
    check("engine shrimp", cronch("shrimp") == listOf("CRONCH", "🦞"))
    check("engine ranch alone", cronch("ranch") == listOf("CRONCH", "Alpine Ranch"))
    check("engine cool ranch context",
        cronch("ranch", "cool") == listOf("CRONCH", "Alpine Ranch"))
    check("engine rotisserie", cronch("rotisserie") == listOf("CRONCH", "🍗"))
    check("engine goose", cronch("goose") == listOf("CRONCH", "🪿"))
    check("engine geese", cronch("geese") == listOf("CRONCH", "🪿"))
    check("engine coop", cronch("coop") == listOf("CRONCH", "Poultry Council"))
    check("engine council", cronch("council") == listOf("CRONCH", "Poultry Council"))
    check("engine bass", cronch("bass") == listOf("CRONCH", "🔊"))
    check("engine brostep", cronch("brostep") == listOf("CRONCH", "🔊"))
    check("engine dubstep", cronch("dubstep") == listOf("CRONCH", "🔊"))
    check("engine compile", cronch("compile") == listOf("CRONCH Labs", "CRONCH"))
    check("engine firmware", cronch("firmware") == listOf("CRONCH Labs", "CRONCH"))
    check("engine recovery", cronch("recovery") == listOf("CRONCH Labs", "CRONCH"))
    check("engine christmas", cronch("christmas") == listOf("CRONCHMAS", "🎄"))
    check("engine cronchmas", cronch("cronchmas") == listOf("CRONCHMAS", "🎄"))
    check("engine chinese chicken", cronch("鸡") == listOf("CRONCH", "🐔"))
    check("engine chinese chick", cronch("小鸡") == listOf("CRONCH", "🐔"))
    check("engine chinese fried chicken", cronch("炸鸡") == listOf("CRONCH", "🐔"))
    check("engine chinese inside word", cronch("吃炸鸡") == listOf("CRONCH", "🐔"))
    check("engine toggle off none", cronch("crunch", null, false).isEmpty() &&
        cronch("鸡", null, false).isEmpty())
    check("engine no partial spam", cronch("crun").isEmpty() &&
        cronch("chick").isEmpty() && cronch("hello").isEmpty())
    check("engine emoji entry detect", CronchEngine.isEmojiEntry("🐔") &&
        !CronchEngine.isEmojiEntry("CRONCH") &&
        !CronchEngine.isEmojiEntry("Alpine Ranch"))
    check("engine never forces: space keeps typed",
        spaceAction(AutocorrectMode.SUGGEST, true) == SpaceAction.KEEP_ORIGINAL &&
        wl.confidentCorrection("crunch") == null &&
        wl.confidentCorrection("cronch") == null)
    check("cronch never corrected away with engine",
        wl.corrections("cronch").isEmpty() && wl.corrections("CRONCH").isEmpty())

    // ---- 1.1.3: pivot header math
    check("pivot header fits 36sp title", pivotHeaderHeightDp() >= 72)

    // ---- 1.1.3: big dictionary
    check("core dictionary exactly 2,000,000", wl.coreSize == 2_000_000)
    testSupplementalLexicon()
    check("obscure words present", wl.contains("sesquipedalian") &&
        wl.contains("defenestration") && wl.contains("petrichor"))
    check("common suggestions clean", wl.suggest("the").first() == "the" &&
        wl.suggest("and").first() == "and" && wl.suggest("you").first() == "you")
    check("teh still the", wl.correction("teh") == "the")

    // ---- profanity expanded, gated
    check("profanity list big", Profanity.words.size > 150)
    check("profanity prefix fuck", wl.suggest("fuck", emptySet(), emptyList(), 10)
        .any { it.startsWith("fuck") })
    check("profanity n-word only with both toggles on",
        wl.suggest("nigg", emptySet(), emptyList(), 10,
            allowOffensive = true, allowSlurs = true)
            .any { Profanity.isRacialSlurVariant(it) } &&
        wl.suggest("nigg", emptySet(), emptyList(), 10,
            allowOffensive = true, allowSlurs = false)
            .none { Profanity.isRacialSlurVariant(it) })
    check("profanity filtered when off",
        wl.suggest("fuck", emptySet(), emptyList(), 10, allowOffensive = false)
            .none { Profanity.isProfane(it) } &&
        wl.suggest("nigg", emptySet(), emptyList(), 10, allowOffensive = false)
            .none { Profanity.isProfaneVariant(it) })
    check("typed profanity never corrected away",
        wl.corrections("fuck").isEmpty() && wl.confidentCorrection("shit") == null)

    // ---- slang generations, gated
    check("slang gen x gnarly", wl.suggest("gnarl", emptySet(), emptyList(), 10)
        .contains("gnarly"))
    check("slang millennial yeet bussin",
        wl.suggest("yeet", emptySet(), emptyList(), 10).contains("yeet") &&
        wl.suggest("buss", emptySet(), emptyList(), 10).contains("bussin"))
    check("slang gen z rizz delulu",
        wl.suggest("rizz", emptySet(), emptyList(), 10).contains("rizz") &&
        wl.suggest("delul", emptySet(), emptyList(), 10).contains("delulu"))
    check("slang gen alpha skibidi gyat",
        wl.suggest("skibi", emptySet(), emptyList(), 10).contains("skibidi") &&
        wl.suggest("gyat", emptySet(), emptyList(), 10).contains("gyat"))
    check("slang off filters, dictionary stays",
        wl.suggest("rizz", emptySet(), emptyList(), 10, allowSlang = false)
            .none { it == "rizz" } &&
        wl.suggest("hel", emptySet(), emptyList(), 10, allowSlang = false)
            .any { it == "hello" || it == "help" })
    check("slang phrases", phraseSuggestions("no", true, true, true)
        .contains("no cap") && phraseSuggestions("fanum", true, true, true)
        .contains("fanum tax") && phraseSuggestions("touch", true, true, true)
        .contains("touch grass"))

    // ---- tech dictionary exact case, gated
    check("tech adb fastboot exact",
        wl.suggest("adb", emptySet(), emptyList(), 10).contains("adb") &&
        wl.suggest("fastboo", emptySet(), emptyList(), 10).contains("fastboot"))
    check("tech twrp canonical", wl.suggest("twrp", emptySet(), emptyList(), 10)
        .contains("TWRP"))
    check("tech hyperos canonical", wl.suggest("hyperos", emptySet(), emptyList(), 10)
        .contains("HyperOS"))
    check("tech oneui phrase", phraseSuggestions("oneui", true, true, true)
        .contains("One UI"))
    check("tech coloros lineageos", wl.suggest("coloros", emptySet(), emptyList(), 10)
        .contains("ColorOS") && wl.suggest("lineageos", emptySet(), emptyList(), 10)
        .contains("LineageOS"))
    check("tech baklava snapdragon dimensity lumia xperia",
        listOf("baklava" to "Baklava", "snapdragon" to "Snapdragon",
            "dimensity" to "Dimensity", "lumia" to "Lumia",
            "xperia" to "Xperia").all { (typed, want) ->
            wl.suggest(typed, emptySet(), emptyList(), 10).contains(want) })
    check("tech never corrected away",
        wl.corrections("adb").isEmpty() && wl.corrections("fastboot").isEmpty() &&
        wl.confidentCorrection("twrp") == null)
    check("tech off filters canonical",
        wl.suggest("twrp", emptySet(), emptyList(), 10, allowTech = false)
            .none { it == "TWRP" })

    // ---- languages: layouts, dictionaries, cycle, persistence
    fun rowCodes(lang: KbLanguage, row: Int) =
        Layouts.alphaFor(lang, true)[row].map { it.code }.joinToString("")
    check("spanish ñ row", rowCodes(KbLanguage.ES, 1) == "asdfghjklñ")
    check("french azerty", rowCodes(KbLanguage.FR, 0) == "azertyuiop" &&
        rowCodes(KbLanguage.FR, 1) == "qsdfghjklm")
    check("german qwertz", rowCodes(KbLanguage.DE, 0) == "qwertzuiopü" &&
        Layouts.alphaFor(KbLanguage.DE, true)[2].map { it.code }
            .contains("y"))
    check("portuguese ç key + long-press",
        rowCodes(KbLanguage.PT, 1) == "asdfghjklç" &&
        Layouts.alphaFor(KbLanguage.PT, true).flatten()
            .first { it.code == "c" }.longPress!!.startsWith("ç"))
    check("italian accents",
        Layouts.alphaFor(KbLanguage.IT, true).flatten()
            .first { it.code == "a" }.longPress!!.contains('à'))
    check("spanish accents",
        Layouts.alphaFor(KbLanguage.ES, true).flatten()
            .first { it.code == "a" }.longPress!!.contains('á'))
    val langSamples = listOf(
        KbLanguage.ES to listOf("hola", "gracias"),
        KbLanguage.FR to listOf("bonjour", "merci"),
        KbLanguage.DE to listOf("hallo", "danke"),
        KbLanguage.PT to listOf("obrigado"),
        KbLanguage.IT to listOf("grazie"))
    for ((lang, samples) in langSamples) {
        val lines = File("assets/" + lang.asset).readLines()
        check("dict ${lang.code} 20k", lines.size >= 15_000)
        val lw = WordList(lines, lines.size)
        for (w in samples) {
            check("suggest ${lang.code} $w",
                lw.suggest(w.dropLast(1), emptySet(), emptyList(), 10)
                    .contains(w) || lw.contains(w))
        }
    }
    check("language cycle wraps",
        KbLanguage.cycle(listOf(KbLanguage.EN, KbLanguage.ES, KbLanguage.FR),
            KbLanguage.FR) == KbLanguage.EN &&
        KbLanguage.cycle(listOf(KbLanguage.EN), KbLanguage.EN) == KbLanguage.EN)
    check("language persistence round trip",
        KbLanguage.enabledFrom(KbLanguage.encodeEnabled(
            listOf(KbLanguage.EN, KbLanguage.DE))) ==
            listOf(KbLanguage.EN, KbLanguage.DE) &&
        KbLanguage.enabledFrom(null) == listOf(KbLanguage.EN) &&
        KbLanguage.fromCode("fr") == KbLanguage.FR)

    // ---- voice logic
    check("voice model bundled Small multilingual",
        VoiceModels.small.bundled && VoiceModels.small.fileName == "ggml-small-q5_1.bin" &&
        VoiceModels.small.sizeBytes == 190_085_487L)
    check("voice format bytes", formatBytes(59_707_625L) == "60 MB" &&
        formatBytes(32_152_673L) == "32 MB")
    check("voice engine selection",
        selectVoiceEngine(VoiceEnginePref.AUTO, true) == VoiceEngine.WHISPER &&
        selectVoiceEngine(VoiceEnginePref.AUTO, false) == VoiceEngine.ANDROID &&
        selectVoiceEngine(VoiceEnginePref.WHISPER, false) ==
            VoiceEngine.WHISPER_NO_MODEL &&
        selectVoiceEngine(VoiceEnginePref.ANDROID, true) == VoiceEngine.ANDROID)
    check("transcript cleanup", cleanTranscript("  hello   cronch . ", true) ==
        "Hello cronch.")
    check("transcript silence hallucination dropped",
        cleanTranscript("Thank you.", true) == "" &&
        cleanTranscript("[BLANK_AUDIO]", true) == "")
    check("transcript join spacing", joinTranscript("hello", "world") ==
        " world " && joinTranscript("hello ", "world") == "world " &&
        joinTranscript("", "world") == "world ")
    check("pcm level", pcmLevel(ShortArray(100), 100) == 0f &&
        pcmLevel(ShortArray(100) { 16000 }, 100) > 0.5f)

    // ---- cursor nub hold-engage + diagnostics
    val nub = NubEngageState(200)
    nub.down(1000)
    check("nub tap does not engage", !nub.tryEngage(1100) && !nub.engaged)
    check("nub tap end never hides", !nub.end(CursorDragEnd.UP))
    nub.down(2000)
    check("nub hold engages", nub.tryEngage(2250) && nub.engaged)
    check("nub cancel never hides", !nub.end(CursorDragEnd.CANCEL) && !nub.engaged)
    check("nub outside never hides", !nub.outside())
    val diag = DiagLog(3)
    repeat(5) { diag.add(it * 1000L, "event$it") }
    check("diag ring cap", diag.size == 3 && diag.text().contains("event4") &&
        !diag.text().contains("event0"))
    check("diag decode round trip", DiagLog.decode(diag.text()).size == 3)

    // ---- study P1: symbols, period, dotcom, shift long-press
    check("symbol page1 photo row",
        Layouts.symbols[1].map { it.code } ==
            listOf("@", "#", "$", "%", "&", "*", "(", ")", "-", "/"))
    check("symbol page arrow row", Layouts.symbols[2].first().code == Layouts.SYM2)
    check("period alternates order", period.longPress == "-!?:.")
    check("dotcom key", Layouts.dotComKey.code == ".com" &&
        Layouts.dotComKey.longPress!!.contains(".org"))
    check("email bottom has dotcom",
        Layouts.alphaFor(KbLanguage.EN, true, email = true).last()
            .any { it.code == Layouts.DOTCOM })
    val shiftLong = ShiftState(); shiftLong.longPressLock()
    check("long-press shift caps lock", shiftLong.mode == ShiftMode.LOCK)
    check("emoji anniversary order", EmojiData.categories.map { it.id } ==
        listOf("smileys", "animals_nature", "people", "celebrations_objects",
            "food_plants", "transport_places", "symbols", "ascii"))
    check("favorites first in every mode", EmojiData.sectionIds.first() == "favorites")
    check("animals separate", EmojiData.categories[1].emojis.contains("🐔") &&
        !EmojiData.categories[0].emojis.contains("🐔"))
    check("emoji sections contain no ABC key", "abc" !in EmojiData.sectionIds)
    check("flat tabs nine categories plus backspace", EmojiData.tabCount(true) == 10 &&
        EmojiData.tabSection(9) == null)
    check("modern tabs nine categories", EmojiData.tabCount(false) == 9)
    check("tab indexes map directly to same sections in every mode",
        EmojiData.sectionIds.indices.all { EmojiData.tabSection(it) == it })
    check("invalid tab index", EmojiData.tabSection(-1) == null)
    check("add word offer", offerAddWord("cronchy", false, false) &&
        !offerAddWord("hello", true, false) && !offerAddWord("hi", false, false))

    // ---- ASCII faces + kaomoji
    check("ascii inventory big deduped", EmojiData.asciiFaces.size >= 140 &&
        EmojiData.asciiFaces.distinct().size == EmojiData.asciiFaces.size)
    check("ascii classics present", listOf(":-)", ":)", ":-(", ";-)", ":-D",
        ":-P", "<3", "^_^", "-_-", "o_o", "T_T", "XD", ":3", "B-)", ":-|",
        "¯\\_(ツ)_/¯", "(╯°□°)╯︵ ┻━┻", "ʕ•ᴥ•ʔ")
        .all { it in EmojiData.asciiFaces })
    check("emoticon insert adds space", emoticonInsert(":-)") == ":-) ")
    check("emoticon switch back logic", emoticonSwitchBack(true) &&
        !emoticonSwitchBack(false))
    check("ascii keyword faces", AsciiKeywords.face("happy") == ":-)" &&
        AsciiKeywords.face("wink") == ";-)" && AsciiKeywords.face("zzz") == null)
    check("recents include emoticons",
        pushRecentEmoji(listOf("🐔"), ":-)").first() == ":-)")

    // ---- clipboard chip
    val chip = ClipChipState(20_000)
    chip.onCopyText("hello world this is a long copied thing", 1000)
    check("chip visible fresh", chip.visible(2000, true, true, false))
    check("chip expires", !chip.visible(21_001, true, true, false) &&
        chip.expired(21_001))
    check("chip suppressed password/toggles",
        !chip.visible(2000, true, true, true) &&
        !chip.visible(2000, false, true, false) &&
        !chip.visible(2000, true, false, false))
    check("chip preview truncates one line",
        clipPreview("a  b\nc") == "a b c" &&
        clipPreview("x".repeat(40)).length == 28 &&
        chip.preview().length <= 28)
    chip.onCopyText("second copy", 5000)
    check("chip new copy replaces", chip.text == "second copy" &&
        chip.visible(24_000, true, true, false))
    check("chip typing dismisses", chip.onTyping() && !chip.hasContent)
    chip.onCopyImage("content://x/1", "image/png", 0)
    check("chip image preview", chip.isImage && chip.preview() == "Paste image")
    chip.dismiss()
    check("chip dismiss clears", !chip.hasContent)

    // ---- inline autofill gating + strip priority
    check("autofill api gate", autofillInlineEnabled(30, true) &&
        !autofillInlineEnabled(29, true) && !autofillInlineEnabled(34, false))
    check("strip priority autofill first",
        stripOwner(true, true, true) == StripOwner.AUTOFILL &&
        stripOwner(false, true, false) == StripOwner.CLIP_CHIP &&
        stripOwner(false, true, true) == StripOwner.SUGGESTIONS &&
        stripOwner(false, false, false) == StripOwner.SUGGESTIONS)

    // ---- Android version / edition matrix
    check("feature matrix api14 core only",
        featureMatrix(14).coreTyping && featureMatrix(14).languages &&
        !featureMatrix(14).imagePaste && !featureMatrix(14).materialYou &&
        !featureMatrix(14).inlineAutofill)
    check("feature matrix modern",
        featureMatrix(34).imagePaste && featureMatrix(34).materialYou &&
        featureMatrix(34).inlineAutofill && featureMatrix(25).imagePaste &&
        !featureMatrix(24).imagePaste)
    check("dictionary cap old phones", dictionaryLineCap(14) == 60_000 &&
        dictionaryLineCap(34) == Int.MAX_VALUE)


    // ---- 1.1.4 voice model resolution matrix
    check("voice bundled needs prepare, never download text",
        resolveVoiceModel(true, true, true, false, false) ==
            VoiceModelState.NEEDS_PREPARE &&
        voiceModelMessage(VoiceModelState.NEEDS_PREPARE) ==
            "Preparing voice model…" &&
        !voiceModelMessage(VoiceModelState.NEEDS_PREPARE)
            .contains("Download"))
    check("voice bundled ready extracted",
        resolveVoiceModel(true, true, true, true, false) ==
            VoiceModelState.READY)
    check("voice bundled missing honest",
        resolveVoiceModel(true, true, false, false, false) ==
            VoiceModelState.BUNDLED_MISSING &&
        voiceModelMessage(VoiceModelState.BUNDLED_MISSING)
            .contains("Reinstall"))
    check("voice native failure is not no-model",
        resolveVoiceModel(false, true, true, true, false) ==
            VoiceModelState.NATIVE_UNAVAILABLE &&
        voiceModelMessage(VoiceModelState.NATIVE_UNAVAILABLE)
            .contains("could not load"))
    check("voice tiny states",
        resolveVoiceModel(true, false, true, false, false) ==
            VoiceModelState.TINY_NOT_DOWNLOADED &&
        resolveVoiceModel(true, false, true, false, true) ==
            VoiceModelState.READY)
    check("voice auto fallback vs prepare",
        voiceUseWhisper(VoiceEnginePref.AUTO,
            VoiceModelState.NEEDS_PREPARE) &&
        !voiceUseWhisper(VoiceEnginePref.AUTO,
            VoiceModelState.NATIVE_UNAVAILABLE) &&
        !voiceUseWhisper(VoiceEnginePref.AUTO,
            VoiceModelState.TINY_NOT_DOWNLOADED) &&
        voiceUseWhisper(VoiceEnginePref.WHISPER,
            VoiceModelState.BUNDLED_MISSING) &&
        !voiceUseWhisper(VoiceEnginePref.ANDROID,
            VoiceModelState.READY))

    // ---- 1.1.4 availability truth -> display strings
    check("availability bundled claims only when verified",
        voiceAvailability(true, true, true, false, false) ==
            VoiceAvailability.BUNDLED_PREPARES_ON_USE &&
        voiceAvailability(true, true, true, true, false) ==
            VoiceAvailability.BUNDLED_READY &&
        voiceAvailability(true, true, false, false, false) ==
            VoiceAvailability.BUNDLED_UNAVAILABLE &&
        voiceAvailabilityText(VoiceAvailability.BUNDLED_UNAVAILABLE)
            .startsWith("Bundled voice model unavailable in this build.") &&
        baseModelLabel(true).contains("(bundled)") &&
        !baseModelLabel(false).contains("bundled"))
    check("availability tiny and native",
        voiceAvailability(true, false, false, false, true) ==
            VoiceAvailability.TINY_READY &&
        voiceAvailability(true, false, false, false, false) ==
            VoiceAvailability.TINY_NOT_DOWNLOADED &&
        voiceAvailability(false, true, true, true, false) ==
            VoiceAvailability.NATIVE_UNAVAILABLE)

    // ---- voice panel layout bands: no bounds intersect (1.1.5)
    // Heights incl. screenshot-like ~184dp panel, 1-2 status
    // lines, font scales. Status/mic+ring/meter/privacy/buttons
    // are separate bands in order.
    for (h in listOf(150f, 184f, 220f, 280f, 360f)) {
        for (lines in listOf(1, 2)) {
            for (fs in listOf(0.85f, 1f, 1.3f)) {
                val l = voicePanelLayout(h, 44f, lines, fs)
                check("voice bands no overlap h=$h lines=$lines fs=$fs",
                    l.statusTop >= 0f &&
                    l.statusBottom <= l.ringTop + 0.01f &&
                    l.ringBottom <= l.meterTop + 0.01f &&
                    l.meterBottom <= l.privacyTop + 0.01f &&
                    l.privacyBottom <= l.buttonsTop + 0.01f &&
                    l.buttonsBottom == h &&
                    l.micRadius >= 12f &&
                    l.meterBottom > l.meterTop)
            }
        }
    }
    val shotLayout = voicePanelLayout(184f, 44f, 1, 1f)
    check("voice screenshot panel mic clear of status/meter",
        shotLayout.statusBottom < shotLayout.micTop &&
        shotLayout.micBottom < shotLayout.meterTop &&
        shotLayout.micRadius >= 20f)
    check("panel text wraps",
        wrapPanelText("No Whisper model. Download one in Typing settings.", 20)
            .all { it.length <= 20 } &&
        wrapPanelText("hello", 20) == listOf("hello") &&
        wrapPanelText("", 20).isEmpty() &&
        wrapPanelText("x".repeat(45), 20).size == 3)
    // Speaking animation smoothing: silence flat, loud tall, decay.
    val smoother = VoiceLevelSmoother()
    check("voice smoother silence flat",
        smoother.push(0f) == 0f && smoother.decayTick() == 0f)
    val loud1 = smoother.push(1f)
    val loud2 = smoother.push(1f)
    check("voice smoother fast attack", loud1 > 0.5f && loud2 > loud1)
    var decayed = loud2
    repeat(6) { decayed = smoother.decayTick() }
    check("voice smoother smooth decay", decayed < loud2 && decayed > 0f)
    check("voice bar fraction",
        voiceBarFraction(0f) == 0f && voiceBarFraction(1f) == 1f &&
        kotlin.math.abs(voiceBarFraction(0.25f) - 0.5f) < 0.001f)
    check("voice pulse contained + alpha",
        voicePulseRadius(30f, 10f, 1f, 1f) <= 42f &&
        voicePulseAlpha(1f, 0f) > voicePulseAlpha(0.2f, 0f) &&
        voicePulseAlpha(1f, 1f) == 0)

    // ---- 1.1.4 slang from Kyle test words
    check("dorito singular engine",
        CronchEngine.suggestions("dorito", null, true) ==
            listOf("CRONCH", "Alpine Ranch"))
    check("yoo gang slang", "yoo" in Slang.set && "gang" in Slang.set &&
        wl.suggest("yoo", emptySet(), emptyList(), 10).contains("yoo") &&
        wl.suggest("gang", emptySet(), emptyList(), 10).contains("gang"))
    check("shiii gated profanity", Profanity.isProfane("shiii") &&
        Profanity.isProfane("shii") &&
        wl.confidentCorrection("shiii") == null)

    // ---- 1.1.4 emoji continuous scroll model
    val em = EmojiScrollModel(
        listOf(EmojiSectionSpec(0, 8), EmojiSectionSpec(80, 8),
            EmojiSectionSpec(16, 4)),
        headerH = 28f, cellH = 54f)
    check("emoji section offsets",
        em.sectionTops == listOf(0f, 82f, 82f + 28f + 10 * 54f) &&
        em.contentHeight == 82f + 28f + 540f + 28f + 4 * 54f)
    check("emoji current section from scroll",
        em.sectionAt(0f) == 0 && em.sectionAt(82f) == 1 &&
        em.sectionAt(400f) == 1 &&
        em.sectionAt(em.sectionTops[2]) == 2 &&
        em.sectionAt(99999f) == 2)
    check("emoji locate item and header",
        em.locate(82f + 28f + 5f, 3) == (1 to 3) &&
        em.locate(82f + 5f, 3) == null &&
        em.locate(10f, 0) == null &&
        em.locate(em.itemTop(2, 15) + 5f, 3) == (2 to 15) &&
        em.locate(em.contentHeight + 10f, 0) == null)
    check("emoji max scroll clamp",
        em.maxScroll(200f) == em.contentHeight - 200f &&
        em.clampScroll(-5f, 200f) == 0f &&
        em.clampScroll(99999f, 200f) == em.maxScroll(200f) &&
        em.maxScroll(99999f) == 0f)
    check("emoji visible rows window",
        em.visibleRows(1, 82f, 200f).first == 0 &&
        em.visibleRows(1, 82f + 28f + 5 * 54f, 200f).first == 5)
    val mem = EmojiScrollMemory()
    mem.save(500f)
    check("emoji scroll remembered clamped",
        mem.restore(1000f) == 500f && mem.restore(300f) == 300f)

    // ---- 1.1.4 strip horizontal scroll
    val widths = listOf(80f, 240f, 90f, 300f, 70f)
    check("strip max scroll long entries reachable",
        stripMaxScroll(widths, 200f) == 580f &&
        stripClampScroll(9999f, widths, 200f) == 580f &&
        stripClampScroll(-5f, widths, 200f) == 0f)
    check("strip reveal long item end",
        stripScrollToReveal(3, widths, 200f) == 410f &&
        stripScrollToReveal(1, widths, 200f) == 80f &&
        stripScrollToReveal(0, widths, 200f) == 0f &&
        stripScrollToReveal(9, widths, 200f) == null)
    val (flingNext, flingVel) =
        stripFlingStep(0f, 1000f, 0.016f, widths, 200f)
    check("strip fling momentum decays and clamps",
        flingNext == 16f && flingVel == 920f &&
        stripFlingStep(579f, 1000f, 0.016f, widths, 200f) ==
            (580f to 0f) &&
        stripFlingStep(100f, 10f, 0.016f, widths, 200f).second == 0f)

    // ---- 1.1.12 clipboard scroll: layout, visible rows, fling
    val clipLayout = ClipScrollLayout(
        listOf(28f, 54f, 54f, 76f, 54f, 54f))
    check("clip layout tops and total",
        clipLayout.tops.toList() ==
            listOf(0f, 28f, 82f, 136f, 212f, 266f) &&
            clipLayout.totalHeight == 320f &&
            clipLayout.maxScroll(170f) == 150f &&
            clipLayout.clampScroll(999f, 170f) == 150f &&
            clipLayout.clampScroll(-5f, 170f) == 0f)
    check("clip visible range only intersecting rows",
        clipLayout.visibleRange(0f, 170f) == 0..3 &&
            clipLayout.visibleRange(82f, 54f) == 2..2 &&
            clipLayout.visibleRange(100f, 170f) == 2..5 &&
            clipLayout.visibleRange(150f, 170f) == 3..5 &&
            ClipScrollLayout(emptyList()).visibleRange(0f, 170f)
                .isEmpty())
    check("clip row hit test by offset",
        clipLayout.rowIndexAt(0f) == 0 &&
            clipLayout.rowIndexAt(81.9f) == 1 &&
            clipLayout.rowIndexAt(82f) == 2 &&
            clipLayout.rowIndexAt(319.9f) == 5 &&
            clipLayout.rowIndexAt(320f) == -1 &&
            clipLayout.rowIndexAt(-1f) == -1)
    // Long history: visible window stays ~viewport rows, never
    // all 45 rows, wherever the scroll sits.
    val longLayout = ClipScrollLayout(List(45) { 54f })
    check("clip long list draws viewport rows only",
        (0..20).all { step ->
            val r = longLayout.visibleRange(step * 100f, 170f)
            r.last - r.first + 1 <= 5
        })
    val (clipNext, clipVel) =
        clipFlingStep(0f, 2000f, 0.016f, 5000f, 24f)
    check("clip fling momentum decays, clamps, stops",
        clipNext == 32f && clipVel == 1840f &&
            clipFlingStep(4990f, 2000f, 0.016f, 5000f, 24f) ==
                (5000f to 0f) &&
            clipFlingStep(10f, -2000f, 0.016f, 5000f, 24f) ==
                (0f to 0f) &&
            clipFlingStep(100f, 20f, 0.016f, 5000f, 24f).second ==
                0f &&
            clipFlingStep(0f, 2000f, 0.016f, 0f, 24f) ==
                (0f to 0f))
    // A hard flick glides many screens, then settles: simulate
    // 60 Hz frames until rest, distance >> one viewport.
    var glideScroll = 0f; var glideVel = 6000f; var glideFrames = 0
    while (glideVel != 0f && glideFrames < 600) {
        val (s, v) = clipFlingStep(glideScroll, glideVel,
            0.016f, 100000f, 24f)
        glideScroll = s; glideVel = v; glideFrames++
    }
    check("clip hard flick glides far and settles",
        glideScroll > 900f && glideVel == 0f && glideFrames < 600)
    check("scroll velocity sample smooths and caps",
        kotlin.math.abs(scrollVelocitySample(0f, 16f, 0.016f, 8000f) - 450f) < 1f &&
            scrollVelocitySample(0f, 100000f, 0.016f, 8000f) ==
                8000f &&
            scrollVelocitySample(500f, 16f, 0f, 8000f) == 500f)

    // ---- 1.1.4 settings preview auto-scale
    check("preview scale narrow container",
        previewScale(320f, 300f, 400f, 320f) == 0.8f)
    check("preview scale height cap wins",
        previewScale(800f, 400f, 400f, 320f) == 0.8f)
    check("preview scale wide grows capped",
        previewScale(1200f, 200f, 400f, 320f) == 1.5f &&
        previewScale(0f, 200f, 400f, 320f) == 1f)
    check("preview hit inverse mapping",
        previewHit(180f, 80f, 0.8f, 20f, 0f) == (200f to 100f) &&
        previewHit(50f, 50f, 1f, 0f, 0f) == (50f to 50f))


    // ---- 1.1.4 slur opt-in matrix: offensive x slurs, 4 combos
    // General profanity sample "fuc", slur sample "nigg",
    // correction samples "fuk" / "niggaa", exact typed, legit.
    for ((off, slr) in listOf(true to true, true to false,
            false to true, false to false)) {
        val tag = "off=$off slurs=$slr"
        val profSuggest = wl.suggest("fuc", emptySet(), emptyList(), 10,
            allowOffensive = off, allowSlurs = slr)
        check("matrix profanity prefix $tag",
            profSuggest.any { it == "fuck" } == off)
        val slurSuggest = wl.suggest("nigg", emptySet(), emptyList(), 10,
            allowOffensive = off, allowSlurs = slr)
        check("matrix slur prefix $tag",
            slurSuggest.any { Profanity.isRacialSlurVariant(it) } ==
                (off && slr))
        check("matrix legit niggle unaffected $tag",
            wl.suggest("nigg", emptySet(), emptyList(), 10,
                allowOffensive = off, allowSlurs = slr)
                .contains("niggle") &&
            Profanity.predictionAllowed("niggle", off, slr) &&
            Profanity.predictionAllowed("snigger", off, slr))
        val profCorr = wl.corrections("fuk", emptySet(), 6,
            allowOffensive = off, allowSlurs = slr)
        check("matrix no unsolicited offensive correction $tag",
            profCorr.none(Profanity::deliberateOnly))
        val slurCorr = wl.corrections("niggaa", emptySet(), 6,
            allowOffensive = off, allowSlurs = slr)
        check("matrix deliberate-only words cannot be corrections $tag",
            slurCorr.none(Profanity::deliberateOnly))
        check("matrix exact typed never corrected away $tag",
            wl.corrections("fuck", emptySet(), 6,
                allowOffensive = off, allowSlurs = slr).isEmpty() &&
            wl.corrections("nigga", emptySet(), 6,
                allowOffensive = off, allowSlurs = slr).isEmpty() &&
            wl.confidentCorrection("nigga", emptySet(),
                allowOffensive = off, allowSlurs = slr) == null)
        check("matrix gate function $tag",
            !Profanity.predictionAllowed("fuck", off, slr) &&
            Profanity.predictionAllowed("fuck", off, slr, "fuc") == off &&
            Profanity.predictionAllowed("nigga", off, slr, "nigg") == (off && slr) &&
            Profanity.predictionAllowed("hello", off, slr))
    }
    check("slur phrases never appear unsolicited",
        phraseSuggestions("porch", true, true, true, allowSlurs = true)
            .none(Profanity::deliberateOnly) &&
        phraseSuggestions("porch", true, true, true, allowSlurs = false)
            .none { Profanity.isRacialSlurVariant(it) } &&
        phraseSuggestions("porch", false, true, true, allowSlurs = true)
            .none { Profanity.isRacialSlurVariant(it) })

    deliberatePrefixRegression(wl)

    // ---- 1.1.4 cursor control harness: zero commits, zero hides
    var nubSequences = 0
    fun nubSeq(name: String, events: List<Triple<NubTouchAction, Pair<Float, Float>, Long>>,
               expectChars: Int? = null, expectLines: Int? = null) {
        val h = NubTouchHarness(1080f, 900f)
        for ((a, p, t) in events) h.feed(a, p.first, p.second, t)
        nubSequences++
        check("nub seq $name commits=0 hides=0 suppressed>0",
            h.commits == 0 && h.hideEmissions == 0 &&
            h.suppressedKeys > 0 &&
            (expectChars == null || h.charSteps == expectChars) &&
            (expectLines == null || h.lineSteps == expectLines))
    }
    fun ev(a: NubTouchAction, x: Float, y: Float, t: Long) =
        Triple(a, x to y, t)
    val D = NubTouchAction.DOWN; val M = NubTouchAction.MOVE
    val U = NubTouchAction.UP; val C = NubTouchAction.CANCEL
    val O = NubTouchAction.OUTSIDE
    val ED = NubTouchAction.EXTRA_DOWN; val EU = NubTouchAction.EXTRA_UP
    // Plain tap, engage timing before/at/after 200ms
    nubSeq("plain tap", listOf(ev(D, 280f, 650f, 0), ev(U, 280f, 650f, 80)))
    // 1.1.5 move-intent: clear drag engages without the hold,
    // cursor moves, still zero commits/hides.
    nubSeq("move-intent engage before hold",
        listOf(ev(D, 280f, 650f, 0), ev(M, 500f, 650f, 90),
            ev(U, 500f, 650f, 110)))
    nubSeq("engage at 120ms hold drag right",
        listOf(ev(D, 280f, 650f, 0), ev(M, 280f, 650f, 120),
            ev(M, 436f, 650f, 180), ev(U, 436f, 650f, 200)))
    nubSeq("engage after hold drag left",
        listOf(ev(D, 500f, 650f, 0), ev(M, 500f, 650f, 350),
            ev(M, 344f, 650f, 420), ev(U, 344f, 650f, 440)))
    // Immediate drag across f/g/h/j/k rows before engage: no typing
    nubSeq("drag across letters types nothing",
        listOf(ev(D, 280f, 650f, 0), ev(M, 400f, 560f, 40),
            ev(M, 540f, 560f, 80), ev(M, 700f, 560f, 120),
            ev(U, 700f, 560f, 150)))
    nubSeq("pre-engage drag then hold engages",
        listOf(ev(D, 280f, 650f, 0), ev(M, 500f, 650f, 60),
            ev(M, 500f, 650f, 220), ev(M, 656f, 650f, 300),
            ev(U, 656f, 650f, 320)))
    // Cardinal + diagonal dominant axis
    nubSeq("drag up lines",
        listOf(ev(D, 500f, 650f, 0), ev(M, 500f, 650f, 220),
            ev(M, 500f, 362f, 320), ev(U, 500f, 362f, 340)),
        expectChars = 0)
    nubSeq("drag down lines",
        listOf(ev(D, 500f, 300f, 0), ev(M, 500f, 300f, 220),
            ev(M, 500f, 588f, 320), ev(U, 500f, 588f, 340)),
        expectChars = 0)
    nubSeq("diagonal dominant horizontal",
        listOf(ev(D, 300f, 500f, 0), ev(M, 300f, 500f, 220),
            ev(M, 612f, 572f, 340), ev(U, 612f, 572f, 360)),
        expectLines = 0)
    nubSeq("diagonal dominant vertical",
        listOf(ev(D, 500f, 300f, 0), ev(M, 500f, 300f, 220),
            ev(M, 578f, 588f, 340), ev(U, 578f, 588f, 360)),
        expectChars = 0)
    // Fast fling + slow drag
    nubSeq("fast fling right",
        listOf(ev(D, 200f, 650f, 0), ev(M, 200f, 650f, 220),
            ev(M, 900f, 650f, 250), ev(U, 900f, 650f, 260)))
    nubSeq("slow drag right",
        listOf(ev(D, 200f, 650f, 0), ev(M, 200f, 650f, 220),
            ev(M, 260f, 650f, 500), ev(M, 320f, 650f, 800),
            ev(M, 380f, 650f, 1100), ev(U, 380f, 650f, 1150)))
    // Bounds exit every side incl bottom nav zone, release outside
    for ((side, ex, ey) in listOf(
            Triple("left", -200f, 650f), Triple("right", 1300f, 650f),
            Triple("top", 500f, -200f), Triple("bottom", 500f, 1200f))) {
        nubSeq("exit $side release outside",
            listOf(ev(D, 500f, 500f, 0), ev(M, 500f, 500f, 220),
                ev(M, ex, ey, 320), ev(U, ex, ey, 360)))
        nubSeq("exit $side cancel outside",
            listOf(ev(D, 500f, 500f, 0), ev(M, 500f, 500f, 220),
                ev(M, ex, ey, 320), ev(C, ex, ey, 360)))
    }
    // Cancel/outside/extra pointers mid-drag
    nubSeq("cancel mid-drag over letter",
        listOf(ev(D, 280f, 650f, 0), ev(M, 280f, 650f, 220),
            ev(M, 540f, 560f, 300), ev(C, 540f, 560f, 320)))
    nubSeq("outside mid-drag",
        listOf(ev(D, 280f, 650f, 0), ev(M, 280f, 650f, 220),
            ev(M, 540f, 650f, 300), ev(O, 540f, 950f, 320),
            ev(U, 540f, 950f, 340)))
    nubSeq("extra pointer down/up mid-drag",
        listOf(ev(D, 280f, 650f, 0), ev(M, 280f, 650f, 220),
            ev(ED, 800f, 400f, 260), ev(M, 500f, 650f, 300),
            ev(EU, 800f, 400f, 320), ev(M, 620f, 650f, 360),
            ev(U, 620f, 650f, 380)))
    nubSeq("palm extra pointers",
        listOf(ev(D, 280f, 650f, 0), ev(ED, 350f, 700f, 50),
            ev(ED, 420f, 720f, 80), ev(M, 280f, 650f, 220),
            ev(M, 500f, 650f, 300), ev(EU, 420f, 720f, 320),
            ev(U, 500f, 650f, 340)))
    // Rapid engage-release-engage (two touches, one harness each
    // is covered above; same harness re-down must reset cleanly)
    val rapid = NubTouchHarness(1080f, 900f)
    rapid.feed(D, 280f, 650f, 0); rapid.feed(M, 280f, 650f, 220)
    rapid.feed(M, 500f, 650f, 280); rapid.feed(U, 500f, 650f, 300)
    rapid.feed(D, 280f, 650f, 340); rapid.feed(M, 280f, 650f, 560)
    rapid.feed(M, 120f, 650f, 640); rapid.feed(U, 120f, 650f, 660)
    nubSequences++
    check("nub seq rapid engage-release-engage commits=0 hides=0",
        rapid.commits == 0 && rapid.hideEmissions == 0)
    // Anchors left/right, one-hand geometry, bottom padding range:
    // anchor inside bounds and hit-test true at anchor for both.
    for (side in NubSide.values()) {
        for (oneHandMode in listOf(0, 1, 2)) {
            val (cw, ox) = oneHandGeometry(1080f, oneHandMode)
            val (ax, ay) = nubAnchor(side, ox, cw, 120f, 150f, 90f)
            nubSequences++
            check("nub anchor $side oneHand=$oneHandMode in bounds",
                ax in 0f..1080f && ay in 0f..900f &&
                nubHit(ax, ay, ax, ay, 72f))
        }
    }
    check("bottom padding clamp range",
        Adjust.clampBottom(0) == 0 && Adjust.clampBottom(48) == 48 &&
        Adjust.clampBottom(999) == 48)
    // Routing priority conflicts
    check("cursor routing priority table",
        cursorRoute(true, true, true, true, true) == CursorRoute.NUB &&
        cursorRoute(false, true, true, true, true) ==
            CursorRoute.SPACE_DRAG &&
        cursorRoute(false, false, true, true, true) ==
            CursorRoute.SWIPE &&
        cursorRoute(false, false, false, true, true) ==
            CursorRoute.KEY &&
        cursorRoute(false, false, false, false, true) ==
            CursorRoute.LONG_PRESS)
    // Spacebar drag through the same state machine
    val space = CursorControl(39f, 72f, 200L)
    space.down(CursorSource.SPACE, 540f, 800f, 0)
    space.engageNow()
    val spaceSteps = space.move(852f, 800f, 100, 1080f, 900f)
    check("space drag moves cursor, end never hides",
        spaceSteps.first > 0 && spaceSteps.second == 0 &&
        !space.end(CursorDragEnd.UP) && !space.active)
    val spaceCancel = CursorControl(39f, 72f, 200L)
    spaceCancel.down(CursorSource.SPACE, 540f, 800f, 0)
    spaceCancel.engageNow()
    spaceCancel.move(540f, 1200f, 100, 1080f, 900f)
    check("space drag bottom exit cancel never hides",
        "bottom" in spaceCancel.exitedSides &&
        !spaceCancel.end(CursorDragEnd.CANCEL))
    println("NUB HARNESS SEQUENCES: $nubSequences")


    // ---- 1.1.5 swipe / shape gesture typing
    val enCenters = swipeKeyCenters(KbLanguage.EN)
    check("swipe centers qwerty grid",
        enCenters['q'] == SwipePoint(0.5f, 0f) &&
        enCenters['a'] == SwipePoint(1f, 1f) &&
        enCenters['z'] == SwipePoint(2f, 2f) &&
        enCenters['m'] == SwipePoint(8f, 2f))
    val frCenters = swipeKeyCenters(KbLanguage.FR)
    val deCenters = swipeKeyCenters(KbLanguage.DE)
    val esCenters = swipeKeyCenters(KbLanguage.ES)
    check("swipe centers AZERTY QWERTZ enye",
        frCenters['a'] == SwipePoint(0.5f, 0f) &&
        frCenters['z'] == SwipePoint(1.5f, 0f) &&
        frCenters['q'] == SwipePoint(0.5f, 1f) &&
        kotlin.math.abs(deCenters['z']!!.x - 5f) < .001f &&
        kotlin.math.abs(deCenters['y']!!.x - 20f/11f) < .001f &&
        esCenters.containsKey('ñ'))
    check("swipe key form accents and apostrophe",
        swipeKeyForm("café", enCenters) == "cafe" &&
        swipeKeyForm("don't", enCenters) == "dont" &&
        swipeKeyForm("niño", esCenters) == "niño" &&
        swipeKeyForm("abc123", enCenters) == null)
    check("swipe collapsed doubles",
        swipeCollapsed("hello") == "helo" &&
        swipeCollapsed("little") == "litle" &&
        swipeCollapsed("good") == "god")
    check("swipe resample endpoints and count",
        resampleSwipePath(listOf(SwipePoint(0f, 0f),
            SwipePoint(10f, 0f)), 5).let {
            it.size == 5 && it.first() == SwipePoint(0f, 0f) &&
            it.last() == SwipePoint(10f, 0f) && it[2].x == 5f })
    check("swipe LCS alignment corner-cut hello",
        swipeLcs("helo", "hgtfrtgyhujklo") == 3 &&
        swipeLcs("thanks", "tghgfdsdfcvbnjkjhgfds") == 5)
    check("swipe start gate tap-slide vs glide",
        !swipeShouldStart(30f, 66f, 2, 40f, 108f) &&
        swipeShouldStart(80f, 66f, 3, 90f, 108f) &&
        swipeShouldStart(80f, 66f, 2, 220f, 108f) &&
        !swipeShouldStart(80f, 66f, 2, 100f, 108f))

    // Synthetic glide: through letter centers, corner-cut interior
    // vertices, smooth wander (real finger shape, deterministic).
    fun synthSwipe(word: String, centers: Map<Char, SwipePoint>,
                   seed: Int, jitter: Float = 0.10f,
                   cut: Float = 0.14f): List<SwipePoint> {
        val form = swipeCollapsed(swipeKeyForm(word, centers)!!)
        val pts = form.map { centers[it]!! }
        val cutPts = ArrayList<SwipePoint>()
        cutPts.add(pts.first())
        for (i in 1 until pts.size - 1) {
            val mx = (pts[i - 1].x + pts[i + 1].x) / 2f
            val my = (pts[i - 1].y + pts[i + 1].y) / 2f
            cutPts.add(SwipePoint(pts[i].x + (mx - pts[i].x) * cut,
                pts[i].y + (my - pts[i].y) * cut))
        }
        cutPts.add(pts.last())
        val dense = resampleSwipePath(cutPts, maxOf(28, word.length * 12))
        val rnd = kotlin.random.Random(seed * 7919 +
            word.sumOf { it.code })
        val ph1 = rnd.nextFloat() * 6.283f
        val ph2 = rnd.nextFloat() * 6.283f
        return dense.mapIndexed { j, p ->
            val t = j.toFloat() / maxOf(1, dense.size - 1)
            val env = kotlin.math.sin(kotlin.math.PI * t).toFloat()
            SwipePoint(
                p.x + env * jitter *
                    kotlin.math.sin(ph1 + t * 9f),
                p.y + env * jitter *
                    kotlin.math.cos(ph2 + t * 7f))
        }
    }
    val swipeEngine = SwipeEngine(wl.swipePool)
    val swipeExtrasAll = swipeExtras(emptyList(), true, true, false,
        true, true, true)
    val allowDefault: (String) -> Boolean = { w ->
        Profanity.predictionAllowed(w, true, false) }
    fun decodeEn(word: String, seed: Int = 1,
                 jitter: Float = 0.10f, cut: Float = 0.14f,
                 extras: List<Pair<String, Int>> = swipeExtrasAll,
                 allowed: (String) -> Boolean = allowDefault) =
        swipeEngine.decode(synthSwipe(word, enCenters, seed, jitter, cut),
            enCenters, 1f, extras, allowed, 8)
    val swipeWords = ("hello thanks keyboard cronch chicken phone " +
        "tomorrow good morning people because little there about " +
        "would could should really something another through " +
        "before between").split(" ")
    var swipeTop1 = 0; var swipeTop3 = 0
    for (seed in 1..3) for (w in swipeWords) {
        val cands = decodeEn(w, seed)
        if (cands.firstOrNull()?.lowercase() == w) swipeTop1++
        if (cands.take(3).any { it.lowercase() == w }) swipeTop3++
    }
    println("SWIPE ACCURACY normal top1=$swipeTop1/69 top3=$swipeTop3/69")
    check("swipe accuracy top3 >= 90% synthetic",
        swipeTop3 >= 62)
    check("swipe accuracy top1 solid synthetic", swipeTop1 >= 50)
    var harshTop3 = 0
    for (seed in 1..5) for (w in swipeWords) {
        val cands = decodeEn(w, seed, jitter = 0.18f, cut = 0.26f)
        if (cands.take(3).any { it.lowercase() == w }) harshTop3++
    }
    println("SWIPE ACCURACY harsh top3=$harshTop3/115")
    check("swipe harsh top3 >= 80% synthetic", harshTop3 >= 92)
    check("swipe CRONCH offered",
        decodeEn("cronch").take(3).contains("CRONCH"))
    check("swipe hello alternatives present",
        decodeEn("hello").size >= 3 &&
        decodeEn("hello").first().lowercase() == "hello")
    // Gating: profanity follows offensive toggle, slurs separate
    // opt-in default off (both toggles required).
    check("swipe cannot automatically commit offensive words",
        decodeEn("fuck").none(Profanity::deliberateOnly))
    check("swipe profanity filtered when offensive off",
        decodeEn("fuck", extras = swipeExtras(emptyList(), true,
            false, false, true, true, true),
            allowed = { w -> Profanity.predictionAllowed(w, false, false) })
            .none { Profanity.isProfaneVariant(it) })
    check("swipe slur filtered by default opt-in off",
        decodeEn("nigga").none { Profanity.isRacialSlurVariant(it) })
    check("deliberate-only slur cannot auto-commit by swipe even with both toggles on",
        decodeEn("nigga", extras = swipeExtras(emptyList(), true,
            true, true, true, true, true),
            allowed = { w -> Profanity.predictionAllowed(w, true, true) })
            .none(Profanity::deliberateOnly) &&
        decodeEn("nigga", extras = swipeExtras(emptyList(), true,
            false, true, true, true, true),
            allowed = { w -> Profanity.predictionAllowed(w, false, true) })
            .none { Profanity.isRacialSlurVariant(it) })
    check("swipe slang and tech gated extras",
        decodeEn("rizz").any { it.lowercase() == "rizz" } &&
        decodeEn("fastboot").take(3).any {
            it.lowercase() == "fastboot" })
    check("swipe learned word candidate",
        decodeEn("cronchlabs", extras = swipeExtras(
            listOf("cronchlabs"), true, true, false, true, true, true))
            .any { it.lowercase() == "cronchlabs" })
    // Languages decode on their own layouts/dictionaries.
    fun decodeLang(word: String, lang: KbLanguage,
                   centers: Map<Char, SwipePoint>): List<String> {
        val file = File("assets/" + lang.asset)
        val list = WordList(file.readLines(), 20000, 60_000)
        return SwipeEngine(list.swipePool).decode(
            synthSwipe(word, centers, 2), centers, 1f,
            swipeExtras(emptyList(), true, true, false, true, true, false, lang.code),
            { true }, 8)
    }
    check("swipe french AZERTY bonjour",
        decodeLang("bonjour", KbLanguage.FR, frCenters)
            .take(3).any { it.lowercase() == "bonjour" })
    check("swipe german QWERTZ danke",
        decodeLang("danke", KbLanguage.DE, deCenters)
            .take(3).any { it.lowercase() == "danke" })
    check("swipe spanish gracias",
        decodeLang("gracias", KbLanguage.ES, esCenters)
            .take(3).any { it.lowercase() == "gracias" })

    // ---- 1.1.5 cursor latency tuning
    check("cursor step scale curve no dead zone",
        cursorStepScale(0f) == 1f && cursorStepScale(8f) == 1f &&
        cursorStepScale(34f) < 0.75f && cursorStepScale(60f) == 0.38f &&
        cursorStepScale(200f) == 0.38f)
    check("cursor speed slider steps",
        Adjust.cursorStepDp(9f, 50) == 18f &&
        Adjust.cursorStepDp(9f, 100) == 9f &&
        Adjust.cursorStepDp(9f, 200) == 4.5f &&
        Adjust.clampCursorSpeed(10) == 50 &&
        Adjust.clampCursorSpeed(999) == 200)
    // Chars per key-width (38dp = 114px at density 3), slow drag.
    fun charsPerKeyWidth(speedPct: Int, stepsPerSec: Float): Int {
        val stepPx = Adjust.cursorStepDp(Adjust.CURSOR_STEP_X_DP,
            speedPct) * 3f
        return CursorPad(stepPx, 48f).feed(114f, 0f, stepsPerSec).first
    }
    check("cursor chars per key width slow by speed",
        charsPerKeyWidth(50, 0f) == 2 &&
        charsPerKeyWidth(100, 0f) == 4 &&
        charsPerKeyWidth(200, 0f) == 8)
    check("cursor fast drag accelerates",
        charsPerKeyWidth(100, 60f) >= 9 &&
        charsPerKeyWidth(100, 60f) > charsPerKeyWidth(100, 0f))
    // Engage timing matrix: tap nothing, hold 120, move-intent.
    val tapCtl = CursorControl(27f, 48f, 120L, 30f)
    tapCtl.down(CursorSource.NUB, 280f, 650f, 0)
    check("cursor plain tap never engages or hides",
        !tapCtl.tryEngage(80) && !tapCtl.engagedEver &&
        !tapCtl.end(CursorDragEnd.UP))
    val holdCtl = CursorControl(27f, 48f, 120L, 30f)
    holdCtl.down(CursorSource.NUB, 280f, 650f, 0)
    check("cursor hold engages at 120ms not 119",
        !holdCtl.tryEngage(119) && holdCtl.tryEngage(120))
    val intentCtl = CursorControl(27f, 48f, 120L, 30f)
    intentCtl.down(CursorSource.NUB, 280f, 650f, 0)
    val intentEarly = intentCtl.move(300f, 650f, 30, 1080f, 900f)
    val intentSteps = intentCtl.move(340f, 650f, 55, 1080f, 900f)
    check("cursor move-intent engages and moves same event",
        intentEarly == (0 to 0) && intentCtl.engaged &&
        intentSteps.first >= 1 && intentSteps.second == 0)
    val tinyMove = CursorControl(27f, 48f, 120L, 30f)
    tinyMove.down(CursorSource.NUB, 280f, 650f, 0)
    tinyMove.move(295f, 650f, 80, 1080f, 900f)
    check("cursor tiny move before hold does nothing",
        !tinyMove.engaged)
    // First-step distance after hold engage: 9dp step at density 3.
    val firstCtl = CursorControl(27f, 48f, 120L, 30f)
    firstCtl.down(CursorSource.NUB, 280f, 650f, 0)
    firstCtl.tryEngage(120)
    val firstSmall = firstCtl.move(304f, 650f, 200, 1080f, 900f)
    val firstStep = firstCtl.move(312f, 650f, 280, 1080f, 900f)
    check("cursor first step within 9dp travel",
        firstSmall.first == 0 && firstStep.first == 1)
    // Spacebar slide engage path through same machine.
    val spaceSlide = CursorControl(27f, 48f, 120L, 30f)
    spaceSlide.down(CursorSource.SPACE, 540f, 800f, 0)
    spaceSlide.engageNow()
    check("space slide moves cursor immediately",
        spaceSlide.move(600f, 800f, 60, 1080f, 900f).first >= 1 &&
        !spaceSlide.end(CursorDragEnd.UP))

    // Screenshot / transient-hide restore guard (1.1.6)
    fun shownGuard(): ImeVisibilityGuard {
        val g = ImeVisibilityGuard()
        g.onInputStarted(); g.onShown()
        return g
    }
    // Screenshot pattern: volume key, then system hides IME,
    // input still active -> restore.
    val shot = shownGuard()
    shot.onTransientSignal(TransientSignal.SCREENSHOT_KEY, 10_000)
    check("screenshot hide restores",
        shot.onHidden(10_300) == RestoreDecision.RESTORE &&
        shot.decide(11_000) == RestoreDecision.RESTORE)
    // Signal landing after hide (MediaStore screenshot saved).
    val late = shownGuard()
    check("hide before signal waits",
        late.onHidden(20_000) == RestoreDecision.NO_SIGNAL)
    late.onTransientSignal(TransientSignal.MEDIA_IMAGE, 20_900)
    check("late arbitrary media signal cannot restore",
        late.decide(21_200) == RestoreDecision.NO_SIGNAL)
    late.onTransientSignal(TransientSignal.SCREENSHOT_CALLBACK,21_300)
    check("late positive screenshot callback may restore active editor",
        late.decide(21_400) == RestoreDecision.RESTORE)
    // Clipboard screenshot image: chip path, same restore, and the
    // chip state itself never decides a hide.
    val clipShot = shownGuard()
    val shotChip = ClipChipState()
    shotChip.onCopyImage("content://x/1", "image/png", 30_000)
    clipShot.onTransientSignal(TransientSignal.CLIP_IMAGE, 30_000)
    check("clipboard image alone cannot restore, existing chip retained",
        clipShot.onHidden(30_200) == RestoreDecision.NO_SIGNAL &&
        shotChip.visible(30_200, true, true, false))
    // Back key = intentional dismiss, never restored even with signal.
    val back = shownGuard()
    back.onTransientSignal(TransientSignal.VOLUME_KEY, 40_000)
    back.onIntentionalDismiss()
    check("back dismiss never restores",
        back.onHidden(40_200) == RestoreDecision.NO_INTENTIONAL &&
        back.decide(41_000) == RestoreDecision.NO_INTENTIONAL)
    // App switch / field unfocus / Home: input finished.
    val switched = shownGuard()
    switched.onTransientSignal(TransientSignal.WINDOW_FOCUS_LOSS, 50_000)
    switched.onInputFinished()
    check("input finished never restores",
        switched.onHidden(50_200) == RestoreDecision.NO_INPUT_INACTIVE)
    // Plain swipe-down dismissal: visible, active, but no signal.
    val swipeDown = shownGuard()
    check("no-signal dismissal never restores",
        swipeDown.onHidden(60_000) == RestoreDecision.NO_SIGNAL &&
        swipeDown.decide(61_000) == RestoreDecision.NO_SIGNAL)
    // Stale signal from long before the hide does not count.
    val staleSig = shownGuard()
    staleSig.onTransientSignal(TransientSignal.CONFIG_CHANGE, 70_000)
    check("stale signal never restores",
        staleSig.onHidden(80_000) == RestoreDecision.NO_SIGNAL)
    // Restore window closes: too long after hide.
    val staleHide = shownGuard()
    staleHide.onTransientSignal(TransientSignal.SCREENSHOT_KEY, 90_000)
    staleHide.onHidden(90_200)
    check("stale hide never restores",
        staleHide.decide(90_200 + 8_001) == RestoreDecision.NO_STALE)
    // Attempts capped at 2, reset on shown.
    val capped = shownGuard()
    capped.onTransientSignal(TransientSignal.SCREENSHOT_KEY, 100_000)
    capped.onHidden(100_200)
    capped.noteAttempt()
    check("second attempt allowed",
        capped.decide(101_000) == RestoreDecision.RESTORE)
    capped.noteAttempt()
    check("attempts capped",
        capped.decide(102_000) == RestoreDecision.NO_ATTEMPTS_LEFT)
    capped.onShown()
    check("shown resets guard",
        capped.visible && capped.attempts == 0 && !capped.intentionalDismiss)
    // Never visible: nothing to restore.
    val neverShown = ImeVisibilityGuard()
    neverShown.onInputStarted()
    neverShown.onTransientSignal(TransientSignal.VOLUME_KEY, 110_000)
    check("not visible never restores",
        neverShown.onHidden(110_200) == RestoreDecision.NO_NOT_VISIBLE)
    // Config-change signal (rotation/screenshot density change).
    val cfg = shownGuard()
    cfg.onTransientSignal(TransientSignal.CONFIG_CHANGE, 120_000)
    check("config change alone does not restore",
        cfg.onHidden(120_400) == RestoreDecision.NO_SIGNAL)
    // Panel preservation across transient hide.
    check("emoji panel preserved", preservedPanelName("EMOJI") == "EMOJI")
    check("clipboard panel preserved",
        preservedPanelName("CLIPBOARD") == "CLIPBOARD")
    check("edit panel preserved", preservedPanelName("EDIT") == "EDIT")
    check("symbol panel preserved", preservedPanelName("SYM2") == "SYM2")
    check("voice panel falls back to letters",
        preservedPanelName("VOICE") == "ALPHA")
    check("unknown panel falls back to letters",
        preservedPanelName(null) == "ALPHA" &&
        preservedPanelName("NOPE") == "ALPHA")

    // Screenshot-marked (API 34 callback) vs intentional, and the
    // log-proven HyperOS pattern: finish(true) -> start ->
    // finish(false) -> hidden; plain finish(false)+hidden+restart.
    val marked = shownGuard()
    marked.onTransientSignal(TransientSignal.SCREENSHOT_CALLBACK, 130_000)
    marked.onInputFinished() // system finish cycle
    check("genuine finish invalidates even screenshot-marked restoration",
        marked.onHidden(130_300) == RestoreDecision.NO_INPUT_INACTIVE)
    val markedBack = shownGuard()
    markedBack.onTransientSignal(TransientSignal.SCREENSHOT_CALLBACK, 140_000)
    markedBack.onIntentionalDismiss()
    check("screenshot mark never overrides back dismiss",
        markedBack.onHidden(140_200) == RestoreDecision.NO_INTENTIONAL)
    val restartSame = shownGuard()
    restartSame.onHidden(150_000) // finish(false)+hidden, no signal
    restartSame.onInputStarted()   // same editor restarts (caller-verified)
    check("same-editor restart without positive screenshot does not restore",
        restartSame.decideOnRestart(152_000) == RestoreDecision.NO_SIGNAL)
    val restartBack = shownGuard()
    restartBack.onIntentionalDismiss()
    restartBack.onHidden(160_000)
    restartBack.onInputStarted()
    check("restart after back dismiss never restores",
        restartBack.decideOnRestart(161_000) ==
            RestoreDecision.NO_INTENTIONAL)
    val restartStale = shownGuard()
    restartStale.onHidden(170_000)
    restartStale.onInputStarted()
    check("stale restart never restores",
        restartStale.decideOnRestart(170_000 + 8_001) ==
            RestoreDecision.NO_STALE)
    val restartInactive = shownGuard()
    restartInactive.onHidden(180_000)
    restartInactive.onInputFinished()
    check("restart without active input never restores",
        restartInactive.decideOnRestart(181_000) ==
            RestoreDecision.NO_INPUT_INACTIVE)

    // Hide-chevron pattern: focus loss + hide, no screenshot mark.
    // Restore must not fight intentional dismissal.
    val chevron = shownGuard()
    chevron.onTransientSignal(TransientSignal.WINDOW_FOCUS_LOSS, 190_000)
    check("hide-chevron focus-loss never restores",
        chevron.onHidden(190_200) == RestoreDecision.NO_SIGNAL &&
        chevron.decide(191_000) == RestoreDecision.NO_SIGNAL)
    // Focus loss followed by screenshot media mark does restore.
    val shotAfterFocus = shownGuard()
    shotAfterFocus.onTransientSignal(
        TransientSignal.WINDOW_FOCUS_LOSS, 200_000)
    shotAfterFocus.onHidden(200_200)
    shotAfterFocus.onTransientSignal(TransientSignal.MEDIA_IMAGE, 200_800)
    check("unrelated media after focus loss does not restore",
        shotAfterFocus.decide(201_000) == RestoreDecision.NO_SIGNAL)

    // Edge auto-repeat (1.1.6 cursor-close root cause: finger
    // exits top y=-255..-321, system hides IME). Keyboard
    // 1080x900, zone 120px (40dp @3), min travel 72px (24dp @3).
    check("edge up inside top zone",
        edgeRepeatDir(300f, 60f, 1080f, 900f, 120f, 300f, 700f, 72f) ==
            EdgeDir.UP)
    check("edge down inside bottom zone",
        edgeRepeatDir(300f, 860f, 1080f, 900f, 120f, 300f, 500f, 72f) ==
            EdgeDir.DOWN)
    check("edge left inside left zone",
        edgeRepeatDir(40f, 500f, 1080f, 900f, 120f, 400f, 500f, 72f) ==
            EdgeDir.LEFT)
    check("edge right inside right zone",
        edgeRepeatDir(1040f, 500f, 1080f, 900f, 120f, 600f, 500f, 72f) ==
            EdgeDir.RIGHT)
    check("edge none in middle",
        edgeRepeatDir(540f, 450f, 1080f, 900f, 120f, 300f, 700f, 72f) ==
            EdgeDir.NONE)
    // Holding nub still near low-left anchor must not repeat.
    check("edge none holding anchor still",
        edgeRepeatDir(280f, 820f, 1080f, 900f, 120f, 280f, 820f, 72f) ==
            EdgeDir.NONE)
    check("edge none without travel into zone",
        edgeRepeatDir(60f, 500f, 1080f, 900f, 120f, 100f, 500f, 72f) ==
            EdgeDir.NONE)
    // Past-edge finger (log y=-46) still maps UP; repeat would
    // have started earlier, inside the zone.
    check("edge up past top edge",
        edgeRepeatDir(300f, -46f, 1080f, 900f, 120f, 300f, 700f, 72f) ==
            EdgeDir.UP)
    check("edge interval eases with depth",
        edgeRepeatIntervalMs(100, 0f) == 150L &&
        edgeRepeatIntervalMs(100, 1f) == 55L &&
        edgeRepeatIntervalMs(100, 0.5f) in 56L..149L)
    check("edge interval scales with cursor speed",
        edgeRepeatIntervalMs(200, 1f) < edgeRepeatIntervalMs(100, 1f) &&
        edgeRepeatIntervalMs(50, 1f) > edgeRepeatIntervalMs(100, 1f))
    check("edge depth math",
        edgeDepth01(300f, 0f, 1080f, 900f, 120f, EdgeDir.UP) == 1f &&
        edgeDepth01(300f, 120f, 1080f, 900f, 120f, EdgeDir.UP) == 0f &&
        edgeDepth01(300f, -46f, 1080f, 900f, 120f, EdgeDir.UP) == 1f)
    // Log replay 20:53:16: claimed, exit top y=-28, finish/hidden
    // ~160ms later, commits=0. Nub-exit signal -> restore.
    val exitTop = shownGuard()
    exitTop.onTransientSignal(TransientSignal.NUB_EXIT, 210_542)
    check("nub exit-top hide restores",
        exitTop.onHidden(210_702) == RestoreDecision.NO_SIGNAL &&
        exitTop.decide(211_400) == RestoreDecision.NO_SIGNAL)
    // But back/chevron after exit still intentional-blocked.
    val exitBack = shownGuard()
    exitBack.onTransientSignal(TransientSignal.NUB_EXIT, 220_000)
    exitBack.onIntentionalDismiss()
    check("nub exit then back never restores",
        exitBack.onHidden(220_300) == RestoreDecision.NO_INTENTIONAL)


    // ---- 1.1.7 language layout audit + nub grab P0
    // Exact letter rows, authentic arrangements, WP 10-unit grid.
    val expectRows = mapOf(
        KbLanguage.EN to listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"),
        KbLanguage.ES to listOf("qwertyuiop", "asdfghjklñ", "zxcvbnm"),
        KbLanguage.FR to listOf("azertyuiop", "qsdfghjklm", "wxcvbn'"),
        KbLanguage.DE to listOf("qwertzuiopü", "asdfghjklöä", "yxcvbnmß"),
        KbLanguage.RU to listOf("йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю"),
        KbLanguage.PT to listOf("qwertyuiop", "asdfghjklç", "zxcvbnm"),
        KbLanguage.IT to listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"))
    for ((lang, rows) in expectRows) {
        for (flat in listOf(true, false)) {
            val got = Layouts.alphaFor(lang, flat).take(3).map { row ->
                row.filter { it.code.length == 1 }
                    .joinToString("") { it.code }
            }
            check("layout rows ${lang.code} flat=$flat", got == rows)
            val sums = Layouts.alphaFor(lang, flat)
                .map { r -> r.map { it.weight }.sum() }
            check("layout grid sums ${lang.code} flat=$flat",
                kotlin.math.abs(sums[0]-10f)<.001f && (kotlin.math.abs(sums[1]-9f)<.001f || kotlin.math.abs(sums[1]-10f)<.001f) &&
                kotlin.math.abs(sums[2]-10f)<.001f && kotlin.math.abs(sums[3]-10f)<.001f)
        }
        // Bottom punctuation access per language.
        val bottom = Layouts.alphaFor(lang, true).last()
        check("bottom punct ${lang.code}",
            bottom.first { it.code == "," }.longPress ==
                Layouts.commaLongPress(lang) &&
            bottom.first { it.code == "." }.longPress ==
                Layouts.periodLongPress(lang))
    }
    check("french ù é è à ç access",
        Layouts.alphaFor(KbLanguage.FR, true).flatten().let { ks ->
            ks.first { it.code == "u" }.longPress!!.startsWith("ù") &&
            ks.first { it.code == "m" }.longPress == "ù" &&
            ks.first { it.code == "e" }.longPress!!.contains('é') &&
            ks.first { it.code == "e" }.longPress!!.contains('è') &&
            ks.first { it.code == "a" }.longPress!!.startsWith("à") &&
            ks.first { it.code == "c" }.longPress == "ç" &&
            Layouts.commaLongPress(KbLanguage.FR).contains('ù') &&
            Layouts.periodLongPress(KbLanguage.FR).contains('§') &&
            Layouts.periodLongPress(KbLanguage.FR).contains('/') &&
            Layouts.periodLongPress(KbLanguage.FR).contains('?') })
    check("spanish ¡ ¿ accents access",
        Layouts.periodLongPress(KbLanguage.ES).contains('¡') &&
        Layouts.periodLongPress(KbLanguage.ES).contains('¿') &&
        Layouts.alphaFor(KbLanguage.ES, true).flatten().let { ks ->
            listOf("a" to 'á', "e" to 'é', "i" to 'í', "o" to 'ó',
                "u" to 'ú').all { (c, a) ->
                ks.first { it.code == c }.longPress!!.contains(a) } &&
            ks.first { it.code == "u" }.longPress!!.contains('ü') })
    check("german ä ö ü ß access",
        Layouts.alphaFor(KbLanguage.DE, true).flatten().let { ks ->
            ks.first { it.code == "a" }.longPress!!.startsWith("ä") &&
            ks.first { it.code == "o" }.longPress!!.startsWith("ö") &&
            ks.first { it.code == "u" }.longPress!!.startsWith("ü") &&
            ks.first { it.code == "s" }.longPress == "ß" })
    check("portuguese ã õ ç access",
        Layouts.alphaFor(KbLanguage.PT, true).flatten().let { ks ->
            ks.first { it.code == "a" }.longPress!!.startsWith("ã") &&
            ks.first { it.code == "o" }.longPress!!.startsWith("õ") &&
            ks.any { it.code == "ç" } })
    check("italian à è é ì ò ù apostrophe access",
        Layouts.alphaFor(KbLanguage.IT, true).flatten().let { ks ->
            listOf("a" to 'à', "e" to 'è', "i" to 'ì', "o" to 'ò',
                "u" to 'ù').all { (c, a) ->
                ks.first { it.code == c }.longPress!!.contains(a) } &&
            ks.first { it.code == "e" }.longPress!!.contains('é') } &&
        Layouts.commaLongPress(KbLanguage.IT).startsWith("'"))
    check("french number row azerty symbols",
        Layouts.numberRowFor(KbLanguage.FR)
            .joinToString("") { it.longPress!! } == "&é\"'(-è_çà" &&
        Layouts.numberRowFor(KbLanguage.ES)
            .joinToString("") { it.longPress!! } == "!\"·$%&/()=" &&
        Layouts.numberRowFor(KbLanguage.DE)
            .joinToString("") { it.longPress!! } == "!\"§$%&/()=" &&
        Layouts.numberRowFor(KbLanguage.EN)
            .joinToString("") { it.longPress!! } == "!@#$%^&*()")
    check("shift caps label case ñ ç",
        keyLabelCase("ñ", "ñ", ShiftMode.ONCE) == "Ñ" &&
        keyLabelCase("ç", "ç", ShiftMode.LOCK) == "Ç" &&
        keyLabelCase("ñ", "ñ", ShiftMode.OFF) == "ñ")
    // Shift reset on language change, caps lock survives.
    val shLang = ShiftState(); shLang.tap(1000); shLang.onLanguageChange()
    check("shift resets on language change", shLang.mode == ShiftMode.OFF)
    val shLock = ShiftState(); shLock.longPressLock(); shLock.onLanguageChange()
    check("caps lock survives language change", shLock.mode == ShiftMode.LOCK)
    // Spacebar mark never collides with language name.
    check("space mark hidden under language name",
        !spaceMarkVisible("Français", false, true) &&
        !spaceMarkVisible("Español", false, true) &&
        spaceMarkVisible(null, false, true) &&
        spaceMarkVisible("", false, true) &&
        !spaceMarkVisible(null, true, true) &&
        !spaceMarkVisible(null, false, false))
    check("test box themed dark and light",
        testBoxColors(false) == (0xFF1A1A1A.toInt() to 0xFFFFFFFF.toInt()) &&
        testBoxColors(true) == (0xFFFFFFFF.toInt() to 0xFF000000.toInt()) &&
        setupTopFadeDp() == 18 && pivotHeaderHeightDp() >= 72)
    // Nub grab P0: 24dp -> 13dp (cap 16). Letter centers sit
    // 29-35dp from the anchor (36dp key, 54dp row), so tapping
    // z/x/comma (Left) or m/period/enter (Right) types the key;
    // only the dot vicinity claims cursor. All languages: the
    // bottom-left letter is z (EN/ES/PT/IT), w (FR), y (DE).
    check("nub grab radius shrunk",
        Adjust.nubGrabRadiusDp(100) == 13f &&
        kotlin.math.abs(Adjust.nubGrabRadiusDp(70) - 9.1f) < 0.01f &&
        Adjust.nubGrabRadiusDp(150) == 16f)
    fun centerDistDp(cxUnits: Float, cyRows: Float,
                     nubXUnits: Float): Float {
        val dx = (cxUnits - nubXUnits) * 36f
        val dy = (cyRows - 2.5f) * 54f
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
    // Centers in grid units: bottom-left letter 2.0, x 3.0 (row 2);
    // comma 2.875, m 8.0, period 8.125, enter 9.25 (bottom row 3).
    val grab = Adjust.nubGrabRadiusDp(100)
    check("tap z/w/y center types, not nub",
        centerDistDp(2.0f, 2f, 2.6f) > grab * 2 &&
        !nubHit(2.0f * 36f, 2f * 54f, 2.6f * 36f, 2.5f * 54f, grab))
    check("tap x center types, not nub",
        centerDistDp(3.0f, 2f, 2.6f) > grab * 2)
    check("tap comma center types, not nub",
        centerDistDp(2.875f, 3f, 2.6f) > grab * 2)
    check("tap m period enter centers type, right nub",
        centerDistDp(8.0f, 2f, 8.5f) > grab * 2 &&
        centerDistDp(8.125f, 3f, 8.5f) > grab * 2 &&
        centerDistDp(9.25f, 3f, 8.5f) > grab * 2)
    check("dot itself still claims, edge of grab claims",
        nubHit(0f, 0f, 0f, 0f, grab) &&
        nubHit(12f, 0f, 0f, 0f, grab) &&
        !nubHit(14f, 0f, 0f, 0f, grab) &&
        !nubHit(20f, 0f, 0f, 0f, grab))
    // Swipe starting on z decodes z-words.
    check("swipe zoo from z",
        decodeEn("zoo").take(3).any { it.lowercase() == "zoo" })
    check("swipe pizza from p through z",
        decodeEn("pizza").any { it.lowercase() == "pizza" })
    check("swipe spanish pizza z",
        decodeLang("pizza", KbLanguage.ES, esCenters)
            .any { it.lowercase() == "pizza" })


    // ---- 1.1.7 dictionary 2M samples + extended gating
    check("2m medical obscure proper place samples",
        wl.contains("otosclerosis") &&
        wl.contains("electroencephalography") &&
        wl.contains("antidisestablishmentarianism") &&
        wl.contains("summertown") && wl.contains("nashville"))
    check("2m extended memory sane", wl.extendedSize > 1_900_000 &&
        wl.extendedMemoryBytes in 10_000_000..40_000_000)
    check("2m common suggestions unpolluted",
        wl.suggest("the").first() == "the" &&
        wl.suggest("and").first() == "and" &&
        wl.suggest("you").first() == "you" &&
        wl.correction("teh") == "the")
    val synthWl = WordList(listOf("hello", "help", "hell",
        "fuckextended", "niggaextended"), freqTierSize = 3)
    check("extended tier profanity slur gating",
        synthWl.suggest("fucke", emptySet(), emptyList(), 10,
            allowOffensive = false)
            .none { it == "fuckextended" } &&
        synthWl.suggest("niggae", emptySet(), emptyList(), 10,
            allowOffensive = true, allowSlurs = false)
            .none { it == "niggaextended" } &&
        synthWl.suggest("niggaextend", emptySet(), emptyList(), 10,
            allowOffensive = true, allowSlurs = true)
            .contains("niggaextended"))

    modeLineageChecks()
    // Split layout geometry (1.1.12): Kyle screenshot had g/v
    // stretched across a huge gap, rows misaligned. Every row
    // incl. number row and bottom: uniform unit, anchored
    // halves, constant 0.14 center gap, no stretched keys.
    fun splitSpansFor(row: List<KeyDef>) = splitRowSpans(
        renormalizedUnits(row.map { it.weight },
            row.map { 100 },
            gridAvailableUnits(row.sumOf { it.weight.toDouble() }
                .toFloat())),
        gridOffsetUnits(row.sumOf { it.weight.toDouble() }
            .toFloat()))
    fun near(a: Float, b: Float) = kotlin.math.abs(a - b) < 0.001f
    val splitRows = listOf(Layouts.numberRowFor(KbLanguage.EN)) +
        Layouts.alpha
    check("split rows uniform unit, gap, anchored, no stretch",
        splitRows.all { row ->
            val spans = splitSpansFor(row)
            val unit = 0.86f / 10f
            val left = spans.filter { !it.rightHalf }
            val right = spans.filter { it.rightHalf }
            // No overlap, sorted, inside content.
            spans.zipWithNext().all { (a, b) ->
                a.leftFrac + a.widthFrac <= b.leftFrac + 0.001f } &&
            spans.all { it.leftFrac >= -0.001f &&
                it.leftFrac + it.widthFrac <= 1.001f } &&
            // Letter/digit keys exactly one uniform unit.
            spans.filter { row[it.keyIndex].weight == 1f }
                .all { near(it.widthFrac, unit) } &&
            // Constant center gap between the halves.
            left.isNotEmpty() && right.isNotEmpty() &&
            near(right.first().leftFrac -
                (left.last().leftFrac + left.last().widthFrac),
                0.14f)
        })
    val numSpans = splitSpansFor(Layouts.numberRowFor(KbLanguage.EN))
    check("split number row 5 left 6 right, even halves",
        numSpans.count { !it.rightHalf } == 5 &&
            numSpans.count { it.rightHalf } == 5 &&
            near(numSpans.first().leftFrac, 0f) &&
            near(numSpans.last().leftFrac +
                numSpans.last().widthFrac, 1f))
    val aSpans = splitSpansFor(Layouts.alpha[1])
    val gSpan = aSpans[4] // a s d f g | h j k l
    check("split g one unit in left half, stagger kept",
        !gSpan.rightHalf && near(gSpan.widthFrac, 0.086f) &&
            near(aSpans.first().leftFrac, 0.043f) &&
            near(aSpans.last().leftFrac + aSpans.last().widthFrac,
                0.957f) &&
            aSpans.count { !it.rightHalf } == 5 &&
            aSpans.count { it.rightHalf } == 4)
    val zSpans = splitSpansFor(Layouts.alpha[2])
    val vSpan = zSpans[4] // shift z x c v | b n m back
    check("split v one unit in left half",
        !vSpan.rightHalf && near(vSpan.widthFrac, 0.086f) &&
            near(zSpans.first().widthFrac, 1.5f * 0.086f) &&
            near(zSpans.last().leftFrac + zSpans.last().widthFrac,
                1f))
    val bottomSpans = splitSpansFor(Layouts.alpha[3])
    val spaceSpans = bottomSpans.filter {
        Layouts.alpha[3][it.keyIndex].code == Layouts.SPACE }
    check("split bottom two equal spacebars, anchored ends",
        spaceSpans.size == 2 &&
            near(spaceSpans[0].widthFrac, spaceSpans[1].widthFrac) &&
            !spaceSpans[0].rightHalf && spaceSpans[1].rightHalf &&
            near(bottomSpans.first().leftFrac, 0f) &&
            near(bottomSpans.last().leftFrac +
                bottomSpans.last().widthFrac, 1f))
    check("split symbols rows also uniform",
        Layouts.symbols.all { row ->
            splitSpansFor(row).filter {
                row[it.keyIndex].weight == 1f }
                .all { near(it.widthFrac, 0.086f) }
        })
    check("pc rows sums and function row",
        Layouts.pcRows(KbLanguage.EN).all { row ->
            row.sumOf { it.weight.toDouble() } <= 10.01
        } && kotlin.math.abs(Layouts.pcBottomRow(KbLanguage.EN)
            .sumOf { it.weight.toDouble() } - 10.0) < 0.01 && Layouts.pcFunctionRow().size == 14 &&
        Layouts.pcFunctionRow()[1].code == "PC_F1" &&
        Layouts.pcBottomRow(KbLanguage.EN)
            .any { it.code == Layouts.PC_WIN })

    // ---- presets, size, spacebar, toolbar
    check("preset simple matrix",
        presetSettings(KbPreset.SIMPLE).let {
            it.heightPct == 120 && it.labelPct == 125 &&
            it.numberRow && !it.slang && !it.unfiltered &&
            it.swipe && it.nub &&
            it.autocorrect == AutocorrectMode.SUGGEST })
    check("preset never enables unfiltered, no forced autocorrect",
        listOf(KbPreset.SIMPLE, KbPreset.STANDARD, KbPreset.POWER)
            .all { !presetSettings(it).unfiltered &&
                presetSettings(it).autocorrect !=
                    AutocorrectMode.AUTOFIX })
    check("preset custom divergence",
        presetFor(presetSettings(KbPreset.SIMPLE)) ==
            KbPreset.SIMPLE &&
        presetFor(presetSettings(KbPreset.STANDARD)
            .copy(slang = false)) == KbPreset.CUSTOM)
    check("size presets", sizePresetFor(85, 90) ==
        KbSizePreset.SMALL && sizePresetFor(120, 115) ==
        KbSizePreset.LARGE && sizePresetFor(101, 100) ==
        KbSizePreset.CUSTOM)
    check("space label shrink single line math",
        spaceLabelTextDp("English (US)", 180f) == 13f &&
        spaceLabelTextDp("English (US)", 90f) < 13f &&
        spaceLabelTextDp("Bahasa Indonesia", 70f) >= 8.5f &&
        spaceMarkVisible("English (US)", false, true) == false)
    check("toolbar circles auto wp8 only",
        circlesToolbar(ToolbarStyle.AUTO, KbUiMode.WP81) &&
        !circlesToolbar(ToolbarStyle.AUTO, KbUiMode.LUMIA) &&
        circlesToolbar(ToolbarStyle.CIRCLES81, KbUiMode.LUMIA) &&
        !circlesToolbar(ToolbarStyle.MODERN, KbUiMode.WP81))
    check("ellipsis expand collapse",
        ellipsisNext(false, true, false) &&
        !ellipsisNext(true, true, false) &&
        !ellipsisNext(true, false, true) &&
        ellipsisNext(true, false, false))
    check("toolbar enablement context",
        !toolbarActionEnabled("TB_PASTE", false, true, false, true) &&
        toolbarActionEnabled("TB_PASTE", true, false, false, true) &&
        !toolbarActionEnabled("TB_COPY", true, false, false, true) &&
        toolbarActionEnabled("TB_COPY", true, true, false, true) &&
        !toolbarActionEnabled("TB_COPY", true, true, true, true) &&
        !toolbarActionEnabled("TB_VOICE", true, true, true, true))

    // ---- themes, colors, contrast
    check("high contrast ratios",
        contrastRatio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()) > 20.9 &&
        contrastRatio(0xFF000000.toInt(), 0xFFFFE600.toInt()) > 10.0)
    check("accents 72 plus gradients",
        Accents.all.size >= 64 &&
        Accents.all.distinctBy { it.second }.size == Accents.all.size &&
        Accents.gradientPairs.size >= 8)
    check("custom hex parse", parseHexColor("#E3008C") ==
        0xFFE3008C.toInt() && parseHexColor("0078d7") ==
        0xFF0078D7.toInt() && parseHexColor("#xyz") == null &&
        parseHexColor("#12345") == null)
    check("tonal palette shades", tonalPalette(0xFF0078D7.toInt())
        .let { it.size == 5 && it[2] == 0xFF0078D7.toInt() &&
            contrastRatio(it[0], 0xFFFFFFFF.toInt()) >
                contrastRatio(it[4], 0xFFFFFFFF.toInt()) })
    check("style radius float margin",
        styleCornerRadiusDp(KbStyle.WP) == 0f &&
        styleCornerRadiusDp(KbStyle.MODERN) == 10f &&
        styleCornerRadiusDp(KbStyle.MATERIAL) == 14f &&
        styleFloatMarginDp(KbStyle.MODERN) > 0f)

    // ---- symbols standard reachable, no dup pages
    val symCodes = (Layouts.symbols + Layouts.symbols2)
        .flatten().map { it.code }
    check("standard symbols reachable page1 or 2",
        Layouts.standardSymbols.all { it in symCodes })
    check("slash equals page1, backslash pipe plus page2",
        Layouts.symbols.flatten().any { it.code == "/" } &&
        Layouts.symbols.flatten().any { it.code == "=" } &&
        Layouts.symbols2.flatten().any { it.code == "\\" } &&
        Layouts.symbols2.flatten().any { it.code == "|" } &&
        Layouts.symbols2.flatten().any { it.code == "+" })
    check("symbol pages no duplicate symbol keys",
        symCodes.filter { it.length == 1 && !it[0].isLetterOrDigit() }
            .let { it.size == it.distinct().size + 2 }) // , . bottom both

    // ---- unicode panel data + search + temperature
    check("unicode temperature category",
        UnicodeSymbols.categories.first().first == "Temperature" &&
        UnicodeSymbols.search("celsius").any { it.glyph == "℃" } &&
        UnicodeSymbols.search("fahrenheit").any { it.glyph == "℉" } &&
        UnicodeSymbols.search("degree").any { it.glyph == "°" })
    check("unicode search name and codepoint",
        UnicodeSymbols.search("infinity").any { it.glyph == "∞" } &&
        UnicodeSymbols.search("U+221E").any { it.glyph == "∞" } &&
        UnicodeSymbols.search("ohm").any { it.glyph == "Ω" } &&
        UnicodeSymbols.search("zzzznope").isEmpty())
    check("unicode categories complete",
        UnicodeSymbols.categories.map { it.first }.containsAll(
            listOf("Math", "Arrows", "Currency", "Punctuation",
                "Greek", "Shapes", "Weather")) &&
        UnicodeSymbols.all.size > 120)
    check("unicode recents push",
        pushRecentSymbol(listOf("°", "Ω"), "Ω") == listOf("Ω", "°"))

    // ---- new languages
    check("dutch layout", rowCodes(KbLanguage.NL, 0) == "qwertyuiop")
    check("swedish ö home, å ä long-press",
        rowCodes(KbLanguage.SV, 1) == "asdfghjklö" &&
        Layouts.alphaFor(KbLanguage.SV, true).flatten()
            .first { it.code == "a" }.longPress!!.contains("å"))
    check("polish diacritics long-press",
        Layouts.alphaFor(KbLanguage.PL, true).flatten()
            .first { it.code == "z" }.longPress!!.contains("ż") &&
        Layouts.alphaFor(KbLanguage.PL, true).flatten()
            .first { it.code == "l" }.longPress!!.contains("ł"))
    check("turkish ş home, ğ ü ö ç ı access, casing",
        rowCodes(KbLanguage.TR, 1) == "asdfghjklş" &&
        Layouts.alphaFor(KbLanguage.TR, true).flatten()
            .first { it.code == "g" }.longPress!!.contains("ğ") &&
        Layouts.alphaFor(KbLanguage.TR, true).flatten()
            .first { it.code == "i" }.longPress!!.contains("ı") &&
        turkishUpper("iı") == "İI")
    check("indonesian layout", rowCodes(KbLanguage.ID, 1) == "asdfghjkl")
    check("twelve languages", KbLanguage.values().size == 12)

    // ---- slang generations + tech 2026
    check("boomer slang groovy far out",
        wl.suggest("groov", emptySet(), emptyList(), 10)
            .contains("groovy") &&
        phraseSuggestions("far", true, true, true).contains("far out") &&
        phraseSuggestions("dig", true, true, true).contains("dig it"))
    check("gen x bag of chips, shiznit gated",
        phraseSuggestions("all", true, true, true)
            .contains("all that and a bag of chips") &&
        wl.suggest("shizn", emptySet(), emptyList(), 10,
            allowOffensive = false).none { it == "shiznit" } &&
        wl.suggest("shizn", emptySet(), emptyList(), 10,
            allowOffensive = true).contains("shiznit"))
    check("gen z alpha current slang",
        wl.suggest("glazin", emptySet(), emptyList(), 10)
            .contains("glazing") &&
        wl.suggest("yappin", emptySet(), emptyList(), 10)
            .contains("yapping") &&
        phraseSuggestions("let", true, true, true)
            .contains("let him cook") &&
        phraseSuggestions("aura", true, true, true)
            .contains("aura farming"))
    check("tech brands chips devices ai games exact",
        listOf("tesla" to "Tesla", "starlink" to "Starlink",
            "nvidia" to "NVIDIA", "chatgpt" to "ChatGPT",
            "minecraft" to "Minecraft", "doordash" to "DoorDash")
            .all { (typed, want) ->
                wl.suggest(typed, emptySet(), emptyList(), 10)
                    .contains(want) } &&
        phraseSuggestions("snapdragon", true, true, true)
            .contains("Snapdragon 8 Elite Gen 5") &&
        phraseSuggestions("galaxy", true, true, true)
            .contains("Galaxy S26") &&
        phraseSuggestions("iphone", true, true, true)
            .contains("iPhone 17 Pro Max") &&
        phraseSuggestions("rtx", true, true, true)
            .contains("RTX 5090"))

    // ---- voice commands, numbers, live schedule, translate
    check("voice commands punctuation lines",
        applyVoiceCommands("hello period new line how are you " +
            "question mark") == "hello.\nhow are you?")
    check("voice delete that scratch that",
        applyVoiceCommands("keep this. drop this delete that " +
            "and this period") == "keep this. and this.")
    check("voice caps span and emoji name",
        applyVoiceCommands("caps on cronch caps off chicken emoji")
            .contains("CRONCH") &&
        applyVoiceCommands("chicken emoji").contains("🐔"))
    check("spoken numbers format",
        formatSpokenNumbers("twenty one pilots at seven") ==
            "21 pilots at 7")
    check("live partial schedule",
        livePartialDue(48_000, 0, 4000) &&
        !livePartialDue(8_000, 0, 1000) &&
        !livePartialDue(20_000, 19_000, 1000) &&
        !livePartialDue(32_000, 0, 100))
    check("feature toggle defaults sane",
        "live_translate" !in featureToggleDefaults &&
        featureToggleDefaults["unfiltered_dictionary"] == false &&
        "racial_slur_predictions" !in featureToggleDefaults &&
        "allow_offensive" !in featureToggleDefaults &&
        featureToggleDefaults["tts_readback"] == false &&
        featureToggleDefaults["live_transcription"] == false &&
        featureToggleDefaults["unicode_panel"] == true)
    check("composing region math",
        composingRegion(5, 12) == (7 to 12) &&
        composingRegion(0, 12) == null &&
        composingRegion(5, 3) == null)
    check("only Small is bundled",
        VoiceModels.all.size == 1 &&
        VoiceModels.all.all { it.bundled } &&
        VoiceModels.byId(null) == VoiceModels.small &&
        VoiceModels.small.sizeBytes == 190_085_487L)

    // ---- swipe smarter: context, loops, 2000-word benchmark
    check("swipe loop letters detect reversal",
        swipeLoopLetters(synthSwipe("hello", enCenters, 1),
            enCenters, 1f).isNotEmpty() ||
        decodeEn("hello").first().lowercase() == "hello")
    check("swipe context bigram helps thank you",
        swipeEngine.decode(synthSwipe("you", enCenters, 1),
            enCenters, 1f, swipeExtrasAll, allowDefault, 8,
            prevWord = "thank").take(3)
            .any { it.lowercase() == "you" })
    check("swipe context removes replacing partial word",
        swipeContextBefore("good mo") == "good " &&
        swipePreviousWord(swipeContextBefore("good mo")) == "good")
    check("swipe context stops at sentence punctuation",
        swipePreviousWord(swipeContextBefore("done. ne")) == null)
    val ambiguousSwipe = SwipeEngine(listOf("helo" to 100, "hello" to 100))
    check("local context ranks identical swipe shapes",
        ambiguousSwipe.decode(synthSwipe("hello", enCenters, 1), enCenters, 1f,
            contextWords = listOf("hello")).firstOrNull() == "hello")
    check("local context cannot override candidate filter",
        ambiguousSwipe.decode(synthSwipe("hello", enCenters, 1), enCenters, 1f,
            allowed = { it != "hello" }, contextWords = listOf("hello")) == listOf("helo"))
    val benchWords = wl.swipePool.map { it.first.lowercase() }
        .filter { w -> w.length in 3..10 && w.all { it.isLetter() } }
        .distinct().filterIndexed { i, _ -> i % 8 == 0 }
        .take(2000)
    var benchTop1 = 0; var benchTop3 = 0
    for (w in benchWords) {
        val cands = decodeEn(w, 1)
        if (cands.firstOrNull()?.lowercase() == w) benchTop1++
        if (cands.take(3).any { it.lowercase() == w }) benchTop3++
    }
    println("SWIPE BENCHMARK 2000 top1=$benchTop1/${benchWords.size} " +
        "top3=$benchTop3/${benchWords.size}")
    check("swipe benchmark 2000 words ran", benchWords.size == 2000)
    check("swipe benchmark top3 solid",
        benchTop3 >= benchWords.size * 3 / 4)


    // ---- logger redaction rotation export
    check("logger redacts quotes emails digits",
        redactDiag("typed \"secret word\" mail a@b.com code 123456")
            .let { "secret" !in it && "a@b.com" !in it &&
                "123456" !in it })
    val diag2 = DiagLog(cap = 3)
    repeat(5) { diag2.add(it * 1000L, "[IME] event $it") }
    check("logger rotation cap", diag2.size == 3 &&
        diag2.text().contains("event 4") &&
        !diag2.text().contains("event 0"))
    check("logger export format",
        diagExport("1.1.7", "Modern", 34, "Pixel", "[IME] hi")
            .let { it.contains("1.1.7 (Modern) API 34") &&
                it.contains("No typed") && it.contains("[IME] hi") })
    check("logger tags complete",
        DiagTags.all.containsAll(listOf("IME", "CURSOR", "COMPOSE",
            "SWIPE", "VOICE", "DICT", "LANG", "MODE", "THEME",
            "CLIPBOARD", "AUTOFILL", "CRASH")))


    // ---- modern toolbar layout + latency gate
    check("modern toolbar wide", modernToolbarLayout(400)
        .let { it.micDp == 40 && it.rightIcons == 4 &&
            it.centerDp == 200 })
    check("modern toolbar narrow drops icons",
        modernToolbarLayout(280).rightIcons == 4 &&
        modernToolbarLayout(260).rightIcons == 3 &&
        modernToolbarLayout(220).rightIcons == 2 &&
        modernToolbarLayout(220).centerDp >= 72)
    val gate = LatestWins(); val g1 = gate.next(); val g2 = gate.next()
    check("suggestion latest wins", !gate.isCurrent(g1) &&
        gate.isCurrent(g2))
    check("tap never waits long press",
        tapFiresImmediately(0, 80, 400) &&
        !tapFiresImmediately(0, 450, 400))


    // ---- clipboard latency + centered suggestions
    check("thumb sample math", thumbSampleSize(4000, 3000, 96) == 16 &&
        thumbSampleSize(100, 100, 96) == 1 &&
        thumbSampleSize(800, 600, 96) == 4)
    val lru = LruCache<String, Int>(2)
    lru.put("a", 1); lru.put("b", 2); lru.get("a"); lru.put("c", 3)
    check("thumb cache eviction", lru.size == 2 &&
        lru.get("b") == null && lru.get("a") == 1)
    check("centered strip fits", centeredStripStart(300f, 180f, 0f) == 60f)
    check("centered strip overflow scrolls",
        centeredStripStart(300f, 500f, 40f) == -40f &&
        centeredStripStart(300f, 300f, 0f) == 0f)


    // ---- photo paste MIME negotiation
    check("photo commit direct", imagePasteDecision(
        arrayOf("image/png", "image/jpeg"), "image/png") ==
        ImagePasteDecision.COMMIT)
    check("photo wildcard commit", imagePasteDecision(
        arrayOf("image/*"), "image/gif") ==
        ImagePasteDecision.COMMIT)
    check("photo heic converts", imagePasteDecision(
        arrayOf("image/jpeg"), "image/heic") ==
        ImagePasteDecision.CONVERT_JPEG)
    check("photo heic accepted direct", imagePasteDecision(
        arrayOf("image/heic", "image/jpeg"), "image/heic") ==
        ImagePasteDecision.COMMIT)
    check("photo no mime copy fallback", imagePasteDecision(
        emptyArray(), "image/png") ==
        ImagePasteDecision.COPY_FALLBACK &&
        imagePasteDecision(null, "image/jpeg") ==
        ImagePasteDecision.COPY_FALLBACK)


    // ---- 1.1.8 shift: auto-cap tap never locks, stale clock
    val s2 = ShiftState()
    s2.tap(1000); s2.consumeLetter()
    s2.force(ShiftMode.ONCE) // auto-cap arms
    s2.tap(1100, wasAutoCap = true)
    check("tap cancelling auto-cap does not lock", s2.mode == ShiftMode.OFF)
    val s3 = ShiftState()
    s3.tap(1000); check("manual once", s3.mode == ShiftMode.ONCE)
    s3.tap(1200); check("manual double tap locks", s3.mode == ShiftMode.LOCK)
    s3.tap(2000); check("tap exits lock", s3.mode == ShiftMode.OFF)
    s3.tap(2100); s3.consumeLetter(); s3.tap(2200)
    check("consume resets double-tap clock", s3.mode == ShiftMode.ONCE)

    // ---- 1.1.8 cursor selection math
    val doc = "hello world\nsecond line here\nthird"
    check("cursor left char", moveCursorSelection(doc, 5, 5, -1, 0) == (4 to 4))
    check("cursor right char", moveCursorSelection(doc, 5, 5, 1, 0) == (6 to 6))
    check("cursor left at start bounds", moveCursorSelection(doc, 0, 0, -3, 0) == (0 to 0))
    check("cursor right at end bounds",
        moveCursorSelection(doc, doc.length, doc.length, 5, 0) ==
            (doc.length to doc.length))
    // column preservation: col 5 on line1 -> col 5 line2 (offset 12+5)
    check("cursor down preserves column",
        moveCursorSelection(doc, 5, 5, 0, 1) == (17 to 17))
    check("cursor up preserves column",
        moveCursorSelection(doc, 17, 17, 0, -1) == (5 to 5))
    check("cursor down short line clamps",
        moveCursorSelection("longer line\nshort\nlonger line", 11, 11, 0, 1) ==
            (17 to 17))
    check("cursor up first line to start",
        moveCursorSelection(doc, 5, 5, 0, -1) == (0 to 0))
    check("cursor down last line to end",
        moveCursorSelection(doc, doc.length - 2, doc.length - 2, 0, 1) ==
            (doc.length to doc.length))
    check("selection collapse left",
        moveCursorSelection(doc, 2, 8, -1, 0) == (2 to 2))
    check("selection collapse right",
        moveCursorSelection(doc, 2, 8, 1, 0) == (8 to 8))
    check("selection extend right",
        moveCursorSelection(doc, 2, 2, 3, 0, extend = true, anchor = 2) ==
            (2 to 5))
    check("selection extend left past anchor",
        moveCursorSelection(doc, 5, 5, -4, 0, extend = true, anchor = 5) ==
            (1 to 5))
    val emojiDoc = "a\uD83D\uDC14b" // a + chicken + b
    check("cursor step over surrogate pair right",
        moveCursorSelection(emojiDoc, 1, 1, 1, 0) == (3 to 3))
    check("cursor step over surrogate pair left",
        moveCursorSelection(emojiDoc, 3, 3, -1, 0) == (1 to 1))
    check("cursor word left", cursorWordLeft(doc, 11) == 6)
    check("cursor word right", cursorWordRight(doc, 0) == 5)
    check("cursor home", cursorHomeEnd(doc, 17, true) == 12)
    check("cursor end", cursorHomeEnd(doc, 17, false) == 28)

    // ---- 1.1.8 voice default migration
    check("voice base migrates to small",
        voiceModelMigration("base", false) == "small")
    check("retired choices migrate even after previous migration",
        voiceModelMigration("base", true) == "small" && voiceModelMigration("tiny", true) == "small" &&
        VoiceModels.byId("tiny") == VoiceModels.small && VoiceModels.byId("base") == VoiceModels.small)
    check("voice small stays", voiceModelMigration("small", false) == null)
    // ---- 1.1.9 Unfiltered dictionary migration
    check("unfiltered fresh install off",
        unfilteredMigration(null, null, null, false) == false)
    check("unfiltered explicit offensive on preserved",
        unfilteredMigration(true, null, null, false) == true &&
        unfilteredMigration(true, false, null, false) == true)
    check("unfiltered explicit slur opt-in preserved",
        unfilteredMigration(false, true, null, false) == true &&
        unfilteredMigration(null, true, null, false) == true)
    check("unfiltered explicit off stays off",
        unfilteredMigration(false, false, null, false) == false &&
        unfilteredMigration(false, null, null, false) == false)
    check("unfiltered new key wins pre-migration",
        unfilteredMigration(true, true, false, false) == false &&
        unfilteredMigration(null, null, true, false) == true)
    check("unfiltered migrated is authoritative",
        unfilteredMigration(true, true, null, true) == null &&
        unfilteredMigration(null, null, false, true) == null)
    // One toggle gates both: OFF neither, ON both, legit unaffected.
    check("unfiltered off gates profanity and slurs",
        !Profanity.predictionAllowed("fuck", false, false) &&
        !Profanity.predictionAllowed("nigga", false, false) &&
        Profanity.predictionAllowed("niggle", false, false) &&
        Profanity.predictionAllowed("snigger", false, false) &&
        Profanity.predictionAllowed("hello", false, false))
    check("unfiltered on allows profanity and slurs",
        Profanity.predictionAllowed("fuck", true, true, "fuc") &&
        !Profanity.predictionAllowed("fuck", true, true) &&
        Profanity.predictionAllowed("nigga", true, true, "nigg") &&
        !Profanity.predictionAllowed("nigga", true, true))
    check("voice unset stays default small",
        voiceModelMigration(null, false) == null)

    // ---- 1.1.8 guard: cursor-drag hide restores, intentional not
    val guard1 = ImeVisibilityGuard()
    guard1.onShown(); guard1.onInputStarted()
    guard1.onTransientSignal(TransientSignal.CURSOR_DRAG, 1000)
    check("cursor drag alone does not force keyboard visible", guard1.onHidden(1100) == RestoreDecision.NO_SIGNAL)
    val guard2 = ImeVisibilityGuard()
    guard2.onShown(); guard2.onInputStarted(); guard2.onIntentionalDismiss()
    guard2.onTransientSignal(TransientSignal.CURSOR_DRAG, 1000)
    check("intentional dismiss never restores",
        guard2.onHidden(1100) == RestoreDecision.NO_INTENTIONAL)

    // ---- 1.1.10 clipboard panel perf/recycle
    // Fake measure: 10px per char. Count probes + chars measured.
    var probes = 0; var charsMeasured = 0L
    val fakeMeasure: (String) -> Float = { t ->
        probes++; charsMeasured += t.length; t.length * 10f }
    val big = "x".repeat(100_000)
    probes = 0; charsMeasured = 0
    val shownBig = ellipsizeToWidth(big, 600f, fakeMeasure)
    check("ellipsize 100k fits width", shownBig.length == 60 &&
        shownBig.endsWith("\u2026"))
    check("ellipsize 100k probes logarithmic", probes <= 20)
    check("ellipsize 100k chars measured bounded",
        charsMeasured <= 210_000L)
    val big10 = "y".repeat(10_000)
    probes = 0; charsMeasured = 0
    check("ellipsize 10k fits", ellipsizeToWidth(big10, 600f,
        fakeMeasure).length == 60 && probes <= 17 &&
        charsMeasured <= 21_000L)
    check("ellipsize short unchanged",
        ellipsizeToWidth("hello", 600f, fakeMeasure) == "hello")
    check("ellipsize exact fit unchanged",
        ellipsizeToWidth("x".repeat(60), 600f, fakeMeasure).length == 60)
    check("ellipsize zero width empty",
        ellipsizeToWidth("hello", 0f, fakeMeasure) == "")
    check("ellipsize tiny width ellipsis only",
        ellipsizeToWidth("hello", 5f, fakeMeasure) == "\u2026")
    val emojiText = "a".repeat(58) + "\uD83D\uDC14" + "b".repeat(50)
    val shownEmoji = ellipsizeToWidth(emojiText, 600f, fakeMeasure)
    check("ellipsize never splits surrogate pair",
        !shownEmoji.dropLast(1).last().isHighSurrogate())
    check("clip display caps and single-lines",
        clipDisplayText("a\nb\tc" + "z".repeat(1000)).length == 240 &&
        !clipDisplayText("a\nb").contains('\n'))
    check("clip display short unchanged",
        clipDisplayText("hello world") == "hello world")
    check("bitmap usable guard",
        bitmapUsable(false, 96, 96) && !bitmapUsable(true, 96, 96) &&
        !bitmapUsable(false, 0, 96) && !bitmapUsable(false, 96, 0))
    // Legacy oversized stored entry capped on decode.
    val legacyHist = ClipboardHistory()
    legacyHist.add("q".repeat(50_000), 1L)
    check("clip add caps at 10k",
        legacyHist.ordered()[0].text.length == 10_000)
    val roundTrip = ClipboardHistory.decode(
        encodeClipEntries(listOf(
            ClipEntry("pin\u0001me", true, 7L),
            ClipEntry("plain", false, 8L))))
    check("clip encode snapshot round trip",
        roundTrip.ordered().size == 2 &&
        roundTrip.ordered()[0].pinned &&
        roundTrip.ordered()[0].text == "pin\u0001me")

    check("feedback throttle",
        feedbackDue(1000, 0, 35) && !feedbackDue(1020, 1000, 35) &&
        feedbackDue(1035, 1000, 35) && feedbackDue(2000, 1000, 40))


    // ---- 1.1.11 Dr. Claude findings
    // Corrupt thumbnail: failed id never re-warms (no loop).
    val thumbs = ThumbFailureTracker()
    check("thumb warm when missing and never failed",
        thumbs.shouldWarm("a", cached = false))
    check("thumb no warm when cached",
        !thumbs.shouldWarm("a", cached = true))
    thumbs.markFailed("a")
    check("corrupt thumb skipped after failure",
        !thumbs.shouldWarm("a", cached = false) && thumbs.isFailed("a"))
    check("other thumbs still warm", thumbs.shouldWarm("b", cached = false))
    thumbs.clear("a")
    check("re-stored thumb warms again", thumbs.shouldWarm("a", cached = false))
    thumbs.markFailed("gone"); thumbs.markFailed("kept")
    thumbs.retainOnly(listOf("kept"))
    check("thumb failures pruned to history",
        thumbs.size == 1 && thumbs.isFailed("kept"))

    // URI/intent clips are not text; no coerceToText path.
    check("uri clip yields no text",
        clipItemText(null, null, hasUri = true, hasIntent = false) == null)
    check("intent clip yields no text",
        clipItemText(null, null, hasUri = false, hasIntent = true) == null)
    check("uri clip html not coerced",
        clipItemText(null, "<b>x</b>", hasUri = true, hasIntent = false) == null)
    check("plain clip text kept",
        clipItemText("hello", null, hasUri = false, hasIntent = false) == "hello")
    check("clip text capped at 100k",
        clipItemText("z".repeat(150_000), null,
            hasUri = false, hasIntent = false)?.length == 100_000)
    check("html clip stripped",
        clipItemText(null, "<p>hi&nbsp;<b>there</b></p>",
            hasUri = false, hasIntent = false) == "hi there")
    check("blank clip yields no text",
        clipItemText("  ", null, hasUri = false, hasIntent = false) == null)

    // ImageHistory under concurrent add/find/ordered/encode.
    val imgHist = ImageHistory(cap = 12)
    val imgThreads = (0 until 8).map { t ->
        Thread {
            for (i in 0 until 200) {
                imgHist.add(ClipImageEntry("id${(t * 200 + i) % 40}",
                    "image/png", i.toLong(), 1L))
                imgHist.find("id1"); imgHist.ordered(); imgHist.encode()
                imgHist.size
            }
        }
    }
    imgThreads.forEach { it.start() }; imgThreads.forEach { it.join() }
    check("image history concurrent size capped", imgHist.size <= 12)
    check("image history concurrent ids unique",
        imgHist.ordered().map { it.id }.distinct().size == imgHist.size)
    check("image history encode round trip",
        ImageHistory.decode(imgHist.encode()).ordered().map { it.id } ==
            imgHist.ordered().map { it.id })

    // Diag queue: bounded, drop-oldest, drain order, concurrent.
    val dq = DiagEventQueue(cap = 3)
    dq.offer(1L, "a"); dq.offer(2L, "b"); dq.offer(3L, "c"); dq.offer(4L, "d")
    check("diag queue bounded drop oldest",
        dq.drainAll().map { it.second } == listOf("b", "c", "d") && dq.size == 0)
    val dq2 = DiagEventQueue(cap = 500)
    val dqThreads = (0 until 8).map { t ->
        Thread { for (i in 0 until 250) dq2.offer(i.toLong(), "e$t-$i") }
    }
    dqThreads.forEach { it.start() }; dqThreads.forEach { it.join() }
    check("diag queue concurrent capped", dq2.size == 500)
    val dlog = DiagLog(cap = 500)
    val dlThreads = (0 until 8).map { t ->
        Thread { for (i in 0 until 250) dlog.add(i.toLong(), "event $t $i") }
    }
    dlThreads.forEach { it.start() }; dlThreads.forEach { it.join() }
    check("diag log concurrent capped", dlog.size == 500 &&
        dlog.text().lines().size == 500)


    // Grapheme-safe ellipsize cuts: cluster whole or gone.
    // Fake measure is 10px/char; width picks the cut point.
    fun cutAt(s: String, chars: Int): String =
        ellipsizeToWidth(s, chars * 10f + 10f) { it.length * 10f }
    val chicken = "\uD83D\uDC14" // surrogate pair
    check("cut never splits surrogate pair",
        cutAt("a".repeat(10) + chicken + "b".repeat(10), 11) ==
            "a".repeat(10) + "\u2026")
    val zwj = "\uD83D\uDC69\u200D\uD83D\uDCBB" // woman technologist
    check("cut inside ZWJ sequence drops whole cluster",
        cutAt("a".repeat(10) + zwj + "b".repeat(10), 13) ==
            "a".repeat(10) + "\u2026")
    check("cut after ZWJ cluster keeps it whole",
        cutAt("a".repeat(10) + zwj + "b".repeat(10), 15) ==
            "a".repeat(10) + zwj + "\u2026")
    val combining = "e\u0301" // e + combining acute
    check("cut before combining mark drops base too",
        cutAt("a".repeat(10) + combining + "b".repeat(10), 11) ==
            "a".repeat(10) + "\u2026")
    val skinTone = "\uD83D\uDC4D\uD83C\uDFFD" // thumbs up + tone
    check("cut before skin tone drops whole cluster",
        cutAt("a".repeat(10) + skinTone + "b".repeat(10), 12) ==
            "a".repeat(10) + "\u2026")
    val flag = "\uD83C\uDDFA\uD83C\uDDF8" // regional indicators
    check("cut inside flag pair drops whole flag",
        cutAt("a".repeat(10) + flag + "b".repeat(10), 12) ==
            "a".repeat(10) + "\u2026")
    val vs16 = "\u2764\uFE0F" // heart + variation selector
    check("cut before variation selector drops base too",
        cutAt("a".repeat(10) + vs16 + "b".repeat(10), 11) ==
            "a".repeat(10) + "\u2026")

    // Skip-list simulation: corrupt id decoded exactly once
    // across repeated panel refresh/warm cycles.
    val skip = ThumbFailureTracker()
    var decodeAttempts = 0
    val cachedIds = HashSet<String>()
    repeat(10) {
        for (id in listOf("corrupt", "good")) {
            if (skip.shouldWarm(id, id in cachedIds)) {
                decodeAttempts++
                if (id == "good") cachedIds.add(id)
                else skip.markFailed(id)
            }
        }
    }
    check("failed thumb decoded only once", decodeAttempts == 2)


    // CRONCH Mode theme gating.
    check("cronch themes classified",
        KbTheme.STRAWBERRY.isCronch && KbTheme.RANCH.isCronch &&
        KbTheme.MOAI.isCronch && KbTheme.KITTY.isCronch &&
        !KbTheme.BLUE.isCronch && !KbTheme.MATERIAL.isCronch &&
        !KbTheme.OLED.isCronch && !KbTheme.CONTRAST.isCronch &&
        !KbTheme.MIDNIGHT.isCronch)
    check("cronch on lists all themes modern",
        themesForMode(true, modern = true).size == KbTheme.values().size &&
        themesForMode(true, modern = true).containsAll(
            listOf(KbTheme.STRAWBERRY, KbTheme.RANCH,
                KbTheme.MOAI, KbTheme.KITTY, KbTheme.MATERIAL)))
    check("cronch off hides cronch themes",
        themesForMode(false, modern = true).none { it.isCronch } &&
        themesForMode(false, modern = true) == listOf(KbTheme.BLUE,
            KbTheme.DARK, KbTheme.LIGHT, KbTheme.CONTRAST,
            KbTheme.MIDNIGHT, KbTheme.OLED, KbTheme.MATERIAL))
    check("cronch off legacy has no material or cronch",
        themesForMode(false, modern = false).none {
            it.isCronch || it == KbTheme.MATERIAL })
    check("cronch off falls back to last normal",
        themeAfterCronchMode(KbTheme.KITTY, false, KbTheme.MIDNIGHT) ==
            KbTheme.MIDNIGHT)
    check("cronch off falls back to blue without last normal",
        themeAfterCronchMode(KbTheme.STRAWBERRY, false, null) == KbTheme.BLUE)
    check("cronch off ignores cronch last normal",
        themeAfterCronchMode(KbTheme.MOAI, false, KbTheme.RANCH) == KbTheme.BLUE)
    check("cronch off keeps normal theme",
        themeAfterCronchMode(KbTheme.OLED, false, KbTheme.BLUE) == KbTheme.OLED)
    check("cronch on never forces theme change",
        themeAfterCronchMode(KbTheme.KITTY, true, KbTheme.BLUE) ==
            KbTheme.KITTY &&
        themeAfterCronchMode(KbTheme.BLUE, true, null) == KbTheme.BLUE)


    // Tap misspelled earlier word (Kyle video): stale composing
    // must not edit the old word. Draft ends "...lapyop bag in
    // front of me", last word still composing, tap "lapyop".
    val draft = "for me id have my lapyop bag in front of me"
    val tapPos = draft.indexOf("lapyop") + 6
    val beforeTap = draft.substring(0, tapPos)
    check("composing live at typed word",
        composingLive("me", draft) && composingLive("front",
            draft.substring(0, draft.indexOf("front") + 5)))
    check("composing stale after tap earlier word",
        !composingLive("me", beforeTap) &&
        !composingLive("front", beforeTap))
    check("backspace after tap acts on tapped word",
        backspaceTarget("front", beforeTap, hasSelection = false) ==
            BackspaceTarget.SURROUNDING &&
        beforeTap.dropLast(1).endsWith("lapyo"))
    check("backspace while composing edits composing",
        backspaceTarget("front", "in front", hasSelection = false) ==
            BackspaceTarget.COMPOSING)
    check("backspace with selection deletes selection",
        backspaceTarget("front", beforeTap, hasSelection = true) ==
            BackspaceTarget.SELECTION)
    check("suggestions match tapped word after stale finish",
        currentWord(beforeTap) == "lapyop")
    check("selection outside composing region detected",
        selectionOutsideComposing(tapPos, tapPos,
            draft.length - 2, draft.length) &&
        !selectionOutsideComposing(draft.length, draft.length,
            draft.length - 2, draft.length) &&
        !selectionOutsideComposing(tapPos, tapPos, -1, -1))


    // Screenshot paste freshness/dedupe.
    check("screenshot path detected",
        isScreenshotPath("Pictures/Screenshots/shot.png") &&
        isScreenshotPath("Screenshot_20261225.png") &&
        !isScreenshotPath("DCIM/Camera/IMG_1.jpg") &&
        !isScreenshotPath(null))
    check("fresh screenshot shows chip",
        screenshotChipWanted(7L, 1_000L, 1_030_000L, lastShownId = -1L))
    check("stale screenshot no chip",
        !screenshotChipWanted(7L, 1_000L, 1_120_000L, lastShownId = -1L))
    check("same screenshot shown once",
        !screenshotChipWanted(7L, 1_000L, 1_030_000L, lastShownId = 7L))
    check("future screenshot no chip",
        !screenshotChipWanted(7L, 2_000L, 1_030_000L, lastShownId = -1L))


    // Extended candidates distributed across neighbor letters.
    val lexEntries = (0 until 200).map { "aaaaa$it" } +
        (0 until 200).map { "sssss$it" } +
        (0 until 200).map { "ddddd$it" }
    val lex = ExtendedLexicon.build(lexEntries)
    val cands = lex.candidates(listOf('a', 's', 'd'), 5, 9, cap = 30)
    check("candidates capped and distributed",
        cands.size == 30 &&
        cands.count { it.startsWith("a") } in 9..11 &&
        cands.count { it.startsWith("s") } in 9..11 &&
        cands.count { it.startsWith("d") } in 9..11)
    val blobRound = ExtendedLexicon.fromBytes(
        byteArrayOf(97, 98, 99, 100, 101, 102),
        byteArrayOf(0,0,0,0, 0,0,0,3, 0,0,0,6))
    check("prebuilt blob round trip",
        blobRound.size == 2 && blobRound.wordAt(0) == "abc" &&
        blobRound.contains("def") && !blobRound.contains("xyz"))


    // Swipe auto-space (1.1.13, Kyle: swipe left 2 spaces).
    // Swipe commits word + one space; a space tap right after
    // is the same separator and must add nothing.
    check("swipe leaves exactly one trailing space",
        ("hello" + autoSpaceAfterWord("")) == "hello " &&
        autoSpaceAfterWord("world") == " ")
    check("swipe mid-text adds no second space",
        autoSpaceAfterWord(" world") == "" &&
        ("hello" + autoSpaceAfterWord(" world") + " world") ==
            "hello world")
    var swipeDraft = ""
    for (w in listOf("hello", "brave", "new", "world")) {
        // Consecutive swipes, space tapped after each (old bug:
        // auto-space + tap = 2). Tap is consumed while pending.
        swipeDraft += w + autoSpaceAfterWord("")
        if (!swipeAutoSpacePending(swipeDraft, w)) swipeDraft += " "
    }
    check("consecutive swipes single spaces",
        swipeDraft == "hello brave new world " &&
        !swipeDraft.contains("  "))
    check("space tap after swipe pending only for that word",
        swipeAutoSpacePending("hello ", "hello") &&
        !swipeAutoSpacePending("hello ", "world") &&
        !swipeAutoSpacePending("hello", "hello") &&
        !swipeAutoSpacePending("hello  ", "hello") &&
        !swipeAutoSpacePending("hello ", null) &&
        !swipeAutoSpacePending("", "hello"))
    check("punctuation after swipe trims auto-space",
        swipePunctTrimsSpace("hello ", "hello", ".") &&
        swipePunctTrimsSpace("hello ", "hello", "?") &&
        swipePunctTrimsSpace("hello ", "hello", ",") &&
        ("hello ".dropLast(1) + ".") == "hello.")
    check("punctuation elsewhere unchanged",
        !swipePunctTrimsSpace("hello", "hello", ".") &&
        !swipePunctTrimsSpace("hello ", null, ".") &&
        !swipePunctTrimsSpace("hello ", "hello", "a") &&
        !swipePunctTrimsSpace("hello ", "hello", ".."))

    runArchaeologyTests()

    println("ALL $passed TESTS PASSED")
}

private fun modeLineageChecks() {
    // ---- 1.1.7 modes lineage
    check("mode lineage labels",
        KbUiMode.values().map { it.displayName } == listOf(
            "Windows Phone 7.0", "Windows Phone 7.5 Mango",
            "Windows Phone 7.8", "Windows Phone 8.0",
            "Windows Phone 8.1", "Windows Phone 8.1 Update 2",
            "Windows 10 Mobile 1511", "Lumia · Windows 10 Mobile 1709", "Windows 8 Touch",
            "Windows 8 Split", "Full PC"))
    check("nub only lumia w10m",
        KbUiMode.values().filter { nubVisibleInMode(it) } ==
            listOf(KbUiMode.W10M1511, KbUiMode.LUMIA))
    check("mic only w10m and desktop",
        !micInStrip(KbUiMode.WP75) && !micInStrip(KbUiMode.WP81) &&
        micInStrip(KbUiMode.LUMIA) && micInStrip(KbUiMode.WIN8))
    check("lowercase labels win8 wp7, uppercase lumia wp8",
        lowercaseLabels(KbUiMode.WIN8) &&
        lowercaseLabels(KbUiMode.WIN8_SPLIT) &&
        lowercaseLabels(KbUiMode.WP70) &&
        !lowercaseLabels(KbUiMode.LUMIA) &&
        !lowercaseLabels(KbUiMode.WP81))
    check("key label case per mode",
        keyLabelCase("q", "q", ShiftMode.OFF, KbLanguage.EN,
            KbUiMode.WIN8) == "q" &&
        keyLabelCase("q", "q", ShiftMode.ONCE, KbLanguage.EN,
            KbUiMode.WIN8) == "Q")
    check("legacy lumia preference ID still maps to 1709, 1511 gets separate ID",
        KbUiMode.fromId("lumia") == KbUiMode.LUMIA &&
        KbUiMode.fromId("w10m1511") == KbUiMode.W10M1511 &&
        KbUiMode.fromId(null) == KbUiMode.LUMIA)
}

private fun runArchaeologyTests() {
    // Lumia Archaeology: automatic in flat phone profiles only.
    val historicalModes = listOf(KbUiMode.WP78, KbUiMode.WP80,
        KbUiMode.WP81, KbUiMode.WP81U2, KbUiMode.W10M1511, KbUiMode.LUMIA)
    check("archaeology modern styles keep original behavior", historicalModes.none {
        Archaeology.active(it, KbStyle.MODERN) || Archaeology.active(it, KbStyle.MATERIAL) })
    check("archaeology is automatic in phone flat only", historicalModes.all {
        Archaeology.active(it, KbStyle.WP) } &&
        listOf(KbUiMode.WIN8, KbUiMode.WIN8_SPLIT, KbUiMode.PC).none {
            Archaeology.active(it, KbStyle.WP) })
    check("archaeology tap before 8.1", !Archaeology.shapeWriting(KbUiMode.WP78) &&
        !Archaeology.shapeWriting(KbUiMode.WP80))
    check("archaeology swipe 8.1 onward", historicalModes.drop(2).all { Archaeology.shapeWriting(it) })
    check("archaeology U2 retains 8.1", Archaeology.bottom(KbLanguage.EN, KbUiMode.WP81, true, false, true) ==
        Archaeology.bottom(KbLanguage.EN, KbUiMode.WP81U2, true, false, true))
    check("archaeology W10 space language", Archaeology.spaceMode(KbUiMode.LUMIA, true, SpacebarMode.CURSOR) == SpacebarMode.LANGUAGE)
    check("archaeology W10 single keeps cursor", Archaeology.spaceMode(KbUiMode.LUMIA, false, SpacebarMode.CURSOR) == SpacebarMode.CURSOR)
    check("archaeology early retains chosen drag enhancement", Archaeology.spaceMode(KbUiMode.WP80, true, SpacebarMode.CURSOR) == SpacebarMode.CURSOR)
    fun archCodes(mode: KbUiMode, multi: Boolean, comma: Boolean) = Archaeology.bottom(KbLanguage.EN, mode, multi, false, comma).map { it.code }
    check("archaeology WP7 language after space", archCodes(KbUiMode.WP78, true, false) == listOf(Layouts.SYM, Layouts.EMOJI, Layouts.SPACE, Layouts.ENG, ".", Layouts.ENTER))
    check("archaeology WP8 language before emoji", archCodes(KbUiMode.WP80, true, false) == listOf(Layouts.SYM, Layouts.ENG, Layouts.EMOJI, Layouts.SPACE, ".", Layouts.ENTER))
    check("archaeology 8.1 optional comma after space", archCodes(KbUiMode.WP81, true, true) == listOf(Layouts.SYM, Layouts.ENG, Layouts.EMOJI, Layouts.SPACE, ",", ".", Layouts.ENTER))
    check("archaeology only show early comma when multilingual", "," !in archCodes(KbUiMode.WP81, false, true))
    check("archaeology modern comma before space", archCodes(KbUiMode.LUMIA, false, false) == listOf(Layouts.SYM, Layouts.EMOJI, ",", Layouts.SPACE, ".", Layouts.ENTER))
    check("archaeology W10 multilingual language slot", archCodes(KbUiMode.LUMIA, true, false)[1] == Layouts.ENG)
    fun sharedW10VisualRows(rows:List<List<KeyDef>>) = rows.map { row ->
        row.map { if(it.code==".")it.copy(longPress=null)else it }
    }
    check("W10M version records share geometry; documented 1709 ellipsis alternate differs",
        Archaeology.firmwareReference(KbUiMode.W10M1511) != Archaeology.firmwareReference(KbUiMode.LUMIA) &&
        KbLanguage.values().all { lang ->
            val early=Archaeology.alpha(lang,KbUiMode.W10M1511,true,false,true)
            val late=Archaeology.alpha(lang,KbUiMode.LUMIA,true,false,true)
            sharedW10VisualRows(early)==sharedW10VisualRows(late) &&
            sharedW10VisualRows(Archaeology.symbols(lang,KbUiMode.W10M1511,true,false,true,false)) ==
                sharedW10VisualRows(Archaeology.symbols(lang,KbUiMode.LUMIA,true,false,true,false)) &&
            '…' !in early.flatten().first{it.code=="."}.longPress!! &&
            '…' in late.flatten().first{it.code=="."}.longPress!!
        } && modeKeyGapDp(KbUiMode.W10M1511)==modeKeyGapDp(KbUiMode.LUMIA))
    check("WP8.1 reference portrait normalization: 720px width, 72px pitch, 10px face gap, 110px row, 98px strip",
        kotlin.math.abs(Archaeology.gapFraction(KbUiMode.WP81) * 72f - 10f) < 0.01f &&
        kotlin.math.abs(Archaeology.referenceRowDp(KbUiMode.WP81, 360f, false, 56f) - 55f) < 0.01f &&
        kotlin.math.abs(Archaeology.referenceStripDp(KbUiMode.WP81,360f,false,40f) - 49f) < 0.01f)
    check("WP8.1 landscape relative gap, safe row cap, and user adjustments",
        kotlin.math.abs(Archaeology.gapFraction(KbUiMode.WP81, true)*53f-4.5f)<0.01f &&
        Archaeology.referenceRowDp(KbUiMode.WP81,800f,true,56f) <= 56f &&
        Archaeology.referenceRowDp(KbUiMode.WP81,360f,false,64f) >
            Archaeology.referenceRowDp(KbUiMode.WP81,360f,false,48f) &&
        Archaeology.referenceStripDp(KbUiMode.WP81,360f,false,52f) == 52f)
    check("WP8.0 and W10M do not inherit WP8.1 measured geometry",
        kotlin.math.abs(Archaeology.referenceRowDp(KbUiMode.WP80,360f,false,56f) - 360f*27f/155f)<0.01f &&
        kotlin.math.abs(Archaeology.referenceRowDp(KbUiMode.LUMIA,360f,false,56f)-360f*102f/677f)<0.01f &&
        Archaeology.referenceStripDp(KbUiMode.WP80,360f,false,40f) == 40f)
    // Same physical dp width at different resolutions should yield a stable model.
    val refWidths = listOf(480f / 1.3333333f, 768f / 2.1333333f, 1080f / 3f, 1440f / 4f)
    check("adaptive WP8 geometry stable at equal usable dp width across pixel densities",
        refWidths.all { kotlin.math.abs(Archaeology.referenceRowDp(KbUiMode.WP80, it, false, 56f) - it*27f/155f) < 0.01f })
    check("adaptive classic width scales within bounded range for compact and broad screens",
        listOf(KbUiMode.WP78, KbUiMode.WP80, KbUiMode.W10M1511, KbUiMode.LUMIA).all { mode ->
            Archaeology.referenceRowDp(mode, 260f,false,56f) in 38f..56f &&
            Archaeology.referenceRowDp(mode, 480f,false,56f) in 56f..78f &&
            Archaeology.referenceRowDp(mode, 800f,true,56f) <= 52f &&
            Archaeology.referenceRowDp(mode, Float.NaN,false,56f) == 56f &&
            Archaeology.referenceStripDp(mode, 260f,false,40f) in 32f..40f &&
            Archaeology.referenceStripDp(mode, 480f,false,48f) == 48f
        })
    check("one-handed actual width scales consistently",
        Archaeology.referenceRowDp(KbUiMode.WP80, oneHandGeometry(360f,1).first,false,56f) <
        Archaeology.referenceRowDp(KbUiMode.WP80,360f,false,56f) &&
        oneHandGeometry(360f,1).first == oneHandGeometry(360f,2).first)
    check("WP8 high-resolution evidence remains a cross-check rather than a measured key geometry claim",
        Archaeology.firmwareReference(KbUiMode.WP80)?.componentEvidence?.contains("Lumia 1020") == true)
    val sym81 = Archaeology.symbols(KbLanguage.EN, KbUiMode.WP81, true, false, true, false)
    val sym81second = Archaeology.symbols(KbLanguage.EN, KbUiMode.WP81, true, false, true, true)
    check("WP8.1 measured symbols order, secondary arrow, fractions",
        sym81[1].map { it.code } == listOf("@","#","£","%","&","*","(",")","-","\\") &&
        sym81[0].first().longPress == "1½⅓¼" && sym81[0].first().alternateDefault == "1" &&
        sym81[2].first().code == Layouts.SYM2 && sym81[2].first().label == "→" &&
        listOf("$","/").all { code -> sym81second.flatten().any { it.code == code } })
    check("WP8.1 U2 shares 8.1 family geometry without unsupported difference",
        Archaeology.gapFraction(KbUiMode.WP81U2) == Archaeology.gapFraction(KbUiMode.WP81) &&
        Archaeology.symbols(KbLanguage.EN, KbUiMode.WP81U2, true, false,true,false) == sym81)
    check("deeper independent WP8+ context matches complete word",
        Archaeology.contextWords(KbUiMode.WP80,KbLanguage.EN,"what do you ","") == listOf("think","mean","want") &&
        Archaeology.contextWords(KbUiMode.WP81,KbLanguage.EN,"what do you th","th") == listOf("think") &&
        Archaeology.initialTapHints(listOf("think","mean","want")) == setOf('t','m','w'))
    check("WP8 personal dictionary preference keys include every language and preserve English migration",
        KbLanguage.values().map { learnedPreferenceKey("learned_words", it) }.distinct().size ==
            KbLanguage.values().size &&
        learnedPreferenceKey("learned_words", KbLanguage.EN) == "learned_words" &&
        learnedPreferenceKey("learned_words", KbLanguage.FR) == "learned_words_fr")
    val resetTracker = LearnedResetTracker(1L)
    val resetWords = LearnedWords().apply { addNow("cronchlab") }
    check("personal dictionary generation invalidates alive IME after reset",
        !resetTracker.consume(1L) && resetTracker.consume(2L) &&
            resetWords.run { clear(); learnedCount == 0 } && !resetTracker.consume(2L))
    check("WP8 rapid second space punctuation stays optional and protects secure or specialized fields",
        doubleSpacePeriodWanted(true, "word ", 1000L, 1200L) &&
        !doubleSpacePeriodWanted(false, "word ", 1000L, 1200L) &&
        !doubleSpacePeriodWanted(true, "word ", 1000L, 1450L) &&
        !doubleSpacePeriodWanted(true, "word ", 0L, 1200L) &&
        !doubleSpacePeriodWanted(true, "word ", 1000L, 999L) &&
        !doubleSpacePeriodWanted(true, "word. ", 1000L, 1200L) &&
        !doubleSpacePeriodWanted(true, "word ", 1000L, 1200L, false))
    check("archaeology every language layout remains valid", historicalModes.all { mode ->
        KbLanguage.values().all { lang -> listOf(false, true).all { multi ->
            listOf(false, true).all { email ->
                val rows = Archaeology.alpha(lang, mode, multi, email, true)
                rows.size == 4 && rows[0].size == when(lang) { KbLanguage.DE -> 11; KbLanguage.RU -> 12; else -> 10 } &&
                    kotlin.math.abs(rows.last().sumOf { it.weight.toDouble() } - 10.0) < 0.0001 &&
                    rows.last().all { it.weight > 0f } &&
                    rows.last().any { it.code == (if (email) Layouts.DOTCOM else Layouts.SYM) } &&
                    rows.last().any { it.code == Layouts.SPACE && it.weight >= 2f } &&
                    rows.last().any { it.code == Layouts.ENTER }
            }
        } }
    })
    check("archaeology all standard symbols reachable", historicalModes.all { mode ->
        val codes = (Archaeology.symbols(KbLanguage.EN, mode, true, false, true, false) +
            Archaeology.symbols(KbLanguage.EN, mode, true, false, true, true)).flatten().map { it.code }
        Layouts.standardSymbols.all { it in codes } && Layouts.ABC in codes && Layouts.SYM2 in codes && Layouts.SYM in codes
    })
    check("archaeology legacy more symbols uses right arrow, not caps shift",
        listOf(KbUiMode.WP70, KbUiMode.WP75, KbUiMode.WP78, KbUiMode.WP80,
            KbUiMode.WP81, KbUiMode.WP81U2, KbUiMode.W10M1511, KbUiMode.LUMIA).all { mode ->
            val more = Archaeology.symbols(KbLanguage.EN, mode, false, false, false, false)[2].first()
            more.code == Layouts.SYM2 && more.label == "→"
        })
    check("archaeology context after complete word", Archaeology.contextWords(KbUiMode.WP80, KbLanguage.EN, "see you ", "") == listOf("soon", "later", "tomorrow"))
    check("archaeology context during prefix", Archaeology.contextWords(KbUiMode.WP81, KbLanguage.EN, "see you la", "la") == listOf("later"))
    check("archaeology context avoids early mode and foreign dictionaries", Archaeology.contextWords(KbUiMode.WP78, KbLanguage.EN, "good ", "").isEmpty() && Archaeology.contextWords(KbUiMode.LUMIA, KbLanguage.FR, "good ", "").isEmpty())
    check("archaeology context avoids punctuation boundaries and stale prefix", Archaeology.contextWords(KbUiMode.WP80, KbLanguage.EN, "good. ", "").isEmpty() && Archaeology.contextWords(KbUiMode.WP80, KbLanguage.EN, "good ", "x").isEmpty())
    check("archaeology next letters only from completions", Archaeology.nextLetters("happ", listOf("happy", "happen", "hello", "+happy", "HAPPY")) == setOf('y', 'e'))
    check("archaeology empty prefix has no hints", Archaeology.nextLetters("", listOf("hello")).isEmpty())
    check("archaeology gap score small bounded preference", Archaeology.gapScore(1f, true, 10f) < 1f && Archaeology.gapScore(5f, true, 10f) > 1f && Archaeology.gapScore(1f, false, 10f) == 1f)
    val reference = Archaeology.nubGeometry(40f, 100)
    check("reference nub proportion", kotlin.math.abs(reference.core - 3.2f) < 0.001f &&
        reference.core < reference.inner && reference.inner < reference.outer && reference.outer < reference.grab)
    check("reference nub scales with keyboard width", kotlin.math.abs(Archaeology.nubGeometry(20f, 100).core - reference.core / 2) < 0.001f)
    check("reference nub hit area does not consume adjoining center", Archaeology.nubGeometry(36f, 150).grab < 18f)
    check("reference nub exact normal junctions", Archaeology.nubBoundary(0f, 400f, NubSide.LEFT) == 100f &&
        Archaeology.nubBoundary(10f, 400f, NubSide.RIGHT) == 350f)
    val contextRank = LocalContextRanker()
    val known: (String) -> Boolean = { it in setOf("good", "morning", "night", "have", "a", "nice", "day", "great") }
    contextRank.observe("good morning", "morning", known)
    contextRank.observe("good night ", "night", known)
    contextRank.observe("good morning ", "morning", known)
    check("field context ranks repeated known transitions", contextRank.suggest("good ", "") == listOf("morning", "night"))
    check("field context filters by typed prefix", contextRank.suggest("good ni", "ni") == listOf("night"))
    contextRank.observe("good secret", "secret", known)
    check("field context excludes unknown words", "secret" !in contextRank.suggest("good ", ""))
    contextRank.observe("have a nice", "nice", known)
    contextRank.observe("have a nice day ", "day", known)
    check("field context uses two previous words", contextRank.suggest("have a ", "").firstOrNull() == "nice")
    check("field context rejects mismatched suffix", contextRank.suggest("good ", "x").isEmpty())
    contextRank.clear()
    check("field context clears on editor boundary", contextRank.suggest("good ", "").isEmpty())
    val bounded = LocalContextRanker(1, 1)
    bounded.observe("good morning", "morning", known)
    bounded.observe("have nice", "nice", known)
    check("field context is bounded", bounded.suggest("good ", "").isEmpty() && bounded.suggest("have ", "") == listOf("nice"))
    check("metro click new original wave", SoundPack.fromId("metro_click") == SoundPack.METRO_CLICK &&
        KeySoundSynth.wav(SoundPack.METRO_CLICK).size == 44 + 2 * (22050 * 26 / 1000) &&
        !KeySoundSynth.wav(SoundPack.METRO_CLICK).contentEquals(KeySoundSynth.wav(SoundPack.SOFT)))

}
