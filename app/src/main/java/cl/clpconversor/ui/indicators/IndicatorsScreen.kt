package cl.clpconversor.ui.indicators

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.InstrumentCategory
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.ui.common.QuotesUiState
import cl.clpconversor.ui.components.ChangeBadge
import cl.clpconversor.ui.components.CurrencyAvatar
import cl.clpconversor.ui.components.OfflineBanner
import cl.clpconversor.ui.components.RefreshButton
import cl.clpconversor.ui.components.SkeletonBlock
import cl.clpconversor.ui.components.Sparkline
import cl.clpconversor.ui.components.clpCard
import cl.clpconversor.ui.components.shortLabel
import cl.clpconversor.ui.theme.AmountStyles
import cl.clpconversor.ui.theme.ClpTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndicatorsScreen(
    quotesState: QuotesUiState,
    onRefresh: () -> Unit,
    onConvert: (Instrument) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: IndicatorsViewModel = hiltViewModel(),
) {
    val c = ClpTheme.colors
    val sparklines by viewModel.sparklines.collectAsStateWithLifecycle()
    val rates by viewModel.rates.collectAsStateWithLifecycle()
    val detail by viewModel.detail.collectAsStateWithLifecycle()

    PullToRefreshBox(
        isRefreshing = quotesState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize().background(c.background),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            fullWidth("header") {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(ChileDates.formatWeekdayDate(ChileDates.today()), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        Text("Indicadores", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                    }
                    RefreshButton(quotesState.isRefreshing, onRefresh)
                    Spacer(Modifier.width(8.dp))
                    SettingsButton(onOpenSettings)
                }
            }
            if (quotesState.isOffline) {
                fullWidth("offline") { OfflineBanner(quotesState.lastSync) }
            }

            when {
                quotesState.isFirstLoad -> items(6) { SkeletonCard() }
                quotesState.quotes.isEmpty() -> fullWidth("empty") {
                    Text(
                        "Aún no hay valores guardados. Desliza hacia abajo o toca actualizar para descargarlos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                        modifier = Modifier.fillMaxWidth().clpCard().padding(18.dp),
                    )
                }
                else -> {
                    val featured = IndicatorsViewModel.FEATURED.mapNotNull { quotesState.quotes[it] }
                    items(featured, key = { it.instrument.name }) { quote ->
                        IndicatorCard(quote, sparklines[quote.instrument].orEmpty(), quotesState.quotes) { viewModel.open(quote.instrument) }
                    }
                    if (rates.isNotEmpty()) {
                        fullWidth("ratesTitle") {
                            Text("Economía", style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.padding(top = 8.dp))
                        }
                        items(rates, key = { "rate_" + it.rate.indicator.name }) { card -> RateCardView(card) }
                    }
                    val others = Instrument.entries
                        .filter { it !in IndicatorsViewModel.FEATURED }
                        .mapNotNull { quotesState.quotes[it] }
                    if (others.isNotEmpty()) {
                        fullWidth("othersTitle") {
                            Text("Más valores", style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.padding(top = 8.dp))
                        }
                        items(others, key = { it.instrument.name }) { quote ->
                            IndicatorCard(quote, sparklines[quote.instrument].orEmpty(), quotesState.quotes) { viewModel.open(quote.instrument) }
                        }
                    }
                }
            }
        }
    }

    val selected = detail.instrument
    val selectedQuote = selected?.let { quotesState.quotes[it] }
    if (selected != null && selectedQuote != null) {
        IndicatorDetailSheet(
            quote = selectedQuote,
            detail = detail,
            quotes = quotesState.quotes,
            onRange = viewModel::selectRange,
            onConvert = {
                viewModel.close()
                onConvert(selected)
            },
            onCreateAlert = { condition, threshold -> viewModel.addAlert(selected, condition, threshold) },
            onDismiss = viewModel::close,
        )
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun IndicatorCard(quote: Quote, sparkline: List<Double>, all: Map<Instrument, Quote>, onClick: () -> Unit) {
    val c = ClpTheme.colors
    val instrument = quote.instrument
    val lineColor = when {
        sparkline.size >= 2 && sparkline.last() < sparkline.first() -> c.negative
        sparkline.size >= 2 && sparkline.last() == sparkline.first() -> c.neutral
        else -> c.accent
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clpCard(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClickLabel = "Ver detalle de ${instrument.displayName}", onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CurrencyAvatar(instrument, size = 28.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                instrument.shortLabel,
                style = MaterialTheme.typography.labelLarge,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (instrument.category == InstrumentCategory.INDICADOR_CHILENO) {
                Text("OFICIAL", style = MaterialTheme.typography.labelSmall, color = c.institutionalText)
            }
        }
        Text(ClpFormat.formatClp(quote.valueClp, instrument.decimals), style = AmountStyles.Card, color = c.textPrimary, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChangeBadge(quote.changePct)
            Spacer(Modifier.weight(1f))
            subtitleFor(instrument, all)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
            }
        }
        Sparkline(sparkline, lineColor)
    }
}

/** Dato secundario útil en algunas tarjetas. */
private fun subtitleFor(instrument: Instrument, all: Map<Instrument, Quote>): String? = when (instrument) {
    Instrument.XAU_OZ -> all[Instrument.XAU_G]?.let { ClpFormat.formatClp(it.valueClp, 0) + "/g" }
    Instrument.UTM -> null
    else -> null
}

/** Tarjeta de un indicador en porcentaje (no se puede convertir, sólo se muestra). */
@Composable
private fun RateCardView(card: RateCard) {
    val c = ClpTheme.colors
    val rate = card.rate
    val indicator = rate.indicator
    Column(
        Modifier
            .fillMaxWidth()
            .clpCard(RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(indicator.displayName, style = MaterialTheme.typography.labelLarge, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            ClpFormat.formatNumber(rate.value, indicator.decimals) + " %",
            style = AmountStyles.Card,
            color = c.textPrimary,
        )
        Text(
            if (indicator.isMonthly) ChileDates.formatMonthYear(rate.date) else "Al ${ChileDates.formatDate(rate.date)}",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
            maxLines = 1,
        )
        Text(
            indicator.caption + (rate.previous?.let { " · antes " + ClpFormat.formatNumber(it, indicator.decimals) + " %" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = c.textSecondary,
            maxLines = 2,
        )
        if (card.history.size >= 2) Sparkline(card.history, c.institutional)
    }
}

@Composable
private fun SettingsButton(onClick: () -> Unit) {
    val c = ClpTheme.colors
    androidx.compose.material3.IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp).clpCard(androidx.compose.foundation.shape.CircleShape),
    ) {
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Outlined.Settings,
            contentDescription = "Ajustes",
            tint = c.textPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SkeletonCard() {
    Column(
        Modifier.fillMaxWidth().clpCard(RoundedCornerShape(20.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonBlock(Modifier.fillMaxWidth(0.6f), height = 14.dp)
        SkeletonBlock(Modifier.fillMaxWidth(0.85f), height = 22.dp)
        SkeletonBlock(Modifier.fillMaxWidth(0.4f), height = 16.dp, shape = RoundedCornerShape(50))
        SkeletonBlock(Modifier.fillMaxWidth(), height = 32.dp)
    }
}
