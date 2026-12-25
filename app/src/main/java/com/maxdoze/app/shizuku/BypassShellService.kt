package com.maxdoze.app.shizuku

import com.maxdoze.app.IBypassShellService
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

class BypassShellService : IBypassShellService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val error = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode == 0) output.trim() else "ERR($exitCode): ${error.trim()}"
        } catch (e: Exception) {
            "ERR: ${e.message}"
        }
    }
}
