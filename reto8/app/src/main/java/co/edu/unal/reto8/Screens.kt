package co.edu.unal.reto8

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.edu.unal.reto8.ui.theme.AccentBlue
import co.edu.unal.reto8.ui.theme.AccentGreen
import co.edu.unal.reto8.ui.theme.AccentRed
import co.edu.unal.reto8.ui.theme.AccentViolet
import co.edu.unal.reto8.ui.theme.SurfaceColor
import co.edu.unal.reto8.ui.theme.SurfaceHigh
import co.edu.unal.reto8.ui.theme.TextPrimary
import co.edu.unal.reto8.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ScreenPadding = 20.dp

private fun Classification.color(): Color = when (this) {
    Classification.CONSULTING -> AccentBlue
    Classification.CUSTOM_DEVELOPMENT -> AccentViolet
    Classification.SOFTWARE_FACTORY -> AccentGreen
}

// ---------------------------------------------------------------- List

@Composable
fun ListScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    classificationMask: Int,
    onMaskChange: (Int) -> Unit,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit
) {
    val context = LocalContext.current
    val db = remember { CompanyDatabase.get(context) }

    // Reloaded every time the search text or the classification filter change
    val companies by produceState<List<Company>?>(null, query, classificationMask) {
        value = withContext(Dispatchers.IO) { db.search(query, classificationMask) }
    }
    val filtering = query.isNotBlank() || classificationMask != 0

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = ScreenPadding)) {
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.list_title),
                color = TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black
            )
            companies?.let {
                Text(
                    pluralStringResource(R.plurals.companies_count, it.size, it.size),
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }
            Spacer(Modifier.height(14.dp))

            AppTextField(
                value = query,
                onValueChange = onQueryChange,
                label = stringResource(R.string.search_hint),
                imeAction = ImeAction.Search,
                trailing = {
                    if (query.isNotEmpty()) {
                        val description = stringResource(R.string.clear_search)
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.semantics { contentDescription = description }
                        ) { Text("✕", color = TextSecondary, fontSize = 16.sp) }
                    }
                }
            )
            Spacer(Modifier.height(10.dp))

            // Filter by classification: any of the selected ones; none selected = all
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppChip(
                    label = stringResource(R.string.filter_all),
                    selected = classificationMask == 0,
                    color = AccentViolet,
                    onClick = { onMaskChange(0) }
                )
                Classification.entries.forEach { c ->
                    AppChip(
                        label = stringResource(c.label),
                        selected = classificationMask and c.bit != 0,
                        color = c.color(),
                        onClick = { onMaskChange(classificationMask xor c.bit) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            val list = companies
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    title = if (filtering) R.string.empty_filtered else R.string.empty_title,
                    hint = if (filtering) null else R.string.empty_hint
                )

                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(list, key = { it.id }) { company ->
                        CompanyCard(company, onClick = { onOpen(company.id) }, modifier = Modifier.animateItem())
                    }
                }
            }
        }

        AddButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(ScreenPadding)
        )
    }
}

@Composable
private fun EmptyState(@StringRes title: Int, @StringRes hint: Int?) {
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🏢", fontSize = 56.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(title),
            color = TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        hint?.let {
            Spacer(Modifier.height(4.dp))
            Text(stringResource(it), color = TextSecondary, fontSize = 15.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun CompanyCard(company: Company, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceColor)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Text(
            company.name,
            color = TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        ClassificationPills(company.categories)
        if (company.products.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                company.products,
                color = TextSecondary,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val contact = listOf(company.phone, company.email).filter { it.isNotBlank() }.joinToString("  ·  ")
        if (contact.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(contact, color = TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassificationPills(categories: List<Classification>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        categories.forEach { c ->
            Text(
                stringResource(c.label),
                color = c.color(),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(c.color().copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    // The button pops in when the list appears
    val scale = remember { Animatable(0f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
    val description = stringResource(R.string.add_company)
    Box(
        modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .size(60.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(AccentViolet, AccentBlue)))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text("+", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------------------------------------------------------- Detail

@Composable
fun DetailScreen(id: Long, onBack: () -> Unit, onEdit: () -> Unit, onDeleted: () -> Unit) {
    val context = LocalContext.current
    val db = remember { CompanyDatabase.get(context) }
    val scope = rememberCoroutineScope()

    // first = already loaded, second = the company (null if it does not exist any more)
    val loaded by produceState(false to (null as Company?), id) {
        value = true to withContext(Dispatchers.IO) { db.get(id) }
    }
    val company = loaded.second
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    // The company was deleted from somewhere else: go back to the list
    LaunchedEffect(loaded) {
        if (loaded.first && company == null) {
            Toast.makeText(context, R.string.company_not_found, Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "",
            onBack = onBack,
            actions = {
                if (company != null) {
                    TextButton(onClick = onEdit) {
                        Text(stringResource(R.string.edit), color = AccentBlue, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(R.string.delete), color = AccentRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
        if (company != null) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)
            ) {
                Text(company.name, color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(10.dp))
                ClassificationPills(company.categories)
                Spacer(Modifier.height(20.dp))

                InfoRow(R.string.field_url, company.url)
                InfoRow(R.string.field_phone, company.phone)
                InfoRow(R.string.field_email, company.email)
                InfoRow(R.string.field_products, company.products)

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (company.url.isNotBlank()) {
                        ActionButton("🌐  " + stringResource(R.string.action_web)) {
                            launchIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(CompanyRules.normalizeUrl(company.url))))
                        }
                    }
                    if (company.phone.isNotBlank()) {
                        ActionButton("📞  " + stringResource(R.string.action_call)) {
                            launchIntent(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + company.phone.filter { it.isDigit() || it == '+' })))
                        }
                    }
                    if (company.email.isNotBlank()) {
                        ActionButton("✉  " + stringResource(R.string.action_email)) {
                            launchIntent(context, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + company.email)))
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Deleting always asks for confirmation first
    if (confirmDelete && company != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = SurfaceColor,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(stringResource(R.string.delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.delete_message, company.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        withContext(Dispatchers.IO) { db.delete(company.id) }
                        Toast.makeText(context, R.string.msg_deleted, Toast.LENGTH_SHORT).show()
                        onDeleted()
                    }
                }) { Text(stringResource(R.string.delete), color = AccentRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel), color = TextSecondary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun InfoRow(@StringRes label: Int, value: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(stringResource(label), color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        if (value.isBlank()) {
            Text(stringResource(R.string.not_provided), color = TextSecondary.copy(alpha = 0.6f), fontSize = 16.sp)
        } else {
            Text(value, color = TextPrimary, fontSize = 17.sp)
        }
    }
}

@Composable
private fun ActionButton(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    )
}

private fun launchIntent(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}

// ---------------------------------------------------------------- Create / edit form

@Composable
fun FormScreen(id: Long, onClose: () -> Unit, onSaved: (Long) -> Unit) {
    val context = LocalContext.current
    val db = remember { CompanyDatabase.get(context) }

    // A new company starts empty; an existing one is loaded from the database first
    val loaded by produceState(if (id == 0L) true to Company() else false to null as Company?, id) {
        if (id != 0L) value = true to withContext(Dispatchers.IO) { db.get(id) }
    }
    val initial = loaded.second

    LaunchedEffect(loaded) {
        if (loaded.first && initial == null) onClose()
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(
            title = stringResource(if (id == 0L) R.string.new_company else R.string.edit_company),
            onBack = onClose
        )
        if (initial != null) {
            CompanyForm(
                initial = initial,
                onCancel = onClose,
                onSave = { company, scope ->
                    scope.launch {
                        val savedId = withContext(Dispatchers.IO) {
                            if (company.id == 0L) db.insert(company) else company.id.also { db.update(company) }
                        }
                        Toast.makeText(
                            context,
                            if (company.id == 0L) R.string.msg_created else R.string.msg_updated,
                            Toast.LENGTH_SHORT
                        ).show()
                        onSaved(savedId)
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.CompanyForm(
    initial: Company,
    onCancel: () -> Unit,
    onSave: (Company, kotlinx.coroutines.CoroutineScope) -> Unit
) {
    val scope = rememberCoroutineScope()

    // Saveable, so what the user typed survives a rotation
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var url by rememberSaveable { mutableStateOf(initial.url) }
    var phone by rememberSaveable { mutableStateOf(initial.phone) }
    var email by rememberSaveable { mutableStateOf(initial.email) }
    var products by rememberSaveable { mutableStateOf(initial.products) }
    var mask by rememberSaveable { mutableIntStateOf(initial.classification) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }

    val problems = CompanyRules.validate(name, url, phone, email, mask)
    val messages = mapOf(
        CompanyRules.Problem.NAME_REQUIRED to stringResource(R.string.error_name),
        CompanyRules.Problem.URL_INVALID to stringResource(R.string.error_url),
        CompanyRules.Problem.PHONE_INVALID to stringResource(R.string.error_phone),
        CompanyRules.Problem.EMAIL_INVALID to stringResource(R.string.error_email),
        CompanyRules.Problem.CLASSIFICATION_REQUIRED to stringResource(R.string.error_classification)
    )
    // An error is only shown after the first attempt to save
    fun error(problem: CompanyRules.Problem): String? =
        if (showErrors && problem in problems) messages[problem] else null

    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppTextField(
            value = name, onValueChange = { name = it },
            label = stringResource(R.string.field_name),
            error = error(CompanyRules.Problem.NAME_REQUIRED),
            capitalization = KeyboardCapitalization.Words
        )
        AppTextField(
            value = url, onValueChange = { url = it },
            label = stringResource(R.string.field_url),
            error = error(CompanyRules.Problem.URL_INVALID),
            keyboardType = KeyboardType.Uri
        )
        AppTextField(
            value = phone, onValueChange = { phone = it },
            label = stringResource(R.string.field_phone),
            error = error(CompanyRules.Problem.PHONE_INVALID),
            keyboardType = KeyboardType.Phone
        )
        AppTextField(
            value = email, onValueChange = { email = it },
            label = stringResource(R.string.field_email),
            error = error(CompanyRules.Problem.EMAIL_INVALID),
            keyboardType = KeyboardType.Email
        )
        AppTextField(
            value = products, onValueChange = { products = it },
            label = stringResource(R.string.field_products),
            minLines = 3,
            imeAction = ImeAction.Default,
            capitalization = KeyboardCapitalization.Sentences
        )

        Text(
            stringResource(R.string.field_classification),
            color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Classification.entries.forEach { c ->
                AppChip(
                    label = stringResource(c.label),
                    selected = mask and c.bit != 0,
                    color = c.color(),
                    onClick = { mask = mask xor c.bit }
                )
            }
        }
        error(CompanyRules.Problem.CLASSIFICATION_REQUIRED)?.let {
            Text(it, color = AccentRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(4.dp))
    }

    Row(
        Modifier.fillMaxWidth().padding(ScreenPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.cancel),
            color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .border(2.dp, AccentViolet.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .clickable(onClick = onCancel)
                .padding(vertical = 15.dp)
        )
        Text(
            stringResource(R.string.save),
            color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.horizontalGradient(listOf(AccentViolet, AccentBlue)), alpha = if (saving) 0.5f else 1f)
                .clickable(enabled = !saving) {
                    showErrors = true
                    if (problems.isEmpty()) {
                        saving = true
                        onSave(
                            Company(
                                id = initial.id,
                                name = name.trim(),
                                url = CompanyRules.normalizeUrl(url),
                                phone = phone.trim(),
                                email = email.trim(),
                                products = products.trim(),
                                classification = mask
                            ),
                            scope
                        )
                    }
                }
                .padding(vertical = 15.dp)
        )
    }
}

// ---------------------------------------------------------------- Shared pieces

@Composable
private fun TopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    val description = stringResource(R.string.back)
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = description }) {
            Text("←", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            title,
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        actions()
    }
}

@Composable
private fun AppChip(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    val container by animateColorAsState(
        if (selected) color.copy(alpha = 0.28f) else SurfaceColor, label = "chip"
    )
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = container,
            selectedContainerColor = container,
            labelColor = TextSecondary,
            selectedLabelColor = TextPrimary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = TextSecondary.copy(alpha = 0.4f),
            selectedBorderColor = color
        )
    )
}

@Composable
private fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    minLines: Int = 1,
    trailing: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = minLines == 1,
        minLines = minLines,
        trailingIcon = trailing,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
            capitalization = capitalization
        ),
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = AccentViolet,
            unfocusedBorderColor = TextSecondary.copy(alpha = 0.6f),
            focusedLabelColor = AccentViolet,
            unfocusedLabelColor = TextSecondary,
            cursorColor = AccentViolet,
            errorBorderColor = AccentRed,
            errorLabelColor = AccentRed,
            errorSupportingTextColor = AccentRed,
            errorTextColor = TextPrimary
        )
    )
}
