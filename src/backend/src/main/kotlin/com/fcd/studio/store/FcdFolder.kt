package com.fcd.studio.store

import com.fcd.studio.model.Fcd
import com.fcd.studio.model.FcdYaml
import com.fcd.studio.model.Parsed
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * One FCD: a folder with a fixed layout, with fcd/fcd-‹naam›.fcd.yaml in it. FCD-studio works on the folder;
 * tool and data are side by side, not inside each other. For FCD-basis the folder is fcd-basis/ in this repository.
 *
 * The file in fcd/ is what FCD-pipeline and FCD-dashboard read: FCD-studio writes it only when it generates (S3, S9),
 * so only when the policies are right and complete. Edits go to the concept in .studio/ first; the difference between
 * the two is what changes per policy at the next generation.
 */
class FcdFolder(
    val root: Path,
    /** "basis", or the ‹naam› of a FCD-‹naam›. */
    val id: String,
) {
    val owned: Boolean get() = id != BASIS
    val fcdName: String get() = "fcd-$id"
    val fileName: String get() = "$fcdName.fcd.yaml"
    val published: Path get() = root.resolve("fcd").resolve(fileName)
    val pipelineFile: Path get() = root.resolve("fcd").resolve("pipeline-$id.fcd.yaml")
    val dashboardFile: Path get() = root.resolve("fcd").resolve("dashboard-$id.fcd.yaml")
    val plates: Path get() = root.resolve("platen")
    val concept: Path get() = root.resolve(".studio").resolve(fileName)

    /** In a FCD-‹naam›: the fcd-basis.fcd.yaml it is based on, to compare with (S4 export, S11). */
    val basisCopy: Path get() = root.resolve(".studio").resolve("fcd-basis.fcd.yaml")

    fun publishedText(): String? = read(published)

    fun publishedFcd(): Parsed? = publishedText()?.let { FcdYaml.parse(it) }

    /** The concept: what is being edited. Without a concept: the published file. */
    fun conceptFcd(): Parsed {
        val text = read(concept) ?: publishedText() ?: return Parsed(Fcd(emptyList()), emptyList())
        return FcdYaml.parse(text)
    }

    fun hasConcept(): Boolean = Files.exists(concept)

    fun saveConcept(fcd: Fcd) = write(concept, FcdYaml.write(fcd, fileName))

    fun dropConcept() {
        Files.deleteIfExists(concept)
    }

    fun basisCopyFcd(): Fcd? = read(basisCopy)?.let { FcdYaml.parse(it).fcd }

    fun plateFiles(): List<String> =
        if (!Files.isDirectory(plates)) {
            emptyList()
        } else {
            Files.list(plates).use { s ->
                s
                    .map { it.fileName.toString() }
                    .filter { it.endsWith(".svg") }
                    .sorted()
                    .toList()
            }
        }

    companion object {
        const val BASIS = "basis"

        fun read(path: Path): String? = if (Files.isRegularFile(path)) Files.readString(path) else null

        /** Writes atomically: first a temporary file next to it, then a move. */
        fun write(
            path: Path,
            text: String,
        ) {
            val dir = path.toAbsolutePath().parent
            Files.createDirectories(dir)
            val tmp = Files.createTempFile(dir, ".fcd-studio-", ".tmp")
            try {
                Files.writeString(tmp, text)
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } finally {
                Files.deleteIfExists(tmp)
            }
        }
    }
}
