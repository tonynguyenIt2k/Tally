package com.monii.moneycalendar.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.monii.moneycalendar.presentation.calendar.CalendarScreen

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
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination

    Scaffold(
        bottomBar = {
            Surface(
                shape = CircleShape,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp).clip(CircleShape)
            ) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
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
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            NavHost(navController = navController, startDestination = MoniiRoute.Calendar.route) {
                composable(MoniiRoute.Calendar.route) {
                    CalendarScreen(
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        onOpenCameraQuickAdd = { /* Launch CameraX receipt sheet */ },
                        onOpenVoiceQuickAdd = { /* Launch SpeechRecognizer sheet */ }
                    )
                }
                composable(MoniiRoute.Bills.route) {
                    Text("Màn hình Hóa đơn", modifier = Modifier.padding(24.dp))
                }
                composable(MoniiRoute.Stats.route) {
                    Text("Màn hình Thống kê", modifier = Modifier.padding(24.dp))
                }
                composable(MoniiRoute.Profile.route) {
                    Text("Màn hình Cá nhân", modifier = Modifier.padding(24.dp))
                }
            }
        }
    }
}
