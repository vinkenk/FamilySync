package com.familyhub.app.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.familyhub.app.notifications.NotificationSetup
import com.familyhub.app.ui.settings.NotificationSettingsScreen
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.familyhub.app.data.Family
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.ui.friends.FriendsScreen
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.calendar.CalendarScreen
import com.familyhub.app.ui.chat.ChatScreen
import com.familyhub.app.ui.family.FamilyScreen
import com.familyhub.app.ui.lists.ListDetailScreen
import com.familyhub.app.ui.lists.ListsScreen
import com.familyhub.app.ui.today.TodayScreen
import com.familyhub.app.ui.shared.SharedEventScreen
import com.familyhub.app.ui.shared.SharedPlansScreen

private enum class Tab(val route: String, val label: String, val emoji: String) {
    TODAY("today", "Today", "🏠"),
    CALENDAR("calendar", "Calendar", "📅"),
    LISTS("lists", "Jobs", "📝"),
    CHAT("chat", "Chat", "💬"),
    FAMILY("family", "Family", "👨‍👩‍👧"),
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

    var quickAdd by remember { mutableStateOf(false) }
    QuickAddHost(
        open = quickAdd,
        onClose = { quickAdd = false },
        profile = profile,
        family = family,
        onOpenChat = { openTab(Tab.CHAT) },
        onOpenLists = { openTab(Tab.LISTS) },
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEachIndexed { index, tab ->
                    // The big ➕ sits in the middle, between Calendar and Jobs.
                    if (index == 2) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            QuickAddButton(onClick = { quickAdd = true })
                        }
                    }
                    val selected = destination?.hierarchy?.any { it.route == tab.route } == true ||
                        (tab == Tab.LISTS && destination?.route?.startsWith("list/") == true) ||
                        (tab == Tab.FAMILY && destination?.route == "notifications") ||
                        (tab == Tab.CALENDAR && destination?.route?.startsWith("shared") == true)
                    NavigationBarItem(
                        selected = selected,
                        onClick = { openTab(tab) },
                        icon = {
                            val scale by animateFloatAsState(
                                if (selected) 1.3f else 1f,
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "tab",
                            )
                            Text(tab.emoji, fontSize = 22.sp, modifier = Modifier.scale(scale))
                        },
                        label = { Text(tab.label, maxLines = 1, softWrap = false) },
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
                    onOpenShared = { navController.navigate("shared/$it") },
                    onOpenSharedPlans = { navController.navigate("shared") },
                )
            }
            composable(Tab.CALENDAR.route) {
                CalendarScreen(
                    profile,
                    family.id,
                    family.name,
                    onOpenShared = { navController.navigate("shared/$it") },
                    onOpenSharedPlans = { navController.navigate("shared") },
                )
            }
            composable("shared") {
                SharedPlansScreen(
                    profile,
                    family,
                    onOpen = { navController.navigate("shared/$it") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "shared/{eventId}",
                arguments = listOf(navArgument("eventId") { type = NavType.StringType }),
            ) { entry ->
                SharedEventScreen(
                    profile,
                    family,
                    eventId = entry.arguments?.getString("eventId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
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
            composable(Tab.CHAT.route) { ChatScreen(profile, family) }
            composable(Tab.FAMILY.route) {
                FamilyScreen(
                    profile,
                    family,
                    onOpenNotifications = { navController.navigate("notifications") },
                    onOpenFriends = { navController.navigate("friends") },
                )
            }
            composable("friends") {
                FriendsScreen(profile, family, onBack = { navController.popBackStack() })
            }
            composable("notifications") {
                NotificationSettingsScreen(familyId = family.id, onBack = { navController.popBackStack() })
            }
        }
    }
}
