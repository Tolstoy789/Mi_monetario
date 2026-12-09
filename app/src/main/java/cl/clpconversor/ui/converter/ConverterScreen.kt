package cl.clpconversor.ui.converter

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.usecase.Equivalence
import cl.clpconversor.ui.assistant.AssistantSheet
import cl.clpconversor.ui.common.QuotesUiState
import cl.clpconversor.ui.components.CurrencyAvatar
import cl.clpconversor.ui.components.LiveStatusPill
import cl.clpconversor.ui.components.NumericKeypad
import cl.clpconversor.ui.components.OfflineBanner
import cl.clpconversor.ui.components.QuickChip
import cl.clpconversor.ui.components.RefreshButton
import cl.clpconversor.ui.components.SkeletonBlock
import cl.clpconversor.ui.components.chipLabel
import cl.clpconversor.ui.components.clpCard
import cl.clpconversor.ui.components.rememberNow
import cl.clpconversor.ui.components.shortLabel
import cl.clpconversor.ui.theme.AmountStyles
import cl.clpconversor.ui.theme.ClpTheme

private enum class PickerFor { SOURCE, TARGET }

@Composable
fun ConverterScreen(
    quotesState: QuotesUiState,
    onRefresh: () -> Unit,
    pendingSource: Instrument?,
    onPendingConsumed: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConverterViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = ClpTheme.colors
    val context = LocalContext.current
    var picker by rememberSaveable { mutableStateOf<PickerFor?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var showAssistant by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pendingSource) {
        if (pendingSource != null) {
            viewModel.startFrom(pendingSource)
            onPendingConsumed()
        }
    }

    Column(modifier.fillMaxSize().background(c.background)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(quotesState, onRefresh, onAsk = { showAssistant = true })
            if (quotesState.isOffline) OfflineBanner(quotesState.lastSync)

            HeroConverter(
                state = state,
                isLoading = quotesState.isFirstLoad,
                onPickSource = { picker = PickerFor.SOURCE },
                onPickTarget = { picker = PickerFor.TARGET },
                onSwap = viewModel::onSwap,
                onSelectAmount = viewModel::onSelectAmount,
                onCopy = { state.resultDisplay?.let { copyToClipboard(context, it) } },
                onShare = { state.shareText?.let { shareText(context, it) } },
                onShowAll = { showAll = true },
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.favorites, key = { it.name }) { instrument ->
                    QuickChip(
                        label = instrument.chipLabel,
                        selected = state.to == instrument,
                        enabled = instrument in state.quotes,
                        onClick = { viewModel.setTo(instrument) },
                    )
                }
            }
        }

        val quickAdds = if (state.from == null) {
            listOf("+10.000" to 10_000.0, "+100.000" to 100_000.0)
        } else {
            listOf("+1" to 1.0, "+10" to 10.0)
        }
        NumericKeypad(
            onDigit = viewModel::onDigit,
            onComma = viewModel::onComma,
            onBackspace = viewModel::onBackspace,
            onClear = viewModel::onClear,
            quickAdds = quickAdds,
            onQuickAdd = viewModel::onQuickAdd,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }

    picker?.let { target ->
        CurrencyPickerSheet(
            title = if (target == PickerFor.SOURCE) "Convertir desde" else "Convertir a",
            selected = if (target == PickerFor.SOURCE) state.from else state.to,
            available = state.quotes.keys,
            onPick = {
                if (target == PickerFor.SOURCE) viewModel.setFrom(it) else viewModel.setTo(it)
                picker = null
            },
            onDismiss = { picker = null },
        )
    }

    if (showAssistant) {
        AssistantSheet(
            onDismiss = { showAssistant = false },
            onOpenInConverter = { query ->
                viewModel.applyQuery(query.amount, query.from, query.to)
                showAssistant = false
            },
            onOpenSettings = {
                showAssistant = false
                onOpenSettings()
            },
        )
    }

    if (showAll) {
        AllCurrenciesSheet(
            amountLabel = (if (state.from == null) "$ " else "${state.from?.code} ") + state.inputDisplay,
            equivalences = state.equivalences,
            onPick = {
                viewModel.setTo(it)
                showAll = false
            },
            onDismiss = { showAll = false },
        )
    }
}

@Composable
private fun Header(quotesState: QuotesUiState, onRefresh: () -> Unit, onAsk: () -> Unit) {
    val c = ClpTheme.colors
    val now = rememberNow()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(ChileDates.greeting(now), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            Text("Conversor", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
        }
        LiveStatusPill(quotesState.lastSync, quotesState.isRefreshing, quotesState.isOffline)
        Spacer(Modifier.width(8.dp))
        // Asistente: preguntas en lenguaje natural ("3 UF en dólares").
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(c.accent.copy(alpha = 0.16f))
                .clickable(role = Role.Button, onClickLabel = "Preguntar al conversor", onClick = onAsk),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = "Preguntar al conversor", tint = c.accentText, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        RefreshButton(quotesState.isRefreshing, onRefresh)
    }
}

@Composable
private fun HeroConverter(
    state: ConverterUiState,
    isLoading: Boolean,
    onPickSource: () -> Unit,
    onPickTarget: () -> Unit,
    onSwap: () -> Unit,
    onSelectAmount: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShowAll: () -> Unit,
) {
    val c = ClpTheme.colors
    Box {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Origen
            Column(
                Modifier.fillMaxWidth().clpCard().padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TIENES", style = AmountStyles.Eyebrow, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Text(
                        if (state.replacing) "Escribe con el teclado ↓" else "Toca el monto para cambiarlo",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 1,
                    )
                }
                CurrencySelector(state.from, onPickSource)
                // El monto va en su propia línea, a todo el ancho, y se achica para caber entero.
                // Seleccionado = fondo de color, como texto marcado: la próxima tecla lo reemplaza.
                FitAmount(
                    text = (if (state.from == null) "$ " else "") + state.inputDisplay,
                    color = c.textPrimary,
                    modifier = Modifier.fillMaxWidth(),
                    textModifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (state.replacing) c.accent.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable(role = Role.Button, onClickLabel = "Escribir otro monto", onClick = onSelectAmount)
                        .padding(horizontal = 6.dp),
                )
            }
            // Destino
            Column(
                Modifier.fillMaxWidth().clpCard().padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("RECIBES", style = AmountStyles.Eyebrow, color = c.textSecondary, modifier = Modifier.weight(1f))
                    state.rateLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textSecondary) }
                }
                CurrencySelector(state.to, onPickTarget)
                if (isLoading) {
                    SkeletonBlock(Modifier.fillMaxWidth(), height = 36.dp)
                } else {
                    FitAmount(
                        text = state.resultDisplay?.let { if (state.to == null) "$ $it" else it } ?: "—",
                        color = c.textPrimary,
                        modifier = Modifier.fillMaxWidth(),
                        textModifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ActionPill(Icons.Outlined.Public, "Ver en todas", enabled = state.result != null, onClick = onShowAll)
                    Spacer(Modifier.weight(1f))
                    ActionPill(Icons.Outlined.Share, "Compartir", enabled = state.result != null, onClick = onShare, iconOnly = true)
                    Spacer(Modifier.width(8.dp))
                    ActionPill(Icons.Outlined.ContentCopy, "Copiar", enabled = state.result != null, onClick = onCopy)
                }
            }
        }

        // Botón flotante para invertir, con giro de 180° en cada toque.
        var turns by remember { mutableFloatStateOf(0f) }
        val rotation by animateFloatAsState(turns, tween(350), label = "swapRotation")
        Box(
            Modifier
                .align(Alignment.Center)
                .size(56.dp)
                .clip(CircleShape)
                .background(c.background)
                .padding(5.dp)
                .clip(CircleShape)
                .background(c.accent)
                .clickable(role = Role.Button, onClickLabel = "Invertir monedas") {
                    turns += 180f
                    onSwap()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.SwapVert, contentDescription = "Invertir monedas", tint = c.onAccent, modifier = Modifier.size(24.dp).rotate(rotation))
        }
    }
}

/**
 * Monto grande en una sola línea que se achica hasta caber completo.
 * Sin esto, un número largo se cortaba en un punto de miles y se veía solo una parte.
 */
@Composable
private fun FitAmount(text: String, color: Color, modifier: Modifier = Modifier, textModifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterEnd) {
        // Descuenta el relleno horizontal del texto (6 dp por lado) y un margen.
        val available = constraints.maxWidth - with(density) { 16.dp.roundToPx() }
        val style = remember(text, available) {
            fun fits(style: TextStyle) =
                measurer.measure(text, style, softWrap = false, maxLines = 1).size.width <= available
            listOf(AmountStyles.Hero, AmountStyles.HeroCompact, AmountStyles.HeroSmall).firstOrNull(::fits)
                ?: generateSequence(AmountStyles.HeroSmall) { s ->
                    val size = s.fontSize.value - 2f
                    if (size < 12f) null else s.copy(fontSize = size.sp, lineHeight = (size + 6f).sp)
                }.firstOrNull(::fits)
                ?: AmountStyles.HeroSmall.copy(fontSize = 12.sp, lineHeight = 18.sp)
        }
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
            modifier = textModifier,
        )
    }
}

@Composable
private fun CurrencySelector(instrument: Instrument?, onClick: () -> Unit) {
    val c = ClpTheme.colors
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = "Cambiar moneda", onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CurrencyAvatar(instrument)
        Column {
            Text(instrument?.code ?: "CLP", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Text(
                instrument?.shortLabel ?: "Peso chileno",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(110.dp),
            )
        }
        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencyPickerSheet(
    title: String,
    selected: Instrument?,
    available: Set<Instrument>,
    onPick: (Instrument?) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = ClpTheme.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary, modifier = Modifier.padding(horizontal = 24.dp))
        LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
            val options: List<Instrument?> = listOf<Instrument?>(null) + Instrument.entries.filter { it in available }
            items(options, key = { it?.name ?: "CLP" }) { option ->
                val isSelected = option == selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) c.accent.copy(alpha = 0.12f) else c.surface)
                        .clickable { onPick(option) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CurrencyAvatar(option)
                    Column(Modifier.weight(1f)) {
                        Text(option?.code ?: "CLP", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Text(option?.displayName ?: "Peso chileno", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    if (isSelected) Text("Elegida", style = MaterialTheme.typography.labelMedium, color = c.accentText)
                }
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    iconOnly: Boolean = false,
) {
    val c = ClpTheme.colors
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, c.border, RoundedCornerShape(50))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = if (iconOnly) 9.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = if (iconOnly) label else null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
        if (!iconOnly) Text(label, style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
    }
}

/** Un monto en todas las monedas a la vez; tocar una fila la deja como destino. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllCurrenciesSheet(
    amountLabel: String,
    equivalences: List<Equivalence>,
    onPick: (Instrument?) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = ClpTheme.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text(amountLabel, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            Text("equivale a", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
            items(equivalences, key = { it.instrument?.name ?: "CLP" }) { eq ->
                val instrument = eq.instrument
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onPick(instrument) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CurrencyAvatar(instrument, size = 32.dp)
                    Column(Modifier.weight(1f)) {
                        Text(instrument?.code ?: "CLP", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Text(instrument?.displayName ?: "Peso chileno", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
                    }
                    val decimals = instrument?.unitDecimals ?: if (eq.amount < 1000) 2 else 0
                    Text(
                        (if (instrument == null) "$ " else "") + ClpFormat.formatNumber(eq.amount, decimals),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Compartir conversión").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Monto", text))
    // Android 13+ ya muestra su propio aviso al copiar.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Monto copiado: $text", Toast.LENGTH_SHORT).show()
    }
}
