package com.familyhub.app.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.familyhub.app.notifications.NotificationSetup
import com.familyhub.app.ui.settings.NotificationSettingsScreen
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
import com.familyhub.app.ui.today.TodayScreen

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    TODAY("today", "Today", Icons.Filled.Home),
    CALENDAR("calendar", "Calendar", Icons.Filled.CalendarMonth),
    LISTS("lists", "Lists", Icons.Filled.TaskAlt),
    CHAT("chat", "Chat", Icons.Filled.Forum),
    FAMILY("family", "Family", Icons.Filled.Groups),
}

@Composable
fun HomeScreen(profile: UserProfile, family: Family) {
    val navController = rememberNavController()
    val context = LocalContext.current

    // Ask for notification permission once (Android 13+), then run reminders and push.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(profile.uid, family.id) { NotificationSetup.run(context, family.id) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    fun openTab(tab: Tab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    val selected = destination?.hierarchy?.any { it.route == tab.route } == true ||
                        (tab == Tab.LISTS && destination?.route?.startsWith("list/") == true) ||
                        (tab == Tab.FAMILY && destination?.route == "notifications")
                    NavigationBarItem(
                        selected = selected,
                        onClick = { openTab(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Tab.TODAY.route,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable(Tab.TODAY.route) {
                TodayScreen(
                    profile = profile,
                    familyId = family.id,
                    familyName = family.name,
                    onOpenCalendar = { openTab(Tab.CALENDAR) },
                    onOpenLists = { openTab(Tab.LISTS) },
                    onOpenList = { navController.navigate("list/$it") },
                    onOpenChat = { openTab(Tab.CHAT) },
                )
            }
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
            composable(Tab.FAMILY.route) {
                FamilyScreen(profile, family, onOpenNotifications = { navController.navigate("notifications") })
            }
            composable("notifications") {
                NotificationSettingsScreen(familyId = family.id, onBack = { navController.popBackStack() })
            }
        }
    }
}
