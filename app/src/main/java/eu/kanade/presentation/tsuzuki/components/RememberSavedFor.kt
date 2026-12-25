package eu.kanade.presentation.tsuzuki.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * What was typed or chosen for one [item], such as the id of the rule a dialog edits.
 *
 * `rememberSaveable` keeps a value under its place on the screen. When Android closes the app with a dialog open,
 * the next item opened in the same place would get the text of the one before, and saving would overwrite it.
 */
@Composable
internal fun <T> rememberSavedFor(item: Any?, initial: () -> T): MutableState<T> =
    key(item) { rememberSaveable { mutableStateOf(initial()) } }
