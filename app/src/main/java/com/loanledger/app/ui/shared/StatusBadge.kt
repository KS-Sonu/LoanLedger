package com.loanledger.app.ui.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loanledger.app.ui.theme.*

@Composable
fun StatusBadge(status: String) {
    val normalizedStatus = status.lowercase()
    
    val (backgroundColor, textColor, icon, label) = when (normalizedStatus) {
        "pending" -> quadruple(PendingBlueLight, PendingBlue, Icons.Default.Schedule, "Pending")
        "awaiting" -> quadruple(AwaitingYellowLight, AwaitingYellowDeep, Icons.Default.HourglassEmpty, "Awaiting ⏳")
        "paid" -> quadruple(SuccessGreenLight, SuccessGreen, Icons.Default.CheckCircle, "Paid ✓")
        "paid_early" -> quadruple(TealLight, TealDeep, Icons.Default.Star, "Early ✓")
        "partial" -> quadruple(WarningOrangeLight, WarningOrange, Icons.Default.DonutLarge, "Partial")
        "overdue" -> quadruple(ErrorRedLight, ErrorRed, Icons.Default.Warning, "Overdue")
        "active" -> quadruple(PendingBlueLight, PendingBlue, null, "Active")
        "completed" -> quadruple(SuccessGreenLight, SuccessGreen, Icons.Default.Check, "Done ✓")
        "disputed" -> quadruple(WarningOrangeLight, WarningOrange, Icons.Default.Flag, "Disputed")
        else -> quadruple(BackgroundGray, TextGrey, null, status.replaceFirstChar { it.uppercase() })
    }

    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .widthIn(min = 80.dp) // Fixed minimum width
            .wrapContentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1, // Fix wrapping
                softWrap = false // Fix wrapping
            )
        }
    }
}

private data class BadgeData(
    val bgColor: androidx.compose.ui.graphics.Color,
    val txtColor: androidx.compose.ui.graphics.Color,
    val icon: ImageVector?,
    val label: String
)

private fun quadruple(
    bgColor: androidx.compose.ui.graphics.Color,
    txtColor: androidx.compose.ui.graphics.Color,
    icon: ImageVector?,
    label: String
) = BadgeData(bgColor, txtColor, icon, label)
