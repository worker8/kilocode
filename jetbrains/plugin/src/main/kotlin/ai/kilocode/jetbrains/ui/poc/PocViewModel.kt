// SPDX-FileCopyrightText: 2025 Weibo, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package ai.kilocode.jetbrains.ui.poc

import ai.kilocode.jetbrains.core.PluginContext
import ai.kilocode.jetbrains.core.ServiceProxyRegistry
import ai.kilocode.jetbrains.ipc.proxy.interfaces.ExtHostCommandsProxy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.intellij.openapi.project.Project
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PocViewModel(private val project: Project) {

    var inputText by mutableStateOf("")
    var resultText by mutableStateOf("")
    var isLoading by mutableStateOf(false)

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun submit() {
        val text = inputText.trim().ifEmpty { return }
        isLoading = true
        resultText = ""
        scope.launch {
            val result = runCatching {
                val rpc = PluginContext.getInstance(project).getRPCProtocol()
                    ?: error("RPC not ready — wait for host initialization")
                val proxy = rpc.getProxy(ServiceProxyRegistry.ExtHostContext.ExtHostCommands)
                    as ExtHostCommandsProxy
                proxy.executeContributedCommand("kilo-code.poc.chat", listOf(text))
                    .await()
                    ?.toString() ?: "(null response)"
            }.getOrElse { "Error: ${it.message}" }

            withContext(Dispatchers.Main) {
                resultText = result
                isLoading = false
            }
        }
    }

    fun dispose() = scope.cancel()
}
