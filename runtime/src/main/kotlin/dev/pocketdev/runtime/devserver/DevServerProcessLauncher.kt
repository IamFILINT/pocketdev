package dev.pocketdev.runtime.devserver

import dev.pocketdev.core.devserver.DevServerCommandSpec
import java.io.File

fun interface DevServerProcessLauncher {
    fun launch(
        workingDir: File,
        program: File,
        args: List<String>,
        environment: Map<String, String>,
    ): Process
}
