@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.unscroll.app.R
import androidx.compose.ui.unit.dp

@Composable internal fun BlockedScreen(label: String, reason: String, home: () -> Unit, limits: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        ScreenColumn {
            Spacer(Modifier.height(48.dp))
            Icon(Icons.Rounded.CheckCircle,null,Modifier.size(64.dp).align(Alignment.CenterHorizontally),tint=MaterialTheme.colorScheme.primary)
            Text("Your time is yours again",style=MaterialTheme.typography.headlineLarge)
            Card(elevation=flatCardElevation(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(label,style=MaterialTheme.typography.titleLarge)
                    Text(reason,style=MaterialTheme.typography.bodyLarge)
                    Text("Your allowance resets at midnight.",style=MaterialTheme.typography.bodyMedium)
                }
            }
            Button(elevation=null,shapes=ButtonDefaults.shapes(),onClick=home,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) { Text(stringResource(R.string.return_to_day)) }
            TextButton(shapes=ButtonDefaults.shapes(),onClick=limits,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(stringResource(R.string.manage_limits)) }
        }
    }
}
