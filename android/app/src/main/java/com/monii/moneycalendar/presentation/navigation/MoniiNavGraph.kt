package com.monii.moneycalendar.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.monii.moneycalendar.presentation.bills.BillsScreen
import com.monii.moneycalendar.presentation.calendar.CalendarScreen
import com.monii.moneycalendar.presentation.onboarding.GuidedTourDialog
import com.monii.moneycalendar.presentation.onboarding.LoginScreen
import com.monii.moneycalendar.presentation.onboarding.OnboardingScreen
import com.monii.moneycalendar.presentation.profile.ProfileScreen
import com.monii.moneycalendar.presentation.session.SessionUiState
import com.monii.moneycalendar.presentation.session.SessionViewModel
import com.monii.moneycalendar.presentation.stats.StatsScreen
import com.monii.moneycalendar.presentation.theme.DarkCardBorder
import com.monii.moneycalendar.presentation.theme.LightCardBorder

sealed class MoniiRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Calendar : MoniiRoute("calendar", "Lịch", Icons.Rounded.CalendarMonth)
    data object Bills : MoniiRoute("bills", "Hóa đơn", Icons.Rounded.Description)
    data object Stats : MoniiRoute("stats", "Thống kê", Icons.Rounded.PieChart)
    data object Profile : MoniiRoute("profile", "Cá nhân", Icons.Rounded.Person)

    companion object {
        val bottomTabs = listOf(Calendar, Bills, Stats, Profile)
    }
}

@Composable
fun MoniiNavGraph(
    session: SessionUiState,
    sessionViewModel: SessionViewModel
) {
    if (!session.hasCompletedOnboarding) {
        OnboardingScreen(onFinish = { sessionViewModel.finishOnboarding() })
        return
    }

    if (!session.isLoggedIn) {
        LoginScreen(
            onAuthenticated = { name, email ->
                sessionViewModel.signInLocal(name = name, email = email, isGuest = false)
            },
            onGuestMode = {
                sessionViewModel.signInLocal(name = "Minh Anh", email = "", isGuest = true)
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination
    val isDark = session.isDarkTheme
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = if (isDark) 2.dp else 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
                        .clip(RoundedCornerShape(26.dp))
                ) {
                    NavigationBar(
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.height(68.dp)
                    ) {
                        MoniiRoute.bottomTabs.forEach { tab ->
                            val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(MoniiRoute.Calendar.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                icon = {
                                    Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(22.dp))
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
        ) {
            NavHost(navController = navController, startDestination = MoniiRoute.Calendar.route) {
                composable(MoniiRoute.Calendar.route) {
                    CalendarScreen(
                        isDarkTheme = isDark,
                        hideAmounts = session.hideAmounts,
                        onToggleTheme = { sessionViewModel.toggleDarkTheme() },
                        onToggleHideAmounts = { sessionViewModel.toggleHideAmounts() }
                    )
                }
                composable(MoniiRoute.Bills.route) {
                    BillsScreen(
                        isDarkTheme = isDark,
                        hideAmounts = session.hideAmounts
                    )
                }
                composable(MoniiRoute.Stats.route) {
                    StatsScreen(
                        isDarkTheme = isDark,
                        hideAmounts = session.hideAmounts
                    )
                }
                composable(MoniiRoute.Profile.route) {
                    ProfileScreen(
                        isDarkTheme = isDark,
                        hideAmounts = session.hideAmounts,
                        onToggleTheme = { sessionViewModel.toggleDarkTheme() },
                        onToggleHideAmounts = { sessionViewModel.toggleHideAmounts() },
                        onReplayTour = { sessionViewModel.replayTour() },
                        onSignOut = { sessionViewModel.signOut() }
                    )
                }
            }
        }
    }

    session.activeTourStep?.let { step ->
        GuidedTourDialog(
            step = step,
            totalSteps = SessionViewModel.TOTAL_TOUR_STEPS,
            onNext = { sessionViewModel.advanceTour() },
            onSkip = { sessionViewModel.skipTour() }
        )
    }
}
