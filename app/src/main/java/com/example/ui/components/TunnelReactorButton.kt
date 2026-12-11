package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.TunnelStatus
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalEmerald

@Composable
fun TunnelReactorButton(
  status: TunnelStatus,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor by animateColorAsState(
    targetValue =
      when (status) {
        TunnelStatus.CONNECTED -> MaterialTheme.colorScheme.primary
        TunnelStatus.CONNECTING, TunnelStatus.DISCONNECTING -> SignalAmber
        TunnelStatus.ERROR -> SignalCoral
        TunnelStatus.DISCONNECTED -> MaterialTheme.colorScheme.secondary
      },
    animationSpec = spring(),
    label = "reactorAccent",
  )

  val buttonScale by animateFloatAsState(
    targetValue = if (status == TunnelStatus.CONNECTED) 1.03f else 1.0f,
    animationSpec = spring(),
    label = "reactorScale",
  )

  val infiniteTransition = rememberInfiniteTransition(label = "pulseTransition")
  val pulsePhase by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Restart,
      ),
    label = "pulsePhase",
  )

  val orbitRotation by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 8000),
        repeatMode = RepeatMode.Restart,
      ),
    label = "orbitRotation",
  )

  val actionLabel =
    when (status) {
      TunnelStatus.CONNECTED -> "TAP TO DISCONNECT"
      TunnelStatus.CONNECTING -> "HANDSHAKING…"
      TunnelStatus.DISCONNECTING -> "CLOSING…"
      TunnelStatus.ERROR -> "RETRY TUNNEL"
      TunnelStatus.DISCONNECTED -> "TAP TO CONNECT"
    }

  val icon =
    when (status) {
      TunnelStatus.CONNECTED -> Icons.Rounded.Shield
      TunnelStatus.CONNECTING, TunnelStatus.DISCONNECTING -> Icons.Rounded.Sync
      TunnelStatus.ERROR -> Icons.Rounded.Close
      TunnelStatus.DISCONNECTED -> Icons.Rounded.PowerSettingsNew
    }

  Box(
    modifier = modifier.size(228.dp),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val baseRadius = size.minDimension * 0.34f

      // Subtle ambient radial halo
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                accentColor.copy(alpha = if (status == TunnelStatus.CONNECTED) 0.24f else 0.12f),
                Color.Transparent,
              ),
            center = center,
            radius = size.minDimension * 0.5f,
          ),
        radius = size.minDimension * 0.5f,
        center = center,
      )

      // Expanding pulse ring when active or connecting
      if (status == TunnelStatus.CONNECTED || status == TunnelStatus.CONNECTING) {
        val ringRadius = baseRadius + (size.minDimension * 0.16f * pulsePhase)
        val ringAlpha = (1f - pulsePhase) * 0.55f
        drawCircle(
          color = accentColor.copy(alpha = ringAlpha),
          radius = ringRadius,
          center = center,
          style = Stroke(width = 2.5.dp.toPx()),
        )
      }

      // Precision telemetry outer arc
      val arcRadius = baseRadius + 18.dp.toPx()
      drawArc(
        color = accentColor.copy(alpha = 0.4f),
        startAngle = orbitRotation,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
        size = androidx.compose.ui.geometry.Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(width = 2.dp.toPx()),
      )
      drawArc(
        color = accentColor.copy(alpha = 0.2f),
        startAngle = orbitRotation + 180f,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
        size = androidx.compose.ui.geometry.Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(width = 2.dp.toPx()),
      )
    }

    val interactionSource = remember { MutableInteractionSource() }
    Box(
      modifier =
        Modifier
          .size(152.dp)
          .scale(buttonScale)
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .background(
            brush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                    MaterialTheme.colorScheme.surface,
                  ),
              ),
          )
          .border(
            width = 2.dp,
            brush =
              Brush.linearGradient(
                colors =
                  listOf(
                    accentColor.copy(alpha = 0.9f),
                    accentColor.copy(alpha = 0.35f),
                  ),
              ),
            shape = CircleShape,
          )
          .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = accentColor),
            role = Role.Button,
            onClick = onClick,
          )
          .testTag("connect_toggle_button"),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = actionLabel,
          tint = if (status == TunnelStatus.CONNECTED) SignalEmerald else accentColor,
          modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = accentColor,
        )
      }
    }
  }
}
