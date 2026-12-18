package app.aloyplan.ui.plantext

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.aloyplan.content.PlanContent
import app.aloyplan.ui.Bullets
import app.aloyplan.ui.ScreenColumn
import app.aloyplan.ui.Title

@Composable
fun PlanTextScreen() {
    ScreenColumn {
        Title("Plan")
        PlanContent.planSections.forEach { (heading, lines) ->
            Text(heading, style = MaterialTheme.typography.titleMedium)
            Bullets(lines)
        }
    }
}
