package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.CurriculumData
import com.example.ui.screens.LessonPlansScreen
import com.example.ui.screens.EvidenceScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MarksScreen
import com.example.ui.screens.MeScreen
import com.example.ui.screens.ObservationsScreen
import com.example.ui.screens.PipelineScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SchemesScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.TimetableScreen
import com.example.ui.theme.ElimuTheme

object ElimuRoutes {
    const val TODAY = "today"
    const val REGISTER = "register"
    const val MARKS = "marks"
    const val SERVICES = "services"
    const val ME = "me"
    const val PLANS = "plans"
    const val OBS = "obs"
    const val EVIDENCE = "evidence"
    const val RECORDS = "records"
    const val REPORTS = "reports"
    const val SCHEMES = "schemes"
    const val PIPELINE = "pipeline"
    const val TIMETABLE = "timetable"
    const val SUPPORT = "support"

    val topLevelTabs = setOf(TODAY, REGISTER, MARKS, SERVICES, ME)
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

private val navTabs = listOf(
    NavTabItem(ElimuRoutes.TODAY, "Today", Icons.Outlined.Home, Icons.Rounded.Home),
    NavTabItem(ElimuRoutes.REGISTER, "Register", Icons.Outlined.Check, Icons.Rounded.Check),
    NavTabItem(ElimuRoutes.MARKS, "Marks", Icons.Outlined.Edit, Icons.Rounded.Edit),
    NavTabItem(ElimuRoutes.SERVICES, "Services", Icons.Outlined.GridView, Icons.Rounded.GridView),
    NavTabItem(ElimuRoutes.ME, "Me", Icons.Outlined.Person, Icons.Rounded.Person)
)

@Composable
fun ElimuApp(
    state: ElimuUiState,
    viewModel: ElimuViewModel,
    onRouteChanged: (String?) -> Unit
) {
    val c = ElimuTheme.colors

    if (!state.isLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        AnimatedContent(
            targetState = state.user != null,
            transitionSpec = {
                fadeIn(tween(260)) togetherWith fadeOut(tween(180))
            },
            label = "auth_gate_anim"
        ) { isLoggedIn ->
            if (!isLoggedIn) {
                onRouteChanged(null)
                LoginScreen(
                    errorMessage = state.loginError,
                    isSigningIn = state.isSigningIn,
                    onLogin = viewModel::login,
                    onAcceptInvitation = viewModel::acceptInvitation
                )
            } else {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route ?: ElimuRoutes.TODAY
                onRouteChanged(currentRoute)

                val activeTab = when (currentRoute) {
                    ElimuRoutes.PLANS,
                    ElimuRoutes.OBS,
                    ElimuRoutes.EVIDENCE,
                    ElimuRoutes.RECORDS,
                    ElimuRoutes.REPORTS,
                    ElimuRoutes.SCHEMES,
                    ElimuRoutes.PIPELINE,
                    ElimuRoutes.TIMETABLE,
                    ElimuRoutes.SUPPORT -> ElimuRoutes.SERVICES
                    else -> currentRoute
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    SyncStatusBanner(
                        state = state,
                        onSyncAll = {
                            viewModel.retryPendingSync()
                            viewModel.syncPendingClassroomWork()
                        }
                    )
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val useRail = maxWidth >= 700.dp

                        if (useRail) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                ElimuNavigationRail(
                                    activeTab = activeTab,
                                    onSelectTab = { route -> navigateToRoute(navController, route) }
                                )
                                VerticalDivider(color = c.line, thickness = 1.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    ElimuNavHost(
                                        navController = navController,
                                        state = state,
                                        viewModel = viewModel
                                    )
                                }
                            }
                        } else {
                            Scaffold(
                                modifier = Modifier.fillMaxSize(),
                                containerColor = c.bg,
                                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                bottomBar = {
                                    ElimuBottomBar(
                                        activeTab = activeTab,
                                        onSelectTab = { route -> navigateToRoute(navController, route) }
                                    )
                                }
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    ElimuNavHost(
                                        navController = navController,
                                        state = state,
                                        viewModel = viewModel
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating toast matching .toast in prototype
        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = slideInVertically(tween(200)) { it / 2 } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 92.dp)
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = RoundedCornerShape(14.dp),
                color = c.ink,
                shadowElevation = 6.dp
            ) {
                Text(
                    text = state.toastMessage.orEmpty(),
                    color = c.bg,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun SyncStatusBanner(
    state: ElimuUiState,
    onSyncAll: () -> Unit
) {
    val c = ElimuTheme.colors
    val pendingOutbox = state.syncOutbox.count { it.status != "sent" && it.status != "submitted" }
    val pendingClassroom = state.pendingSyncCount()
    val totalPending = pendingOutbox + pendingClassroom
    val submittedCount = state.syncOutbox.count { it.status == "sent" || it.status == "submitted" }
    val failedItem = state.syncOutbox.firstOrNull { it.status == "failed" }
    val shouldShow = state.offlineMode || totalPending > 0 || submittedCount > 0 || failedItem != null
    if (!shouldShow) return

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surf2)
            .statusBarsPadding()
            .consumeWindowInsets(WindowInsets.statusBars)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = c.surf,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = when {
                    state.offlineMode -> "Offline mode — schemes, attendance, marks, lesson plans & records work on this device and will sync when online."
                    totalPending > 0 && submittedCount > 0 -> "$totalPending offline item(s) waiting to sync; $submittedCount awaiting server confirmation."
                    totalPending > 0 -> "$totalPending offline item(s) ready to sync to backend."
                    else -> "$submittedCount write(s) awaiting school-server confirmation."
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.ink,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            if (failedItem != null) {
                Text(
                    text = "Last ${failedItem.kind} sync failed: ${failedItem.error.ifBlank { "Try again when connected." }.take(140)}",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if ((totalPending > 0 || submittedCount > 0) && state.backendConnected) {
                Button(
                    onClick = onSyncAll,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(if (totalPending > 0) "Sync now" else "Verify sync")
                }
            }
        }
    }
}

private fun navigateToRoute(navController: NavHostController, route: String) {
    if (route in ElimuRoutes.topLevelTabs) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    } else {
        navController.navigate(route) {
            launchSingleTop = true
        }
    }
}

@Composable
private fun ElimuBottomBar(
    activeTab: String,
    onSelectTab: (String) -> Unit
) {
    val c = ElimuTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = c.line, thickness = 1.dp)
        NavigationBar(
            containerColor = c.surf,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
        ) {
            navTabs.forEach { tab ->
                val selected = activeTab == tab.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.icon,
                            contentDescription = tab.label
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = c.teal,
                        selectedTextColor = c.teal,
                        indicatorColor = c.teal.copy(alpha = 0.16f),
                        unselectedIconColor = c.mute,
                        unselectedTextColor = c.mute
                    ),
                    modifier = Modifier.testTag("nav_${tab.route}")
                )
            }
        }
    }
}

@Composable
private fun ElimuNavigationRail(
    activeTab: String,
    onSelectTab: (String) -> Unit
) {
    val c = ElimuTheme.colors
    NavigationRail(
        containerColor = c.surf
    ) {
        navTabs.forEach { tab ->
            val selected = activeTab == tab.route
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.icon,
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = c.teal,
                    selectedTextColor = c.teal,
                    indicatorColor = c.teal.copy(alpha = 0.16f),
                    unselectedIconColor = c.mute,
                    unselectedTextColor = c.mute
                )
            )
        }
    }
}

@Composable
private fun ElimuNavHost(
    navController: NavHostController,
    state: ElimuUiState,
    viewModel: ElimuViewModel
) {
    val goProfile = { navigateToRoute(navController, ElimuRoutes.ME) }
    val goBackToServices = {
        val popped = navController.popBackStack(ElimuRoutes.SERVICES, inclusive = false)
        if (!popped) {
            navigateToRoute(navController, ElimuRoutes.SERVICES)
        }
    }

    NavHost(
        navController = navController,
        startDestination = ElimuRoutes.TODAY,
        enterTransition = {
            if (targetState.destination.route in ElimuRoutes.topLevelTabs &&
                initialState.destination.route in ElimuRoutes.topLevelTabs
            ) {
                fadeIn(tween(180))
            } else {
                slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(220))
            }
        },
        exitTransition = {
            if (targetState.destination.route in ElimuRoutes.topLevelTabs &&
                initialState.destination.route in ElimuRoutes.topLevelTabs
            ) {
                fadeOut(tween(140))
            } else {
                slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(180))
            }
        },
        popEnterTransition = {
            if (targetState.destination.route in ElimuRoutes.topLevelTabs &&
                initialState.destination.route in ElimuRoutes.topLevelTabs
            ) {
                fadeIn(tween(180))
            } else {
                slideInHorizontally(tween(240)) { -it / 5 } + fadeIn(tween(220))
            }
        },
        popExitTransition = {
            if (targetState.destination.route in ElimuRoutes.topLevelTabs &&
                initialState.destination.route in ElimuRoutes.topLevelTabs
            ) {
                fadeOut(tween(140))
            } else {
                slideOutHorizontally(tween(200)) { it / 6 } + fadeOut(tween(180))
            }
        }
    ) {
        composable(ElimuRoutes.TODAY) {
            TodayScreen(
                userName = state.user.orEmpty(),
                selectedClass = state.selectedClass,
                activeTerm = state.activeTerm,
                classOptions = state.availableClasses(),
                learnersCount = state.learnersForClass(state.selectedClass).size,
                todayCounts = viewModel.countsFor(),
                timetable = state.timetable,
                supportCount = viewModel.learnersNeedingSupport(state.selectedClass).size,
                onSelectClass = viewModel::selectClass,
                onNavigate = { route -> navigateToRoute(navController, route) },
                onPlanLesson = { subjLabel ->
                    val subjName = CurriculumData.subjectNameForTimetableLabel(state.selectedClass, subjLabel)
                    viewModel.preparePlanForSubject(subjName)
                    navigateToRoute(navController, ElimuRoutes.PLANS)
                },
                onRecordLesson = { subjLabel ->
                    val subjName = CurriculumData.subjectNameForTimetableLabel(state.selectedClass, subjLabel)
                    viewModel.prepareRecordForSubject(subjName)
                    navigateToRoute(navController, ElimuRoutes.RECORDS)
                },
                onProfileClick = goProfile
            )
        }

        composable(ElimuRoutes.REGISTER) {
            RegisterScreen(
                state = state,
                countsForDate = { d -> viewModel.countsFor(d) },
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onRegisterModeChange = viewModel::setRegisterMode,
                onViewModeChange = viewModel::setViewMode,
                onViewDateChange = viewModel::setViewDateIso,
                onViewWeekChange = viewModel::setViewWeekIso,
                onMarkAttendance = viewModel::markAttendance,
                onAllPresent = viewModel::markAllPresent,
                onSaveAttendance = { viewModel.saveAttendance() }
            )
        }

        composable(ElimuRoutes.MARKS) {
            MarksScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onSelectSubject = viewModel::selectSubjectCode,
                onScoreChange = viewModel::updateScore,
                onSelectRubric = viewModel::setRubricLevel,
                onSbaScoreChange = viewModel::updateSbaScore,
                onSelectSbaRubric = viewModel::setSbaRubricLevel,
                onSaveMarks = viewModel::saveMarks,
                onProfileClick = goProfile
            )
        }

        composable(ElimuRoutes.SERVICES) {
            ServicesScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onNavigate = { route -> navigateToRoute(navController, route) }
            )
        }

        composable(ElimuRoutes.ME) {
            MeScreen(
                state = state,
                onSelectClass = { cls ->
                    viewModel.selectClass(cls)
                    viewModel.showToast("Switched to $cls")
                },
                onTermChange = viewModel::setActiveTerm,
                onThemeChange = viewModel::setThemeMode,
                onConnectBackend = viewModel::login,
                onSyncWork = viewModel::syncPendingClassroomWork,
                onLogout = viewModel::logout
            )
        }

        composable(ElimuRoutes.OBS) {
            ObservationsScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBack = goBackToServices,
                onAddObservation = { idx, note, category -> viewModel.addObservation(idx, note, category) },
                onPromoteToEvidence = { obs ->
                    viewModel.prepareEvidenceFromObservation(obs)
                    navigateToRoute(navController, ElimuRoutes.EVIDENCE)
                }
            )
        }

        composable(ElimuRoutes.EVIDENCE) {
            EvidenceScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBack = goBackToServices,
                onAddEvidence = viewModel::addEvidence,
                onAddBatchChecklist = viewModel::addBatchChecklistEvidence,
                onClearPrefill = viewModel::clearEvidencePrefill
            )
        }

        composable(ElimuRoutes.SUPPORT) {
            SupportScreen(
                state = state,
                supportLearners = viewModel.learnersNeedingSupport(state.selectedClass),
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBack = goBackToServices,
                onLogObservation = { navigateToRoute(navController, ElimuRoutes.OBS) }
            )
        }

        composable(ElimuRoutes.SCHEMES) {
            SchemesScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBack = goBackToServices,
                onSelectSubject = viewModel::selectSchemeSubject,
                onTermChange = viewModel::setActiveTerm,
                onConnectBackend = viewModel::login,
                onGenerateSchemes = viewModel::generateSchemes,
                onOpenPipeline = { navigateToRoute(navController, ElimuRoutes.PIPELINE) },
                onAutoPlanScheme = { scheme ->
                    viewModel.autoPlanScheme(scheme) {
                        navigateToRoute(navController, ElimuRoutes.PLANS)
                    }
                },
                onAutoPlanAll = viewModel::autoPlanAllMissing,
                onMarkSchemeTaught = { scheme ->
                    viewModel.markSchemeTaught(scheme) {
                        navigateToRoute(navController, ElimuRoutes.RECORDS)
                    }
                },
                onPlanFromScheme = { scheme ->
                    viewModel.preparePlanFromScheme(scheme)
                    navigateToRoute(navController, ElimuRoutes.PLANS)
                },
                onRecordFromScheme = { scheme ->
                    viewModel.prepareRecordFromScheme(scheme)
                    navigateToRoute(navController, ElimuRoutes.RECORDS)
                },
                onDeleteScheme = viewModel::deleteScheme
            )
        }

        composable(ElimuRoutes.PIPELINE) {
            PipelineScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBack = goBackToServices,
                onSelectSubject = viewModel::selectSchemeSubject,
                onTermChange = viewModel::setActiveTerm,
                onRefreshPipeline = { subj ->
                    viewModel.syncPendingClassroomWork(quiet = true)
                    viewModel.fetchSchemesForSubject(subj)
                },
                onAutoPlanScheme = { scheme ->
                    viewModel.autoPlanScheme(scheme) {
                        navigateToRoute(navController, ElimuRoutes.PLANS)
                    }
                },
                onAutoPlanAll = viewModel::autoPlanAllMissing,
                onMarkSchemeTaught = { scheme ->
                    viewModel.markSchemeTaught(scheme) {
                        navigateToRoute(navController, ElimuRoutes.RECORDS)
                    }
                },
                onEditOrViewPlan = { plan ->
                    viewModel.editLessonPlan(plan)
                    navigateToRoute(navController, ElimuRoutes.PLANS)
                },
                onPlanFromScheme = { scheme ->
                    viewModel.preparePlanFromScheme(scheme)
                    navigateToRoute(navController, ElimuRoutes.PLANS)
                },
                onRecordFromPlan = { plan ->
                    viewModel.prepareRecordFromPlan(plan)
                    navigateToRoute(navController, ElimuRoutes.RECORDS)
                },
                onRecordFromScheme = { scheme ->
                    viewModel.prepareRecordFromScheme(scheme)
                    navigateToRoute(navController, ElimuRoutes.RECORDS)
                },
                onEditRecord = { record ->
                    viewModel.editRecord(record)
                    navigateToRoute(navController, ElimuRoutes.RECORDS)
                },
                onCarryOverToPlan = { record ->
                    viewModel.preparePlanFromCarryOver(record)
                    navigateToRoute(navController, ElimuRoutes.PLANS)
                },
                onReviewRecord = viewModel::reviewRecordOfWork,
                onOpenSchemes = { navigateToRoute(navController, ElimuRoutes.SCHEMES) },
                onOpenPlans = { navigateToRoute(navController, ElimuRoutes.PLANS) },
                onOpenRecords = { navigateToRoute(navController, ElimuRoutes.RECORDS) }
            )
        }

        composable(ElimuRoutes.PLANS) {
            LessonPlansScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBack = goBackToServices,
                onOpenPipeline = { navigateToRoute(navController, ElimuRoutes.PIPELINE) },
                onOpenSchemes = { navigateToRoute(navController, ElimuRoutes.SCHEMES) },
                onRefreshSchemes = viewModel::fetchSchemesForSubject,
                onSelectSubject = viewModel::selectPlanSubject,
                onUpdateForm = viewModel::updatePlanForm,
                onPickScheme = viewModel::pickPlanFromSchemeId,
                onPickCurriculum = viewModel::pickPlanCurriculum,
                onAddPlan = viewModel::addLessonPlan,
                onEditPlan = viewModel::editLessonPlan,
                onCancelEdit = viewModel::cancelPlanEdit,
                onConfirmPlan = viewModel::confirmLessonPlan,
                onMarkPlanTaught = { plan ->
                    viewModel.markLessonPlanTaught(plan) {
                        navigateToRoute(navController, ElimuRoutes.RECORDS)
                    }
                },
                onRecordFromPlan = { plan ->
                    viewModel.prepareRecordFromPlan(plan)
                    navigateToRoute(navController, ElimuRoutes.RECORDS)
                },
                onDeletePlan = viewModel::deleteLessonPlan
            )
        }

        composable(ElimuRoutes.RECORDS) {
            RecordsScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBack = goBackToServices,
                onOpenPipeline = { navigateToRoute(navController, ElimuRoutes.PIPELINE) },
                onOpenPlans = { navigateToRoute(navController, ElimuRoutes.PLANS) },
                onOpenSchemes = { navigateToRoute(navController, ElimuRoutes.SCHEMES) },
                onRefreshSchemes = viewModel::fetchSchemesForSubject,
                onSelectSubject = viewModel::selectRecordSubject,
                onUpdateForm = viewModel::updateRecordForm,
                onPickPlan = viewModel::pickRecordFromPlanId,
                onPickScheme = viewModel::pickRecordFromSchemeId,
                onAddRecord = viewModel::addRecord,
                onEditRecord = viewModel::editRecord,
                onCancelEdit = viewModel::cancelRecordEdit,
                onSignRecord = viewModel::signRecord,
                onReviewRecord = viewModel::reviewRecordOfWork,
                onCarryOverToPlan = { record ->
                    viewModel.preparePlanFromCarryOver(record)
                    navigateToRoute(navController, ElimuRoutes.PLANS)
                },
                onOpenEvidence = { navigateToRoute(navController, ElimuRoutes.EVIDENCE) },
                onOpenSupport = { navigateToRoute(navController, ElimuRoutes.SUPPORT) },
                onDeleteRecord = viewModel::deleteRecord
            )
        }

        composable(ElimuRoutes.REPORTS) {
            ReportsScreen(
                state = state,
                reportCardFor = viewModel::reportCardSummary,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBackToServices = goBackToServices,
                onSaveComment = viewModel::saveReportComment
            )
        }

        composable(ElimuRoutes.TIMETABLE) {
            TimetableScreen(
                state = state,
                onSelectClass = viewModel::selectClass,
                onProfileClick = goProfile,
                onBack = goBackToServices,
                onUpdateEntry = viewModel::updateTimetableEntry,
                onSaveTimetable = viewModel::notifyTimetableSaved,
                onResetTimetable = viewModel::resetTimetableForSelectedClass
            )
        }
    }
}
