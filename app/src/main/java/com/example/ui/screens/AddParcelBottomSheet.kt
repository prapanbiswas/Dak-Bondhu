package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.MailType
import com.example.ui.components.AirmailChevronBorder
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.AirmailIndigoSoft
import com.example.ui.theme.CourierPrimeFontFamily
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.KraftTan
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.VintageBorder
import com.example.util.CountryCatalog
import com.example.util.TimeFormatter
import com.example.util.TrackingIdValidator
import com.example.util.ValidationError
import com.example.util.ValidationResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddParcelBottomSheet(
    initialMailType: MailType = MailType.INTERNATIONAL,
    isBangla: Boolean = true,
    onAddParcel: (trackingId: String, nickname: String, mailType: MailType) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedType by remember(initialMailType) { mutableStateOf(initialMailType) }
    var trackingInput by remember { mutableStateOf("") }
    var nicknameInput by remember { mutableStateOf("") }
    var hasAttemptedSubmit by remember { mutableStateOf(false) }

    val normalized = remember(trackingInput) { TrackingIdValidator.normalize(trackingInput) }
    val validation = remember(normalized) { TrackingIdValidator.validate(normalized) }
    val showError = (hasAttemptedSubmit || normalized.isNotEmpty()) && validation is ValidationResult.Invalid

    val errorMessage = if (validation is ValidationResult.Invalid) {
        when (validation.reason) {
            ValidationError.EMPTY -> stringResource(R.string.err_id_empty)
            ValidationError.WRONG_LENGTH -> stringResource(R.string.err_id_length, normalized.length)
            ValidationError.INVALID_PREFIX_LETTERS -> stringResource(R.string.err_id_prefix)
            ValidationError.INVALID_MIDDLE_DIGITS -> stringResource(R.string.err_id_digits)
            ValidationError.INVALID_COUNTRY_SUFFIX -> stringResource(R.string.err_id_suffix)
            ValidationError.INVALID_FORMAT -> stringResource(R.string.err_id_format)
        }
    } else null

    val submit: () -> Unit = {
        hasAttemptedSubmit = true
        if (validation is ValidationResult.Valid) {
            onAddParcel(validation.normalizedId, nicknameInput.trim(), selectedType)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CrispIvory,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(bottom = 28.dp)
        ) {
            AirmailChevronBorder(height = 5.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.add_parcel_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = SepiaInk
                )

                // Unified International / Domestic Postcard Mode Toggle
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = KraftTan.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, VintageBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SheetMailTypeButton(
                            label = stringResource(R.string.international_tab_label),
                            icon = Icons.Rounded.Flight,
                            selected = selectedType == MailType.INTERNATIONAL,
                            accent = AirmailIndigo,
                            onClick = { selectedType = MailType.INTERNATIONAL },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_mode_international")
                        )
                        SheetMailTypeButton(
                            label = stringResource(R.string.domestic_tab_label),
                            icon = Icons.Rounded.LocalShipping,
                            selected = selectedType == MailType.DOMESTIC,
                            accent = PostalCrimson,
                            onClick = { selectedType = MailType.DOMESTIC },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_mode_domestic")
                        )
                    }
                }

                OutlinedTextField(
                    value = trackingInput,
                    onValueChange = { raw ->
                        trackingInput = TrackingIdValidator.normalize(raw).take(13)
                    },
                    label = { Text(stringResource(R.string.tracking_id_label)) },
                    placeholder = {
                        Text(
                            if (selectedType == MailType.DOMESTIC) "DP743148498BD" else "RR123456789MV",
                            fontFamily = CourierPrimeFontFamily
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = CourierPrimeFontFamily),
                    singleLine = true,
                    isError = showError,
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val helper = when {
                                showError && errorMessage != null -> errorMessage
                                validation is ValidationResult.Valid && selectedType == MailType.DOMESTIC ->
                                    "✓ ${TrackingIdValidator.describeServicePrefix(validation.servicePrefix, isBangla)} (${CountryCatalog.getName("BD", isBangla)})"
                                validation is ValidationResult.Valid ->
                                    "✓ ${TrackingIdValidator.describeServicePrefix(validation.servicePrefix, isBangla)} (${CountryCatalog.getName(validation.sendingCountryCode, isBangla)})"
                                selectedType == MailType.DOMESTIC -> stringResource(R.string.domestic_id_helper)
                                else -> stringResource(R.string.tracking_id_helper)
                            }
                            Text(
                                text = helper,
                                color = when {
                                    showError -> PostalCrimson
                                    validation is ValidationResult.Valid -> HeritagePostGreen
                                    else -> FadedInk
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val lenText = if (isBangla) {
                                "${TimeFormatter.toBanglaDigits(normalized.length)}/১৩"
                            } else {
                                "${normalized.length}/13"
                            }
                            Text(text = lenText, color = FadedInk)
                        }
                    },
                    trailingIcon = {
                        Surface(
                            color = AirmailIndigoSoft,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .testTag("paste_clipboard_button")
                                .clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = clipboard?.primaryClip
                                    val clipText = if (clip != null && clip.itemCount > 0) {
                                        clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    } else {
                                        ""
                                    }
                                    val cleaned = TrackingIdValidator.normalize(clipText)
                                    if (cleaned.isNotEmpty()) {
                                        trackingInput = cleaned.take(13)
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = stringResource(R.string.paste),
                                    tint = AirmailIndigo,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.paste),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AirmailIndigo
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracking_id_input")
                )

                OutlinedTextField(
                    value = nicknameInput,
                    onValueChange = { nicknameInput = it.take(50) },
                    label = { Text(stringResource(R.string.nickname_label)) },
                    placeholder = { Text(stringResource(R.string.nickname_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nickname_input")
                )

                Surface(
                    color = KraftTan.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, VintageBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedType == MailType.DOMESTIC) {
                            stringResource(R.string.domestic_add_sheet_note)
                        } else {
                            stringResource(R.string.international_add_sheet_note)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = FadedInk,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = submit,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedType == MailType.DOMESTIC) PostalCrimson else AirmailIndigo,
                        contentColor = CrispIvory
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_parcel_button")
                ) {
                    Text(
                        text = if (selectedType == MailType.DOMESTIC) {
                            stringResource(R.string.save_and_track_domestic)
                        } else {
                            stringResource(R.string.start_watching)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetMailTypeButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) CrispIvory else Color.Transparent,
        border = if (selected) BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)) else null,
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else FadedInk,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) SepiaInk else FadedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
