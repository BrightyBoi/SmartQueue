package com.example.smartqueue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.*

private object Routes {
    const val HOME = "home"
    const val CUSTOMER = "customer"
    const val STAFF_LOGIN = "staff_login"
    const val STAFF = "staff"
}

@Composable
fun AppNav(vm: QueueViewModel) {
    val navController = rememberNavController()
    val ctx = LocalContext.current
    val pinStore = remember { StaffPinStore(ctx) }

    NavHost(navController, startDestination = Routes.HOME) {

        composable(Routes.HOME) {
            RoleSelectScreen(
                onCustomer = { navController.navigate(Routes.CUSTOMER) },
                onStaff = { navController.navigate(Routes.STAFF_LOGIN) }
            )
        }

        composable(Routes.CUSTOMER) {
            CustomerScreen(vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.STAFF_LOGIN) {
            StaffLoginScreen(
                pinStore = pinStore,
                onSuccess = { navController.navigate(Routes.STAFF) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.STAFF) {
            StaffScreen(vm, onBack = {
                navController.popBackStack(Routes.HOME, inclusive = false)
            })
        }
    }
}
