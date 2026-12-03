import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipFile
import kotlin.io.path.createDirectories
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Extracts the `element-list` (or `package-list`) from each library's javadoc jar.
 * javadoc.io doesn't host these for every published version.
 */
abstract class DownloadJavadocListFiles : DefaultTask() {

    @get:Input
    abstract val dependencies: ListProperty<MinimalExternalModuleDependency>

    /** The resolved `javadoc` classifier jar for each entry in [dependencies]. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val javadocJars: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun run() {
        val outDir = output.get().asFile.toPath()
        val jarsByName = javadocJars.files.associateBy { it.name }
        val types = listOf("element", "package")

        dependencies.get().forEach { m ->
            val group = m.module.group
            val name = m.module.name
            val version = m.versionConstraint.toString()

            val jarFile = jarsByName["$name-$version-javadoc.jar"]
                ?: throw Exception("No javadoc jar resolved for $group:$name:$version")

            ZipFile(jarFile).use { zip ->
                val (type, entry) = types.firstNotNullOfOrNull { type ->
                    zip.getEntry("$type-list")?.let { type to it }
                } ?: throw Exception("No element-list or package-list in $jarFile")

                val outFile = outDir.resolve("$group/$name/$version/$type-list")
                outFile.parent.createDirectories()
                zip.getInputStream(entry).use { Files.copy(it, outFile, StandardCopyOption.REPLACE_EXISTING) }
            }
        }
    }
}
