package com.olive.diary

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.custompages.CustomPagesScreen
import com.olive.diary.ui.custompages.CustomPagesViewModel
import com.olive.diary.ui.editor.CustomPageEditorScreen
import com.olive.diary.ui.editor.CustomPageEditorViewModel
import com.olive.diary.ui.editor.DailyEditorScreen
import com.olive.diary.ui.editor.DailyEditorViewModel
import com.olive.diary.ui.home.HomeScreen
import com.olive.diary.ui.home.HomeViewModel
import com.olive.diary.ui.profiles.ProfilesScreen
import com.olive.diary.ui.profiles.ProfilesViewModel
import com.olive.diary.ui.ratings.RatingsDashboardScreen
import com.olive.diary.ui.ratings.RatingsDashboardViewModel
import com.olive.diary.ui.secret.SecretScreen
import com.olive.diary.ui.secret.SecretViewModel
import com.olive.diary.ui.settings.SettingsScreen
import com.olive.diary.ui.settings.SettingsViewModel
import com.olive.diary.ui.statistics.StatisticsScreen
import com.olive.diary.ui.statistics.StatisticsViewModel
import com.olive.diary.ui.trackers.HabitsGoalsScreen
import com.olive.diary.ui.trackers.HabitsGoalsViewModel

@Composable
fun OliveNavigation(
    repository: OliveRepository,
    onSecureWindowChanged: (Boolean) -> Unit,
) {
    val backStack = rememberNavBackStack(Home)

    fun popBack() {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = ::popBack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        transitionSpec = {
            (slideInHorizontally(
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> fullWidth / 5 },
            ) + fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> -fullWidth / 10 },
                ) + fadeOut(tween(180)))
        },
        popTransitionSpec = {
            (slideInHorizontally(
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> -fullWidth / 10 },
            ) + fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> fullWidth / 5 },
                ) + fadeOut(tween(180)))
        },
        entryProvider = entryProvider {
            entry<Home> {
                val vm: HomeViewModel = viewModel(
                    key = "home",
                    factory = HomeViewModel.Factory(repository),
                )
                HomeScreen(
                    viewModel = vm,
                    onOpenDailyEntry = { dateIso -> backStack.add(DailyEditor(dateIso)) },
                    onOpenCustomPage = { pageId -> backStack.add(CustomPageEditor(pageId)) },
                    onOpenAllCustomPages = { backStack.add(CustomPagesList) },
                    onOpenHabitsGoals = { backStack.add(HabitsGoals) },
                    onOpenStatistics = { backStack.add(Statistics) },
                    onOpenRatingsDashboard = { backStack.add(RatingsDashboard) },
                    onOpenSettings = { backStack.add(Settings) },
                    onOpenProfiles = { backStack.add(Profiles) },
                )
            }

            entry<DailyEditor> { key ->
                val vm: DailyEditorViewModel = viewModel(
                    key = "daily_${key.dateIso}",
                    factory = DailyEditorViewModel.Factory(repository, key.dateIso),
                )
                DailyEditorScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                    onOpenHabitsGoals = { backStack.add(HabitsGoals) },
                )
            }

            entry<CustomPageEditor> { key ->
                val vm: CustomPageEditorViewModel = viewModel(
                    key = "custom_page_${key.pageId}",
                    factory = CustomPageEditorViewModel.Factory(repository, key.pageId),
                )
                CustomPageEditorScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                )
            }

            entry<CustomPagesList>(
                metadata = NavDisplay.transitionSpec {
                    (slideInVertically(
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                        initialOffsetY = { fullHeight -> fullHeight },
                    ) + fadeIn(tween(220))) togetherWith
                        fadeOut(tween(220))
                } + NavDisplay.popTransitionSpec {
                    fadeIn(tween(220)) togetherWith
                        (slideOutVertically(
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                            targetOffsetY = { fullHeight -> fullHeight },
                        ) + fadeOut(tween(200)))
                },
            ) {
                val vm: CustomPagesViewModel = viewModel(
                    key = "custom_pages_list",
                    factory = CustomPagesViewModel.Factory(repository),
                )
                CustomPagesScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                    onOpenPage = { pageId -> backStack.add(CustomPageEditor(pageId)) },
                )
            }

            entry<HabitsGoals> {
                val vm: HabitsGoalsViewModel = viewModel(
                    key = "habits_goals",
                    factory = HabitsGoalsViewModel.Factory(repository),
                )
                HabitsGoalsScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                )
            }

            entry<Statistics> {
                val vm: StatisticsViewModel = viewModel(
                    key = "statistics",
                    factory = StatisticsViewModel.Factory(repository),
                )
                StatisticsScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                    onOpenDailyEntry = { dateIso -> backStack.add(DailyEditor(dateIso)) },
                    onOpenRatingsChart = { backStack.add(RatingsDashboard) },
                    onOpenHabitsGoals = { backStack.add(HabitsGoals) },
                )
            }

            entry<RatingsDashboard> {
                val vm: RatingsDashboardViewModel = viewModel(
                    key = "ratings_dashboard",
                    factory = RatingsDashboardViewModel.Factory(repository),
                )
                RatingsDashboardScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                    onOpenDailyEntry = { dateIso -> backStack.add(DailyEditor(dateIso)) },
                )
            }

            entry<SecretPage> {
                val vm: SecretViewModel = viewModel(
                    key = "secret_page",
                    factory = SecretViewModel.Factory(repository),
                )
                SecretScreen(
                    viewModel = vm,
                    onSecureWindowChanged = onSecureWindowChanged,
                    onBack = ::popBack,
                )
            }

            entry<Profiles> {
                val vm: ProfilesViewModel = viewModel(
                    key = "profiles",
                    factory = ProfilesViewModel.Factory(repository),
                )
                ProfilesScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                    onHiddenSecretPages = { backStack.add(SecretPage) },
                )
            }

            entry<Settings> {
                val vm: SettingsViewModel = viewModel(
                    key = "settings",
                    factory = SettingsViewModel.Factory(repository),
                )
                SettingsScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                )
            }
        },
    )
}
