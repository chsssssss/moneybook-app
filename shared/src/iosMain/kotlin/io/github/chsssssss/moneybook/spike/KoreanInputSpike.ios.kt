package io.github.chsssssss.moneybook.spike

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.text.input.PlatformImeOptions

@OptIn(ExperimentalComposeUiApi::class)
actual fun spikeKeyboardOptions(native: Boolean): KeyboardOptions =
    KeyboardOptions(platformImeOptions = PlatformImeOptions { usingNativeTextInput(native) })
