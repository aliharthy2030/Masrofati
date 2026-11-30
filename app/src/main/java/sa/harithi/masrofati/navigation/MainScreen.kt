package sa.harithi.masrofati.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import sa.harithi.masrofati.R
import sa.harithi.masrofati.feature.history.HistoryScreen
import sa.harithi.masrofati.feature.home.HomeScreen
import sa.harithi.masrofati.feature.loans.LoansScreen
import sa.harithi.masrofati.feature.reports.ReportsScreen
import sa.harithi.masrofati.ui.components.TransactionItem

private enum class MainTab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    HOME(R.string.tab_home, R.drawable.ic_home),
    HISTORY(R.string.tab_history, R.drawable.ic_receipt_long),
    REPORTS(R.string.tab_reports, R.drawable.ic_pie_chart),
    LOANS(R.string.tab_loans, R.drawable.ic_handshake),
}

/**
 * شريط سفلي على الهاتف، وسكة جانبية على الأجهزة اللوحية والشاشات العريضة تلقائيًا
 * (NavigationSuiteScaffold حسب حجم النافذة).
 */
@Composable
fun MainScreen(
    onAddExpense: () -> Unit,
    onAddLoan: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onOpenLoan: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    val openItem: (TransactionItem) -> Unit = { item ->
        if (item.isLoan) onOpenLoan(item.id) else onEditExpense(item.id)
    }

    // زر الرجوع من أي تبويب يعيد إلى الرئيسية أولًا قبل الخروج من التطبيق.
    BackHandler(enabled = tab != MainTab.HOME) { tab = MainTab.HOME }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            MainTab.entries.forEach { t ->
                item(
                    selected = tab == t,
                    onClick = { tab = t },
                    icon = { Icon(painterResource(t.icon), contentDescription = null) },
                    label = { Text(stringResource(t.label)) },
                )
            }
        },
    ) {
        when (tab) {
            MainTab.HOME -> HomeScreen(
                onAddExpense = onAddExpense,
                onOpenItem = openItem,
                onOpenSettings = onOpenSettings,
                onShowHistory = { tab = MainTab.HISTORY },
                onShowReports = { tab = MainTab.REPORTS },
                onShowLoans = { tab = MainTab.LOANS },
            )
            MainTab.HISTORY -> HistoryScreen(onAddExpense = onAddExpense, onOpenItem = openItem)
            MainTab.REPORTS -> ReportsScreen()
            MainTab.LOANS -> LoansScreen(onAddLoan = onAddLoan, onOpenLoan = onOpenLoan)
        }
    }
}
