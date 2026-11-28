package com.erkam.peyk.ui

import androidx.navigation.NavHostController

class Nav(private val nc: NavHostController) {
    fun openChat(id: String) = nc.navigate("chat/$id") { launchSingleTop = true }
    fun replaceWithChat(id: String) {
        nc.popBackStack()
        nc.navigate("chat/$id") { launchSingleTop = true }
    }
    fun newGroup() = nc.navigate("new?group=true")
    fun newChat() = nc.navigate("new")
    fun go(route: String) = nc.navigate(route) { launchSingleTop = true }
    fun back() { if (!nc.popBackStack()) Unit }
}
