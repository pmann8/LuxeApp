package com.luxe.companion.gemini

import com.luxe.companion.data.BandKind
import com.luxe.companion.data.CoachAdvice
import com.luxe.companion.data.CoachStep
import com.luxe.companion.data.PuckIssue
import com.luxe.companion.data.Reading
import com.luxe.companion.data.Source
import com.luxe.companion.data.Taste
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.CommunityAdvice
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.data.machine.Strength
import java.util.Locale

/** The setting the rule coach's step moves, if it moves one. */
fun ruleChange(a: CoachAdvice): Change? = when (a.step) {
    CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE, CoachStep.CONFLICT -> a.grindTo?.let { Change(Lever.GRIND, it.toString()) }
    CoachStep.STRENGTH -> a.strengthTo?.let { Change(Lever.STRENGTH, it.dots.toString()) }
    CoachStep.TEMP -> a.tempTo?.let { Change(Lever.TEMP, it.name) }
    else -> null
}

private fun f1(v: Double) = String.format(Locale.US, "%.1f", v)

private fun stepText(a: CoachAdvice, shot: ShotEntity, profile: MachineProfile): String {
    val src = if (a.source == Source.COMMUNITY) "community rule of thumb" else "manual's order of levers"
    val tampHint = if (profile.hasIntegratedTamper) "pull the integrated tamper lever evenly, clean rim"
    else "level, tamp until the tamper meets the funnel, clean rim"
    return when (a.step) {
        CoachStep.KEEP -> "keep every setting (taste balanced)"
        CoachStep.PUCK_PREP -> "change no setting; fix the puck prep first ($tampHint) ($src)"
        CoachStep.REPEAT -> "change no setting yet: the flow contradicts the taste (confidence low), so repeat the same shot with careful prep ($tampHint) and taste it neat ($src)"
        CoachStep.DONE_ALL -> "every lever has been tried for this taste; no change"
        CoachStep.MATCH_GRIND -> "grind ${shot.grindUsed} -> ${a.grindTo}, matching the machine's RECOMMENDED value ($src)"
        CoachStep.CONFLICT -> "grind ${shot.grindUsed} -> ${a.grindTo} to match RECOMMENDED, although the taste points the other way ($src)"
        CoachStep.GRIND_NUDGE -> "grind ${shot.grindUsed} -> ${a.grindTo}, ${if (profile.grindNudgeClicks == 1) "one click" else "${profile.grindNudgeClicks} clicks"} (${a.reason.name.lowercase()}) ($src)"
        CoachStep.STRENGTH -> "intensity ${"•".repeat(shot.strengthDots)} -> ${a.strengthTo?.glyph} (${a.reason.name.lowercase()}) ($src)"
        CoachStep.TEMP -> "brew temperature ${if (profile.hasTempButton) "TEMP/STRENGTH" else "_h06"} ${shot.brewTemp ?: "M"} -> ${a.tempTo?.name} (${a.reason.name.lowercase()}) ($src)"
    }
}

/**
 * Everything Gemini is told about one shot. Prompt in English, answer in [lang] ("en" or "it").
 * [earlier]: shots of the same coffee and drink before this one, newest first.
 */
fun shotPrompt(
    shot: ShotEntity, drink: Drink?, taste: Taste, r: Reading, advice: CoachAdvice,
    beanName: String?, beanDays: Int?, beanInfo: BeanInfo?, puck: PuckIssue?, puckLine: String?, earlier: List<ShotEntity>,
    profile: MachineProfile = MachineProfile(), lang: String = "en",
): String {
    val st = Strength.ofDots(shot.strengthDots)
    val ratio = st?.let { MachineFacts.ESPRESSO_RATIO[it] }
    val outLang = com.luxe.companion.ui.theme.langEnglishName(lang)
    val sampleCause = when (lang) {
        "it" -> "\"più lento dei tuoi bilanciati\", \"100% arabica\", \"puck bagnato\""
        "de" -> "\"langsamer als deine ausgewogenen Shots\", \"100% Arabica\", \"nasser Puck\""
        "cs" -> "\"pomalejší než tvé vyvážené shoty\", \"100% arabica\", \"mokrý puk\""
        "es" -> "\"más lento que tus shots equilibrados\", \"100% arábica\", \"puck húmedo\""
        "pt" -> "\"mais lento que os teus shots equilibrados\", \"100% arábica\", \"puck húmido\""
        "fr" -> "\"plus lent que tes shots équilibrés\", \"100% arabica\", \"galette humide\""
        else -> "\"slower than your balanced shots\", \"100% arabica\", \"wet puck\""
    }
    val grindMax = shot.grindMax ?: profile.grindMax
    val tempHow = if (profile.hasTempButton) "hold TEMP/STRENGTH 3 s (not in the hidden menu on this model)" else "hidden menu _h06"
    val preInfusion = if (profile.isMini) "Each shot starts with a pre-infusion phase before the main run."
    else "Each shot starts with ~1.3 s of pump, a ~9 s pause (pre-infusion), then the main run."
    val lines = buildList {
        add("Machine: ${profile.promptDescription}. Built-in grinder, grind 1 (finest) to $grindMax (coarsest); the machine shows a RECOMMENDED grind next to the one set. Intensity (STRENGTH) 1-3 dots sets the ratio of espresso to coffee (• 4:1 longer, •• 2.5:1, ••• 2:1 shorter); the machine doses the water itself. Brew temperature is $tempHow: LO, M (default), HI. $preInfusion")
        add("Drink: ${drink?.id ?: shot.drinkId}" + (drink?.basket?.let { ", ${it.name.lowercase()} basket" } ?: "") +
            (drink?.doseG?.let { ", nominal dose $it g" } ?: "") +
            (r.targetMl?.let { ", the manual's nominal output ${f1(it)} ml (NOT a target: this machine meters its own water and real cups weigh more; never call a yield high or low against this number)" } ?: ""))
        add("Coffee: " + (beanName ?: "not set") + (beanDays?.let { ", $it days since roast" } ?: ", roast date not printed") +
            (beanInfo?.facts()?.takeIf { it.isNotEmpty() }?.let { " ($it, from a web search)" } ?: ""))
        add("Settings: grind ${shot.grindUsed}" + (shot.grindRec?.let { " (machine RECOMMENDED $it)" } ?: "") +
            ", intensity ${st?.glyph ?: shot.strengthDots}" + (ratio?.let { " (${it}:1)" } ?: "") + ", temperature ${shot.brewTemp ?: "M"}")
        add(
            "Measured: total ${f1(shot.seconds)} s from START" +
                (r.mainS?.let { ", main run ${f1(it)} s" + (if (r.timeEstimated) " (estimated: total minus 10 s)" else " (heard by the microphone)") }
                    ?: (if (shot.mainStartS == null && drink?.kind == com.luxe.companion.data.machine.DrinkKind.ESPRESSO) " (timed by hand and implausible: the taps missed the shot, do NOT judge the time)" else "")) +
                (shot.firstDripSeconds?.let { ", first drip at ${f1(it)} s" } ?: "") +
                (r.doseG?.let { ", dose weighed in the basket ${f1(it)} g" } ?: "") +
                (r.yieldG?.let { ", yield weighed ${f1(it)} g" } ?: ", yield not weighed") +
                (r.ratio?.let { ", ratio 1:${f1(it)}" + (if (r.doseG == null) " (on the nominal dose)" else "") } ?: "") +
                (r.usualG?.let { ", this machine usually pours ${f1(it)} g for this drink and intensity (judge the yield only against this)" }
                    ?: (if (r.yieldG != null) ", no usual yield yet: do not judge the yield" else "")),
        )
        if (r.mainS != null) {
            val fb = r.flowBand
            add(
                when (r.bandKind) {
                    BandKind.PERSONAL_FLOW -> "Flow ${f1(r.flowGs ?: 0.0)} g/s of main run. The owner's balanced neat shots of this coffee and drink flowed ${f1(fb!!.start)}-${f1(fb.endInclusive)} g/s (for this cup: ${f1(r.timeLow)}-${f1(r.timeHigh)} s). This machine is volumetric, so judge the flow, not raw seconds."
                    BandKind.REFERENCE_FLOW -> "Flow ${f1(r.flowGs ?: 0.0)} g/s of main run. No balanced shots of this coffee yet; reference flow from published guides ${f1(fb!!.start)}-${f1(fb.endInclusive)} g/s (for this cup: ${f1(r.timeLow)}-${f1(r.timeHigh)} s). This machine is volumetric, so judge the flow, not raw seconds."
                    BandKind.PERSONAL_TIME -> "Main run of the owner's balanced shots of this coffee and drink: ${f1(r.timeLow)}-${f1(r.timeHigh)} s (cup not weighed). Judge the time against this."
                    BandKind.COMMUNITY -> "No balanced shots of this coffee yet and the cup was not weighed. Community window for the main run: ${CommunityAdvice.SHOT_MIN_S}-${CommunityAdvice.SHOT_MAX_S} s (a rough reference from other machines, not from the manual; this machine often runs shorter and tastes fine)."
                },
            )
            add("The rule evaluator's confidence that the measurements back the taste: ${advice.confidence.name.lowercase()}." +
                (if (advice.confidence == com.luxe.companion.data.Confidence.LOW) " Low: suggest a prep check or a repeat, not a setting change (agrees true)." else ""))
        } else {
            add("This drink has no time target: do not judge its time.")
        }
        add("Taste reported by the owner: ${taste.key}" + (if (shot.recipeId != null) " (tasted inside a milk drink, ${shot.recipeId}: milk hides sourness)." else ", tasted neat."))
        add("Puck after brewing: " + (puck?.key ?: "not photographed") + (puckLine?.let { " ($it)" } ?: ""))
        val sameScaleEarlier = earlier.filter { it.scale == grindMax }
        if (sameScaleEarlier.isNotEmpty()) {
            add("Earlier shots of this coffee and drink, newest first: " + sameScaleEarlier.take(3).joinToString("; ") { e ->
                "grind ${e.grindUsed}, intensity ${e.strengthDots} dots, temp ${e.brewTemp ?: "M"}, ${f1(e.seconds)} s total" +
                    (e.yieldMl?.let { ", ${f1(it)} g" } ?: "") + ", taste ${e.taste ?: "not rated"}"
            })
        }
        add("The app's rule coach suggests for the next shot: ${stepText(advice, shot, profile)}.")
    }
    return """
        You help one person dial in espresso on their home machine. Read the shot below and say, in $outLang, why it tasted the way it did.

        ${lines.joinToString("\n        ")}

        The owner's taste is the verdict. If the taste is balanced the shot is good: agrees true, no change, and no cause marked warn because of time or yield alone.
        Any change must go the way the taste asks: bitter -> coarser grind (higher number), more dots (shorter) or a lower temperature; sour -> finer grind (lower number), fewer dots or a higher temperature.

        Answer with the JSON schema given:
        - agrees: true if the coach's suggestion is a sensible next step; false only if a different single change is clearly better.
        - reading: one or two short $outLang sentences (at most 140 characters) on why it tasted so, plain words, no lists.
        - causes: 0 to 3 short $outLang labels of what drove it (e.g. $sampleCause); warn true when it is off.
        - change: only when agrees is false: ONE setting, lever "grind" (to: 1-$grindMax), "strength" (to: 1-3 dots) or "temp" (to: LO, M or HI). Nothing else exists on this machine.
        - compare: optional, the main run against the range given above (metric "time") or the yield against the usual (metric "yield"), with value, low and high.
        - tip: optional, one short $outLang tip that is not a setting (prep, cup, milk), with source "Gemini" or "Community".
        - puck: optional, one short $outLang line about the puck when it matters.
        Never invent measurements. Keep the $outLang simple and concrete.
    """.trimIndent()
}
