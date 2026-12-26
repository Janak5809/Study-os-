package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.DataUiState
import com.example.data.model.UserProfile
import com.example.data.remote.GeminiTutorService
import com.example.data.remote.StudyRepository
import com.example.data.remote.configureAppCheck
import com.example.domain.DateUtils
import com.example.ui.AiTutorViewModel
import com.example.ui.StudyOsViewModel
import com.example.ui.arena.PracticeArenaScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingScreen
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.signOutUser
import com.example.ui.home.DashboardScreen
import com.example.ui.planner.PlannerScreen
import com.example.ui.settings.SettingsDialog
import com.example.ui.theme.StudyOsTheme
import com.example.ui.tutor.AiTutorScreen
import com.example.ui.vault.VaultHubScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class MainDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    PLANNER("Planner", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_planner"),
    ARENA("Arena", Icons.Rounded.Quiz, Icons.Outlined.Quiz, "nav_arena"),
    TUTOR("Tutor", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tutor"),
    VAULT("Vault", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_vault")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            StudyOsRoot()
        }
    }
}

@Composable
private fun StudyOsRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        StudyOsTheme(darkTheme = true) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        key(user.uid) {
            AuthenticatedStudyOsShell(
                uid = user.uid,
                userDisplayName = user.displayName ?: "",
                userEmail = user.email ?: ""
            )
        }
    }
}

@Composable
private fun AuthenticatedStudyOsShell(
    uid: String,
    userDisplayName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val repository = remember(uid) { StudyRepository(context) }
    val geminiService = remember { GeminiTutorService() }

    val studyVm: StudyOsViewModel = viewModel(
        key = "study_$uid",
        factory = StudyOsViewModel.factory(uid, repository, geminiService)
    )
    val tutorVm: AiTutorViewModel = viewModel(
        key = "tutor_$uid",
        factory = AiTutorViewModel.factory(uid, repository, geminiService)
    )

    val profileState by studyVm.profileState.collectAsStateWithLifecycle()
    val darkThemeEnabled = (profileState as? DataUiState.Success)?.data?.darkThemeEnabled ?: true

    StudyOsTheme(darkTheme = darkThemeEnabled) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (val pState = profileState) {
                is DataUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is DataUiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Dashboard,
                            title = "Could not load StudyOS profile",
                            subtitle = pState.message
                        )
                    }
                }
                is DataUiState.Success -> {
                    val profile = pState.data
                    if (profile == null || !profile.onboardingDone) {
                        OnboardingScreen(
                            initialName = profile?.displayName ?: userDisplayName,
                            onFinish = { name, exams, dates, hours, breaks, seed ->
                                studyVm.completeOnboarding(name, exams, dates, hours, breaks, seed)
                            }
                        )
                    } else {
                        StudyOsMainWorkspace(
                            profile = profile,
                            userEmail = userEmail,
                            studyVm = studyVm,
                            tutorVm = tutorVm,
                            onSignOut = { signOutUser(credentialManager, scope) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyOsMainWorkspace(
    profile: UserProfile,
    userEmail: String,
    studyVm: StudyOsViewModel,
    tutorVm: AiTutorViewModel,
    onSignOut: () -> Unit
) {
    var currentTab by remember { mutableStateOf(MainDestination.HOME) }
    var vaultSubTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        studyVm.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    if (currentTab != MainDestination.HOME) {
        BackHandler { currentTab = MainDestination.HOME }
    }

    val subjects by studyVm.subjectsState.collectAsStateWithLifecycle()
    val chapters by studyVm.chaptersState.collectAsStateWithLifecycle()
    val formulas by studyVm.formulasState.collectAsStateWithLifecycle()
    val studyBlocks by studyVm.studyBlocksState.collectAsStateWithLifecycle()
    val tests by studyVm.practiceTestsState.collectAsStateWithLifecycle()
    val flashcards by studyVm.flashcardsState.collectAsStateWithLifecycle()
    val mistakes by studyVm.mistakesState.collectAsStateWithLifecycle()
    val analytics by studyVm.analyticsState.collectAsStateWithLifecycle()
    val selectedExamFilter by studyVm.selectedExamFilter.collectAsStateWithLifecycle()
    val quizGenState by studyVm.quizGenState.collectAsStateWithLifecycle()
    val capacityWarning by studyVm.lastPlanWarning.collectAsStateWithLifecycle()

    val threads by tutorVm.threadsState.collectAsStateWithLifecycle()
    val activeThreadId by tutorVm.activeThreadId.collectAsStateWithLifecycle()
    val messages by tutorVm.messagesState.collectAsStateWithLifecycle()
    val explanationLevel by tutorVm.explanationLevel.collectAsStateWithLifecycle()
    val reasoningMode by tutorVm.reasoningMode.collectAsStateWithLifecycle()
    val searchEnabled by tutorVm.searchEnabled.collectAsStateWithLifecycle()
    val isStreaming by tutorVm.isStreaming.collectAsStateWithLifecycle()
    val streamingDraft by tutorVm.streamingDraft.collectAsStateWithLifecycle()
    val chatError by tutorVm.chatError.collectAsStateWithLifecycle()
    val diagramState by tutorVm.diagramState.collectAsStateWithLifecycle()

    val todayKey = DateUtils.todayKey()
    val todayBlocks = remember(studyBlocks, todayKey) { studyBlocks.filter { it.dateKey == todayKey } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        MainDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        MainDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.fillMaxSize().widthIn(max = 900.dp)) {
                        when (currentTab) {
                            MainDestination.HOME -> DashboardScreen(
                                profile = profile,
                                analytics = analytics,
                                todayBlocks = todayBlocks,
                                recentTests = tests,
                                selectedExamFilter = selectedExamFilter,
                                onSelectExamFilter = studyVm::setExamFilter,
                                onOpenTutor = { currentTab = MainDestination.TUTOR },
                                onOpenPlanner = { currentTab = MainDestination.PLANNER },
                                onOpenArena = { currentTab = MainDestination.ARENA },
                                onOpenVault = { tabIdx ->
                                    vaultSubTab = tabIdx
                                    currentTab = MainDestination.VAULT
                                },
                                onOpenSettings = { showSettings = true }
                            )
                            MainDestination.PLANNER -> PlannerScreen(
                                profile = profile,
                                subjects = subjects,
                                chapters = chapters,
                                allBlocks = studyBlocks,
                                capacityWarning = capacityWarning,
                                onDismissWarning = studyVm::dismissPlanWarning,
                                onAddBlock = studyVm::addStudyBlock,
                                onToggleBlock = studyVm::toggleStudyBlock,
                                onDeleteBlock = studyVm::deleteStudyBlock,
                                onAutoPlanDay = studyVm::autoPlanDay
                            )
                            MainDestination.ARENA -> PracticeArenaScreen(
                                chapters = chapters,
                                recentTests = tests,
                                quizGenState = quizGenState,
                                onGenerateQuiz = studyVm::generateAiPracticeTest,
                                onStartCustomQuiz = studyVm::startCustomQuiz,
                                onResetQuiz = studyVm::resetQuizState,
                                onSaveTestResult = studyVm::savePracticeTestResult,
                                onSaveToMistakeNotebook = { sub, topic, cat, prompt, exp ->
                                    val subId = subjects.firstOrNull { it.name == sub }?.id ?: sub.lowercase()
                                    studyVm.addMistake(subId, sub, topic, cat, prompt, exp, "Logged from Practice Arena")
                                }
                            )
                            MainDestination.TUTOR -> AiTutorScreen(
                                threads = threads,
                                activeThreadId = activeThreadId,
                                messages = messages,
                                explanationLevel = explanationLevel,
                                reasoningMode = reasoningMode,
                                searchEnabled = searchEnabled,
                                isStreaming = isStreaming,
                                streamingDraft = streamingDraft,
                                chatError = chatError,
                                diagramState = diagramState,
                                onSelectThread = tutorVm::selectThread,
                                onNewThread = tutorVm::startNewThread,
                                onSetLevel = tutorVm::setExplanationLevel,
                                onSetMode = tutorVm::setReasoningMode,
                                onSetSearch = tutorVm::setSearchEnabled,
                                onDismissError = tutorVm::clearChatError,
                                onSendMessage = tutorVm::sendMessage,
                                onGenerateDiagram = tutorVm::generateDiagram
                            )
                            MainDestination.VAULT -> VaultHubScreen(
                                activeTab = vaultSubTab,
                                onSelectTab = { vaultSubTab = it },
                                subjects = subjects,
                                chapters = chapters,
                                formulas = formulas,
                                flashcards = flashcards,
                                mistakes = mistakes,
                                tests = tests,
                                analytics = analytics,
                                onAddSubject = studyVm::addSubject,
                                onAddChapter = studyVm::addChapter,
                                onUpdateChapterMastery = studyVm::updateChapterMastery,
                                onDeleteChapter = studyVm::deleteChapter,
                                onAddFormula = studyVm::addFormula,
                                onToggleFormulaBookmark = studyVm::toggleFormulaBookmark,
                                onScheduleFormulaRevision = studyVm::addFormulaToRevision,
                                onMarkFormulaReviewed = studyVm::markFormulaReviewed,
                                onDeleteFormula = studyVm::deleteFormula,
                                onAddFlashcard = studyVm::addFlashcard,
                                onReviewFlashcard = studyVm::reviewFlashcard,
                                onDeleteFlashcard = studyVm::deleteFlashcard,
                                onAddMistake = studyVm::addMistake,
                                onToggleMistakeResolved = studyVm::toggleMistakeResolved,
                                onDeleteMistake = studyVm::deleteMistake,
                                onSeedStarter = studyVm::seedStarterCurriculumNow
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            profile = profile,
            userEmail = userEmail,
            onDismiss = { showSettings = false },
            onSave = studyVm::updateProfileSettings,
            onSeedStarter = studyVm::seedStarterCurriculumNow,
            onSignOut = onSignOut
        )
    }
}
