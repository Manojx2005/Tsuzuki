package eu.kanade.presentation.tsuzuki.novel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.reader.settings.RegexReplacement
import eu.kanade.presentation.reader.settings.SnippetCategory
import eu.kanade.presentation.reader.settings.decodeCategoriesOrNull
import eu.kanade.presentation.reader.settings.withoutCategory
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.tsuzuki.components.rememberSavedFor
import eu.kanade.presentation.tsuzuki.settings.tsuzukiCase
import eu.kanade.presentation.tsuzuki.settings.tsuzukiDialogColor
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Find and replace rules in the Tsuzuki themes (board 06-reader "ReplaceRules"): one tile per rule showing
 * pattern → replacement as two mono chips, a type line and an enable switch; tapping a tile edits it; New rule
 * is the wide accent action. The list has a switch and categories ([TsuzukiGroupedRules]).
 *
 * Left out (no data): the board's chapter preview and per-rule scope / match counts; rules here apply everywhere.
 */
@Composable
internal fun TsuzukiReplaceRulesSection(preferences: ReaderPreferences) {
    val rulesPref = preferences.novelRegexReplacements
    val json by rulesPref.collectAsState()
    val categoriesJson by preferences.novelRegexCategories.collectAsState()
    val rules = remember(json) { ReplaceRulesLogic.decode(json) }
    val categories = remember(categoriesJson) { decodeCategoriesOrNull(categoriesJson) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var addingTo by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by retain { mutableStateOf<RegexReplacement?>(null) }

    fun save(updated: List<RegexReplacement>) = rulesPref.set(ReplaceRulesLogic.encode(updated))

    TsuzukiGroupedRules(
        title = stringResource(TDMR.strings.novel_regex_find_replace),
        enabledPref = preferences.novelRegexEnabled,
        categoriesPref = preferences.novelRegexCategories,
        items = rules,
        spec = ruleSpec,
        emptyText = stringResource(TDMR.strings.novel_no_rules),
        addText = stringResource(TDMR.strings.novel_add_rule),
        deleteText = stringResource(TDMR.strings.novel_delete_rule_confirm),
        onSave = ::save,
        onAdd = {
            addingTo = it
            adding = true
        },
        onEdit = { editing = it },
    ) { rule, alpha -> RuleContent(rule, alpha) }

    if (rules != null && categories != null && (adding || editing != null)) {
        val current = editing
        fun close() {
            adding = false
            editing = null
        }
        TsuzukiReplaceRuleDialog(
            initialRule = current,
            onDismiss = ::close,
            onConfirm = { rule ->
                save(ReplaceRulesLogic.upsert(rules, rule, current?.id))
                close()
            },
            onDelete = current?.let { target ->
                {
                    save(rules.filterNot { it.id == target.id })
                    close()
                }
            },
            categories = categories,
            newCategoryId = addingTo,
        )
    }
}

private val ruleSpec = GroupedItemSpec<RegexReplacement>(
    id = { it.id },
    title = { it.title },
    enabled = { it.enabled },
    categoryId = { it.categoryId },
    withEnabled = { rule, enabled -> rule.copy(enabled = enabled) },
    withoutCategory = { rules, id -> rules.withoutCategory(id) },
)

@Composable
private fun RuleContent(rule: RegexReplacement, dim: Float) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Chip(
                text = if (rule.isRegex) "/${rule.pattern}/" else rule.pattern,
                modifier = Modifier.weight(1f, fill = false),
                alpha = dim,
            )
            Text("→", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f * dim))
            Chip(
                text = rule.replacement.ifEmpty { stringResource(TDMR.strings.novel_rule_remove) },
                modifier = Modifier.weight(1f, fill = false),
                alpha = dim,
            )
        }
        Text(
            text = tsuzukiCase(ruleMeta(rule)).orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f * dim),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ruleMeta(rule: RegexReplacement): String {
    val parts = buildList {
        add(rule.title)
        add(stringResource(if (rule.isRegex) TDMR.strings.novel_tag_regex else TDMR.strings.novel_tag_text))
        if (!rule.isRegex) {
            if (rule.matchWholeWord) add(stringResource(TDMR.strings.novel_match_whole_word))
            if (rule.caseSensitive) add(stringResource(TDMR.strings.novel_case_sensitive_matching))
        }
    }
    return parts.joinToString(" · ")
}

@Composable
private fun Chip(text: String, modifier: Modifier = Modifier, alpha: Float = 1f) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Add / edit sheet for one rule. Same fields and validation as the stock dialog (title, pattern, replacement,
 * regex or text with whole-word / case options). The test line runs the rule over a sample typed here, with the
 * reader's own semantics, and shows the result live. [onDelete] is given when editing an existing rule.
 */
@Composable
internal fun TsuzukiReplaceRuleDialog(
    initialRule: RegexReplacement?,
    onDismiss: () -> Unit,
    onConfirm: (RegexReplacement) -> Unit,
    onDelete: (() -> Unit)? = null,
    categories: List<SnippetCategory> = emptyList(),
    newCategoryId: String? = null,
) {
    val tokens = TsuzukiTheme.tokens
    var title by rememberSavedFor(initialRule?.id) { initialRule?.title ?: "" }
    var pattern by rememberSavedFor(initialRule?.id) { initialRule?.pattern ?: "" }
    var replacement by rememberSavedFor(initialRule?.id) { initialRule?.replacement ?: "" }
    var isRegex by rememberSavedFor(initialRule?.id) { initialRule?.isRegex ?: true }
    var wholeWord by rememberSavedFor(initialRule?.id) { initialRule?.matchWholeWord ?: false }
    var caseSensitive by rememberSavedFor(initialRule?.id) { initialRule?.caseSensitive ?: false }
    var categoryId by rememberSavedFor(initialRule?.id) {
        if (initialRule != null) initialRule.categoryId else newCategoryId
    }
    var sample by rememberSavedFor(initialRule?.id) { "" }
    var tried by rememberSavedFor(initialRule?.id) { false }
    var confirmDelete by remember { mutableStateOf(false) }

    val problem = ReplaceRulesLogic.validate(title, pattern, isRegex)
    val testResult = if (sample.isNotEmpty()) {
        ReplaceRulesLogic.test(sample, pattern, replacement, isRegex, wholeWord, caseSensitive)
    } else {
        null
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.accent,
        unfocusedBorderColor = tokens.track,
        focusedLabelColor = tokens.accent,
        cursorColor = tokens.accent,
    )
    val fieldStyle = MaterialTheme.typography.bodyMedium
    val problemText = when (problem) {
        ReplaceRuleProblem.PatternEmpty -> stringResource(TDMR.strings.novel_pattern_empty)
        ReplaceRuleProblem.InvalidRegex -> stringResource(
            TDMR.strings.novel_invalid_regex_format,
            regexMessage(pattern),
        )
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tsuzukiDialogColor() ?: MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(tokens.tileRadius),
        title = {
            Text(
                text = tsuzukiCase(
                    stringResource(
                        if (initialRule !=
                            null
                        ) {
                            TDMR.strings.novel_edit_rule
                        } else {
                            TDMR.strings.novel_add_rule_title
                        },
                    ),
                ).orEmpty(),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(tsuzukiCase(stringResource(TDMR.strings.novel_rule_title)).orEmpty()) },
                    singleLine = true,
                    isError = tried && problem == ReplaceRuleProblem.TitleEmpty,
                    textStyle = fieldStyle,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TsuzukiPill(
                        text = stringResource(TDMR.strings.novel_tag_regex),
                        selected = isRegex,
                        onClick = { isRegex = true },
                        role = Role.RadioButton,
                    )
                    TsuzukiPill(
                        text = stringResource(TDMR.strings.novel_tag_text),
                        selected = !isRegex,
                        onClick = { isRegex = false },
                        role = Role.RadioButton,
                    )
                }
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = {
                        Text(
                            tsuzukiCase(
                                stringResource(
                                    if (isRegex) TDMR.strings.novel_regex_pattern else TDMR.strings.novel_find_text,
                                ),
                            ).orEmpty(),
                        )
                    },
                    maxLines = 3,
                    isError = (pattern.isNotEmpty() && problem == ReplaceRuleProblem.InvalidRegex) ||
                        (tried && problem == ReplaceRuleProblem.PatternEmpty),
                    supportingText = problemText?.takeIf { pattern.isNotEmpty() || tried }?.let { { Text(it) } },
                    textStyle = fieldStyle,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = replacement,
                    onValueChange = { replacement = it },
                    label = { Text(tsuzukiCase(stringResource(TDMR.strings.novel_replace_with)).orEmpty()) },
                    maxLines = 3,
                    textStyle = fieldStyle,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!isRegex) {
                    OptionSwitch(stringResource(TDMR.strings.novel_match_whole_word), wholeWord) { wholeWord = it }
                    OptionSwitch(stringResource(TDMR.strings.novel_case_sensitive_matching), caseSensitive) {
                        caseSensitive = it
                    }
                }
                RuleCategoryChoice(categories, categoryId, { categoryId = it })
                TsuzukiSectionLabel(
                    text = stringResource(TDMR.strings.novel_test),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp),
                )
                OutlinedTextField(
                    value = sample,
                    onValueChange = { sample = it },
                    label = { Text(tsuzukiCase(stringResource(TDMR.strings.novel_sample_input)).orEmpty()) },
                    minLines = 2,
                    maxLines = 4,
                    textStyle = fieldStyle,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                testResult?.let { result ->
                    result.fold(
                        onSuccess = {
                            Text(
                                text = stringResource(TDMR.strings.novel_output_format, it),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.accent,
                            )
                        },
                        onFailure = {
                            Text(
                                text = stringResource(
                                    TDMR.strings.novel_error_format,
                                    it.message ?: stringResource(TDMR.strings.novel_invalid_regex),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    tried = true
                    if (problem == null) {
                        onConfirm(
                            ReplaceRulesLogic.build(
                                initialRule,
                                title,
                                pattern,
                                replacement,
                                isRegex,
                                wholeWord,
                                caseSensitive,
                                categoryId,
                            ),
                        )
                    }
                },
            ) {
                Text(
                    tsuzukiCase(stringResource(MR.strings.action_save)).orEmpty(),
                    color = tokens.accent,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(
                            tsuzukiCase(stringResource(MR.strings.action_delete)).orEmpty(),
                            color = tokens.accent,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        tsuzukiCase(stringResource(MR.strings.action_cancel)).orEmpty(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
    )

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = tsuzukiDialogColor() ?: MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(tsuzukiCase(stringResource(MR.strings.action_delete)).orEmpty()) },
            text = { Text(stringResource(TDMR.strings.novel_delete_rule_confirm)) },
            confirmButton = {
                TextButton(onClick = onDelete) {
                    Text(
                        tsuzukiCase(stringResource(MR.strings.action_delete)).orEmpty(),
                        color = tokens.accent,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(tsuzukiCase(stringResource(MR.strings.action_cancel)).orEmpty())
                }
            },
        )
    }
}

private fun regexMessage(pattern: String): String =
    runCatching { Regex(pattern) }.exceptionOrNull()?.message?.lineSequence()?.firstOrNull().orEmpty()

@Composable
private fun OptionSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val tokens = TsuzukiTheme.tokens
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = tsuzukiCase(label).orEmpty(),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            modifier = Modifier.semantics { contentDescription = label },
            colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent, checkedThumbColor = tokens.onAccent),
        )
    }
}
