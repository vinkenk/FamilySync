package com.familyhub.app.ui.home

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.familyhub.app.data.Family
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.calendar.CalendarScreen
import com.familyhub.app.ui.chat.ChatScreen
import com.familyhub.app.ui.family.FamilyScreen
import com.familyhub.app.ui.lists.ListDetailScreen
import com.familyhub.app.ui.lists.ListsScreen

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    CALENDAR("calendar", "Calendar", Icons.Filled.CalendarMonth),
    LISTS("lists", "Lists", Icons.Filled.TaskAlt),
    CHAT("chat", "Chat", Icons.Filled.Forum),
    FAMILY("family", "Family", Icons.Filled.Groups),
}

@Composable
fun HomeScreen(profile: UserProfile, family: Family) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    val selected = destination?.hierarchy?.any { it.route == tab.route } == true ||
                        (tab == Tab.LISTS && destination?.route?.startsWith("list/") == true)
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Tab.CALENDAR.route,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable(Tab.CALENDAR.route) { CalendarScreen(profile, family.id) }
            composable(Tab.LISTS.route) {
                ListsScreen(family.id, onOpenList = { navController.navigate("list/$it") })
            }
            composable(
                route = "list/{listId}",
                arguments = listOf(navArgument("listId") { type = NavType.StringType }),
            ) { entry ->
                ListDetailScreen(
                    profile = profile,
                    familyId = family.id,
                    listId = entry.arguments?.getString("listId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Tab.CHAT.route) { ChatScreen(profile, family.id) }
            composable(Tab.FAMILY.route) { FamilyScreen(profile, family) }
        }
    }
}
