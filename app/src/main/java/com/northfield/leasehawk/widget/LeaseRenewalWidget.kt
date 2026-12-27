package com.northfield.leasehawk.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.northfield.leasehawk.MainActivity
import com.northfield.leasehawk.R
import com.northfield.leasehawk.data.db.LeaseDatabase
import com.northfield.leasehawk.data.db.RoomLeaseRepository
import com.northfield.leasehawk.domain.LeaseImportSanitizer
import kotlinx.coroutines.flow.firstOrNull

data class WidgetLeaseSnapshot(
    val propertyName: String,
    val daysLeft: Long,
    val deadlineIso: String,
    val effectiveMonthlyRent: String,
    val riskIndex: Int,
)

class LeaseRenewalWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = RoomLeaseRepository(LeaseDatabase.getInstance(context).leaseDao())
        val firstBundle = runCatching { repo.observeBundles().firstOrNull()?.firstOrNull() }.getOrNull()
        val snapshot = if (firstBundle != null) {
            WidgetLeaseSnapshot(
                propertyName = firstBundle.document.propertyName,
                daysLeft = firstBundle.summary.daysUntilNoticeDeadline,
                deadlineIso = firstBundle.summary.noticeDeadlineIso,
                effectiveMonthlyRent = LeaseImportSanitizer.formatDollars(
                    firstBundle.summary.effectiveMonthlyCostCents,
                ),
                riskIndex = firstBundle.summary.leaseRiskIndex,
            )
        } else {
            null
        }

        provideContent {
            WidgetContent(context = context, snapshot = snapshot)
        }
    }

    @Composable
    private fun WidgetContent(context: Context, snapshot: WidgetLeaseSnapshot?) {
        val bg = ColorProvider(Color(0xFFFAF7F2))
        val ink = ColorProvider(Color(0xFF17191C))
        val accent = ColorProvider(Color(0xFFB45309))
        val muted = ColorProvider(Color(0xFF4B4E54))

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(bg)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = context.getString(R.string.widget_header),
                style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            if (snapshot == null) {
                Text(
                    text = context.getString(R.string.widget_empty_title),
                    style = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = context.getString(R.string.widget_empty_subtitle),
                    style = TextStyle(color = muted, fontSize = 12.sp),
                )
            } else {
                Text(
                    text = snapshot.propertyName,
                    style = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        text = context.getString(R.string.widget_days_left_opt_out, snapshot.daysLeft.coerceAtLeast(0)),
                        style = TextStyle(color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    )
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = context.getString(
                        R.string.widget_rent_risk_line,
                        snapshot.effectiveMonthlyRent,
                        snapshot.riskIndex,
                    ),
                    style = TextStyle(color = muted, fontSize = 12.sp),
                )
                Text(
                    text = context.getString(R.string.widget_deadline_line, snapshot.deadlineIso),
                    style = TextStyle(color = muted, fontSize = 11.sp),
                )
            }
        }
    }

    companion object {
        suspend fun requestUpdateAll(context: Context) {
            runCatching {
                val manager = GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(LeaseRenewalWidget::class.java)
                ids.forEach { LeaseRenewalWidget().update(context, it) }
            }
        }
    }
}

class LeaseRenewalWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LeaseRenewalWidget()
}
