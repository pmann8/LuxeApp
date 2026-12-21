package com.luxe.companion.data

import android.app.Application
import android.graphics.Bitmap
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.gemini.BagScanner
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** The bag: `bean.meta.<id>` JSON, the label reader's answer checked, roast level → _h06, the photo-only fallback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BeanMetaTest {
    private val today = LocalDate.of(2026, 12, 21)

    @Test fun metaRoundTrip() {
        val m = BeanMeta("Mokador", RoastLevel.DARK, "Brasile, India", "Cacao, nocciola", "bag_3.jpg")
        assertEquals(m, BeanMeta.fromJson(m.toJson()))
        val j = JSONObject(m.toJson())
        assertEquals("dark", j.getString("roastLevel"))
        assertEquals("bag_3.jpg", j.getString("photo"))
        assertEquals("bean.meta.3", BeanMeta.key(3))
        assertEquals("bag_3.jpg", BeanMeta.photoName(3))
    }

    @Test fun metaReadsWhatTheWebWrites() {
        // The web stores the thumbnail as a data URL and leaves unset fields out or null.
        val web = """{"roaster":"  Rubra ","roastLevel":"light","origin":null,"notes":"","photo":"data:image/jpeg;base64,/9j/AA=="}"""
        val m = BeanMeta.fromJson(web)!!
        assertEquals("Rubra", m.roaster)
        assertEquals(RoastLevel.LIGHT, m.roastLevel)
        assertNull(m.origin)
        assertNull(m.notes)
        assertTrue(m.photo!!.startsWith("data:image/jpeg"))
    }

    @Test fun metaBrokenOrMissing() {
        assertNull(BeanMeta.fromJson("not json"))
        assertNull(BeanMeta.fromJson(null))
        assertEquals(BeanMeta(), BeanMeta.of(emptyMap(), 1))
        assertEquals(RoastLevel.MEDIUM, BeanMeta.of(mapOf("bean.meta.1" to """{"roastLevel":"medium"}"""), 1).roastLevel)
        assertNull(BeanMeta.fromJson("""{"roastLevel":"burnt"}""")!!.roastLevel)
        assertTrue(BeanMeta().isEmpty)
    }

    @Test fun metaCleanTrimsAndCaps() {
        val m = BeanMeta("  a   b  ", null, "x".repeat(200), "   ", null).clean()
        assertEquals("a b", m.roaster)
        assertEquals(BeanMeta.ORIGIN_MAX, m.origin!!.length)
        assertNull(m.notes)
    }

    @Test fun roastLevelSetsTemperature() {
        // Manual: lighter roasts take more heat. light → HI, medium → M, dark → LO.
        assertEquals(BrewTemp.HI, RoastLevel.LIGHT.temp)
        assertEquals(BrewTemp.M, RoastLevel.MEDIUM.temp)
        assertEquals(BrewTemp.LO, RoastLevel.DARK.temp)
        assertEquals(BrewTemp.HI, BagScan(roastLevel = RoastLevel.LIGHT).temp)
        assertNull(BagScan(name = "x").temp)
    }

    @Test fun roastLevelGuessesLabelWords() {
        assertEquals(RoastLevel.DARK, RoastLevel.guess("Medium-Dark"))
        assertEquals(RoastLevel.DARK, RoastLevel.guess("tostatura scura"))
        assertEquals(RoastLevel.DARK, RoastLevel.guess("Espresso roast"))
        assertEquals(RoastLevel.LIGHT, RoastLevel.guess("Blonde"))
        assertEquals(RoastLevel.LIGHT, RoastLevel.guess("hell"))
        assertEquals(RoastLevel.MEDIUM, RoastLevel.guess("Mittel"))
        assertNull(RoastLevel.guess(""))
        assertNull(RoastLevel.guess("unknown"))
    }

    @Test fun parseFullAnswer() {
        val r = BagScan.parse(
            """{"name":"Kiambu AA","roaster":"Torrefazione Rubra","origin":"Kenya","roastLevel":"light","roastDate":"2026-12-12","notes":"Ribes, pompelmo"}""",
            today,
        )!!
        assertEquals("Kiambu AA", r.name)
        assertEquals("Torrefazione Rubra", r.roaster)
        assertEquals("Kenya", r.origin)
        assertEquals(RoastLevel.LIGHT, r.roastLevel)
        assertEquals(LocalDate.of(2026, 12, 12), r.roastDate)
        assertEquals("Ribes, pompelmo", r.notes)
        assertEquals(BrewTemp.HI, r.temp)
    }

    @Test fun parsePartialAnswer() {
        val r = BagScan.parse("""```json
            {"name":"Super Crema","roaster":"Lavazza","origin":null,"roastLevel":null,"roastDate":null,"notes":null}
        ```""", today)!!
        assertEquals("Super Crema", r.name)
        assertEquals("Lavazza", r.roaster)
        assertNull(r.origin)
        assertNull(r.roastLevel)
        assertNull(r.roastDate)
        // Only a roast date: still a result.
        assertEquals(LocalDate.of(2026, 11, 30), BagScan.parse("""{"roastDate":"2026-11-30"}""", today)!!.roastDate)
    }

    @Test fun parseDropsBadFields() {
        val r = BagScan.parse(
            """{"name":"${"N".repeat(80)}","roaster":"null","roastLevel":"extra","roastDate":"2027-03-01","notes":"-"}""",
            today,
        )!!
        assertEquals(BagScan.NAME_MAX, r.name!!.length)
        assertNull(r.roaster)
        assertNull(r.roastLevel)
        assertNull(r.roastDate) // in the future: a best-before date
        assertNull(r.notes)
        assertNull(BagScan.parse("""{"name":"x","roastDate":"2023-01-10"}""", today)!!.roastDate) // older than two years
        assertNull(BagScan.parse("""{"name":"x","roastDate":"12/12/2026"}""", today)!!.roastDate)
        assertNull(BagScan.parse("""{"name":"x","roastDate":"2026-02-30"}""", today)!!.roastDate)
    }

    @Test fun parseInvalidAnswer() {
        assertNull(BagScan.parse("", today))
        assertNull(BagScan.parse(null, today))
        assertNull(BagScan.parse("Sorry, I can't read this label.", today))
        assertNull(BagScan.parse("""["light"]""", today))
        assertNull(BagScan.parse("""{"name":null,"roaster":null,"origin":null,"roastLevel":null,"roastDate":null,"notes":null}""", today))
    }

    @Test fun requestAsksForTheSchemaInTheActiveLanguage() {
        val schema = BagScanner.schema()
        assertEquals(6, schema.getJSONArray("required").length())
        assertEquals(3, schema.getJSONObject("properties").getJSONObject("roastLevel").getJSONArray("enum").length())
        assertTrue(BagScanner.prompt("de", today).contains("German"))
        assertTrue(BagScanner.prompt("it", today).contains("2026-12-21"))
        val body = JSONObject(String(BagScanner.body(byteArrayOf(1, 2, 3), "fr", today)))
        val cfg = body.getJSONObject("generationConfig")
        assertEquals("application/json", cfg.getString("response_mime_type"))
        assertNotNull(cfg.getJSONObject("response_schema"))
        val parts = body.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        assertEquals("image/jpeg", parts.getJSONObject(1).getJSONObject("inline_data").getString("mime_type"))
        // Thought parts are skipped when the answer is read.
        val resp = """{"candidates":[{"content":{"parts":[{"text":"thinking","thought":true},{"text":"{\"name\":\"A\"}"}]}}]}"""
        assertEquals("""{"name":"A"}""", BagScanner.textOf(resp))
    }

    @Test fun offlineKeepsThePhotoOnly() {
        // A build with gemini.key in local.properties has a key: this test is about having none.
        org.junit.Assume.assumeTrue(com.luxe.companion.BuildConfig.GEMINI_KEY.isBlank())
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = LuxeViewModel(app)
        val raw = File(app.cacheDir, "raw_bag.jpg")
        Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF8C5A36.toInt()) }
            .let { b -> raw.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
        vm.scanBag(raw)
        val until = System.currentTimeMillis() + 10_000
        while (vm.bagScan.value?.busy != false && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val ui = vm.bagScan.value!!
        assertFalse(ui.busy)
        assertTrue(ui.noKey)
        assertNull(ui.scan)
        assertNull(ui.failure)
        val thumb = ui.thumb!!
        assertTrue(thumb.exists())
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(thumb.path, bounds)
        assertEquals(480, maxOf(bounds.outWidth, bounds.outHeight))
        assertFalse(raw.exists())
        vm.clearBagScan()
        assertNull(vm.bagScan.value)
    }
}
