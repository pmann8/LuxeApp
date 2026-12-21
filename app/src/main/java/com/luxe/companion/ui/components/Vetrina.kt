package com.luxe.companion.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.luxe.companion.data.machine.ExtraKind
import com.luxe.companion.data.machine.MyDrink
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.data.machine.MyLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.luxe.companion.R
import com.luxe.companion.data.Taste
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Froth
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.delay

/*
 * Proposal A "Vetrina" (owner's pick, 2026-12-09): the drink is the hero. Every drink is drawn as a lit
 * glass with its real layers, chips carry an icon, the one amber action ends in the machine's steel knob.
 * Type scale shared by every screen: sentences never under 14 sp.
 */
object TypeScale {
    val display = 40.sp
    val title = 26.sp
    val head = 20.sp
    val step = 18.sp
    val body = 16.sp
    val cap = 14.sp
    val eye = 12.sp
}

/* ---------- Drink glass ---------- */

object Liquid {
    val Coffee = Color(0xFF3E2416)
    val Crema = Color(0xFFC98A4B)
    val Americano = Color(0xFF6A4129)
    val Filter = Color(0xFF4A3220)
    val ColdBrew = Color(0xFF2E1E14)
    val Milk = Color(0xFFE6D8C2)
    val Foam = Color(0xFFF7F2EA)
    val Matcha = Color(0xFF8DB36B)
    val Ice = Color(0xFFB9C6CE)
    val Water = Color(0xFFB9D3E0)
    val Cocoa = Color(0xFF5A3424)
    val Syrup = Color(0xFF9A6638)
    val Tea = Color(0xFF8A4E24)
    val Chai = Color(0xFFB07A4C)
    val Condensed = Color(0xFFEBDDBF)
    val Gelato = Color(0xFFF3E9D2)
    val Pistachio = Color(0xFFA8B86A)
    val Lavender = Color(0xFFB7A2CC)
    val Pumpkin = Color(0xFFE0A86A)
}

enum class Vessel { CUP, MUG, TALL, TUMBLER }

/** What can sit on a drink's surface: a dome of cream first, the rest scattered over it (or over the liquid). */
enum class Topping { CREAM, DRIZZLE, COCOA, CINNAMON, SHAVINGS, NUTS }

/** One band of liquid, bottom-up. [ice] draws cubes in it; [label] names it on the recipe screen when its colour does not. */
class Layer(val f: Float, val color: Color, val ice: Boolean = false, val label: Int? = null, val text: String? = null)

/** A glass in dp at scale 1: body width and height, bottom radius, layers bottom-up. */
class GlassSpec(
    val vessel: Vessel,
    val w: Float,
    val h: Float,
    val layers: List<Layer>,
    val hot: Boolean = true,
    /** Drawn on the surface once every layer is in (owner, 2026-12-15: show what goes on top). */
    val toppings: List<Topping> = emptyList(),
) {
    val handle: Boolean get() = vessel == Vessel.CUP || vessel == Vessel.MUG
    /** Width including the handle, the size the composable takes. */
    val outerW: Float get() = if (handle) w + w * .26f else w
    val radius: Float get() = when (vessel) {
        Vessel.CUP -> w * .40f
        Vessel.MUG -> w * .26f
        Vessel.TALL -> w * .22f
        Vessel.TUMBLER -> w * .14f
    }
    val taper: Float get() = when (vessel) {
        Vessel.TALL -> .12f
        Vessel.TUMBLER -> .08f
        else -> 0f
    }
}

/** A drink's name: the one the owner typed for their own drinks, else the string resource. */
@Composable
fun drinkName(d: Drink): String = d.label ?: stringResource(d.nameRes)

/** The glass for each drink. Sizes grow with the dose so single, double and quad read at a glance. */
fun glassOf(d: Drink): GlassSpec = when (d.kind) {
    DrinkKind.ESPRESSO -> {
        val fill = when {
            d.id.startsWith("ristretto_") -> -.10f
            d.id.startsWith("lungo_") -> +.10f
            else -> 0f
        }
        when {
            (d.doseG ?: 0.0) <= 9.0 -> GlassSpec(Vessel.CUP, 54f, 40f, listOf(Layer(.42f + fill, Liquid.Coffee), Layer(.16f, Liquid.Crema)))
            (d.doseG ?: 0.0) <= 18.0 -> GlassSpec(Vessel.CUP, 60f, 44f, listOf(Layer(.52f + fill, Liquid.Coffee), Layer(.16f, Liquid.Crema)))
            else -> GlassSpec(Vessel.CUP, 68f, 48f, listOf(Layer(.62f + fill, Liquid.Coffee), Layer(.16f, Liquid.Crema)))
        }
    }
    DrinkKind.AMERICANO -> when (d.basket) {
        Basket.SINGLE -> GlassSpec(Vessel.MUG, 42f, 52f, listOf(Layer(.68f, Liquid.Americano), Layer(.08f, Liquid.Crema)))
        Basket.DOUBLE -> GlassSpec(Vessel.MUG, 46f, 56f, listOf(Layer(.72f, Liquid.Americano), Layer(.08f, Liquid.Crema)))
        else -> GlassSpec(Vessel.MUG, 52f, 60f, listOf(Layer(.78f, Liquid.Americano), Layer(.08f, Liquid.Crema)))
    }
    DrinkKind.COLD_PRESSED -> GlassSpec(
        Vessel.TUMBLER, if ((d.doseG ?: 0.0) <= 18.0) 44f else 50f, if ((d.doseG ?: 0.0) <= 18.0) 56f else 62f,
        listOf(Layer(.56f, Liquid.Coffee, ice = true), Layer(.12f, Liquid.Crema)), hot = false,
    )
    DrinkKind.FILTER -> if (d.tempControl) {
        GlassSpec(Vessel.MUG, 50f, 60f, listOf(Layer(.80f, Liquid.Filter)))
    } else {
        GlassSpec(Vessel.TUMBLER, 48f, 64f, listOf(Layer(.74f, Liquid.ColdBrew, ice = true)), hot = false)
    }
    DrinkKind.HOT_WATER -> GlassSpec(Vessel.MUG, 50f, 60f, listOf(Layer(.78f, Liquid.Water.copy(alpha = .55f))))
    DrinkKind.FROTH -> when (d.id) {
        "froth_steamed" -> GlassSpec(Vessel.TALL, 46f, 66f, listOf(Layer(.70f, Liquid.Milk), Layer(.08f, Liquid.Foam)))
        "froth_thin" -> GlassSpec(Vessel.TALL, 46f, 66f, listOf(Layer(.58f, Liquid.Milk), Layer(.20f, Liquid.Foam)))
        "froth_extra_thick" -> GlassSpec(Vessel.TALL, 46f, 66f, listOf(Layer(.30f, Liquid.Milk), Layer(.50f, Liquid.Foam)))
        "froth_cold" -> GlassSpec(Vessel.TALL, 46f, 66f, listOf(Layer(.44f, Liquid.Milk), Layer(.36f, Liquid.Foam)), hot = false)
        else -> GlassSpec(Vessel.TALL, 46f, 66f, listOf(Layer(.44f, Liquid.Milk), Layer(.36f, Liquid.Foam)))
    }
    DrinkKind.RECIPE -> d.mine?.let { myGlass(it) } ?: recipeGlass(d.id)
}

/**
 * The glass of one of the owner's drinks, from its parts: the vessel from ice and milk, each band's height from
 * its volume (coffee from the machine's preset, the milk typed, a splash for what goes in the cup).
 */
fun myGlass(m: MyDrink): GlassSpec {
    val base = m.base?.let { MachineFacts.drink(it) }
    val coffeeMl = base?.outputMl?.values?.firstOrNull() ?: 40.0
    val foamShare = when (m.froth) {
        Froth.STEAMED -> .10; Froth.THIN -> .22; Froth.THICK -> .36; Froth.EXTRA_THICK -> .50; Froth.COLD_FOAM -> .45; null -> 0.0
    }
    val kinds = MyDrinks.layers(m)
    val vol = kinds.map {
        when (it) {
            MyLayer.CUP -> 14.0
            MyLayer.COFFEE -> coffeeMl
            MyLayer.MILK -> m.milkMl * (1 - foamShare)
            MyLayer.FOAM -> m.milkMl * foamShare * 1.6
        }
    }
    val total = vol.sum().coerceAtLeast(1.0)
    val americano = base?.kind == DrinkKind.AMERICANO
    val layers = kinds.mapIndexed { i, k ->
        val f = (vol[i] / total * .80).toFloat().coerceAtLeast(.07f)
        when (k) {
            MyLayer.CUP -> m.cup.first().let { e ->
                if (e.kind == ExtraKind.OTHER) Layer(f, Liquid.Syrup, text = e.text) else Layer(f, Liquid.Syrup, label = e.kind.nameRes)
            }
            MyLayer.COFFEE -> Layer(f, if (americano) Liquid.Americano else Liquid.Coffee, ice = m.ice && !m.hasMilk)
            MyLayer.MILK -> Layer(f, Liquid.Milk, ice = m.ice)
            MyLayer.FOAM -> Layer(f, Liquid.Foam)
        }
    }
    // Cold milk poured as it is cools the drink: no steam (owner, 2026-12-15), as with ice or cold foam.
    val hot = !m.ice && m.froth != Froth.COLD_FOAM && !(m.hasMilk && m.froth == null)
    val tops = m.top.mapNotNull {
        when (it.kind) {
            ExtraKind.WHIPPED_CREAM -> Topping.CREAM
            ExtraKind.CARAMEL_DRIZZLE -> Topping.DRIZZLE
            ExtraKind.COCOA -> Topping.COCOA
            ExtraKind.CINNAMON -> Topping.CINNAMON
            ExtraKind.CHOCOLATE_SHAVINGS -> Topping.SHAVINGS
            ExtraKind.PISTACHIOS -> Topping.NUTS
            else -> null
        }
    }
    return when {
        m.ice -> GlassSpec(Vessel.TUMBLER, 48f, 70f, layers, hot = false, toppings = tops)
        m.milkMl >= 150 -> GlassSpec(Vessel.TALL, 46f, 74f, layers, hot = hot, toppings = tops)
        m.hasMilk -> GlassSpec(Vessel.CUP, 62f, 50f, layers, hot = hot, toppings = tops)
        americano -> GlassSpec(Vessel.MUG, 50f, 60f, layers, toppings = tops)
        else -> GlassSpec(Vessel.CUP, 56f, 42f, layers, toppings = tops)
    }
}

/** Recipe glasses: real layers bottom-up. Also drawn big on the recipe screen. */
fun recipeGlass(id: String): GlassSpec = when (id) {
    "recipe_cappuccino" -> GlassSpec(Vessel.CUP, 64f, 50f, listOf(Layer(.30f, Liquid.Coffee), Layer(.26f, Liquid.Milk), Layer(.30f, Liquid.Foam)))
    "recipe_latte" -> GlassSpec(Vessel.TALL, 46f, 74f, listOf(Layer(.18f, Liquid.Coffee), Layer(.60f, Liquid.Milk), Layer(.10f, Liquid.Foam)))
    "recipe_cafe_au_lait" -> GlassSpec(Vessel.MUG, 52f, 60f, listOf(Layer(.42f, Liquid.Filter), Layer(.40f, Liquid.Milk)))
    "recipe_cold_brew_foam" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.56f, Liquid.ColdBrew, ice = true), Layer(.26f, Liquid.Foam)), hot = false)
    "recipe_hot_cocoa" -> GlassSpec(Vessel.MUG, 52f, 60f, listOf(Layer(.58f, Liquid.Cocoa), Layer(.22f, Liquid.Foam)))
    "cr_matcha_cloud" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.52f, Liquid.Ice.copy(alpha = .55f), ice = true), Layer(.30f, Liquid.Matcha)), hot = false)
    "cr_matcha_hot" -> GlassSpec(Vessel.MUG, 52f, 60f, listOf(Layer(.68f, Liquid.Matcha), Layer(.12f, Liquid.Foam)))
    "cr_matcha_iced" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.16f, Liquid.Matcha), Layer(.48f, Liquid.Milk, ice = true), Layer(.16f, Liquid.Foam)), hot = false)
    "cr_brown_sugar" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.10f, Liquid.Syrup), Layer(.46f, Liquid.Milk, ice = true), Layer(.24f, Liquid.Coffee)), hot = false)
    "cr_sweet_cream" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.56f, Liquid.ColdBrew, ice = true), Layer(.26f, Liquid.Foam)), hot = false)
    "cr_cortado" -> GlassSpec(Vessel.TUMBLER, 46f, 46f, listOf(Layer(.40f, Liquid.Coffee), Layer(.30f, Liquid.Milk), Layer(.10f, Liquid.Foam)))
    "cr_marocchino" -> GlassSpec(Vessel.TUMBLER, 44f, 48f, listOf(Layer(.08f, Liquid.Cocoa), Layer(.34f, Liquid.Coffee), Layer(.20f, Liquid.Milk), Layer(.18f, Liquid.Foam)))
    "cr_mocha" -> GlassSpec(Vessel.MUG, 52f, 60f, listOf(Layer(.16f, Liquid.Cocoa, label = R.string.rc_l_chocolate), Layer(.20f, Liquid.Coffee), Layer(.36f, Liquid.Milk), Layer(.10f, Liquid.Foam)))
    "cr_honey_cinnamon" -> GlassSpec(Vessel.TALL, 46f, 72f, listOf(Layer(.08f, Liquid.Syrup, label = R.string.rc_l_honey), Layer(.18f, Liquid.Coffee), Layer(.50f, Liquid.Milk), Layer(.10f, Liquid.Foam)))
    "cr_caramel_macchiato" -> GlassSpec(Vessel.TALL, 46f, 74f, listOf(Layer(.08f, Liquid.Syrup, label = R.string.rc_l_vanilla), Layer(.46f, Liquid.Milk), Layer(.14f, Liquid.Coffee), Layer(.12f, Liquid.Foam)))
    "cr_affogato" -> GlassSpec(Vessel.CUP, 62f, 46f, listOf(Layer(.42f, Liquid.Gelato, label = R.string.rc_l_gelato), Layer(.28f, Liquid.Coffee)))
    "cr_shakerato" -> GlassSpec(Vessel.TUMBLER, 46f, 58f, listOf(Layer(.50f, Liquid.Coffee), Layer(.20f, Liquid.Crema, label = R.string.rc_l_foam)), hot = false)
    "cr_freddo_cappuccino" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.42f, Liquid.Coffee, ice = true), Layer(.34f, Liquid.Foam)), hot = false)
    "cr_spanish_latte" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.10f, Liquid.Condensed, label = R.string.rc_l_condensed), Layer(.22f, Liquid.Coffee), Layer(.46f, Liquid.Milk, ice = true)), hot = false)
    "cr_oatmeal_cookie" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.08f, Liquid.Syrup, label = R.string.rc_l_vanilla), Layer(.22f, Liquid.Coffee, ice = true), Layer(.50f, Liquid.Milk, label = R.string.rc_l_oat)), hot = false)
    "cr_espresso_tonic" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.54f, Liquid.Water, ice = true, label = R.string.rc_l_tonic), Layer(.24f, Liquid.Coffee)), hot = false)
    "cr_dirty_chai" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.22f, Liquid.Chai, label = R.string.rc_l_chai), Layer(.38f, Liquid.Milk, ice = true), Layer(.18f, Liquid.Coffee)), hot = false)
    "cr_london_fog" -> GlassSpec(Vessel.MUG, 52f, 60f, listOf(Layer(.40f, Liquid.Tea, label = R.string.rc_l_tea), Layer(.28f, Liquid.Milk), Layer(.12f, Liquid.Foam)))
    "cr_ice_cubes" -> GlassSpec(Vessel.TUMBLER, 48f, 62f, listOf(Layer(.66f, Liquid.Coffee.copy(alpha = .85f), ice = true)), hot = false)
    "cr_cookie_butter" -> GlassSpec(Vessel.TALL, 46f, 74f, listOf(Layer(.10f, Liquid.Syrup, label = R.string.rc_l_cookie_butter), Layer(.18f, Liquid.Coffee), Layer(.48f, Liquid.Milk), Layer(.12f, Liquid.Foam)))
    "cr_white_mocha" -> GlassSpec(Vessel.TALL, 46f, 74f, listOf(Layer(.12f, Liquid.Condensed, label = R.string.rc_l_white_choc), Layer(.18f, Liquid.Coffee), Layer(.46f, Liquid.Milk), Layer(.12f, Liquid.Foam)))
    "cr_pistachio_latte" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.12f, Liquid.Pistachio, label = R.string.rc_l_pistachio), Layer(.20f, Liquid.Coffee), Layer(.46f, Liquid.Milk, ice = true)), hot = false, toppings = listOf(Topping.NUTS))
    "cr_dirty_matcha" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.18f, Liquid.Matcha), Layer(.40f, Liquid.Milk, ice = true), Layer(.20f, Liquid.Coffee)), hot = false)
    "cr_proffee" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.54f, Liquid.Milk, ice = true, label = R.string.rc_l_protein), Layer(.24f, Liquid.Coffee)), hot = false)
    "cr_espresso_martini" -> GlassSpec(Vessel.TUMBLER, 46f, 58f, listOf(Layer(.56f, Liquid.Coffee), Layer(.20f, Liquid.Crema, label = R.string.rc_l_foam)), hot = false)
    "cr_maple_latte" -> GlassSpec(Vessel.TALL, 46f, 72f, listOf(Layer(.08f, Liquid.Syrup, label = R.string.rc_l_maple), Layer(.18f, Liquid.Coffee), Layer(.50f, Liquid.Milk), Layer(.10f, Liquid.Foam)))
    "cr_cheesecake_foam" -> GlassSpec(Vessel.TUMBLER, 48f, 72f, listOf(Layer(.08f, Liquid.Syrup, label = R.string.rc_l_vanilla), Layer(.38f, Liquid.Milk, ice = true, label = R.string.rc_l_oat), Layer(.16f, Liquid.Coffee), Layer(.24f, Liquid.Gelato, label = R.string.rc_l_cheesecake)), hot = false)
    "cr_vietnamese_iced" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.14f, Liquid.Condensed, label = R.string.rc_l_condensed), Layer(.62f, Liquid.ColdBrew, ice = true)), hot = false)
    "cr_salted_caramel_cold" -> GlassSpec(Vessel.TUMBLER, 48f, 72f, listOf(Layer(.06f, Liquid.Syrup, label = R.string.rc_l_caramel), Layer(.52f, Liquid.Filter, ice = true), Layer(.24f, Liquid.Foam)), hot = false, toppings = listOf(Topping.DRIZZLE))
    "cr_pumpkin_cream" -> GlassSpec(Vessel.TUMBLER, 48f, 72f, listOf(Layer(.06f, Liquid.Syrup, label = R.string.rc_l_vanilla), Layer(.52f, Liquid.ColdBrew, ice = true), Layer(.24f, Liquid.Pumpkin, label = R.string.rc_l_pumpkin)), hot = false, toppings = listOf(Topping.CINNAMON))
    "cr_vanilla_sweet_cold_brew" -> GlassSpec(Vessel.TUMBLER, 48f, 72f, listOf(Layer(.06f, Liquid.Syrup, label = R.string.rc_l_vanilla), Layer(.52f, Liquid.ColdBrew, ice = true), Layer(.24f, Liquid.Foam)), hot = false)
    "cr_lavender_oat" -> GlassSpec(Vessel.TALL, 46f, 72f, listOf(Layer(.08f, Liquid.Lavender, label = R.string.rc_l_lavender), Layer(.18f, Liquid.Coffee), Layer(.50f, Liquid.Milk, label = R.string.rc_l_oat), Layer(.10f, Liquid.Foam)))
    "cr_cinnamon_dolce" -> GlassSpec(Vessel.TALL, 46f, 72f, listOf(Layer(.08f, Liquid.Syrup, label = R.string.rc_l_cinnamon), Layer(.18f, Liquid.Coffee), Layer(.48f, Liquid.Milk), Layer(.12f, Liquid.Foam)), toppings = listOf(Topping.CINNAMON))
    "cr_iced_mocha" -> GlassSpec(Vessel.TUMBLER, 48f, 70f, listOf(Layer(.14f, Liquid.Cocoa, label = R.string.rc_l_chocolate), Layer(.20f, Liquid.Coffee), Layer(.46f, Liquid.Milk, ice = true)), hot = false)
    "cr_flat_white_cafe" -> GlassSpec(Vessel.CUP, 60f, 46f, listOf(Layer(.34f, Liquid.Coffee), Layer(.36f, Liquid.Milk), Layer(.08f, Liquid.Foam)))
    "cr_irish_cream" -> GlassSpec(Vessel.MUG, 52f, 60f, listOf(Layer(.10f, Liquid.Condensed, label = R.string.rc_l_irish), Layer(.18f, Liquid.Coffee), Layer(.44f, Liquid.Milk), Layer(.12f, Liquid.Foam)))
    else -> GlassSpec(Vessel.TALL, 46f, 70f, listOf(Layer(.28f, Liquid.Coffee), Layer(.48f, Liquid.Milk), Layer(.10f, Liquid.Foam))) // flat white
}

private val Pour = CubicBezierEasing(.22f, 1f, .36f, 1f)

/**
 * A lit glass with its layers. Pours in once (1.4 s, after [delayMs]); hot drinks steam. The steam and the
 * amber floor glow are drawn outside the glass bounds, so leave room above and below.
 * All animation is read in the draw phase only: no recomposition per frame.
 */
@Composable
fun DrinkGlass(
    spec: GlassSpec,
    scale: Float = 1f,
    modifier: Modifier = Modifier,
    steam: Boolean = spec.hot,
    glow: Boolean = true,
    pour: Boolean = true,
    delayMs: Long = 0,
) {
    val c = LocalLuxe.current
    val level = remember { Animatable(if (pour) 0f else 1f) }
    if (pour) {
        LaunchedEffect(Unit) {
            delay(delayMs)
            level.animateTo(1f, tween(1400, easing = Pour))
        }
    }
    val rise = if (steam) {
        rememberInfiniteTransition(label = "steam").animateFloat(
            0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "rise",
        )
    } else null
    Canvas(modifier.size((spec.outerW * scale).dp, (spec.h * scale).dp)) {
        val s = scale * density
        val w = spec.w * s
        val h = spec.h * s
        if (glow) floorGlow(w, h, s)
        glassBody(spec, w, h, s, level.value, c.edge, c.isLight)
        rise?.let { steamWisps(w, s, it.value, c.wisp) }
    }
}

/**
 * The recipe glass that fills with the steps: layer i is poured to [fills] (animated), the layer at [glowAt]
 * glows, and while it pours a stream falls into the glass from above (leave ~48 dp of room on top).
 */
@Composable
fun StagedGlass(spec: GlassSpec, scale: Float, fills: List<Float>, glowAt: Int, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val anim = fills.mapIndexed { i, f -> animateFloatAsState(f, tween(if (f > 0f) 1300 else 650, easing = Pour), label = "layer$i") }
    val any = fills.any { it > 0f }
    // The layer the open step is about to pour breathes in grey (owner, 2026-12-12: no dashed outlines).
    val breathe by rememberInfiniteTransition(label = "next").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b",
    )
    val rise = if (spec.hot && any) {
        rememberInfiniteTransition(label = "steam").animateFloat(
            0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "rise",
        )
    } else null
    Canvas(modifier.size((spec.outerW * scale).dp, (spec.h * scale).dp)) {
        val s = scale * density
        val w = spec.w * s
        val h = spec.h * s
        val now = FloatArray(anim.size) { anim[it].value }
        floorGlow(w, h, s)
        // Stream: the layer still on its way up gets a pour from above, in its colour.
        val pouring = now.indices.firstOrNull { fills[it] > 0f && now[it] < fills[it] - .02f }
        if (pouring != null) {
            var top = h
            spec.layers.forEachIndexed { i, l -> top -= h * l.f * now[i] }
            val sw = 9f * s
            drawRoundRect(
                Brush.verticalGradient(listOf(spec.layers[pouring].color.copy(alpha = .75f), spec.layers[pouring].color), startY = -48f * s, endY = top),
                Offset(w / 2f - sw / 2f, -48f * s), Size(sw, top + 48f * s), CornerRadius(sw / 2f),
            )
        }
        glassBody(spec, w, h, s, 1f, c.edge, c.isLight, now, glowAt, c.fill.copy(alpha = .55f), c.mute, breathe)
        rise?.let { steamWisps(w, s, it.value, c.wisp) }
    }
}

private fun DrawScope.floorGlow(w: Float, h: Float, s: Float) {
    val gw = w * 1.9f
    val gh = 18f * s
    val cx = w / 2f
    val cy = h + 1f * s
    scale(1f, gh / gw, Offset(cx, cy)) {
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFE8B26A).copy(alpha = .50f), Color(0xFFE8B26A).copy(alpha = .18f), Color.Transparent),
                center = Offset(cx, cy), radius = gw / 2f,
            ),
            radius = gw / 2f, center = Offset(cx, cy),
        )
    }
}

private fun glassPath(w: Float, h: Float, r: Float, taper: Float): Path {
    val inset = w * taper / 2f
    return Path().apply {
        moveTo(0f, 0f)
        lineTo(inset, h - r)
        quadraticTo(inset, h, inset + r, h)
        lineTo(w - inset - r, h)
        quadraticTo(w - inset, h, w - inset, h - r)
        lineTo(w, 0f)
        close()
    }
}

private fun DrawScope.glassBody(
    spec: GlassSpec, w: Float, h: Float, s: Float, level: Float, edge: Color, light: Boolean,
    fills: FloatArray? = null, glowAt: Int = -1, glowColor: Color = Color.Transparent,
    pendingColor: Color = Color.Gray, breathe: Float = 0f,
) {
    val r = spec.radius * s
    val body = glassPath(w, h, r, spec.taper)
    clipPath(body) {
        // The empty glass: a faint horizontal sheen.
        drawRect(
            Brush.horizontalGradient(
                0f to Color.White.copy(alpha = .07f), .4f to Color.White.copy(alpha = .02f), 1f to Color.White.copy(alpha = .09f),
                startX = 0f, endX = w,
            ),
        )
        // Liquid, bottom-up. Poured whole: each layer starts when the one below is full. Staged ([fills]): each
        // layer holds its own share, stacked; what is still to come is a faint grey block above, the next one breathing.
        val total = spec.layers.sumOf { it.f.toDouble() }.toFloat()
        var poured = level * total
        var y = h
        var glowY = -1f
        spec.layers.forEachIndexed { i, l ->
            val part = if (fills != null) l.f * fills[i].coerceIn(0f, 1f) else poured.coerceIn(0f, l.f)
            poured -= part
            if (part <= 0f) return@forEachIndexed
            val lh = h * part
            drawRect(l.color, Offset(0f, y - lh), Size(w, lh))
            if (l.ice) iceCubes(w, y - lh, lh, s)
            y -= lh
            if (i == glowAt) glowY = y
        }
        if (fills != null) {
            var dy = y
            spec.layers.forEachIndexed { i, l ->
                val left = l.f * (1f - fills[i].coerceIn(0f, 1f))
                if (left * h < 3f * s) return@forEachIndexed
                val lh = h * left
                val a = if (i == glowAt) .14f + .22f * breathe else .10f
                drawRect(pendingColor.copy(alpha = a), Offset(0f, dy - lh), Size(w, lh))
                // A hairline between blocks still to come, so each layer reads as its own.
                drawLine(pendingColor.copy(alpha = .22f), Offset(0f, dy - lh), Offset(w, dy - lh), 1f * s)
                dy -= lh
            }
        }
        if (glowY >= 0f) {
            // The layer being poured now glows at its surface.
            val gh = 16f * s
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, glowColor), startY = glowY - gh, endY = glowY + 2f * s), Offset(0f, glowY - gh), Size(w, gh + 2f * s))
        }
        if (y < h) {
            // Surface line of the top layer.
            drawLine(Color.White.copy(alpha = .35f), Offset(0f, y + .75f * s), Offset(w, y + .75f * s), 1.2f * s)
            val full = if (fills != null) fills.all { it >= .99f } else level >= .99f
            if (full && spec.toppings.isNotEmpty()) toppings(spec.toppings, w, y, h, s)
        }
        // Volume: darker sides, lighter middle.
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = .22f), .28f to Color.Transparent, .72f to Color.Transparent,
                1f to Color.Black.copy(alpha = .26f), startX = 0f, endX = w,
            ),
        )
        // Highlight streak on the left.
        val hx = w * .16f
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = .45f), Color.White.copy(alpha = 0f)), startY = h * .08f, endY = h * .86f),
            topLeft = Offset(hx, h * .08f),
            size = Size(4.5f * s, h * .78f),
            cornerRadius = CornerRadius(3f * s),
        )
    }
    // Rim without the top edge.
    val stroke = 2f * s
    val inset = w * spec.taper / 2f
    val half = stroke / 2f
    val rim = Path().apply {
        moveTo(half, 0f)
        lineTo(inset + half, h - r)
        quadraticTo(inset + half, h - half, inset + r, h - half)
        lineTo(w - inset - r, h - half)
        quadraticTo(w - inset - half, h - half, w - inset - half, h - r)
        lineTo(w - half, 0f)
    }
    val rimColor = if (light) edge else edge.copy(alpha = .42f)
    drawPath(rim, rimColor, style = Stroke(stroke, cap = StrokeCap.Round))
    if (spec.handle) {
        val hw = w * .24f
        val top = h * (if (spec.vessel == Vessel.CUP) .18f else .20f)
        val bottom = h * (if (spec.vessel == Vessel.CUP) .62f else .70f)
        val handle = Path().apply {
            moveTo(w - half, top)
            cubicTo(w + hw, top, w + hw, bottom, w - inset - half - (if (spec.vessel == Vessel.CUP) w * .04f else 0f), bottom)
        }
        drawPath(handle, rimColor, style = Stroke(stroke * 1.1f, cap = StrokeCap.Round))
    }
}

/** The toppings on a surface at [surface]: cream as a dome, the rest scattered along it (on the cream if any). */
private fun DrawScope.toppings(tops: List<Topping>, w: Float, surface: Float, h: Float, s: Float) {
    val ch = if (Topping.CREAM in tops) minOf(h * .22f, surface * .92f) else 0f
    // Height of the top at x (0..1): the dome's flat-topped curve, or the flat surface.
    fun at(fx: Float): Float {
        val u = 2f * fx - 1f
        return surface - ch * (1f - u * u * u * u)
    }
    if (ch > 0f) {
        val dome = Path().apply {
            moveTo(0f, surface + 1f * s)
            var i = 0
            while (i <= 24) { val fx = i / 24f; lineTo(w * fx, at(fx)); i++ }
            lineTo(w, surface + 1f * s)
            close()
        }
        drawPath(dome, Brush.verticalGradient(listOf(Color(0xFFFFFBF5), Color(0xFFEFE6D8)), startY = surface - ch, endY = surface))
        // Piping lines so it reads as whipped cream, not foam.
        for (k in 1..2) {
            val inset = w * (.08f + .13f * k)
            val yy = surface - ch * (.30f + .28f * k)
            drawPath(
                Path().apply { moveTo(inset, yy + ch * .22f); quadraticTo(w / 2f, yy - ch * .06f, w - inset, yy + ch * .22f) },
                Color(0xFFD6C8B2), style = Stroke(1.1f * s, cap = StrokeCap.Round),
            )
        }
    }
    // Scattered spots: x spread by the golden ratio, depth by another sequence, the same on every draw.
    fun spots(n: Int, from: Float, to: Float, depth: Float, seed: Float = 0f) = (0 until n).map { i ->
        val fx = from + (to - from) * ((.13f + seed + i * .618034f) % 1f)
        val fy = (.29f + seed + i * .414214f) % 1f
        Offset(w * fx, at(fx) + (fy * depth - .8f) * s)
    }
    tops.forEach { t ->
        when (t) {
            Topping.CREAM -> Unit
            Topping.DRIZZLE -> for (pass in 0..1) {
                // Two thin threads that wander across and cross each other.
                val path = Path()
                val n = 28
                for (i in 0..n) {
                    val fx = .08f + .84f * i / n
                    val wave = kotlin.math.sin((fx * 13f + pass * 2.1f).toDouble()).toFloat()
                    val p = Offset(w * fx, at(fx) + (1.2f + wave * 1.6f + pass * .8f) * s)
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, Color(0xFFB8732E).copy(alpha = .92f), style = Stroke(1.3f * s, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            Topping.COCOA, Topping.CINNAMON -> {
                val col = if (t == Topping.COCOA) Color(0xFF4A2A1C) else Color(0xFF9A5A2E)
                spots(46, .06f, .94f, 4.2f).forEachIndexed { i, p ->
                    drawCircle(col.copy(alpha = .55f + .4f * ((i * .37f) % 1f)), (.45f + .35f * ((i * .61f) % 1f)) * s, p)
                }
            }
            Topping.SHAVINGS -> spots(14, .10f, .90f, 4f, .2f).forEachIndexed { i, p ->
                val len = (2.2f + 2.4f * ((i * .53f) % 1f)) * s
                rotate(-40f + 80f * ((i * .71f) % 1f), p) {
                    drawRoundRect(Color(0xFF3A2014), Offset(p.x - len / 2f, p.y - .6f * s), Size(len, 1.2f * s), CornerRadius(.6f * s))
                }
            }
            Topping.NUTS -> spots(12, .10f, .90f, 3.6f, .4f).forEachIndexed { i, p ->
                val g = if (i % 3 == 0) Color(0xFF6E8F3E) else Color(0xFF9DBB64)
                rotate(-30f + 60f * ((i * .43f) % 1f), p) {
                    drawOval(g, Offset(p.x - 1.4f * s, p.y - .9f * s), Size(2.8f * s, 1.8f * s))
                }
            }
        }
    }
}

private fun DrawScope.iceCubes(w: Float, top: Float, lh: Float, s: Float) {
    val cube = minOf(w * .30f, lh * .42f)
    if (cube < 4f * s) return
    val spots = listOf(.16f to .20f, .52f to .08f, .30f to .56f, .60f to .50f)
    spots.forEach { (fx, fy) ->
        val x = w * fx
        val y = top + lh * fy
        if (y + cube > top + lh) return@forEach
        drawRoundRect(Color.White.copy(alpha = .20f), Offset(x, y), Size(cube, cube), CornerRadius(2.5f * s))
        drawRoundRect(Color.White.copy(alpha = .55f), Offset(x, y), Size(cube, cube), CornerRadius(2.5f * s), style = Stroke(1f * s))
    }
}

private fun DrawScope.steamWisps(w: Float, s: Float, t: Float, wisp: Color) {
    val xs = floatArrayOf(.38f, .60f)
    val heights = floatArrayOf(24f, 18f)
    val phases = floatArrayOf(0f, .45f)
    for (i in 0..1) {
        val p = (t + phases[i]) % 1f
        val a = if (p < .4f) p / .4f else (1f - p) / .6f
        val len = heights[i] * s * (.75f + .35f * p)
        val x = w * xs[i] + 3f * s * p
        val bottom = -3f * s + (8f - 20f * p) * s
        val sway = 3.5f * s * (if (i == 0) 1f else -1f)
        // A soft S curve rather than a straight stick.
        val path = Path().apply {
            moveTo(x, bottom)
            cubicTo(x + sway, bottom - len * .33f, x - sway, bottom - len * .66f, x + sway * .5f, bottom - len)
        }
        drawPath(
            path,
            Brush.verticalGradient(
                listOf(Color.Transparent, wisp.copy(alpha = wisp.alpha * a), Color.Transparent),
                startY = bottom - len, endY = bottom,
            ),
            style = Stroke(2.6f * s, cap = StrokeCap.Round),
        )
    }
}

/* ---------- Chips and tags ---------- */

/** Fact tag (.a-tag): 32 dp, a muted label and an ink value, e.g. "Macina 13". */
@Composable
fun Tag(value: String, label: String? = null, modifier: Modifier = Modifier, valueColor: Color = LocalLuxe.current.ink, height: Dp = 32.dp) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(height / 2)
    Row(
        modifier.height(height).clip(shape).background(c.chip).border(1.dp, c.line, shape).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label != null) Txt(label, size = 14.sp, weight = FontWeight.Medium, color = c.mute, maxLines = 1)
        Txt(value, size = 14.sp, weight = FontWeight.SemiBold, color = valueColor, maxLines = 1)
    }
}

fun tasteColor(t: Taste, c: com.luxe.companion.ui.theme.LuxeColors): Color = when (t) {
    Taste.SOUR -> c.sour
    Taste.BALANCED -> c.bal
    Taste.BITTER -> c.bit
}

/** Taste chip (.a-taste): a coloured dot and the word. Null = not rated yet ("Da valutare", amber outline). */
@Composable
fun TasteChip(taste: Taste?, label: String, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(17.dp)
    Row(
        modifier.height(34.dp).clip(shape).background(c.chip)
            .border(1.dp, if (taste == null) c.acc else c.line, shape)
            .padding(start = 8.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(18.dp)) {
            if (taste == null) drawCircle(c.acc, radius = size.minDimension / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            else drawCircle(tasteColor(taste, c))
        }
        Txt(label, size = 14.sp, weight = FontWeight.Bold, color = if (taste == null) c.acc else c.ink, maxLines = 1)
    }
}

/* ---------- Notes, steps, segments ---------- */

/** Amber "!" disc. */
@Composable
fun BangDisc(size: Dp = 30.dp) {
    val c = LocalLuxe.current
    Box(Modifier.size(size).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) {
        H("!", (size.value * .5f).sp, color = c.onFill, maxLines = 1)
    }
}

/**
 * Snackbar (.snack): a glass bar at the top of a screen saying why something is switched off and what to do about it.
 * "!" disc, then [content] (text and one quiet action, or a field while the action is under way).
 */
@Composable
fun Snackbar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.heightIn(min = 52.dp).glass(26.dp).padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BangDisc(30.dp)
        content()
    }
}

/**
 * Feedback note (.a-note): "!" disc and 16 sp text. [inline] = amber-tinted band inside a step card;
 * otherwise a glass card of its own.
 */
@Composable
fun NoteCard(text: AnnotatedString, modifier: Modifier = Modifier, inline: Boolean = false, size: TextUnit = 16.sp) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(if (inline) 14.dp else 18.dp)
    Row(
        modifier
            .fillMaxWidth()
            .then(if (inline) Modifier.clip(shape).background(c.fill.copy(alpha = if (c.isLight) .18f else .12f)) else Modifier.glass(shape))
            .padding(horizontal = if (inline) 12.dp else 14.dp, vertical = if (inline) 9.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(if (inline) 10.dp else 12.dp),
        verticalAlignment = if (inline) Alignment.CenterVertically else Alignment.Top,
    ) {
        BangDisc(if (inline) 24.dp else 30.dp)
        Txt(text, Modifier.weight(1f).padding(top = if (inline) 0.dp else 4.dp), size = size, color = c.ink, lineHeight = size * 1.38f)
    }
}

@Composable
fun NoteCard(text: String, modifier: Modifier = Modifier, inline: Boolean = false, size: TextUnit = 16.sp) =
    NoteCard(AnnotatedString(text), modifier, inline, size)

/** Amber step number disc. */
@Composable
fun NumberDisc(n: String, size: Dp = 38.dp, done: Boolean = false) {
    val c = LocalLuxe.current
    Box(
        Modifier.size(size).clip(CircleShape).background(if (done) c.hover else c.fill),
        contentAlignment = Alignment.Center,
    ) {
        if (done) LuxeIcon(Icons.Check, size * .5f, c.acc)
        else H(n, (size.value * .45f).sp, color = c.onFill, maxLines = 1, tabular = true)
    }
}

/** Progress dots: the current step is a short amber bar. */
@Composable
fun ProgressDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until count) {
            Box(
                Modifier
                    .size(if (i == current) 22.dp else 6.dp, 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (i == current) c.fill else if (i < current) c.acc.copy(alpha = .45f) else c.track),
            )
        }
    }
}

/** Glass segmented control: 38 dp segments, the selected one inverted; [fill] = equal shares of the width. */
@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, fill: Boolean = false, onSelect: (Int) -> Unit) {
    val c = LocalLuxe.current
    Row(modifier.glass(22.dp).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .then(if (fill) Modifier.weight(1f) else Modifier)
                    .press { onSelect(i) }
                    .height(38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(if (on) c.inv else Color.Transparent)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Txt(label, size = 14.sp, weight = if (on) FontWeight.Bold else FontWeight.SemiBold, color = if (on) c.onInv else c.soft, maxLines = 1)
            }
        }
    }
}

/** Day header of a grouped list: "OGGI" on the left, "2 shot" on the right. */
@Composable
fun DayHeader(left: String, right: String, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    Row(modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Lab(left, Modifier.weight(1f), color = c.mute)
        Lab(right, color = c.mute)
    }
}

/** Big tabular figure with a small unit (.a-big) and an optional caption under it. */
@Composable
fun BigFigure(
    value: String,
    unit: String = "",
    caption: String? = null,
    modifier: Modifier = Modifier,
    color: Color = LocalLuxe.current.ink,
    size: TextUnit = 22.sp,
    align: Alignment.Horizontal = Alignment.Start,
) {
    val c = LocalLuxe.current
    Column(modifier, horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            H(value, size, color = color, tabular = true, maxLines = 1)
            if (unit.isNotEmpty()) Txt(unit, Modifier.padding(bottom = 2.dp), size = 14.sp, weight = FontWeight.Medium, color = c.mute, maxLines = 1)
        }
        if (caption != null) Txt(caption, size = 14.sp, color = c.mute, maxLines = 1)
    }
}

/** Round glass icon button, 44 dp by default. */
@Composable
fun RoundIcon(
    icon: IconSpec,
    description: String,
    modifier: Modifier = Modifier,
    tint: Color = LocalLuxe.current.ink,
    size: Dp = 44.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier.press(onClick = onClick).size(size).glass(CircleShape).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { LuxeIcon(icon, size * (20f / 44f), tint) }
}

/** Card title row: eyebrow on the left, anything on the right. */
@Composable
fun CardHead(eyebrow: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Lab(eyebrow, Modifier.weight(1f))
        trailing()
    }
}

/** Builds "label **value**" with the value bold in ink. */
@Composable
fun boldParts(vararg parts: Pair<String, Boolean>, bold: Color = LocalLuxe.current.ink): AnnotatedString = buildAnnotatedString {
    parts.forEach { (t, b) -> if (b) withStyle(SpanStyle(color = bold, fontWeight = FontWeight.Bold)) { append(t) } else append(t) }
}

/** Marks every **…** span of a sentence bold in ink (amounts inside instructions). */
@Composable
fun markBold(text: String, bold: Color = LocalLuxe.current.ink): AnnotatedString = buildAnnotatedString {
    val parts = text.split("**")
    parts.forEachIndexed { i, p ->
        if (i % 2 == 1) withStyle(SpanStyle(color = bold, fontWeight = FontWeight.Bold)) { append(p) } else append(p)
    }
}

/**
 * One font size for a set of texts sharing a width: the largest size, from [max] down to [min], at which
 * every text fits on one line. Tiles in a grid all use it, so they never differ by their text (owner,
 * 2026-12-09: "everything should be adapted to the worst case"). Returns null when even [min] is too big:
 * then give every text two lines.
 */
@Composable
fun fitOneLine(texts: List<String>, widthPx: Int, max: TextUnit, min: TextUnit, heading: Boolean = true): TextUnit? {
    val measurer = rememberTextMeasurer()
    return remember(texts, widthPx, max, min, heading) {
        var sz = max.value
        while (sz >= min.value) {
            val style = TextStyle(
                fontFamily = if (heading) Jakarta else DmSans,
                fontWeight = FontWeight.Bold,
                fontSize = sz.sp,
                letterSpacing = if (heading) (-0.015).em else 0.em,
            )
            val fits = texts.all { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width <= widthPx }
            if (fits) return@remember sz.sp
            sz -= .5f
        }
        null
    }
}

/** Fixed-height slot so a row of cards keeps the same layout whatever the text. */
@Composable
fun Slot(height: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.TopStart) { content() }
}

@Composable
fun Gap(w: Dp = 0.dp, h: Dp = 0.dp) = Spacer(Modifier.width(w).height(h))

/**
 * Name of a tile in a slot as tall as [lines] lines, text sitting on the bottom of the slot: a short name
 * in a two-line grid keeps the glass and the spec line exactly where every other tile has them.
 */
@Composable
fun TileName(text: String, size: TextUnit, lines: Int, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    val lineH = size * 1.15f
    Box(
        modifier.fillMaxWidth().heightIn(min = with(androidx.compose.ui.platform.LocalDensity.current) { (lineH * lines).toDp() }),
        contentAlignment = if (align == TextAlign.Center) Alignment.BottomCenter else Alignment.BottomStart,
    ) {
        androidx.compose.foundation.text.BasicText(
            text = text,
            style = TextStyle(
                color = LocalLuxe.current.ink,
                fontSize = size,
                fontFamily = Jakarta,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.015).em,
                lineHeight = lineH,
                textAlign = align,
            ),
            maxLines = lines,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/** Fades the last [from]..1 of the height out: a scrolling column shows it continues instead of a hard cut. */
fun Modifier.fadeBottom(from: Float = .84f): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Black, from to Color.Black, 1f to Color.Transparent),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }

/**
 * The microphone at work, the same row everywhere (grind step, brew step, timer; owner 2026-12-12: "two
 * different designs, why?"): a pulsing amber dot while listening, a solid one when the sound is heard,
 * the words, and a meter of how loud that sound is over the room.
 */
@Composable
fun EarRow(text: String, heard: Boolean, level: () -> Float, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    var shown by androidx.compose.runtime.mutableFloatStateOf(0f)
    LaunchedEffect(Unit) {
        while (true) {
            shown = level()
            kotlinx.coroutines.delay(100)
        }
    }
    val meter by animateFloatAsState(shown, tween(100), label = "level")
    val pulse = rememberInfiniteTransition(label = "ear").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "p")
    Row(
        modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(14.dp))
            .background(c.fill.copy(alpha = if (c.isLight) .16f else .10f)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(18.dp).drawWithContent {
                val r = size.minDimension / 2f
                if (!heard) drawCircle(c.fill.copy(alpha = .5f * (1f - pulse.value)), radius = r * (.45f + .55f * pulse.value))
                drawCircle(c.fill, radius = r * .42f)
            },
        )
        Txt(text, size = 14.sp, weight = FontWeight.SemiBold, color = if (heard) c.acc else c.ink, maxLines = 1, minSize = 12.sp)
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(meter).background(c.fill))
        }
    }
}

/** Segments lit per digit, in the order a (top), b (top right), c, d (bottom), e, f (top left), g (middle). */
private val SEGMENTS = mapOf(
    '0' to "abcdef", '1' to "bc", '2' to "abdeg", '3' to "abcdg", '4' to "bcfg", '5' to "acdfg",
    '6' to "acdefg", '7' to "abc", '8' to "abcdefg", '9' to "abcdfg", '-' to "g", ' ' to "",
)

/**
 * Digits the way the machine's display draws them (owner, 2026-12-12: "the style of the font should be THE
 * SAME of the machine"): seven bevelled segments with small gaps, lit blue-white with a faint glow; the
 * unlit segments show as a ghost, like on a real LCD.
 */
@Composable
fun LcdDigits(text: String, height: Dp, modifier: Modifier = Modifier, lit: Color = Color(0xFFE3ECF7), glow: Boolean = true) {
    val digitW = height * .56f
    val gap = height * .16f
    Canvas(modifier.size(width = digitW * text.length + gap * (text.length - 1).coerceAtLeast(0), height = height)) {
        val w = digitW.toPx()
        val h = size.height
        val t = h * .13f          // segment thickness
        val s = t * .22f          // gap between segments
        val half = h / 2
        fun seg(x0: Float, k: Char): Path = Path().apply {
            val ht = t / 2
            when (k) {
                'a', 'g', 'd' -> {
                    val y = when (k) { 'a' -> ht; 'g' -> half; else -> h - ht }
                    val l = x0 + ht + s; val r = x0 + w - ht - s
                    moveTo(l, y); lineTo(l + ht, y - ht); lineTo(r - ht, y - ht); lineTo(r, y); lineTo(r - ht, y + ht); lineTo(l + ht, y + ht); close()
                }
                else -> {
                    val x = if (k == 'b' || k == 'c') x0 + w - ht else x0 + ht
                    val (top, bot) = if (k == 'b' || k == 'f') ht + s to half - s else half + s to h - ht - s
                    moveTo(x, top); lineTo(x + ht, top + ht); lineTo(x + ht, bot - ht); lineTo(x, bot); lineTo(x - ht, bot - ht); lineTo(x - ht, top + ht); close()
                }
            }
        }
        text.forEachIndexed { i, ch ->
            val x0 = i * (w + gap.toPx())
            val on = SEGMENTS[ch] ?: ""
            for (k in "abcdefg") {
                val p = seg(x0, k)
                if (k in on) {
                    if (glow) drawPath(p, lit.copy(alpha = .22f), style = Stroke(t * .9f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawPath(p, lit)
                } else drawPath(p, Color.White.copy(alpha = .045f))
            }
        }
    }
}
