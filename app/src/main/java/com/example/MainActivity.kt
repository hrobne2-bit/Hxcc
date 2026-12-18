package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
          BlankCanvasScreen(modifier = Modifier.fillMaxSize().padding(innerPadding))
        }
      }
    }
  }
}

@Composable
fun BlankCanvasScreen(modifier: Modifier = Modifier) {
  val dotColor = MaterialTheme.colorScheme.outlineVariant
  val backgroundColor = MaterialTheme.colorScheme.background
  val canvasDescription = stringResource(R.string.blank_canvas_content_description)

  Box(
    modifier =
      modifier
        .background(backgroundColor)
        .testTag("blank_canvas_root")
        .semantics { contentDescription = canvasDescription }
        .drawBehind {
          val spacingPx = 28.dp.toPx()
          val dotRadiusPx = 1.25.dp.toPx()
          val horizontalCount = (size.width / spacingPx).toInt()
          val verticalCount = (size.height / spacingPx).toInt()
          val offsetX = (size.width - horizontalCount * spacingPx) / 2f
          val offsetY = (size.height - verticalCount * spacingPx) / 2f

          for (row in 0..verticalCount) {
            val y = offsetY + row * spacingPx
            for (col in 0..horizontalCount) {
              val x = offsetX + col * spacingPx
              drawCircle(color = dotColor, radius = dotRadiusPx, center = Offset(x, y))
            }
          }
        }
  )
}

@Preview(showBackground = true)
@Composable
fun BlankCanvasPreview() {
  MyApplicationTheme { BlankCanvasScreen(modifier = Modifier.fillMaxSize()) }
}
