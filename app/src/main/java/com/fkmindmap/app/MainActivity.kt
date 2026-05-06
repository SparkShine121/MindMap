package com.fkmindmap.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fkmindmap.app.ui.detail.DetailScreen
import com.fkmindmap.app.ui.directory.DirectoryScreen
import com.fkmindmap.app.ui.theme.FKMindMapTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FKMindMapTheme {
                val windowSizeClass = calculateWindowSizeClass(this)
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FKMindMapApp(windowSizeClass = windowSizeClass)
                }
            }
        }
    }
}

@Composable
fun FKMindMapApp(windowSizeClass: androidx.compose.material3.windowsizeclass.WindowSizeClass) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "directory"
    ) {
        composable("directory") {
            DirectoryScreen(
                windowSizeClass = windowSizeClass,
                onMindMapClick = { mindMapId ->
                    navController.navigate("detail/$mindMapId")
                }
            )
        }

        composable(
            route = "detail/{mindMapId}",
            arguments = listOf(
                navArgument("mindMapId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val mindMapId = backStackEntry.arguments?.getString("mindMapId") ?: ""
            DetailScreen(
                mindMapId = mindMapId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}