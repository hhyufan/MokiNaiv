package com.mokidown.novelaiv5.data

import android.content.Context
import android.content.res.AssetManager
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.NaturalSort
import java.io.File

/**
 * Seeds the bundled sample pack.
 *
 * The content lives in `assets/demo-pack`: one `.naiv5` file per document plus the `assets/`
 * folder that their image links resolve against. Each seeding run copies that tree into the
 * pack directory and parses the documents from the copied files, so what the app shows always
 * matches what shipped in the APK.
 */
object SamplePackSeeder {

    const val DEMO_PACK_ID = "demo-pack-novelaiv5"
    const val DEMO_PACK_NAME = "MokiNaiv 示例合集"

    /** Bump when the bundled samples change so existing installs replace the old demo pack. */
    const val SEED_VERSION = 2

    private const val ASSET_ROOT = "demo-pack"
    private const val PROMPT_EXTENSION = ".naiv5"

    fun createDemoPack(context: Context, packsDir: File): Pair<PromptPack, List<Naiv5Document>> {
        val packDir = File(packsDir, DEMO_PACK_ID)
        // Drop the previous seed (including art from older sample sets) before copying again.
        if (packDir.exists()) packDir.deleteRecursively()
        packDir.mkdirs()

        copyAssetTree(context.assets, ASSET_ROOT, packDir)

        val docs = packDir
            .listFiles { file -> file.isFile && file.name.endsWith(PROMPT_EXTENSION, ignoreCase = true) }
            .orEmpty()
            .sortedWith { left, right -> NaturalSort.compare(left.name, right.name) }
            .mapIndexed { index, file ->
                val document = Naiv5Parser.parseDocument(
                    text = file.readText(),
                    fileName = file.name,
                    packId = DEMO_PACK_ID,
                    packName = DEMO_PACK_NAME,
                    relativePath = file.name,
                    id = "demo-doc-${index + 1}",
                )
                resolveImagePaths(document, packDir)
            }

        val pack = PromptPack(
            id = DEMO_PACK_ID,
            name = DEMO_PACK_NAME,
            sourceType = "demo",
            documentCount = docs.size,
            imageCount = docs.sumOf { it.images.size },
        )
        return pack to docs
    }

    private fun resolveImagePaths(doc: Naiv5Document, packDir: File): Naiv5Document = doc.copy(
        images = doc.images.map { image ->
            val resolved = File(packDir, image.sourceRef)
            image.copy(localPath = if (resolved.isFile) resolved.absolutePath else null)
        },
    )

    /**
     * `AssetManager.list` returns child names for a directory and an empty array for a file,
     * so a single recursive walk copies the whole tree without a hard-coded file list.
     */
    private fun copyAssetTree(assets: AssetManager, assetPath: String, target: File) {
        val children = assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            return
        }
        target.mkdirs()
        for (child in children) {
            copyAssetTree(assets, "$assetPath/$child", File(target, child))
        }
    }
}
