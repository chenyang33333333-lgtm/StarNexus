package zed.rainxch.core.data.services.external

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

object DotNetRequirements {
    data class Match(val framework: String, val version: String, val candidates: List<WindowsInventory>)

    private const val MAX_BYTES = 128 * 1024
    private const val MAX_NESTING = 256
    private const val MAX_DECLARATIONS = 16
    private val versionPattern = Regex("""\d{1,5}\.\d{1,5}\.\d{1,5}""")
    private val labels = mapOf(
        "Microsoft.NETCore.App" to """\.NET(?: Core)? Runtime""",
        "Microsoft.WindowsDesktop.App" to """(?:Windows Desktop|\.NET Desktop) Runtime""",
        "Microsoft.AspNetCore.App" to """ASP\.NET Core (?:Shared Framework|Runtime)""",
    )

    fun compare(file: Path, apps: List<WindowsInventory>): List<Match> {
        require(file.fileName.toString().endsWith(".runtimeconfig.json", true))
        require(Files.isRegularFile(file, NOFOLLOW_LINKS))
        val bytes = Files.newInputStream(file, NOFOLLOW_LINKS).use { it.readNBytes(MAX_BYTES + 1) }
        require(bytes.size <= MAX_BYTES)
        val json = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        require(json.count { it == '{' || it == '[' } <= MAX_NESTING)
        val options = Json.parseToJsonElement(json).jsonObject.getValue("runtimeOptions").jsonObject
        require("includedFrameworks" !in options)
        require(("framework" in options) xor ("frameworks" in options))
        val declarations = options["frameworks"]?.jsonArray ?: listOf(options.getValue("framework"))
        require(declarations.size in 1..MAX_DECLARATIONS)
        val runtimes = RuntimeInventory.classify(apps).getValue(RuntimeInventory.Family.DOTNET)
        return declarations.map { declaration ->
            val fields = declaration.jsonObject
            val name = fields.getValue("name").jsonPrimitive.content
            val version = fields.getValue("version").jsonPrimitive.content
            require(versionPattern.matches(version))
            val label = requireNotNull(labels[name])
            val pattern = Regex(
                """(?:Microsoft )?$label\s+(?:-\s*)?${Regex.escape(version)}(?:\s+\([^()]+\))?""",
                RegexOption.IGNORE_CASE,
            )
            Match(name, version, runtimes.filter { pattern.matches(it.label) })
        }
    }
}
