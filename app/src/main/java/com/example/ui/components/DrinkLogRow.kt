package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.EmojiFoodBeverage
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BeverageType
import com.example.data.HydrationLog
import com.example.data.VolumeUnit
import com.example.data.formatMillisTime
import com.example.data.formatVolume
import com.example.ui.theme.BeverageElectrolyte
import com.example.ui.theme.BeverageInfused
import com.example.ui.theme.BeverageSparkling
import com.example.ui.theme.BeverageTea
import com.example.ui.theme.OceanPrimary

fun beverageIcon(type: BeverageType): ImageVector = when (type) {
    BeverageType.WATER -> Icons.Rounded.WaterDrop
    BeverageType.SPARKLING -> Icons.Rounded.BubbleChart
    BeverageType.TEA -> Icons.Rounded.EmojiFoodBeverage
    BeverageType.ELECTROLYTE -> Icons.Rounded.Bolt
    BeverageType.INFUSED -> Icons.Rounded.Spa
}

fun beverageTint(type: BeverageType): Color = when (type) {
    BeverageType.WATER -> OceanPrimary
    BeverageType.SPARKLING -> BeverageSparkling
    BeverageType.TEA -> BeverageTea
    BeverageType.ELECTROLYTE -> BeverageElectrolyte
    BeverageType.INFUSED -> BeverageInfused
}

@Composable
fun DrinkLogRow(
    log: HydrationLog,
    unit: VolumeUnit,
    onDelete: (HydrationLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = beverageTint(log.beverage)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = CircleShape,
                color = tint.copy(alpha = 0.14f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = beverageIcon(log.beverage),
                        contentDescription = log.beverage.displayName,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatVolume(log.amountMl.toInt(), unit),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = log.beverage.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = tint
                    )
                }
                val note = log.note
                Text(
                    text = if (!note.isNullOrBlank()) {
                        "${formatMillisTime(log.loggedAtMillis)} · $note"
                    } else {
                        formatMillisTime(log.loggedAtMillis)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = { onDelete(log) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_log_${log.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove drink entry",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
