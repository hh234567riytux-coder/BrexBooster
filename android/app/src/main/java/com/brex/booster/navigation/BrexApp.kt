package com.brex.booster.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brex.booster.dashboard.DashboardScreen
import com.brex.booster.dashboard.DashboardViewModel
import com.brex.booster.ui.theme.BrexColors

@Composable
fun BrexApp(
    dashboardViewModel: DashboardViewModel = viewModel(),
) {
    val state by dashboardViewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = BrexColors.Obsidian,
    ) { innerPadding ->
        DashboardScreen(
            state = state,
            onRefresh = dashboardViewModel::refresh,
            modifier = Modifier.padding(innerPadding),
        )
    }
}
