@file:Suppress("ktlint:standard:function-naming") // Compose UI functions use PascalCase.

package io.github.ptsinganos.pokeinventory.feature.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.LocalPrinting
import io.github.ptsinganos.pokeinventory.domain.Variant

@Composable
internal fun HoldingEditor(form: EntryForm, state: CollectionState, model: CollectionViewModel) {
    val editing = form.original != null
    val enabled = !state.busy
    val cancellable = { model.closeEditor() }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val existing = form.existing
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        SectionTitle(if (editing) R.string.collection_edit_title else R.string.collection_add_title)
        CancelButton(cancellable, state.busy)
        state.message?.let { Feedback(it) }
        Column(
            modifier = Modifier.weight(
                1f
            ).verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!editing && form.localPrintings.isNotEmpty()) {
                TextButton(onClick = { pickerOpen = true }, enabled = enabled) {
                    Text(stringResource(R.string.collection_use_local))
                }
            }
            when {
                !editing && existing == null -> CreationFields(form, enabled, model)

                else -> {
                    Text(form.name.takeIf { editing } ?: checkNotNull(existing).card.name)
                    if (editing) {
                        Text(stringResource(R.string.collection_set_number, form.set, form.number))
                    } else {
                        PrintingSummary(checkNotNull(existing).printing.details)
                        TextButton(
                            onClick = { model.changeForm { copy(choice = PrintingChoice.New) } },
                            enabled = enabled
                        ) { Text(stringResource(R.string.collection_enter_new)) }
                    }
                }
            }
            InputField(
                form.quantity,
                { model.changeForm { copy(quantity = it) } },
                R.string.collection_quantity,
                "quantity",
                enabled,
                numeric = true
            )
            if (editing) {
                Text(stringResource(R.string.collection_edit_quantity_help))
                Button(onClick = { model.saveQuantity(form) }, enabled = enabled) {
                    Text(stringResource(R.string.collection_save_quantity))
                }
                HorizontalDivider()
            }
            if (editing || existing == null) {
                LanguageChoices(form.language, enabled) { model.changeForm { copy(language = it) } }
                VariantChoices(form.variants, enabled) { model.changeForm { copy(variants = it) } }
            }
            ConditionChoices(form.condition, enabled) { model.changeForm { copy(condition = it) } }
            if (form.printingChanged) {
                PrintingDestination(form, enabled, { pickerOpen = true }, model)
            }
            if (editing) {
                val changed =
                    form.printingChanged || form.condition != form.original.holding.key.condition
                Button(onClick = { model.saveIdentity(form) }, enabled = enabled && changed) {
                    Text(stringResource(R.string.collection_save_identity))
                }
            } else {
                Button(onClick = { model.saveCreation(form) }, enabled = enabled) {
                    Text(
                        stringResource(
                            if (existing ==
                                null
                            ) {
                                R.string.collection_save
                            } else {
                                R.string.collection_add_copies
                            }
                        )
                    )
                }
            }
        }
    }

    if (pickerOpen) {
        PrintingPicker(
            if (editing) form.compatibleChoices else form.localPrintings,
            onCancel = { pickerOpen = false },
            onSelect = { selected ->
                model.changeForm {
                    copy(
                        choice = PrintingChoice.Existing(selected),
                        language = selected.printing.details.language
                    )
                }
                pickerOpen = false
            }
        )
    }
}

@Composable
private fun CreationFields(form: EntryForm, enabled: Boolean, model: CollectionViewModel) {
    InputField(form.name, {
        model.changeForm { copy(name = it) }
    }, R.string.collection_name, "name", enabled)
    InputField(form.set, {
        model.changeForm { copy(set = it) }
    }, R.string.collection_set, "set", enabled)
    InputField(form.number, {
        model.changeForm { copy(number = it) }
    }, R.string.collection_number, "number", enabled)
}

@Composable
private fun InputField(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    tag: String,
    enabled: Boolean,
    numeric: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text
        ),
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )
}

@Composable
private fun LanguageChoices(selected: Language, enabled: Boolean, onChoose: (Language) -> Unit) {
    Text(stringResource(R.string.collection_language))
    Column(Modifier.selectableGroup()) {
        Language.entries.forEach { choice ->
            RadioChoice(choice.label(), choice == selected, enabled) { onChoose(choice) }
        }
    }
}

@Composable
private fun ConditionChoices(selected: Condition, enabled: Boolean, onChoose: (Condition) -> Unit) {
    Text(stringResource(R.string.collection_condition))
    Column(Modifier.selectableGroup()) {
        Condition.entries.forEach { choice ->
            RadioChoice(choice.label(), choice == selected, enabled) { onChoose(choice) }
        }
    }
}

@Composable
private fun RadioChoice(label: String, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected,
            onClick = null,
            enabled = enabled,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Text(label)
    }
}

@Composable
private fun VariantChoices(
    selection: Set<Variant>,
    enabled: Boolean,
    onChoose: (Set<Variant>) -> Unit
) {
    Text(stringResource(R.string.collection_variants))
    Variant.entries.forEach { variant ->
        val checked = variant in selection
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onChoose(if (it) selection + variant else selection - variant) }
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Text(variant.label())
        }
    }
}

@Composable
private fun PrintingDestination(
    form: EntryForm,
    enabled: Boolean,
    select: () -> Unit,
    model: CollectionViewModel
) {
    Text(stringResource(R.string.collection_pick_target))
    Column(Modifier.selectableGroup()) {
        RadioChoice(
            stringResource(R.string.collection_new_printing),
            form.choice == PrintingChoice.New,
            enabled
        ) { model.changeForm { copy(choice = PrintingChoice.New) } }
    }
    if (form.compatibleChoices.isNotEmpty()) {
        TextButton(onClick = select, enabled = enabled) {
            Text(stringResource(R.string.collection_use_local))
        }
        form.existing?.let {
            Text(stringResource(R.string.collection_selected_printing, it.printing.id.value))
        }
    } else {
        Text(stringResource(R.string.collection_no_compatible))
    }
}

@Composable
private fun PrintingPicker(
    printings: List<LocalPrinting>,
    onCancel: () -> Unit,
    onSelect: (LocalPrinting) -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.collection_use_local)) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp).testTag("printing-picker")) {
                items(printings, key = { it.printing.id.value }) { printing ->
                    TextButton(onClick = {
                        onSelect(printing)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(printing.card.name)
                            PrintingSummary(printing.printing.details)
                            Text(
                                stringResource(
                                    R.string.collection_printing_id,
                                    printing.printing.id.value
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { CancelButton(onCancel, busy = false) }
    )
}
