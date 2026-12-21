package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.CommunityAdvice
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength

enum class Taste(val key: String) {
    SOUR("sour"), BALANCED("balanced"), BITTER("bitter");

    companion object {
        fun of(s: String?): Taste? = entries.firstOrNull { it.key == s }
    }
}

enum class Level { LOW, OK, HIGH }

/**
 * What the after-brew puck photo shows, as Gemini classes it. The manual has no puck criteria:
 * these are our (community) readings. A puck that channeled or was tamped unevenly makes time
 * and taste say nothing reliable about the grind.
 */
enum class PuckIssue(val key: String) {
    OK("ok"), CHANNELING("channeling"), UNEVEN("uneven"), WET("wet"), UNCLEAR("unclear");

    /** Water went around the coffee instead of through it. */
    val badPrep get() = this == CHANNELING || this == UNEVEN

    companion object {
        fun of(s: String?): PuckIssue? = entries.firstOrNull { it.key == s }
    }
}

/** What the time was judged against. */
enum class BandKind {
    /** Flow (g/s) of the owner's balanced neat shots of this coffee and drink. */
    PERSONAL_FLOW,
    /** The cold-start flow band from the references ([Coach.REFERENCE_FLOW]), for a weighed shot. */
    REFERENCE_FLOW,
    /** Main-run seconds of the owner's balanced shots (shot not weighed). */
    PERSONAL_TIME,
    /** The community 25–30 s window (shot not weighed, no balanced shots yet). */
    COMMUNITY,
}

/** How far the measurements back the taste. */
enum class Confidence { HIGH, MEDIUM, LOW }

/**
 * What the shot measured, judged. Time is the main extraction (the ES601EU's own ~10 s
 * pre-infusion is left out: heard by the microphone, or estimated for hand-timed shots).
 * The Luxe pours a volume of its own (volumetric), so seconds scale with what it pours: a weighed
 * shot is judged on its flow (cup g per main-run second) against the owner's balanced neat shots of
 * this coffee and drink, else the references' cold-start band (owner's log, 2026-12-15: on Doi
 * Inthanon sour shots ran 2.2–2.3 g/s and bitter ones 1.7–2.0, while their seconds overlapped).
 * An unweighed shot falls back to seconds: the owner's balanced ones, else the community 25–30 s.
 * [timeBand] is that band in seconds for this cup, whichever it came from.
 *
 * Yield is weighed in grams (1 g of espresso is about 1 ml, crema weighs next to nothing). The
 * machine doses its own volume, and the owner's unit pours more than the manual's preset on every
 * single (27 g and up for 22.5 ml), so a yield is judged against what this machine usually pours
 * for the same drink and strength ([usualG]) once there are enough weighed shots. Before that, only
 * a yield well under the preset is flagged: over the preset says nothing about the shot.
 */
class Reading(
    val mainS: Double?,
    val timeEstimated: Boolean,
    val time: Level?,
    val yieldG: Double?,
    /** Manual preset (dose × ratio for strengths with no stated volume), ml ≈ g. */
    val targetMl: Double?,
    /** Median of recent weighed shots of the same drink and strength, any coffee. */
    val usualG: Double?,
    /** Off the usual, or off the preset when there is no usual yet. */
    val yieldPct: Double?,
    /** Null when not judged (no reference, or over the preset with no usual yet). */
    val yield: Level?,
    /** The main-run seconds the time was judged against (null: the community window). */
    val timeBand: ClosedFloatingPointRange<Double>? = null,
    /** Coffee weighed in the basket after grinding, when the owner weighed it. */
    val doseG: Double? = null,
    /** Cup grams per main-run second, when the cup was weighed. */
    val flowGs: Double? = null,
    /** The flow band it was judged against (g/s). */
    val flowBand: ClosedFloatingPointRange<Double>? = null,
    val bandKind: BandKind = BandKind.COMMUNITY,
) {
    /** Yield over dose (1:N), from the weighed dose, else from the drink's nominal dose. */
    val ratio: Double? get() = yieldG?.let { y -> (doseG ?: nominalDoseG)?.takeIf { it > 0 }?.let { y / it } }
    var nominalDoseG: Double? = null
        internal set
    /** The band the time was judged against: the owner's own, else the community window. */
    val timeLow: Double get() = timeBand?.start ?: CommunityAdvice.SHOT_MIN_S.toDouble()
    val timeHigh: Double get() = timeBand?.endInclusive ?: CommunityAdvice.SHOT_MAX_S.toDouble()
}

/** The lever to move next. The manual's order is grind (match RECOMMENDED), strength, temperature. */
enum class CoachStep { PUCK_PREP, REPEAT, MATCH_GRIND, CONFLICT, GRIND_NUDGE, STRENGTH, TEMP, DONE_ALL, KEEP }

/** Where the step comes from, shown as its label. */
enum class Source { MANUAL, COMMUNITY }

/** Why the step was chosen: the clause the screen puts in its "perché" sentence. */
enum class Reason {
    /** Machine's RECOMMENDED differs and goes the way taste/time say. */
    MACHINE_AGREES,
    /** Time out of window, same way as the taste: grind is the strongest lever (community). */
    TIME_AND_TASTE,
    /** Bitter and a wet puck (too fine, community): one click coarser even with the time in the window. */
    PUCK_AND_TASTE,
    /** Bitter: shorter ratio cuts the late bitter part (community direction). */
    BITTER_SHORTER,
    /** Sour, yield fine: a longer ratio extracts more (community direction). */
    SOUR_LONGER,
    /** Sour but too much in the cup already: more water would make it thinner, temperature instead. */
    SOUR_TOO_MUCH,
    /** The grind the data points to was already tried with the opposite taste. */
    OTHER_SIDE_TRIED,
    /** Temperature direction from taste (community; manual: low/medium for dark roasts). */
    TEMP_FOR_TASTE,
    NONE,
}

/** Extra lines under the step, at most two shown, most useful first. */
enum class CoachNote { DOSE_OFF, PUCK_CHANNELING, PUCK_UNEVEN, PUCK_WET, PUCK_WET_SOUR, MIXED, OVER_YIELD, UNDER_YIELD, STALE, SETTLING, TIME_ESTIMATED }

class CoachAdvice(
    val step: CoachStep,
    /** The after-brew puck, when photographed and classed. */
    val puck: PuckIssue?,
    val source: Source,
    val reason: Reason,
    val reading: Reading,
    val notes: List<CoachNote>,
    val settlingDone: Int? = null,
    /** Grind to go to (MATCH_GRIND, CONFLICT, GRIND_NUDGE). */
    val grindTo: Int? = null,
    /** Strength to set (STRENGTH). */
    val strengthTo: Strength? = null,
    /** Temperature to set (TEMP). */
    val tempTo: BrewTemp? = null,
    /** Grind already tried on the other side (OTHER_SIDE_TRIED), for the sentence. */
    val triedGrind: Int? = null,
    /** How far time/flow back the taste: low means they point the other way. */
    val confidence: Confidence = Confidence.MEDIUM,
)

object Coach {
    /** The machine's own pre-infusion (1.3 s pump + ~9 s pause), measured on two shots 2026-11-12. */
    const val PRE_INFUSION_S = 10.0

    /** Longest believable hand-timed main run; past it the time is not judged (shot 41, 2026-12-15: 64 s by hand, pump never heard). */
    const val HAND_MAX_MAIN_S = 40.0
    /** Yield within ±15 % of the reference counts as on target (community). */
    private const val YIELD_TOLERANCE = .15
    /** Weighed shots of the same drink and strength needed before "the usual" exists. */
    const val USUAL_MIN_SHOTS = 3
    /** How many recent weighed shots the usual is the median of. */
    private const val USUAL_WINDOW = 8
    /** Balanced shots of a coffee and drink needed before their times replace the community window. */
    const val BAND_MIN_SHOTS = 2
    /** Seconds added on each side of the balanced shots' range. */
    const val BAND_MARGIN_S = 3.0
    /** g/s added on each side of the balanced shots' flow range. */
    const val FLOW_MARGIN = 0.2
    /**
     * Cold-start flow band (g/s of main run). Classic 36 g over ~20–24 s of flow ≈ 1.5–1.8 g/s (Clive Coffee);
     * a Luxe double 45 g over 17–22 s from the first drips ≈ 2.0–2.6 g/s (coffeeblog.co.uk). Widened to cover both.
     */
    val REFERENCE_FLOW = 1.3..2.3
    /** A weighed dose further than this from the nominal one gets a note (the grinder doses by weight). */
    const val DOSE_TOLERANCE_G = 0.5

    /** Cup grams per second of main run, when the cup was weighed and the run is long enough to mean something. */
    fun flow(s: ShotEntity): Double? = s.yieldMl?.let { y -> mainRun(s)?.takeIf { it > 3 }?.let { y / it } }

    /**
     * Flow of the owner's balanced NEAT shots of this coffee and drink before [before] (a shot pulled for a milk
     * recipe was tasted in milk, which hides sourness): their range widened by [FLOW_MARGIN]. Null under [BAND_MIN_SHOTS].
     */
    fun flowBand(history: List<ShotEntity>, beanId: Long?, drinkId: String, before: Long = Long.MAX_VALUE): ClosedFloatingPointRange<Double>? {
        val fs = history
            .filter { it.beanId == beanId && it.drinkId == drinkId && it.atMillis < before && it.recipeId == null && Taste.of(it.taste) == Taste.BALANCED }
            .mapNotNull { flow(it) }
        if (fs.size < BAND_MIN_SHOTS) return null
        return (fs.min() - FLOW_MARGIN).coerceAtLeast(0.1)..(fs.max() + FLOW_MARGIN)
    }

    /**
     * The main-run seconds to expect for a cup of [cupG] grams (the usual, when known) before the shot: the flow
     * band turned into seconds, else the balanced shots' seconds, else null (the community window). For the timer.
     */
    fun expectedSeconds(history: List<ShotEntity>, beanId: Long?, drinkId: String, cupG: Double?): ClosedFloatingPointRange<Double>? {
        if (MachineFacts.drink(drinkId)?.kind != DrinkKind.ESPRESSO) return null
        if (cupG != null && cupG > 0) {
            val f = flowBand(history, beanId, drinkId) ?: REFERENCE_FLOW
            return cupG / f.endInclusive..cupG / f.start
        }
        return timeBand(history, beanId, drinkId)
    }

    /** Main extraction of an espresso: total minus the pre-infusion (heard, or the usual ~10 s). */
    fun mainRun(s: ShotEntity): Double? = when {
        MachineFacts.drink(s.drinkId)?.kind != DrinkKind.ESPRESSO -> null
        s.mainStartS != null -> s.seconds - s.mainStartS
        // Hand-timed: a main run past HAND_MAX_MAIN_S means the taps missed the shot (a volumetric single never runs that long).
        else -> (s.seconds - PRE_INFUSION_S).takeIf { it > 3 && it <= HAND_MAX_MAIN_S }
    }

    /**
     * The main-run times this owner tasted as balanced for [drinkId] with this coffee, before [before]:
     * their range widened by [BAND_MARGIN_S] each side. Null with fewer than [BAND_MIN_SHOTS].
     */
    fun timeBand(history: List<ShotEntity>, beanId: Long?, drinkId: String, before: Long = Long.MAX_VALUE): ClosedFloatingPointRange<Double>? {
        val ts = history
            .filter { it.beanId == beanId && it.drinkId == drinkId && it.atMillis < before && Taste.of(it.taste) == Taste.BALANCED }
            .mapNotNull { mainRun(it) }
        if (ts.size < BAND_MIN_SHOTS) return null
        return (ts.min() - BAND_MARGIN_S).coerceAtLeast(0.0)..(ts.max() + BAND_MARGIN_S)
    }

    /**
     * What this machine usually pours for [drinkId] at [dots] strength: the median of the last
     * weighed shots pulled before [before], any coffee. Null with fewer than [USUAL_MIN_SHOTS].
     */
    fun usualYield(history: List<ShotEntity>, drinkId: String, dots: Int, before: Long = Long.MAX_VALUE): Double? {
        val ys = history
            .filter { it.drinkId == drinkId && it.strengthDots == dots && it.atMillis < before && it.yieldMl != null }
            .sortedByDescending { it.atMillis }
            .take(USUAL_WINDOW)
            .map { it.yieldMl!! }
            .sorted()
        if (ys.size < USUAL_MIN_SHOTS) return null
        val n = ys.size
        return if (n % 2 == 1) ys[n / 2] else (ys[n / 2 - 1] + ys[n / 2]) / 2
    }

    fun target(s: ShotEntity): Double? {
        val d = MachineFacts.drink(s.drinkId) ?: return null
        val st = Strength.ofDots(s.strengthDots) ?: return null
        d.outputMl[st]?.let { return it }
        // Espresso: the manual gives the volume at •• only; the other strengths follow its ratios.
        if (d.kind != DrinkKind.ESPRESSO) return null
        return d.doseG?.let { it * MachineFacts.ESPRESSO_RATIO.getValue(st) }
    }

    /** @param history any shots (the shot itself and later ones are ignored for the usual yield). */
    fun read(s: ShotEntity, history: List<ShotEntity> = emptyList()): Reading {
        val main = mainRun(s)
        val fl = flow(s)
        val personalFlow = if (fl != null) flowBand(history, s.beanId, s.drinkId, s.atMillis) else null
        val fBand = if (fl != null) personalFlow ?: REFERENCE_FLOW else null
        val kind: BandKind
        val band: ClosedFloatingPointRange<Double>?
        if (fl != null && fBand != null && s.yieldMl != null) {
            // Volumetric machine: judge the flow, shown as the seconds this cup would take inside the band.
            kind = if (personalFlow != null) BandKind.PERSONAL_FLOW else BandKind.REFERENCE_FLOW
            band = s.yieldMl / fBand.endInclusive..s.yieldMl / fBand.start
        } else {
            band = if (main != null) timeBand(history, s.beanId, s.drinkId, s.atMillis) else null
            kind = if (band != null) BandKind.PERSONAL_TIME else BandKind.COMMUNITY
        }
        val lo = band?.start ?: CommunityAdvice.SHOT_MIN_S.toDouble()
        val hi = band?.endInclusive ?: CommunityAdvice.SHOT_MAX_S.toDouble()
        val time = main?.let {
            when {
                it < lo -> Level.LOW
                it > hi -> Level.HIGH
                else -> Level.OK
            }
        }
        val t = target(s)
        val usual = usualYield(history, s.drinkId, s.strengthDots, s.atMillis)
        val ref = usual ?: t
        val pct = if (ref != null && s.yieldMl != null) (s.yieldMl - ref) / ref else null
        val y = pct?.let {
            when {
                it > YIELD_TOLERANCE -> if (usual != null) Level.HIGH else null
                it < -YIELD_TOLERANCE -> Level.LOW
                else -> Level.OK
            }
        }
        val estimated = main != null && s.mainStartS == null
        return Reading(main, estimated, time, s.yieldMl, t, usual, pct, y, band, s.doseG, fl, fBand, kind)
            .also { it.nominalDoseG = MachineFacts.drink(s.drinkId)?.doseG }
    }

    /**
     * @param earlier shots of the same bean and drink pulled before [shot], newest first.
     * @param recNow the machine's RECOMMENDED as last entered, for the newest shot only.
     * @param history all shots, for the usual yield of this drink (any coffee).
     * @param puck what the after-brew puck photo shows, if one was taken and classed.
     */
    fun advise(
        shot: ShotEntity, taste: Taste, earlier: List<ShotEntity>, settlingDone: Int?, beanDay: Int?,
        kind: DrinkKind?, recNow: Int? = null, history: List<ShotEntity> = earlier, puck: PuckIssue? = null,
        grindMax: Int = shot.scale, clicks: Int = if (grindMax > MachineFacts.GRIND_COARSEST) 2 else 1,
    ): CoachAdvice {
        val r = read(shot, history)
        val sour = taste == Taste.SOUR
        // A channeled or unevenly tamped puck: fix the prep before reading time and taste as a grind problem.
        val prepFirst = taste != Taste.BALANCED && puck?.badPrep == true
        // 1 = finest, grindMax = coarsest (25 full-size, 60 Mini). Sour wants finer (lower), bitter coarser (higher).
        val finer = sour
        val nudge = (shot.grindUsed + if (finer) -clicks else clicks).coerceIn(MachineFacts.GRIND_FINEST, grindMax)
        val opposite = if (sour) Taste.BITTER else Taste.SOUR
        val sameScaleEarlier = earlier.filter { it.scale == grindMax }
        val nudgeTried = sameScaleEarlier.any { it.grindUsed == nudge && Taste.of(it.taste) == opposite }
        // A wet, soft puck reads as "ground too fine" (community), like a slow shot. Manual: water on a
        // quad (luxe basket) puck is normal, so it says nothing there.
        val wetFine = puck == PuckIssue.WET && MachineFacts.drink(shot.drinkId)?.basket != Basket.LUXE
        // Bitter + wet: the puck agrees with the taste, one click coarser even with the time in the window.
        val wetNudge = wetFine && taste == Taste.BITTER && !nudgeTried && nudge != shot.grindUsed
        val nominalDose = MachineFacts.drink(shot.drinkId)?.doseG
        // How far time (flow, for a weighed cup) backs the taste. A personal band counts more than the references.
        val personal = r.bandKind == BandKind.PERSONAL_FLOW || r.bandKind == BandKind.PERSONAL_TIME
        val confidence = when {
            taste == Taste.BALANCED -> Confidence.HIGH
            r.time == null || r.time == Level.OK -> Confidence.MEDIUM
            (sour && r.time == Level.LOW) || (!sour && r.time == Level.HIGH) -> if (personal) Confidence.HIGH else Confidence.MEDIUM
            // Tasted in milk, a weak taste against the reference band: not enough to doubt the taste.
            shot.recipeId != null && !personal -> Confidence.MEDIUM
            else -> Confidence.LOW
        }
        val notes = buildList {
            // A weighed dose well off the nominal one explains a flow shift by itself (the grinder doses by weight).
            if (shot.doseG != null && nominalDose != null && kotlin.math.abs(shot.doseG - nominalDose) > DOSE_TOLERANCE_G) add(CoachNote.DOSE_OFF)
            // The puck first: it is the photo's verdict on this very shot.
            if (!prepFirst && puck == PuckIssue.CHANNELING) add(CoachNote.PUCK_CHANNELING)
            if (!prepFirst && puck == PuckIssue.UNEVEN) add(CoachNote.PUCK_UNEVEN)
            // Manual: a quad (luxe basket) may leave water on the puck, "this is normal".
            // Sour + wet: the puck says too fine, the taste the opposite; no finer click (see below).
            if (wetFine && sour) add(CoachNote.PUCK_WET_SOUR)
            else if (wetFine && !wetNudge) add(CoachNote.PUCK_WET)
            // Taste and time disagreeing usually means channeling: said only when the puck photo has not settled it.
            val mixed = taste != Taste.BALANCED && ((sour && r.time == Level.HIGH) || (!sour && r.time == Level.LOW))
            if (mixed && confidence != Confidence.LOW && puck != PuckIssue.OK && puck?.badPrep != true) add(CoachNote.MIXED)
            if (r.yield == Level.HIGH) add(CoachNote.OVER_YIELD)
            if (r.yield == Level.LOW) add(CoachNote.UNDER_YIELD)
            if (beanDay != null && beanDay > BrewPrefs.BEAN_OK_DAYS) add(CoachNote.STALE)
            if (settlingDone != null && settlingDone < BrewPrefs.SETTLING_SHOTS) add(CoachNote.SETTLING)
            if (r.timeEstimated) add(CoachNote.TIME_ESTIMATED)
        }
        fun advice(step: CoachStep, src: Source, why: Reason, grind: Int? = null, st: Strength? = null, tp: BrewTemp? = null, tried: Int? = null) =
            CoachAdvice(step, puck, src, why, r, notes, settlingDone, grind, st, tp, tried, confidence)

        if (taste == Taste.BALANCED) return advice(CoachStep.KEEP, Source.MANUAL, Reason.NONE)
        // The puck rules are ours (community); the fixes it points to (tamp to the funnel, clean rim) are the manual's.
        if (prepFirst) return advice(CoachStep.PUCK_PREP, Source.COMMUNITY, Reason.NONE)

        fun wantedWay(to: Int) = if (finer) to < shot.grindUsed else to > shot.grindUsed

        // Manual step 1: match RECOMMENDED.
        val rec = recNow ?: shot.grindRec
        if (rec != null && rec != shot.grindUsed) {
            return if (wantedWay(rec)) advice(CoachStep.MATCH_GRIND, Source.MANUAL, Reason.MACHINE_AGREES, grind = rec)
            else advice(CoachStep.CONFLICT, Source.MANUAL, Reason.NONE, grind = rec)
        }

        // Time (flow) says the opposite of the taste: before moving a lever, the same shot again with careful prep,
        // unless the last shot of this coffee and drink already tasted the same (then the levers, as usual).
        val repeatedAlready = earlier.firstOrNull()?.let { Taste.of(it.taste) == taste } == true
        if (confidence == Confidence.LOW && !repeatedAlready && !wetNudge) return advice(CoachStep.REPEAT, Source.COMMUNITY, Reason.NONE)

        // Grind matches. If the time agrees with the taste, one click is the strongest lever,
        // unless that grind was already tried and tasted the other way.
        val timeAgrees = (finer && r.time == Level.LOW) || (!finer && r.time == Level.HIGH)
        // A wet puck says the grind is already too fine: never a finer click against it.
        val noFiner = wetFine && finer
        if (wetNudge) return advice(CoachStep.GRIND_NUDGE, Source.COMMUNITY, Reason.PUCK_AND_TASTE, grind = nudge)
        if (timeAgrees && !noFiner && !nudgeTried && nudge != shot.grindUsed) {
            return advice(CoachStep.GRIND_NUDGE, Source.COMMUNITY, Reason.TIME_AND_TASTE, grind = nudge)
        }
        val triedNote = if (nudgeTried) nudge else null

        // Manual step 2: strength, in the direction the taste needs, unless already tried for this problem.
        val sameProblem = earlier.takeWhile { Taste.of(it.taste) == taste }
        val triedStrength = sameProblem.any { it.strengthDots != shot.strengthDots }
        val triedTemp = sameProblem.any { it.brewTemp != shot.brewTemp }
        val st = Strength.ofDots(shot.strengthDots)
        if (!triedStrength && st != null && kind != DrinkKind.AMERICANO) {
            val to = if (sour) Strength.ofDots(st.dots - 1) else Strength.ofDots(st.dots + 1)
            val tooMuch = sour && r.yield == Level.HIGH
            if (to != null && !tooMuch) {
                return advice(
                    CoachStep.STRENGTH, Source.MANUAL,
                    if (triedNote != null) Reason.OTHER_SIDE_TRIED else if (sour) Reason.SOUR_LONGER else Reason.BITTER_SHORTER,
                    st = to, tried = triedNote,
                )
            }
        }

        // Manual step 3: brew temperature, one step the way the taste needs.
        val tp = shot.brewTemp?.let { BrewTemp.of(it) }
        if (!triedTemp && tp != null && kind != DrinkKind.COLD_PRESSED) {
            val to = BrewTemp.entries.getOrNull(tp.ordinal + if (sour) 1 else -1)
            if (to != null) {
                val why = when {
                    triedNote != null -> Reason.OTHER_SIDE_TRIED
                    sour && r.yield == Level.HIGH -> Reason.SOUR_TOO_MUCH
                    else -> Reason.TEMP_FOR_TASTE
                }
                return advice(CoachStep.TEMP, Source.MANUAL, why, tp = to, tried = triedNote)
            }
        }

        // Manual levers used up: one click the taste's way (community), if not tried the other side.
        if (!noFiner && !nudgeTried && nudge != shot.grindUsed) return advice(CoachStep.GRIND_NUDGE, Source.COMMUNITY, Reason.NONE, grind = nudge)
        return advice(CoachStep.DONE_ALL, Source.MANUAL, Reason.NONE)
    }

    /** The last 3–4 weighed yields (newest first) spread over 20 % around their own median, both ways. */
    fun yieldSwings(shots: List<ShotEntity>): Boolean {
        val last = shots.mapNotNull { it.yieldMl }.take(4)
        if (last.size < 3) return false
        val m = last.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }
        val dev = last.map { (it - m) / m }
        return dev.any { it > .20 } && dev.any { it < -.20 }
    }
}
