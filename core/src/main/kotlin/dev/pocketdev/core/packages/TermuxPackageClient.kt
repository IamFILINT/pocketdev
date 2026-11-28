package dev.pocketdev.core.packages

import dev.pocketdev.core.command.CommandExecutor
import java.io.File

class TermuxPackageClient(
    private val pkgProgram: File,
    private val executor: CommandExecutor,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
) : PackageOperations {
    override fun search(query: String): List<ManagedPackage> {
        val result = run("search", PackageNames.validateQuery(query))
        require(result.succeeded) { "Package search failed: ${result.tail()}" }
        return PackageOutputParser.parseSearch(result.stdout)
    }

    override fun installed(): List<ManagedPackage> {
        val result = run("list-installed")
        require(result.succeeded) { "Package inventory failed: ${result.tail()}" }
        return PackageOutputParser.parseInstalled(result.stdout)
    }

    override fun refreshIndex(): PackageActionResult = action("update", "-y")

    override fun install(name: String): PackageActionResult =
        action("install", "-y", PackageNames.validateName(name))

    override fun remove(name: String): PackageActionResult =
        action("remove", "-y", PackageNames.validateName(name))

    private fun action(vararg args: String): PackageActionResult {
        val result = run(*args)
        return PackageActionResult(
            success = result.succeeded,
            message = if (result.succeeded) {
                result.output.ifEmpty { "Command completed" }
            } else {
                result.tail()
            },
        )
    }

    private fun run(vararg args: String) =
        executor.execute(null, pkgProgram, args.toList(), timeoutMs)

    companion object {
        const val DEFAULT_TIMEOUT_MS = 300_000L
    }
}
