/*
 * Every GeckoLib model and animation in the assets, read with GeckoLib's own loader. One file it cannot read fails the whole resource reload in game, fonts
 * included (every text turns into boxes), and nothing else in the build opens these files.
 */
package daio7771.everytunnel.common

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import software.bernie.geckolib.loading.json.raw.Model
import software.bernie.geckolib.loading.`object`.BakedAnimations
import software.bernie.geckolib.loading.`object`.BakedModelFactory
import software.bernie.geckolib.loading.`object`.GeometryTree
import software.bernie.geckolib.util.JsonUtil
import java.io.File

class GeckoAssetsTest {
    private val assets = File("src/main/resources/assets/every_tunnel")

    private fun files(folder: String, suffix: String): List<File> =
        assets.resolve(folder).walk().filter { it.name.endsWith(suffix) }.sortedBy { it.path }.toList()

    private fun read(file: File): JsonObject = JsonParser.parseString(file.readText()).asJsonObject

    @Test
    fun `GeckoLib loads every model`() {
        val models = files("geo", ".geo.json")
        assertTrue(models.isNotEmpty())
        val failed = models.mapNotNull { file ->
            runCatching {
                val model = JsonUtil.GEO_GSON.fromJson(read(file), Model::class.java)
                BakedModelFactory.getForNamespace("every_tunnel").constructGeoModel(GeometryTree.fromModel(model))
            }.exceptionOrNull()?.let { "${file.name}: $it" }
        }
        assertEquals(emptyList<String>(), failed)
    }

    @Test
    fun `GeckoLib loads every animation file`() {
        val animations = files("animations", ".animation.json")
        assertTrue(animations.isNotEmpty())
        val failed = animations.mapNotNull { file ->
            runCatching { JsonUtil.GEO_GSON.fromJson(read(file).getAsJsonObject("animations"), BakedAnimations::class.java) }
                .exceptionOrNull()?.let { "${file.name}: $it" }
        }
        assertEquals(emptyList<String>(), failed)
    }

    /** GeckoLib takes keyframes in file order: out of order they do not always fail to load, but they play wrong. */
    @Test
    fun `keyframes are in time order`() {
        val wrong = mutableListOf<String>()
        for (file in files("animations", ".animation.json")) {
            for ((animation, body) in read(file).getAsJsonObject("animations").entrySet()) {
                val bones = body.asJsonObject.getAsJsonObject("bones") ?: continue
                for ((bone, channels) in bones.entrySet()) {
                    for ((channel, keys) in channels.asJsonObject.entrySet()) {
                        if (!keys.isJsonObject) continue
                        val times = keys.asJsonObject.keySet().mapNotNull { it.toDoubleOrNull() }
                        if (times != times.sorted()) wrong += "${file.name} $animation $bone $channel $times"
                    }
                }
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }
}
