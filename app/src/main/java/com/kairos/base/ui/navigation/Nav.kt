package com.kairos.base.ui.navigation

/** Tujuan navigasi aplikasi. */
sealed class Destination(val route: String) {
    data object Members : Destination("members")
    data object Tasks : Destination("tasks")
    data object Gaps : Destination("gaps")
    data object Accounts : Destination("accounts")
    data object Settings : Destination("settings")
    data object Chat : Destination("chat/{roomId}") {
        fun route(roomId: String) = "chat/$roomId"
    }
}
