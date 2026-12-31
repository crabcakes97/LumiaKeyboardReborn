package com.cronch.wpkeyboard

import java.io.File
import java.nio.ByteBuffer
import java.util.zip.ZipFile
import kotlin.random.Random
import kotlin.system.measureNanoTime

/** Deterministic synthetic replay; exact frozen production APK corpus and lexicon.
 * It is not held-out text or a human typing trial. No tuning against this sample. */
fun main(args: Array<String>) {
    require(args.size in 1..2 && (args.size==1 || args[1]=="--mixed"))
    val mixed=args.size==2
    val list: WordList
    val context: CorpusContextModel
    val rows: List<Pair<String,String>>
    ZipFile(File(args[0])).use { z ->
        fun data(s: String) = z.getInputStream(z.getEntry("assets/"+s)).use { it.readBytes() }
        list = WordList(data("words.txt").toString(Charsets.UTF_8).lineSequence().filter(String::isNotBlank).toList(),
            prebuiltExtended=ExtendedLexicon.fromBytes(data("extended_blob.bin"),data("extended_offsets.bin")),
            supplemental=SupplementalLexicon.fromBuffers(ByteBuffer.wrap(data("supplemental_blob.lxs")),
                ByteBuffer.wrap(data("supplemental_offsets.lxs"))))
        val bytes=data("context_en.ctx")
        context=CorpusContextModel.fromBuffer(ByteBuffer.wrap(bytes))
        rows=bytes.toString(Charsets.US_ASCII).lineSequence().mapNotNull { line ->
            val prior=line.substringBefore('\t'); val cs=line.substringAfter('\t',"").split(' ')
            if(prior.split(' ').size !in 2..3) return@mapNotNull null
            val choices=(if(mixed) cs else cs.take(1)).mapNotNull { token ->
                val target=token.substringBefore(':');val count=token.substringAfter(':',"").toIntOrNull()?:0
                if(target.length !in 5..10 || !target.all{it in 'a'..'z'} || count<8 ||
                    !list.isFrequentWord(target) || Profanity.isProfane(target) || MatureLexicon.containsToken(target)) null
                else target to count
            }
            if(choices.isEmpty()) return@mapNotNull null
            // Independent second sample: choose among up to 8 continuations
            // proportional to observed aggregate counts; not always the top.
            var ticket=if(mixed) Random(prior.hashCode() xor 420242).nextLong(choices.sumOf { it.second.toLong() }) else 0L
            val target=choices.first { (_,count)-> ticket-=count;ticket<0 }.first
            prior to target
        }.toList()
    }
    check(list.size==5_000_000)
    val seed=if(mixed) 420242 else 420241
    val random=Random(seed)
    val cases=rows.shuffled(random).take(240)
    val types=listOf("initial-drop","initial-sub","inside-drop","near-sub","transpose","repeat")
    // Reflection only bridges baseline vs patched overload. Baseline calls its
    // exact production strongContinuations; patched calls its production typed path.
    val conditional = context.javaClass.methods.singleOrNull { it.name=="correctionContinuations" && it.parameterCount==2 }
    fun evidence(prior:String,word:String): List<String> {
        @Suppress("UNCHECKED_CAST")
        return if (conditional != null) conditional.invoke(context,prior,word) as List<String> else context.strongContinuations(prior)
    }
    fun replay(prior: String, word: String) = computePrediction(PredictionInput(prior+word,word,KbUiMode.LUMIA,KbStyle.WP,KbUiMode.LUMIA,
        KbLanguage.EN,ShiftMode.OFF,true,false,emptyList(),emptyList(),list,context,emptyList(),
        AutocorrectMode.SUGGEST,false,true,false,false,true,true,false,false,KeyboardAdjacency::adjacent))
    var top1=0;var top3=0;var auto=0;var wrong=0;var known=0;var knownChanged=0;var cleanChanged=0;var unknown=0
    val counts=Array(6){IntArray(7)}
    val elapsed=measureNanoTime {
        for((i,pair) in cases.withIndex()) {
            val (phrase,w)=pair;val t=i%types.size;val prior="$phrase ";val j=random.nextInt(1,w.lastIndex)
            val typo=when(t){
                0->w.drop(1)
                1->('a'..'z').filter{it!=w.first() && !KeyboardAdjacency.adjacent(it,w.first())}.random(random)+w.drop(1)
                2->w.removeRange(j,j+1)
                3->{val near=('a'..'z').filter{it!=w[j]&&KeyboardAdjacency.adjacent(it,w[j])};w.replaceRange(j,j+1,near.random(random).toString())}
                4->{val pos=(0 until w.lastIndex).filter{w[it]!=w[it+1]}.random(random);w.substring(0,pos)+w[pos+1]+w[pos]+w.substring(pos+2)}
                else->w.substring(0,j)+w[j]+w.substring(j)
            }
            val c=counts[t];c[0]++
            val ev=evidence(prior,typo)
            val result=replay(prior,typo).suggestions
            if(result.firstOrNull()?.equals(w,true)==true){top1++;c[1]++}
            if(result.take(3).any{it.equals(w,true)}){top3++;c[2]++}
            val fix=list.confidentCorrection(typo,allowOffensive=false,strongContext=ev)
            val isKnown=list.contains(typo)&&!list.explicitCorrection(typo)
            if(isKnown){known++;c[3]++;if(fix!=null){knownChanged++;c[4]++}}
            else {unknown++;if(fix==w){auto++;c[5]++}else if(fix!=null){wrong++;c[6]++}}
            if(list.confidentCorrection(w,allowOffensive=false,strongContext=evidence(prior,w))!=null)cleanChanged++
            println("${types[t]}\t$phrase\t$w\t$typo\t$isKnown\t${result.take(3).joinToString("|")}\t${fix?:"-"}")
        }
    }
    println("SUMMARY mixed=$mixed seed=$seed sampledRows=${rows.size} n=${cases.size} manualTop1=$top1 manualTop3=$top3 unknown=$unknown autoCorrect=$auto autoWrong=$wrong known=$known knownChanged=$knownChanged cleanChanged=$cleanChanged elapsedMs=${elapsed/1e6}")
    for(i in types.indices)println("TYPE ${types[i]} (N, top1, top3, known, knownChanged, autoCorrect, autoWrong)="+counts[i].joinToString(","))
    check(knownChanged==0 && cleanChanged==0)
}
