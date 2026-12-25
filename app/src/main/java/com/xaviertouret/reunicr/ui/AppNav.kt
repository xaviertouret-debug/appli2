package com.xaviertouret.reunicr.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.xaviertouret.reunicr.AppState

@Composable
fun AppNav() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                reunions = AppState.reunions.sortedByDescending { it.dateEpochMs },
                dossiers = AppState.dossiers,
                recordingActive = AppState.recordingState.active,
                recordingElapsedMs = AppState.recordingState.elapsedMs,
                onOpenMeeting = { reunion -> navController.navigate("meeting/${reunion.id}") },
                onCreateReunion = { reunion, demarrer ->
                    AppState.upsertReunion(reunion)
                    if (demarrer) {
                        navController.navigate("record/${reunion.id}")
                    } else {
                        navController.navigate("meeting/${reunion.id}")
                    }
                },
                onOpenRecording = {
                    AppState.recordingState.reunionId?.let { id ->
                        navController.navigate("record/$id")
                    }
                },
                onOpenSettings = { navController.navigate("settings") }
            )
        }
        composable("record/{id}") { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id").orEmpty()
            RecordScreen(
                reunionId = id,
                onBack = { navController.popBackStack() },
                onFinished = { finishedId ->
                    navController.navigate("meeting/$finishedId") {
                        popUpTo("home")
                    }
                }
            )
        }
        composable("meeting/{id}") { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id").orEmpty()
            MeetingDetailScreen(
                reunionId = id,
                onBack = { navController.popBackStack() },
                onOpenSynthese = { reunionId -> navController.navigate("synthese/$reunionId") }
            )
        }
        composable("synthese/{id}") { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id").orEmpty()
            SyntheseScreen(
                reunionId = id,
                onBack = { navController.popBackStack() }
            )
        }
        composable("settings") {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
