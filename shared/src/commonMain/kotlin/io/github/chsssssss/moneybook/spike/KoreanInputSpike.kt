package io.github.chsssssss.moneybook.spike

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** SPIKE(1.9a) — 머지하지 않는 브랜치. 기본 입력과 iOS 네이티브 입력을 나란히 비교한다. */
@Composable
fun KoreanInputSpikeScreen() {
    val defaultState = rememberTextFieldState()
    val nativeState = rememberTextFieldState()
    val defaultMemo = rememberTextFieldState()
    val nativeMemo = rememberTextFieldState()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("A. 기본 입력 (CMP)")
        OutlinedTextField(state = defaultState, modifier = Modifier.fillMaxWidth(), label = { Text("카테고리 이름") })
        OutlinedTextField(state = defaultMemo, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("메모(여러 줄)") }, lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.MultiLine(maxHeightInLines = 4))
        Text("B. iOS 네이티브 입력 (usingNativeTextInput)", Modifier.padding(top = 24.dp))
        OutlinedTextField(state = nativeState, modifier = Modifier.fillMaxWidth(), label = { Text("카테고리 이름") }, keyboardOptions = spikeKeyboardOptions(native = true))
        OutlinedTextField(state = nativeMemo, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("메모(여러 줄)") }, keyboardOptions = spikeKeyboardOptions(native = true), lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.MultiLine(maxHeightInLines = 4))
        Text("A값: ${defaultState.text} / B값: ${nativeState.text}", Modifier.padding(top = 24.dp))
    }
}

expect fun spikeKeyboardOptions(native: Boolean): KeyboardOptions
