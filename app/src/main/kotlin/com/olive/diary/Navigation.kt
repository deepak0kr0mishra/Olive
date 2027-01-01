package com.olive.diary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.OliveBottomBar
import com.olive.diary.ui.components.OliveBottomDestination
import com.olive.diary.ui.theme.LocalOlivePalette
import com.olive.diary.ui.custompages.CustomPagesScreen
import com.olive.diary.ui.custompages.CustomPagesViewModel
import com.olive.diary.ui.editor.CustomPageEditorScreen
import com.olive.diary.ui.editor.CustomPageEditorViewModel
import com.olive.diary.ui.editor.DailyEditorScreen
import com.olive.diary.ui.editor.DailyEditorViewModel
import com.olive.diary.ui.home.HomeScreen
import com.olive.diary.ui.home.HomeViewModel
import com.olive.diary.ui.journal.JournalScreen
import com.olive.diary.ui.journal.JournalViewModel
import com.olive.diary.ui.profiles.ProfilesScreen
import com.olive.diary.ui.profiles.ProfilesViewModel
import com.olive.diary.ui.ratings.RatingsDashboardScreen
import com.olive.diary.ui.ratings.RatingsDashboardViewModel
import com.olive.diary.ui.reader.BookReaderScreen
import com.olive.diary.ui.reader.BookReaderViewModel
import com.olive.diary.ui.reminders.RemindersScreen
import com.olive.diary.ui.reminders.RemindersViewModel
import com.olive.diary.ui.search.SearchScreen
import com.olive.diary.ui.search.SearchTarget
import com.olive.diary.ui.search.SearchViewModel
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
    var showLaunchBanner by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (showLaunchBanner) {
            delay(2400L)
            showLaunchBanner = false
        }
    }

    fun popBack() {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    fun navigateBottomTab(dest: OliveBottomDestination) {
        val target = when (dest) {
            OliveBottomDestination.HOME -> Home
            OliveBottomDestination.JOURNAL -> Journal
            OliveBottomDestination.TRACKERS -> HabitsGoals
            OliveBottomDestination.STATS -> Statistics
            OliveBottomDestination.SETTINGS -> Settings
        }
        if (backStack.lastOrNull() == target) return
        while (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
        if (target != Home) {
            backStack.add(target)
        }
    }

    val currentBottomDest = when (backStack.lastOrNull()) {
        Home -> OliveBottomDestination.HOME
        Journal -> OliveBottomDestination.JOURNAL
        HabitsGoals -> OliveBottomDestination.TRACKERS
        Statistics -> OliveBottomDestination.STATS
        Settings -> OliveBottomDestination.SETTINGS
        else -> null
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
    ) {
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
                    onOpenBookReader = { backStack.add(BookReader) },
                    onOpenSearch = { backStack.add(Search) },
                    onOpenReminders = { backStack.add(Reminders) },
                    onOpenHabitsGoals = { backStack.add(HabitsGoals) },
                    onOpenStatistics = { backStack.add(Statistics) },
                    onOpenSettings = { backStack.add(Settings) },
                    onOpenProfiles = { backStack.add(Profiles) },
                )
            }

            entry<Journal> {
                val vm: JournalViewModel = viewModel(
                    key = "journal_feed",
                    factory = JournalViewModel.Factory(repository),
                )
                JournalScreen(
                    viewModel = vm,
                    onOpenDailyEntry = { dateIso -> backStack.add(DailyEditor(dateIso)) },
                    onOpenCustomPage = { pageId -> backStack.add(CustomPageEditor(pageId)) },
                    onOpenBookReader = { backStack.add(BookReader) },
                )
            }

            entry<DailyEditor> { key ->
                DailyEditorScreen(
                    repository = repository,
                    initialDateIso = key.dateIso,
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

            entry<BookReader> {
                val vm: BookReaderViewModel = viewModel(
                    key = "book_reader",
                    factory = BookReaderViewModel.Factory(repository),
                )
                BookReaderScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                    onEditDate = { dateIso -> backStack.add(DailyEditor(dateIso)) },
                )
            }

            entry<Reminders> {
                val vm: RemindersViewModel = viewModel(
                    key = "reminders",
                    factory = RemindersViewModel.Factory(repository),
                )
                RemindersScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                )
            }

            entry<Search> {
                val vm: SearchViewModel = viewModel(
                    key = "search",
                    factory = SearchViewModel.Factory(repository),
                )
                SearchScreen(
                    viewModel = vm,
                    onBack = ::popBack,
                    onOpenTarget = { target ->
                        when (target) {
                            is SearchTarget.DailyPage -> backStack.add(DailyEditor(target.dateIso))
                            is SearchTarget.CustomPage -> backStack.add(CustomPageEditor(target.pageId))
                            SearchTarget.HabitsGoals -> backStack.add(HabitsGoals)
                            SearchTarget.Reminders -> backStack.add(Reminders)
                        }
                    },
                )
            }
        },
    )
    }

    AnimatedVisibility(visible = currentBottomDest != null) {
        currentBottomDest?.let { activeDest ->
            OliveBottomBar(
                current = activeDest,
                onSelect = ::navigateBottomTab,
            )
        }
    }
    }

    val palette = LocalOlivePalette.current
    AnimatedVisibility(
        visible = showLaunchBanner,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(420)),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 62.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp,
        ) {
            Text(
                text = "Olive · v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedInk,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
    }
}
