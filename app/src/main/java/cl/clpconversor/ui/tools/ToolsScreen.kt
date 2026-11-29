package cl.clpconversor.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.usecase.Afp
import cl.clpconversor.domain.usecase.ContractType
import cl.clpconversor.domain.usecase.HealthPlan
import cl.clpconversor.ui.components.QuickChip
import cl.clpconversor.ui.components.ReceiptCard
import cl.clpconversor.ui.components.SegmentedControl
import cl.clpconversor.ui.components.clpCard
import cl.clpconversor.ui.components.clpPill
import cl.clpconversor.ui.settings.clpSwitchColors
import cl.clpconversor.ui.theme.AmountStyles
import cl.clpconversor.ui.theme.ClpTheme
import java.time.LocalDate

/**
 * Pantalla 3 · Herramientas Chile: boleta de honorarios, IVA, sueldo líquido,
 * reajuste por UF y UF de los próximos días.
 */
@Composable
fun ToolsScreen(
    pendingTool: Tool?,
    onPendingToolConsumed: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ToolsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = ClpTheme.colors

    LaunchedEffect(pendingTool) {
        if (pendingTool != null) {
            viewModel.selectTool(pendingTool)
            onPendingToolConsumed()
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Cálculos para Chile", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                Text("Herramientas", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(44.dp).clpCard(CircleShape)) {
                Icon(Icons.Outlined.Settings, contentDescription = "Ajustes", tint = c.textPrimary, modifier = Modifier.size(20.dp))
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Tool.entries, key = { it.name }) { tool ->
                QuickChip(label = tool.label, selected = state.tool == tool, onClick = { viewModel.selectTool(tool) })
            }
        }

        when (state.tool) {
            Tool.HONORARIOS, Tool.IVA -> TaxTool(state, viewModel)
            Tool.SUELDO -> SalaryTool()
            Tool.REAJUSTE -> ReajusteTool()
            Tool.UF_FUTURA -> UpcomingUfTool()
        }
    }
}

// ---------------------------------------------------------------- Boleta e IVA

@Composable
private fun TaxTool(state: ToolsUiState, viewModel: ToolsViewModel) {
    InputCard(label = state.inputLabel) {
        BigAmountField(state.inputDisplay, state.inputLabel, viewModel::onInputChange)
        HorizontalDivider(color = ClpTheme.colors.border)
        SwitchRow(state.switchTitle, state.switchHint, state.switchOn, viewModel::onSwitchChange)
    }
    ReceiptCard(
        badge = state.badge,
        lines = state.lines,
        totalLabel = state.totalLabel,
        totalValue = state.totalValue,
        ufEquivalent = state.ufEquivalent,
        footnote = state.footnote,
    )
}

// ---------------------------------------------------------------- Sueldo líquido

@Composable
private fun SalaryTool(viewModel: SalaryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = ClpTheme.colors
    val label = if (state.fromLiquido) "Líquido que quieres recibir" else "Sueldo bruto mensual"

    InputCard(label = label) {
        BigAmountField(state.inputDisplay, label, viewModel::onInputChange)
        HorizontalDivider(color = c.border)
        SwitchRow(
            title = "Calcular desde líquido",
            hint = if (state.fromLiquido) "Te decimos qué bruto pedir" else "Enciéndelo para partir del líquido",
            checked = state.fromLiquido,
            onCheckedChange = viewModel::setFromLiquido,
        )
    }

    InputCard(label = "Tu previsión") {
        Text("AFP", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Afp.entries, key = { it.name }) { afp ->
                QuickChip(
                    label = "${afp.displayName} ${ClpFormat.formatNumber(afp.commissionPct, 2)} %",
                    selected = state.profile.afp == afp,
                    onClick = { viewModel.setAfp(afp) },
                )
            }
        }
        Text("Salud", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
        SegmentedControl(
            options = HealthPlan.entries.map { it.label },
            selectedIndex = state.profile.health.ordinal,
            onSelect = { viewModel.setHealth(HealthPlan.entries[it]) },
            filledSelection = false,
        )
        if (state.profile.health == HealthPlan.ISAPRE) {
            var planText by rememberSaveable {
                mutableStateOf(state.profile.isaprePlanUf.takeIf { it > 0 }?.let { ClpFormat.formatNumber(it, 2) }.orEmpty())
            }
            OutlinedTextField(
                value = planText,
                onValueChange = { new ->
                    planText = new.filter { it.isDigit() || it == ',' || it == '.' }.take(8)
                    viewModel.setIsaprePlan(planText)
                },
                singleLine = true,
                label = { Text("Precio del plan") },
                suffix = { Text("UF") },
                supportingText = { Text("Si el plan cuesta menos que el 7 %, se descuenta el 7 %.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text("Contrato", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
        SegmentedControl(
            options = ContractType.entries.map { it.label },
            selectedIndex = state.profile.contract.ordinal,
            onSelect = { viewModel.setContract(ContractType.entries[it]) },
            filledSelection = false,
        )
    }

    val result = state.result
    if (result == null) {
        NoticeCard("Para calcular hacen falta la UF y la UTM del día. Actualiza los valores en el Conversor.")
    } else {
        val lines = state.lines.toMutableList()
        if (state.fromLiquido && lines.isNotEmpty()) lines[0] = lines[0].copy(label = "Bruto necesario")
        ReceiptCard(
            badge = "Tabla SII 2026",
            lines = lines,
            totalLabel = "Sueldo líquido",
            totalValue = ClpFormat.formatClp(result.liquido.toDouble(), 0),
            ufEquivalent = null,
            footnote = state.footnote,
        )
    }
}

// ---------------------------------------------------------------- Reajuste por UF

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReajusteTool(viewModel: UfToolsViewModel = hiltViewModel()) {
    val state by viewModel.reajuste.collectAsStateWithLifecycle()
    val c = ClpTheme.colors
    var showPicker by rememberSaveable { mutableStateOf(false) }

    SegmentedControl(
        options = ReajusteMode.entries.map { it.label },
        selectedIndex = state.mode.ordinal,
        onSelect = { viewModel.setMode(ReajusteMode.entries[it]) },
        filledSelection = false,
    )

    val label = if (state.mode == ReajusteMode.ACTUALIZAR) "Monto en pesos de esa fecha" else "Cantidad de UF"
    InputCard(label = label) {
        BigAmountField(
            display = state.amountDisplay,
            description = label,
            onChange = viewModel::setAmount,
            keyboardType = KeyboardType.Decimal,
            cursorAtEnd = state.mode == ReajusteMode.ACTUALIZAR,
        )
        HorizontalDivider(color = c.border)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (state.mode == ReajusteMode.ACTUALIZAR) "Fecha del monto" else "Fecha de pago", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    when (state.lookup) {
                        UfLookup.Loading -> "Buscando la UF de ese día…"
                        UfLookup.NotFound -> "No encontramos la UF de ese día. Revisa tu conexión."
                        is UfLookup.Found -> "UF ${ClpFormat.formatClp((state.lookup as UfLookup.Found).point.valueClp, 2)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.lookup == UfLookup.NotFound) c.negative else c.textSecondary,
                )
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClickLabel = "Elegir fecha") { showPicker = true }
                    .clpPill(c.accent.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = c.accentText, modifier = Modifier.size(16.dp))
                Text(ChileDates.formatDate(state.date), style = MaterialTheme.typography.labelLarge, color = c.accentText)
            }
        }
    }

    if (state.lines.isNotEmpty()) {
        ReceiptCard(
            badge = "UF oficial",
            lines = state.lines,
            totalLabel = state.totalLabel,
            totalValue = state.totalValue,
            ufEquivalent = state.ufEquivalent,
            footnote = if (state.mode == ReajusteMode.ACTUALIZAR) {
                "Reajuste según la variación de la UF entre ambas fechas (refleja la inflación). Fuente: Banco Central vía mindicador.cl."
            } else {
                "Útil para arriendos, dividendos y contratos en UF. Fuente: Banco Central vía mindicador.cl."
            },
        )
    }

    if (showPicker) {
        val maxMillis = state.maxDate.toEpochDay() * DAY_MILLIS
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.date.toEpochDay() * DAY_MILLIS,
            selectableDates = remember(maxMillis) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in MIN_MILLIS..maxMillis
                    override fun isSelectableYear(year: Int) = year in 1990..state.maxDate.year
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { viewModel.setDate(LocalDate.ofEpochDay(it / DAY_MILLIS)) }
                    showPicker = false
                }) { Text("Elegir", color = c.accentText) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancelar", color = c.textSecondary) } },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private const val DAY_MILLIS = 86_400_000L
private val MIN_MILLIS = LocalDate.of(1990, 1, 1).toEpochDay() * DAY_MILLIS

// ---------------------------------------------------------------- UF de los próximos días

@Composable
private fun UpcomingUfTool(viewModel: UfToolsViewModel = hiltViewModel()) {
    val state by viewModel.upcomingUf.collectAsStateWithLifecycle()
    val c = ClpTheme.colors

    InputCard(label = "UF de hoy") {
        Text(
            state.today?.let { ClpFormat.formatClp(it.valueClp, 2) } ?: "—",
            style = AmountStyles.Detail,
            color = c.textPrimary,
        )
        Text(
            state.today?.let { ChileDates.formatWeekdayDate(it.date) } ?: "Actualiza los valores para verla",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
        )
    }

    InputCard(label = "Próximos días") {
        if (state.upcoming.isEmpty()) {
            Text(
                "Todavía no hay valores futuros guardados. Se descargan junto con la UF de hoy cuando el Banco Central los publica.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
            )
        } else {
            state.upcoming.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        ChileDates.formatWeekdayShort(item.date),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.date.dayOfMonth == 9) c.textPrimary else c.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.isEstimated) {
                        Text(
                            "estimado",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.warningText,
                            modifier = Modifier.clpPill(c.warning.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    Text(ClpFormat.formatClp(item.valueClp, 2), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                }
            }
        }
    }

    Text(
        "El Banco Central fija la UF por adelantado: del día 10 de cada mes al 9 del siguiente, según el IPC del mes anterior. " +
            "Los valores marcados como estimados los calcula la app con la misma fórmula mientras la fuente no los entrega.",
        style = MaterialTheme.typography.bodySmall,
        color = c.textSecondary,
    )
}

// ---------------------------------------------------------------- Piezas comunes

@Composable
private fun InputCard(label: String, content: @Composable () -> Unit) {
    val c = ClpTheme.colors
    Column(
        Modifier.fillMaxWidth().clpCard().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(label.uppercase(), style = AmountStyles.Eyebrow, color = c.textSecondary)
        content()
    }
}

/** Monto grande que se reformatea en cada tecla; el cursor queda al final. */
@Composable
private fun BigAmountField(
    display: String,
    description: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Number,
    cursorAtEnd: Boolean = true,
) {
    val c = ClpTheme.colors
    val selection = if (cursorAtEnd) TextRange(display.length) else TextRange(display.removeSuffix(" UF").length)
    BasicTextField(
        value = TextFieldValue(display, selection = selection),
        onValueChange = { onChange(it.text) },
        singleLine = true,
        textStyle = AmountStyles.heroFor(display).copy(color = c.textPrimary),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
    )
}

@Composable
private fun SwitchRow(title: String, hint: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = ClpTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = clpSwitchColors())
    }
}

@Composable
private fun NoticeCard(text: String) {
    val c = ClpTheme.colors
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = c.textSecondary,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(18.dp),
    )
}

@Composable
private fun fieldColors() = ClpTheme.colors.let { c ->
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.border,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        cursorColor = c.accent,
        focusedLabelColor = c.accentText,
        unfocusedLabelColor = c.textSecondary,
    )
}
