package dev.pocketdev.runtime.devserver

import dev.pocketdev.core.devserver.DevServerSessionId
import dev.pocketdev.core.devserver.DevServerSessionSnapshot
import dev.pocketdev.core.devserver.DevServerCommandSpec
import dev.pocketdev.core.devserver.DevServerStartResult
import kotlinx.coroutines.flow.StateFlow

interface DevServerSessionController {
    val sessions: StateFlow<List<DevServerSessionSnapshot>>

    fun start(spec: DevServerCommandSpec): DevServerStartResult
    fun stop(id: DevServerSessionId)
    fun stopAll()
}
