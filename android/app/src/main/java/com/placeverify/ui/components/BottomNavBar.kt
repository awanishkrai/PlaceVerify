package com.placeverify.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.placeverify.R
import com.placeverify.ui.navigation.NavRoutes

@Composable
fun PlaceVerifyBottomBar(
    currentRoute: String,
    onNavigateToFeed: () -> Unit,
    onNavigateToTracker: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(modifier = modifier) {
        val feedLabel = stringResource(R.string.nav_feed)
        val trackerLabel = stringResource(R.string.nav_tracker)

        NavigationBarItem(
            selected = currentRoute == NavRoutes.HOME,
            onClick = {
                if (currentRoute != NavRoutes.HOME) {
                    onNavigateToFeed()
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DynamicFeed,
                    contentDescription = feedLabel
                )
            },
            label = { Text(feedLabel) },
            modifier = Modifier.semantics { contentDescription = "$feedLabel tab" }
        )

        NavigationBarItem(
            selected = currentRoute == NavRoutes.TRACKER,
            onClick = {
                if (currentRoute != NavRoutes.TRACKER) {
                    onNavigateToTracker()
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Filled.AssignmentTurnedIn,
                    contentDescription = trackerLabel
                )
            },
            label = { Text(trackerLabel) },
            modifier = Modifier.semantics { contentDescription = "$trackerLabel tab" }
        )
    }
}
