package dev.nesyou.scopai.ui.main

import androidx.compose.runtime.Composable

fun interface Content {

    @Composable
    operator fun invoke()

}
