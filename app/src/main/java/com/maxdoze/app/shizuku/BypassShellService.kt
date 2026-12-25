package com.maxdoze.app.shizuku

import com.maxdoze.app.IBypassShellService
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

class BypassShellService : IBypassShellService.Stub() {

    companion object {
        private val ALLOWED_COMMANDS = setOf(
            "settings get system pass_through",
            "settings put system pass_through 0",
            "settings put system pass_through 1",
            "dumpsys battery",
            "dumpsys deviceidle whitelist +com.maxdoze.app"
        )
    }

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(command: String): String {
        val trimmed = command.trim()
        if (trimmed !in ALLOWED_COMMANDS) {
            return "ERR: command not permitted"
        }
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", trimmed))
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val error = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode == 0) output.trim() else "ERR($exitCode): ${error.trim()}"
        } catch (e: Exception) {
            "ERR: ${e.message}"
        }
    }
}
