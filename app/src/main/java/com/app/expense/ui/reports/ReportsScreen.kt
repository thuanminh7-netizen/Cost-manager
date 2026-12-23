package com.app.expense.ui.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.expense.R
import com.app.expense.domain.analytics.BurnRateResult
import com.app.expense.domain.analytics.BurnRateStatus
import com.app.expense.domain.analytics.HealthInsight
import com.app.expense.domain.analytics.HealthScoreResult
import com.app.expense.domain.model.BillingCycleRange
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.MoneyFormatter
import com.app.expense.ui.components.AppIconMapper
import com.app.expense.ui.components.DonutSliceData
import com.app.expense.ui.components.HealthScoreGauge
import com.app.expense.ui.components.InteractiveDonutChart
import com.app.expense.ui.components.MoneyText
import com.app.expense.ui.components.SevenDaySpendingBarChart
import com.app.expense.ui.components.SixMonthComparisonBarChart
import com.app.expense.ui.components.TransactionRowItem
import com.app.expense.ui.components.localizedName
import com.app.expense.ui.theme.AppSpacing
import com.app.expense.ui.theme.AppTheme
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ReportsShortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    contentPadding: PaddingValues,
    onEditTransaction: (Long) -> Unit,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var detailSheetCategoryId by remember { mutableStateOf<Long?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }

    val hasActiveAlerts = (uiState.burnRate?.status == BurnRateStatus.WARNING ||
        uiState.burnRate?.status == BurnRateStatus.DANGER) ||
        uiState.anomalies.isNotEmpty() ||
        uiState.latteFactor != null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = AppSpacing.ScreenHorizontal,
            end = AppSpacing.ScreenHorizontal,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing),
    ) {
        // Period selector + Expense / Income toggle
        item(key = "reports_period_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportsPeriodHeader(
                    cycle = uiState.activeCycle,
                    cycleStartDay = uiState.cycleStartDay,
                    onPrev = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.previousPeriod()
                    },
                    onNext = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.nextPeriod()
                    },
                )

                val typeOptions = listOf(
                    CategoryType.EXPENSE to R.string.quick_add_type_expense,
                    CategoryType.INCOME to R.string.quick_add_type_income,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    typeOptions.forEachIndexed { index, (type, labelRes) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index, typeOptions.size),
                            selected = uiState.selectedCategoryType == type,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectCategoryType(type)
                            },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
            }
        }

        // Financial Health Score Card + 50/30/20 + Offline Insights
        uiState.healthScore?.let { score ->
            item(key = "health_score_card", contentType = "health_score") {
                HealthScoreCard(score = score)
            }
        }

        // Smart Alerts Section (only active alerts!)
        if (hasActiveAlerts) {
            item(key = "alerts_header", contentType = "section_header") {
                Text(
                    text = stringResource(R.string.reports_alerts_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            val burn = uiState.burnRate
            if (burn != null && burn.status != BurnRateStatus.SAFE) {
                item(key = "alert_burn_rate", contentType = "alert") {
                    BurnRateAlertCard(
                        burnRate = burn,
                        topCategory = uiState.burnRateTopCategory,
                        currencyCode = uiState.currencyCode,
                        isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                    )
                }
            }

            items(
                items = uiState.anomalies,
                key = { "anomaly_${it.first.categoryId}" },
                contentType = { "alert" },
            ) { (anomaly, category) ->
                val currentText = if (uiState.isPrivacyModeEnabled) {
                    stringResource(R.string.common_masked_amount)
                } else {
                    MoneyFormatter.format(anomaly.currentMtd, uiState.currencyCode)
                }
                val avgText = if (uiState.isPrivacyModeEnabled) {
                    stringResource(R.string.common_masked_amount)
                } else {
                    MoneyFormatter.format(anomaly.avgBaselineMtd, uiState.currencyCode)
                }
                AlertCardShell(
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    accentColor = AppTheme.extendedColors.warningAmber,
                    containerColor = AppTheme.extendedColors.warningContainer.copy(alpha = 0.4f),
                    title = stringResource(
                        R.string.alert_anomaly_title,
                        category.localizedName(),
                        anomaly.percentIncrease,
                    ),
                    body = stringResource(R.string.alert_anomaly_body, currentText, avgText),
                )
            }

            uiState.latteFactor?.let { latte ->
                item(key = "alert_latte", contentType = "alert") {
                    val thresholdText = MoneyFormatter.format(latte.thresholdAmount, uiState.currencyCode)
                    val totalText = if (uiState.isPrivacyModeEnabled) {
                        stringResource(R.string.common_masked_amount)
                    } else {
                        MoneyFormatter.format(latte.totalAmount, uiState.currencyCode)
                    }
                    AlertCardShell(
                        icon = Icons.Rounded.LocalCafe,
                        accentColor = AppTheme.extendedColors.warningAmber,
                        containerColor = AppTheme.extendedColors.warningContainer.copy(alpha = 0.4f),
                        title = stringResource(R.string.alert_latte_title, latte.transactionCount),
                        body = stringResource(R.string.alert_latte_body, thresholdText, totalText),
                    )
                }
            }
        }

        // Category Breakdown Donut Chart
        item(key = "donut_card", contentType = "donut_chart") {
            CategoryDonutSectionCard(
                uiState = uiState,
                onSliceTap = { catId ->
                    viewModel.selectDonutCategory(catId)
                    detailSheetCategoryId = catId
                },
                onCategoryRowClick = { catId ->
                    viewModel.selectDonutCategory(catId)
                    detailSheetCategoryId = catId
                },
            )
        }

        // Daily Spending (Last 7 Days) Bar Chart
        item(key = "seven_day_daily_chart", contentType = "daily_bar_chart") {
            SevenDayDailyChartCard(
                uiState = uiState,
                onSelectBar = viewModel::selectDailyBarIndex,
            )
        }

        // 6-Cycle Income vs Expense Comparison Bar Chart
        item(key = "bar_chart_card", contentType = "bar_chart") {
            SixMonthBarChartCard(
                uiState = uiState,
                onSelectBar = viewModel::selectBarIndex,
            )
        }

        // Budget Progress Section
        item(key = "budgets_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.reports_budgets_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(onClick = { showBudgetDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(text = stringResource(R.string.reports_budget_add))
                }
            }
        }

        if (uiState.budgetProgressList.isEmpty()) {
            item(key = "budgets_empty", contentType = "empty_budgets") {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = stringResource(R.string.reports_budget_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(AppSpacing.CardPadding),
                    )
                }
            }
        } else {
            items(
                items = uiState.budgetProgressList,
                key = { "budget_${it.budget.id}" },
                contentType = { "budget_row" },
            ) { item ->
                BudgetProgressCard(
                    item = item,
                    currencyCode = uiState.currencyCode,
                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                    onDelete = { viewModel.deleteBudget(item.budget.id) },
                )
            }
        }
    }

    // Category drill-down BottomSheet
    val inspectedCategoryId = detailSheetCategoryId
    if (inspectedCategoryId != null) {
        val txs = uiState.transactionsByCategory[inspectedCategoryId].orEmpty()
        val category = uiState.categoryBreakdowns.firstOrNull { it.category.id == inspectedCategoryId }?.category
        if (category != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { detailSheetCategoryId = null },
                sheetState = sheetState,
                shape = RoundedCornerShape(
                    topStart = AppSpacing.BottomSheetTopCorner,
                    topEnd = AppSpacing.BottomSheetTopCorner,
                ),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.reports_category_detail_title,
                            category.localizedName(),
                            txs.size,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = txs,
                            key = { "detail_tx_${it.transaction.id}" },
                            contentType = { "detail_tx" },
                        ) { details ->
                            TransactionRowItem(
                                details = details,
                                currencyCode = uiState.currencyCode,
                                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                                showDateInSubtitle = true,
                                onClick = {
                                    detailSheetCategoryId = null
                                    onEditTransaction(details.transaction.id)
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    if (showBudgetDialog) {
        SetBudgetDialog(
            currencyCode = uiState.currencyCode,
            expenseCategories = uiState.expenseCategories,
            onDismiss = { showBudgetDialog = false },
            onSave = { catId, limit, autoRenew ->
                viewModel.upsertBudget(catId, limit, autoRenew)
                showBudgetDialog = false
            },
        )
    }
}

@Composable
private fun ReportsPeriodHeader(
    cycle: BillingCycleRange,
    cycleStartDay: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val locale = Locale.getDefault()
    val periodLabel = if (cycleStartDay == 1) {
        val monthDisplay = if (locale.language.equals("vi", ignoreCase = true)) {
            cycle.anchorMonth.monthValue.toString()
        } else {
            cycle.anchorMonth.month.getDisplayName(TextStyle.FULL, locale)
        }
        stringResource(R.string.home_cycle_month_label, monthDisplay, cycle.anchorMonth.year)
    } else {
        stringResource(
            R.string.home_cycle_range_label,
            cycle.startDate.format(ReportsShortDateFormatter),
            cycle.endDate.format(ReportsShortDateFormatter),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPrev) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(R.string.history_prev_period_cd),
            )
        }
        Text(
            text = periodLabel,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.history_next_period_cd),
            )
        }
    }
}

@Composable
private fun HealthScoreCard(
    score: HealthScoreResult,
) {
    val extendedColors = AppTheme.extendedColors
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.reports_health_score_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                HealthScoreGauge(score = score.totalScore)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ScorePillRow(
                        label = stringResource(R.string.reports_score_savings, score.savingsScore),
                        progress = score.savingsScore / 40f,
                        color = extendedColors.incomeGreen,
                    )
                    ScorePillRow(
                        label = stringResource(R.string.reports_score_budget, score.budgetScore),
                        progress = score.budgetScore / 35f,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    ScorePillRow(
                        label = stringResource(R.string.reports_score_balance, score.balanceScore),
                        progress = score.balanceScore / 25f,
                        color = extendedColors.warningAmber,
                    )
                }
            }

            // 50/30/20 Stacked Bar
            val totalRatio = (score.needPercent + score.wantPercent + score.savingPercent).coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (score.needPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(score.needPercent.toFloat() / totalRatio)
                                .height(10.dp)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    if (score.wantPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(score.wantPercent.toFloat() / totalRatio)
                                .height(10.dp)
                                .background(extendedColors.warningAmber),
                        )
                    }
                    if (score.savingPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(score.savingPercent.toFloat() / totalRatio)
                                .height(10.dp)
                                .background(extendedColors.incomeGreen),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.reports_bucket_need, score.needPercent),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.reports_bucket_want, score.wantPercent),
                        style = MaterialTheme.typography.labelSmall,
                        color = extendedColors.warningAmber,
                    )
                    Text(
                        text = stringResource(R.string.reports_bucket_saving, score.savingPercent),
                        style = MaterialTheme.typography.labelSmall,
                        color = extendedColors.incomeGreen,
                    )
                }
            }

            // Offline Generated Insights
            if (score.insights.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    score.insights.forEach { insight ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TipsAndUpdates,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp),
                            )
                            Text(
                                text = resolveInsightText(insight),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorePillRow(
    label: String,
    progress: Float,
    color: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

@Composable
private fun resolveInsightText(insight: HealthInsight): String = when (insight) {
    HealthInsight.NoIncomeData -> stringResource(R.string.insight_no_income)
    is HealthInsight.StrongSavings -> stringResource(R.string.insight_strong_savings, insight.savingsPercent)
    is HealthInsight.ModerateSavings -> stringResource(R.string.insight_moderate_savings, insight.savingsPercent)
    HealthInsight.OverspendingIncome -> stringResource(R.string.insight_overspending_income)
    HealthInsight.SuggestCreatingBudget -> stringResource(R.string.insight_suggest_budget)
    HealthInsight.StrongBudgetDiscipline -> stringResource(R.string.insight_strong_budget)
    is HealthInsight.OverBudgetWarning -> stringResource(R.string.insight_over_budget, insight.exceededCount)
    is HealthInsight.WantBucketHigh -> stringResource(R.string.insight_want_high, insight.wantPercent)
    HealthInsight.BalancedRule503020 -> stringResource(R.string.insight_balanced_503020)
}

@Composable
private fun BurnRateAlertCard(
    burnRate: BurnRateResult,
    topCategory: Category?,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
) {
    val extendedColors = AppTheme.extendedColors
    val isDanger = burnRate.status == BurnRateStatus.DANGER
    val accent = if (isDanger) extendedColors.expenseRed else extendedColors.warningAmber
    val bg = (if (isDanger) extendedColors.expenseContainer else extendedColors.warningContainer).copy(alpha = 0.45f)

    val ratioStr = "%.2f".format(Locale.US, burnRate.burnRatio)
    val spentPct = (burnRate.budgetSpentPercent * 100.0).toInt()
    val elapsedPct = (burnRate.daysElapsedPercent * 100.0).toInt()

    val body = if (isDanger && topCategory != null) {
        val amtStr = if (isPrivacyModeEnabled) {
            stringResource(R.string.common_masked_amount)
        } else {
            MoneyFormatter.format(burnRate.topBurningCategoryAmount, currencyCode)
        }
        stringResource(R.string.alert_burn_rate_danger, spentPct, elapsedPct, topCategory.localizedName(), amtStr)
    } else {
        stringResource(R.string.alert_burn_rate_warning, spentPct, elapsedPct)
    }

    AlertCardShell(
        icon = Icons.Rounded.Speed,
        accentColor = accent,
        containerColor = bg,
        title = stringResource(R.string.alert_burn_rate_title, ratioStr),
        body = body,
    )
}

@Composable
private fun AlertCardShell(
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    title: String,
    body: String,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CategoryDonutSectionCard(
    uiState: ReportsUiState,
    onSliceTap: (Long) -> Unit,
    onCategoryRowClick: (Long) -> Unit,
) {
    val slices = uiState.categoryBreakdowns.map { item ->
        DonutSliceData(
            categoryId = item.category.id,
            label = item.category.localizedName(),
            amount = item.amount,
            percentage = item.percentage,
            color = AppIconMapper.parseHexColor(item.category.colorHex),
        )
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.reports_donut_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (slices.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.reports_donut_tap_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (slices.isEmpty()) {
                Text(
                    text = stringResource(R.string.reports_donut_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    InteractiveDonutChart(
                        slices = slices,
                        totalAmount = uiState.breakdownTotal,
                        currencyCode = uiState.currencyCode,
                        isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                        selectedCategoryId = uiState.selectedSliceCategoryId,
                        onSliceTap = onSliceTap,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    uiState.categoryBreakdowns.forEach { item ->
                        val accent = AppIconMapper.parseHexColor(item.category.colorHex)
                        val isSelected = item.category.id == uiState.selectedSliceCategoryId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (isSelected) accent.copy(alpha = 0.1f) else Color.Transparent,
                                )
                                .clickable { onCategoryRowClick(item.category.id) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIconMapper.iconFor(item.category.iconName),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.category.localizedName(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${(item.percentage * 100f).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            MoneyText(
                                amountMinorUnits = item.amount,
                                currencyCode = uiState.currencyCode,
                                isHidden = uiState.isPrivacyModeEnabled,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SevenDayDailyChartCard(
    uiState: ReportsUiState,
    onSelectBar: (Int) -> Unit,
) {
    val extendedColors = AppTheme.extendedColors
    val selectedDay = uiState.sevenDayBars.getOrNull(uiState.selectedDailyBarIndex)
    val avgFormatted = if (uiState.isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(uiState.sevenDayAverage, uiState.currencyCode)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.reports_daily_chart_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.reports_daily_chart_avg, avgFormatted),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (selectedDay != null) {
                val amountFormatted = if (uiState.isPrivacyModeEnabled) {
                    stringResource(R.string.common_masked_amount)
                } else {
                    MoneyFormatter.format(selectedDay.expense, uiState.currencyCode)
                }
                Text(
                    text = stringResource(
                        R.string.reports_daily_chart_selected,
                        selectedDay.fullDateLabel,
                        amountFormatted,
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (selectedDay.expense > 0L) {
                        extendedColors.expenseRed
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            SevenDaySpendingBarChart(
                bars = uiState.sevenDayBars,
                averageExpense = uiState.sevenDayAverage,
                selectedIndex = uiState.selectedDailyBarIndex,
                onSelectBar = onSelectBar,
            )
        }
    }
}

@Composable
private fun SixMonthBarChartCard(
    uiState: ReportsUiState,
    onSelectBar: (Int) -> Unit,
) {
    val extendedColors = AppTheme.extendedColors
    val selectedBar = uiState.sixMonthBars.getOrNull(uiState.selectedBarIndex)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.reports_bar_chart_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (selectedBar != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(extendedColors.incomeGreen),
                        )
                        MoneyText(
                            amountMinorUnits = selectedBar.income,
                            currencyCode = uiState.currencyCode,
                            isHidden = uiState.isPrivacyModeEnabled,
                            style = MaterialTheme.typography.labelMedium,
                            color = extendedColors.incomeGreen,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(extendedColors.expenseRed),
                        )
                        MoneyText(
                            amountMinorUnits = selectedBar.expense,
                            currencyCode = uiState.currencyCode,
                            isHidden = uiState.isPrivacyModeEnabled,
                            style = MaterialTheme.typography.labelMedium,
                            color = extendedColors.expenseRed,
                        )
                    }
                }
            }

            SixMonthComparisonBarChart(
                bars = uiState.sixMonthBars,
                selectedIndex = uiState.selectedBarIndex,
                onSelectBar = onSelectBar,
            )
        }
    }
}

@Composable
private fun BudgetProgressCard(
    item: BudgetProgressItem,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    onDelete: () -> Unit,
) {
    val extendedColors = AppTheme.extendedColors
    // Dynamic color thresholds (SPEC.md Section 6.2): Green (<75%), Amber (75-95%), Red (>95%)
    val barColor = when {
        item.progressPercent < 75 -> extendedColors.incomeGreen
        item.progressPercent <= 95 -> extendedColors.warningAmber
        else -> extendedColors.expenseRed
    }

    val title = item.category?.localizedName()
        ?: stringResource(R.string.reports_budget_total_label)

    val spentText = if (isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(item.spent, currencyCode)
    }
    val limitText = if (isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(item.budget.amountLimit, currencyCode)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.dialog_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (item.progressPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            Text(
                text = stringResource(
                    R.string.reports_budget_progress_detail,
                    spentText,
                    limitText,
                    item.progressPercent,
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = barColor,
            )
        }
    }
}

@Composable
fun SetBudgetDialog(
    currencyCode: String,
    expenseCategories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (categoryId: Long?, amountLimit: Long, autoRenew: Boolean) -> Unit,
) {
    val currency = CurrencyCatalog.byCode(currencyCode)
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var limitInput by remember { mutableStateOf("") }
    var autoRenew by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_set_budget)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.dialog_budget_scope),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "budget_total_opt", contentType = "budget_scope") {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            shape = MaterialTheme.shapes.small,
                            label = { Text(stringResource(R.string.reports_budget_total_label)) },
                        )
                    }
                    items(
                        items = expenseCategories,
                        key = { "budget_cat_${it.id}" },
                        contentType = { "budget_scope" },
                    ) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            shape = MaterialTheme.shapes.small,
                            label = { Text(cat.localizedName(), maxLines = 1) },
                        )
                    }
                }

                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { raw ->
                        limitInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(15)
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.dialog_budget_limit, currency.code)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency.fractionDigits == 0) {
                            KeyboardType.Number
                        } else {
                            KeyboardType.Decimal
                        },
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.dialog_budget_auto_renew),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = autoRenew, onCheckedChange = { autoRenew = it })
                }
            }
        },
        confirmButton = {
            val parsedLimit = MoneyFormatter.parseToMinorUnits(limitInput, currencyCode)
            TextButton(
                enabled = parsedLimit > 0L,
                onClick = { onSave(selectedCategoryId, parsedLimit, autoRenew) },
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
