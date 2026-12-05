package sa.harithi.masrofati.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import sa.harithi.masrofati.feature.add.AddExpenseScreen
import sa.harithi.masrofati.feature.categories.CategoriesScreen
import sa.harithi.masrofati.feature.loans.LoanDetailScreen
import sa.harithi.masrofati.feature.sections.SectionDetailScreen
import sa.harithi.masrofati.feature.settings.SettingsScreen

@Composable
fun AppNavDisplay() {
    val backStack = rememberNavBackStack(MainRoute)
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() }

    NavDisplay(
        backStack = backStack,
        onBack = { back() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            // يربط كل ViewModel بمدخله في المكدّس، فيُمسح عند الخروج من الشاشة.
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<MainRoute> {
                MainScreen(
                    onAddExpense = { backStack.add(AddExpenseRoute()) },
                    onEditExpense = { id -> backStack.add(AddExpenseRoute(expenseId = id)) },
                    onOpenLoan = { id -> backStack.add(LoanDetailRoute(id)) },
                    onOpenSettings = { backStack.add(SettingsRoute) },
                    onOpenSection = { id -> backStack.add(SectionDetailRoute(id)) },
                )
            }
            entry<AddExpenseRoute> { route ->
                AddExpenseScreen(
                    expenseId = route.expenseId,
                    startAsLoan = route.startAsLoan,
                    onDone = back,
                )
            }
            entry<LoanDetailRoute> { route ->
                LoanDetailScreen(loanId = route.loanId, onBack = back)
            }
            entry<SectionDetailRoute> { route ->
                SectionDetailScreen(
                    sectionId = route.sectionId,
                    onBack = back,
                    onOpenLoan = { id -> backStack.add(LoanDetailRoute(id)) },
                )
            }
            entry<SettingsRoute> {
                SettingsScreen(onBack = back, onOpenCategories = { backStack.add(CategoriesRoute) })
            }
            entry<CategoriesRoute> {
                CategoriesScreen(onBack = back)
            }
        },
    )
}
