package com.novaai.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novaai.engine.ActivityStatus
import com.novaai.ui.chat.AgentLog
import com.novaai.ui.components.GlassPanel
import com.novaai.ui.theme.NovaCyan
import com.novaai.ui.theme.NovaError
import com.novaai.ui.theme.NovaSuccess
import com.novaai.ui.theme.NovaText
import com.novaai.ui.theme.NovaTextDim
import com.novaai.ui.theme.NovaTextFaint
import com.novaai.ui.theme.NovaWarning

@Composable
fun ActivityScreen(agentLog: AgentLog) {
    val entries by agentLog.entries.collectAsState()

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Agent Activity", color = NovaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        "What NOVA is doing right now",
                        color = NovaTextFaint,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                IconButton(onClick = { agentLog.clear() }) {
                    Icon(Icons.Filled.ClearAll, contentDescription = "Clear log", tint = NovaTextDim)
                }
            }

            if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = NovaTextFaint, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.padding(8.dp))
                        Text("No agent activity yet", color = NovaTextFaint)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(entries.reversed(), key = { it.id }) { a ->
                        ActivityRow(a)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(a: com.novaai.engine.AgentActivity) {
    val (icon, tint) = when (a.status) {
        ActivityStatus.Running -> Icons.Filled.Memory to NovaCyan
        ActivityStatus.Done -> Icons.Filled.Check to NovaSuccess
        ActivityStatus.Failed -> Icons.Filled.ErrorOutline to NovaError
        ActivityStatus.Denied -> Icons.Filled.Close to NovaWarning
        ActivityStatus.Pending -> Icons.Filled.Memory to NovaTextFaint
    }
    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 14) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .background(tint.copy(alpha = 0.14f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(a.text, color = NovaText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(com.novaai.core.util.Time.stamp(a.timestamp), color = NovaTextFaint, style = MaterialTheme.typography.labelSmall)
        }
    }
}
