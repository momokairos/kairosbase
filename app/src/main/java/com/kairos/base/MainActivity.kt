package com.kairos.base

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Task
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kairos.base.data.auth.AuthManager
import com.kairos.base.ui.accounts.AccountsScreen
import com.kairos.base.ui.auth.AuthScreen
import com.kairos.base.ui.chat.ChatScreen
import com.kairos.base.ui.gaps.GapsScreen
import com.kairos.base.ui.members.MemberListScreen
import com.kairos.base.ui.navigation.Destination
import com.kairos.base.ui.settings.CleanupSettingsScreen
import com.kairos.base.ui.tasks.TasksScreen
import com.kairos.base.ui.theme.KairosBaseTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: KairosViewModel by lazy {
        val repository = (application as KairosBaseApp).repository
        ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return KairosViewModel(repository) as T
                }
            }
        )[KairosViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as KairosBaseApp
        setContent {
            KairosBaseTheme {
                val session by app.authManager.session.collectAsStateWithLifecycle()
                if (session == null) {
                    AuthScreen(authManager = app.authManager)
                } else {
                    KairosBaseApp(viewModel, app.authManager)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KairosBaseApp(viewModel: KairosViewModel, authManager: AuthManager) {
    val navController = rememberNavController()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    var inboxCount by remember { mutableStateOf(0) } // TODO: hitung pesan belum dibaca
    val scope = rememberCoroutineScope()

    val tabs = listOf(
        Triple(Destination.Members, "Chat", Icons.Filled.Chat),
        Triple(Destination.Tasks, "Tugas", Icons.Filled.Task),
        Triple(Destination.Gaps, "Kekurangan", Icons.Filled.Warning),
        Triple(Destination.Accounts, "Akun", Icons.Filled.AccountCircle),
        Triple(Destination.Settings, "Pengaturan", Icons.Filled.Settings),
    )
    val showBottomBar = tabs.any { it.first.route == currentRoute }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("KairosBase  •  ${members.size} anggota")
                },
                actions = {
                    if (inboxCount > 0) Text("Inbox ($inboxCount)")
                    IconButton(onClick = { scope.launch { authManager.signOut() } }) {
                        Icon(Icons.Filled.Logout, contentDescription = "Keluar")
                    }
                }
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { (dest, label, icon) ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Members.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destination.Members.route) {
                MemberListScreen(
                    viewModel = viewModel,
                    onOpenChat = { roomId ->
                        navController.navigate(Destination.Chat.route(roomId))
                    },
                )
            }
            composable(Destination.Tasks.route) {
                TasksScreen(viewModel = viewModel)
            }
            composable(Destination.Gaps.route) {
                GapsScreen(viewModel = viewModel)
            }
            composable(Destination.Accounts.route) {
                AccountsScreen(
                    viewModel = viewModel,
                    onOpenChat = { roomId ->
                        navController.navigate(Destination.Chat.route(roomId))
                    },
                )
            }
            composable(Destination.Settings.route) {
                CleanupSettingsScreen(viewModel = viewModel)
            }
            composable(
                route = Destination.Chat.route,
                arguments = listOf(navArgument("roomId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val roomId = backStackEntry.arguments?.getString("roomId") ?: return@composable
                ChatScreen(
                    viewModel = viewModel,
                    roomId = roomId,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
