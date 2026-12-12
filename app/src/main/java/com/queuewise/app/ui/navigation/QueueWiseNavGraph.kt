package com.queuewise.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.queuewise.app.model.QueueService
import com.queuewise.app.ui.screens.HomeScreen
import com.queuewise.app.ui.screens.StaffQueueScreen
import com.queuewise.app.ui.screens.StudentTokenScreen

private object Routes {
    const val HOME = "home"
    const val STUDENT = "student/{serviceId}"
    const val STAFF = "staff/{serviceId}"

    fun studentRoute(service: QueueService) = "student/${service.id}"
    fun staffRoute(service: QueueService) = "staff/${service.id}"
}

/**
 * Defines navigation paths between Home, Student Token, and Staff Queue Management screens.
 */
@Composable
fun QueueWiseNavGraph() {
    val navController = rememberNavController()
    var selectedServiceId by rememberSaveable { mutableStateOf(QueueService.CANTEEN.id) }
    val selectedService = QueueService.fromId(selectedServiceId)

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                selectedService = selectedService,
                onSelectService = { service -> selectedServiceId = service.id },
                onOpenStudent = { service -> navController.navigate(Routes.studentRoute(service)) },
                onOpenStaff = { service -> navController.navigate(Routes.staffRoute(service)) }
            )
        }

        composable(
            route = Routes.STUDENT,
            arguments = listOf(navArgument("serviceId") { type = NavType.StringType })
        ) { backStackEntry ->
            val service = QueueService.fromId(backStackEntry.arguments?.getString("serviceId"))
            StudentTokenScreen(
                initialService = service,
                onServiceChanged = { updated -> selectedServiceId = updated.id },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.STAFF,
            arguments = listOf(navArgument("serviceId") { type = NavType.StringType })
        ) { backStackEntry ->
            val service = QueueService.fromId(backStackEntry.arguments?.getString("serviceId"))
            StaffQueueScreen(
                initialService = service,
                onServiceChanged = { updated -> selectedServiceId = updated.id },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
