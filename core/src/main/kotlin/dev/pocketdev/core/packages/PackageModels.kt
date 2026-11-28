package dev.pocketdev.core.packages

data class ManagedPackage(
    val name: String,
    val version: String,
    val description: String,
    val installed: Boolean,
)

data class PackageActionResult(
    val success: Boolean,
    val message: String,
)

interface PackageOperations {
    fun search(query: String): List<ManagedPackage>

    fun installed(): List<ManagedPackage>

    fun refreshIndex(): PackageActionResult

    fun install(name: String): PackageActionResult

    fun remove(name: String): PackageActionResult
}
