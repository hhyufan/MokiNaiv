package com.mokidown.novelaiv5.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.parser.Naiv5Parser
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

object SamplePackSeeder {

    const val DEMO_PACK_ID = "demo-pack-novelaiv5"

    fun createDemoPack(packsDir: File): Pair<PromptPack, List<Naiv5Document>> {
        val packDir = File(packsDir, DEMO_PACK_ID).apply { mkdirs() }
        val assetsDir = File(packDir, "assets").apply { mkdirs() }

        val imgSunset = File(assetsDir, "sunset_rooftop.png")
        val imgCyber = File(assetsDir, "cyber_rain.png")
        val imgLibrary = File(assetsDir, "academy_library.png")
        val imgShrine = File(assetsDir, "starry_shrine.png")

        renderArt(imgSunset, 1024, 1280, Style.SUNSET)
        renderArt(imgCyber, 1280, 960, Style.CYBER)
        renderArt(imgLibrary, 1024, 1024, Style.LIBRARY)
        renderArt(imgShrine, 1024, 1280, Style.SHRINE)

        val docs = listOf(
            Naiv5Parser.parseDocument(
                id = "demo-doc-1",
                packId = DEMO_PACK_ID,
                packName = "MokiNaiv 示例合集",
                fileName = "黄昏天台风铃.naiv5",
                relativePath = "黄昏天台风铃.naiv5",
                text = """
                    @title: 黄昏天台风铃
                    @rating: G
                    @note: 示例 1：Bot 指令流写法，演示 1.3::权重::、{微调} 与画师串降权

                    novelaiv5 draw --steps 28 --size Portrait --scale 6.0 --cfg-rescale 0.15 A serene anime girl standing by a school rooftop fence at golden hour, warm wind blowing her dark blue hair and white summer ribbon. Glass wind chimes sparkle against the amber sunset clouds, lens flare, cinematic rim lighting, 1.3::golden hour glow::, {floating dust particles}, [distant city skyline], 0.7::artist:ask_(askzy)::, artist:mika_pikazo -n "lowres, blurry, extra fingers, distorted face"

                    ![黄昏逆光构图 | rating:G](assets/sunset_rooftop.png)
                    ![星空神社联动预览 | rating:G](assets/starry_shrine.png)
                """.trimIndent(),
            ).let { resolveDemoPaths(it, packDir) },
            Naiv5Parser.parseDocument(
                id = "demo-doc-2",
                packId = DEMO_PACK_ID,
                packName = "MokiNaiv 示例合集",
                fileName = "赛博雨夜街头.naiv5",
                relativePath = "赛博雨夜街头.naiv5",
                text = """
                    @title: 赛博雨夜街头
                    @rating: R-12
                    @note: 示例 2：Markdown Prompt Architect 分段格式 + 画面文字块 Text:

                    ### Base Prompt
                    A cyberpunk street hacker girl working on a glowing holographic terminal on a rainy neon alleyway. She wears a translucent iridescent raincoat over a dark techwear jacket, neon cyan and magenta reflections shimmering across wet asphalt puddles. cinematic lighting, volumetric rain, 1.25::neon reflections::, english text, artist:loundraw

                    Text: NEON DISTRICT 05

                    ### Undesired Content
                    watermark, bad anatomy, -0.8::oversaturated::

                    ### Recommended Settings
                    - **Quality Tags**：`None`
                    - **UC Preset**：`Light V5`
                    - **steps**：`28`
                    - **size**：`Landscape`
                    - **scale**：`5.5`
                    - **sampler**：`Euler Ancestral`

                    ![雨夜霓虹全幅 | rating:R-12](assets/cyber_rain.png)
                """.trimIndent(),
            ).let { resolveDemoPaths(it, packDir) },
            Naiv5Parser.parseDocument(
                id = "demo-doc-3",
                packId = DEMO_PACK_ID,
                packName = "MokiNaiv 示例合集",
                fileName = "星夜双人绘本.naiv5",
                relativePath = "星夜双人绘本.naiv5",
                text = """
                    @title: 星夜双人绘本
                    @rating: G
                    @note: 示例 3：多角色分段与互动标签 source# / target#

                    [settings]
                    steps = 28
                    size = Square
                    scale = 6.0
                    cfg_rescale = 0.1
                    sampler = Euler Ancestral

                    [base]
                    Two girls reading an illuminated celestial grimoire together inside a tall wooden academy library at midnight, warm candlelight floating beside tall arched windows, watercolor texture, soft gouache brushstrokes, artist:wlop

                    [character 1 | position: left]
                    A silver-haired scholar girl in an indigo cape holding an open glowing book, leaning slightly forward with gentle curiosity, source#pointing_at_book

                    [character 2 | position: right]
                    A warm-eyed brunette girl in a cream sweater listening attentively with a soft smile, resting her chin on one hand, target#pointing_at_book

                    [uc]
                    cropped head, extra limbs, modern electronics

                    ![魔法图书馆烛光 | rating:G](assets/academy_library.png)
                """.trimIndent(),
            ).let { resolveDemoPaths(it, packDir) },
        )

        val pack = PromptPack(
            id = DEMO_PACK_ID,
            name = "MokiNaiv 示例合集",
            sourceType = "demo",
            documentCount = docs.size,
            imageCount = docs.sumOf { it.images.size },
        )
        return pack to docs
    }

    private fun resolveDemoPaths(doc: Naiv5Document, packDir: File): Naiv5Document {
        return doc.copy(
            images = doc.images.map { img ->
                val resolved = File(packDir, img.sourceRef)
                img.copy(localPath = if (resolved.exists()) resolved.absolutePath else null)
            },
        )
    }

    private enum class Style { SUNSET, CYBER, LIBRARY, SHRINE }

    private fun renderArt(outFile: File, width: Int, height: Int, style: Style) {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (style) {
            Style.SUNSET -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(0xFF1D1B4B.toInt(), 0xFF7B2CBF.toInt(), 0xFFFF6D4D.toInt(), 0xFFFFCA68.toInt()),
                    floatArrayOf(0f, 0.35f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

                // Sun glow
                paint.shader = RadialGradient(
                    width * 0.56f, height * 0.62f, width * 0.48f,
                    intArrayOf(0xFFFFF6C9.toInt(), 0xCCFFB347.toInt(), 0x00FF6D4D),
                    null, Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(width * 0.56f, height * 0.62f, width * 0.48f, paint)
                paint.shader = null

                // Horizon hills & rooftop railing
                paint.color = 0xFF1A1432.toInt()
                canvas.drawRect(0f, height * 0.80f, width.toFloat(), height.toFloat(), paint)
                paint.color = 0xFF2B224B.toInt()
                paint.strokeWidth = 6f
                for (y in listOf(0.70f, 0.75f)) {
                    canvas.drawLine(0f, height * y, width.toFloat(), height * y, paint)
                }
                for (i in 0..8) {
                    val x = width * (i / 8f)
                    canvas.drawLine(x, height * 0.68f, x, height * 0.80f, paint)
                }
            }

            Style.CYBER -> {
                paint.shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(0xFF090B1A.toInt(), 0xFF14183D.toInt(), 0xFF1F0E33.toInt()),
                    null, Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

                paint.shader = RadialGradient(
                    width * 0.25f, height * 0.35f, width * 0.4f,
                    intArrayOf(0xAA00F5D4.toInt(), 0x0000F5D4),
                    null, Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(width * 0.25f, height * 0.35f, width * 0.4f, paint)

                paint.shader = RadialGradient(
                    width * 0.78f, height * 0.42f, width * 0.42f,
                    intArrayOf(0xAAFF2A85.toInt(), 0x00FF2A85),
                    null, Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(width * 0.78f, height * 0.42f, width * 0.42f, paint)
                paint.shader = null

                // Skyline & neon reflections
                paint.color = 0xFF0A0D1C.toInt()
                val heights = listOf(0.45f, 0.32f, 0.52f, 0.28f, 0.40f, 0.35f, 0.48f)
                val bw = width / heights.size.toFloat()
                heights.forEachIndexed { i, h ->
                    canvas.drawRect(i * bw + 6f, height * h, (i + 1) * bw - 6f, height * 0.72f, paint)
                }
                paint.color = 0x5500F5D4
                paint.strokeWidth = 4f
                for (i in 0..18) {
                    val x = (i * 73 % width).toFloat()
                    val y = height * 0.74f + (i * 29 % (height * 0.22f).toInt())
                    canvas.drawLine(x, y, x + 54f, y, paint)
                }
            }

            Style.LIBRARY -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(0xFF15192E.toInt(), 0xFF282038.toInt(), 0xFF3E2924.toInt()),
                    null, Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

                paint.shader = RadialGradient(
                    width * 0.5f, height * 0.55f, width * 0.45f,
                    intArrayOf(0xDDFFE08A.toInt(), 0x66F59E0B.toInt(), 0x00F59E0B),
                    null, Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(width * 0.5f, height * 0.55f, width * 0.45f, paint)
                paint.shader = null

                // Arched window
                paint.color = 0x6693C5FD
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 8f
                val path = Path().apply {
                    moveTo(width * 0.34f, height * 0.65f)
                    lineTo(width * 0.34f, height * 0.34f)
                    arcTo(width * 0.34f, height * 0.16f, width * 0.66f, height * 0.50f, 180f, 180f, false)
                    lineTo(width * 0.66f, height * 0.65f)
                }
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.FILL
            }

            Style.SHRINE -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(0xFF090D24.toInt(), 0xFF16204A.toInt(), 0xFF243B6B.toInt()),
                    null, Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

                // Moon
                paint.color = 0xFFF5F3C2.toInt()
                canvas.drawCircle(width * 0.68f, height * 0.24f, width * 0.10f, paint)

                // Stars
                paint.color = Color.WHITE
                for (i in 1..42) {
                    val x = ((i * 197) % width).toFloat()
                    val y = ((i * 131) % (height * 0.65f).toInt()).toFloat()
                    val r = if (i % 5 == 0) 4f else 2f
                    canvas.drawCircle(x, y, r, paint)
                }

                // Torii silhouette
                paint.color = 0xFF1B1325.toInt()
                canvas.drawRect(width * 0.24f, height * 0.44f, width * 0.76f, height * 0.47f, paint)
                canvas.drawRect(width * 0.28f, height * 0.52f, width * 0.72f, height * 0.545f, paint)
                canvas.drawRect(width * 0.34f, height * 0.46f, width * 0.38f, height * 0.88f, paint)
                canvas.drawRect(width * 0.62f, height * 0.46f, width * 0.66f, height * 0.88f, paint)
            }
        }

        // Subtle bokeh sparkles
        paint.color = 0x55FFF8DC
        for (i in 0..10) {
            val angle = i * 0.62
            val cx = (width * 0.5f + cos(angle) * width * 0.28f).toFloat()
            val cy = (height * 0.45f + sin(angle * 1.3) * height * 0.22f).toFloat()
            canvas.drawCircle(cx, cy, (6 + (i % 4) * 5).toFloat(), paint)
        }

        outFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
        bmp.recycle()
    }
}
