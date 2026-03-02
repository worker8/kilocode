// SPDX-FileCopyrightText: 2025 Weibo, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package ai.kilocode.jetbrains.ui.poc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Button
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
fun PocScreen(vm: PocViewModel) {
    MaterialTheme {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Compose → RPC → LLM PoC",
                style = MaterialTheme.typography.h6,
            )

            OutlinedTextField(
                value = vm.inputText,
                onValueChange = { vm.inputText = it },
                label = { Text("Ask the LLM anything") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Button(
                onClick = vm::submit,
                enabled = !vm.isLoading,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(if (vm.isLoading) "Sending…" else "Send via RPC")
            }

            if (vm.resultText.isNotEmpty()) {
                Divider()
                Text(
                    text = "Response:",
                    style = MaterialTheme.typography.subtitle2,
                )
                Text(
                    text = vm.resultText,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}
