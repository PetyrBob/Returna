package com.example.returna.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.returna.data.Category
import com.example.returna.data.ItemStatus
import com.example.returna.ui.components.FieldLabel
import com.example.returna.ui.components.FieldShape
import com.example.returna.ui.components.ReturnaToggle
import com.example.returna.ui.components.icon
import com.example.returna.ui.components.returnaFieldColors
import com.example.returna.ui.theme.Amber500
import com.example.returna.ui.theme.Blue50
import com.example.returna.ui.theme.Blue800
import com.example.returna.ui.theme.Teal500
import com.example.returna.util.Formatters
import com.example.returna.viewmodel.ReportStatus
import com.example.returna.viewmodel.ReturnaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    viewModel: ReturnaViewModel,
    onBack: () -> Unit,
    onSubmitted: () -> Unit
) {
    var reportType by rememberSaveable { mutableStateOf(ItemStatus.LOST) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.OTHER) }
    var dateMillis by rememberSaveable { mutableLongStateOf(Formatters.todayUtc()) }
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var triedSubmit by rememberSaveable { mutableStateOf(false) }

    // Runs only on the first visit (not on rotation).
    rememberSaveable { viewModel.resetFinishedReport(); true }
    val reportStatus by viewModel.reportStatus.collectAsStateWithLifecycle()
    val saving = reportStatus == ReportStatus.SAVING
    LaunchedEffect(reportStatus) {
        if (reportStatus == ReportStatus.DONE) {
            viewModel.reportHandled()
            onSubmitted()
        }
    }

    // Android's photo picker: no storage permission needed.
    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) photoUri = uri }
    val openPicker = {
        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val isLost = reportType == ItemStatus.LOST
    val titleError = triedSubmit && title.isBlank()
    val descriptionError = triedSubmit && description.isBlank()
    val locationError = triedSubmit && location.isBlank()

    val submit = {
        triedSubmit = true
        if (title.isNotBlank() && description.isNotBlank() && location.isNotBlank()) {
            viewModel.reportItem(
                title = title.trim(),
                description = description.trim(),
                category = category,
                status = reportType,
                location = location.trim(),
                dateMillis = dateMillis,
                imageUri = photoUri
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text("Report an Item", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 32.dp)
        ) {
            // I Lost Something / I Found Something (amber / teal when selected)
            ReturnaToggle(
                options = listOf("I Lost Something", "I Found Something"),
                selectedIndex = if (isLost) 0 else 1,
                onSelect = { reportType = if (it == 0) ItemStatus.LOST else ItemStatus.FOUND },
                selectedColor = { index -> if (index == 0) Amber500 else Teal500 },
                trackRadius = 16.dp,
                buttonRadius = 12.dp,
                bold = true
            )
            Spacer(Modifier.height(32.dp))

            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    FieldLabel("Photo")
                    PhotoPicker(photoUri = photoUri, onPick = openPicker, onRemove = { photoUri = null })
                }

                Column {
                    FieldLabel("Item Name")
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text("e.g., Apple AirPods Pro") },
                        isError = titleError,
                        supportingText = if (titleError) {
                            { Text("Please enter the item name") }
                        } else null,
                        singleLine = true,
                        shape = FieldShape,
                        colors = returnaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column {
                    FieldLabel("Category")
                    CategoryDropdown(selected = category, onSelect = { category = it })
                }

                Column {
                    FieldLabel("Description")
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = { Text("Provide details like color, brand, distinct marks...") },
                        isError = descriptionError,
                        supportingText = if (descriptionError) {
                            { Text("Please add a short description") }
                        } else null,
                        minLines = 4,
                        shape = FieldShape,
                        colors = returnaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column {
                    FieldLabel(if (isLost) "Where did you lose it?" else "Where did you find it?")
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        placeholder = { Text("e.g., Main Library, 2nd Floor") },
                        leadingIcon = { Icon(Icons.Outlined.Place, contentDescription = null) },
                        isError = locationError,
                        supportingText = if (locationError) {
                            { Text("Please enter a location") }
                        } else null,
                        singleLine = true,
                        shape = FieldShape,
                        colors = returnaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column {
                    FieldLabel("Date")
                    DateField(dateMillis = dateMillis, onClick = { showDatePicker = true })
                }

                TipsBlock(isLost = isLost)

                Button(
                    onClick = submit,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Submitting...", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                    } else {
                        Text(
                            "Post ${if (isLost) "Lost" else "Found"} Item",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        ReportDatePicker(
            initialMillis = dateMillis,
            onConfirm = { dateMillis = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )
    }
}

/** Dashed box "Tap to upload a photo"; shows the picked photo with change/remove buttons. */
@Composable
private fun PhotoPicker(photoUri: Uri?, onPick: () -> Unit, onRemove: () -> Unit) {
    val dashColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 1f)
    val dashBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    if (photoUri == null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.background)
                .drawBehind {
                    drawRoundRect(
                        color = dashBorder,
                        cornerRadius = CornerRadius(16.dp.toPx()),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))
                        )
                    )
                }
                .clickable(onClickLabel = "Choose a photo", onClick = onPick),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Outlined.PhotoCamera,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Tap to upload a photo",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(dashColor)
        ) {
            AsyncImage(
                model = photoUri,
                contentDescription = "Selected photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalIconButton(onClick = onPick) {
                    Icon(Icons.Filled.Edit, contentDescription = "Change photo")
                }
                FilledTonalIconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove photo")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDropdown(selected: Category, onSelect: (Category) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = FieldShape,
            colors = returnaFieldColors(),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            Category.entries.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.label) },
                    leadingIcon = { Icon(category.icon(), contentDescription = null) },
                    onClick = {
                        onSelect(category)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DateField(dateMillis: Long, onClick: () -> Unit) {
    Box {
        OutlinedTextField(
            value = Formatters.date(dateMillis),
            onValueChange = {},
            readOnly = true,
            leadingIcon = { Icon(Icons.Outlined.CalendarToday, contentDescription = null) },
            shape = FieldShape,
            colors = returnaFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        // Transparent overlay so tapping anywhere on the field opens the date picker.
        Box(
            Modifier
                .matchParentSize()
                .clip(FieldShape)
                .clickable(onClickLabel = "Pick a date", onClick = onClick)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportDatePicker(
    initialMillis: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { Formatters.todayUtc() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        selectableDates = object : SelectableDates {
            // Can't lose or find something in the future.
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= today
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(state.selectedDateMillis ?: initialMillis) }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = state)
    }
}

/** bg-blue-50 tip box; the text changes for lost vs found. */
@Composable
private fun TipsBlock(isLost: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Blue50)
            .padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = if (isLost) {
                "Be as descriptive as possible. If someone finds it, they will match these details."
            } else {
                "Do not share overly specific details (like lock screen photos or ID numbers). Let the owner verify them to claim it."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Blue800
        )
    }
}
