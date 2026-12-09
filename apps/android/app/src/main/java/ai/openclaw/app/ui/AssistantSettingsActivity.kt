package ai.openclaw.app.ui

import ai.openclaw.app.MainViewModel
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Full-screen settings for the hold-to-ask assistant: agent, model, and conversation mode.
 * Started from the assistant sheet's gear icon; changes apply immediately through prefs.
 */
class AssistantSettingsActivity : AppCompatActivity() {
  private val app: ai.openclaw.app.NodeApp get() = application as ai.openclaw.app.NodeApp
  private val viewModel: MainViewModel by lazy { app.sharedMainViewModel(this) }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent {
      val themeMode by viewModel.appearanceThemeMode.collectAsState()
      val textScale by viewModel.appearanceTextScale.collectAsState()
      OpenClawTheme(themeMode = themeMode, textScale = textScale) {
        AssistantSettingsScreen(viewModel = viewModel, onBack = ::finish)
      }
    }
  }

  companion object {
    fun start(activity: Activity) {
      activity.startActivity(Intent(activity, AssistantSettingsActivity::class.java))
    }
  }
}

@Composable
private fun AssistantSettingsScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
) {
  val agentId by viewModel.assistantAgentId.collectAsState()
  val modelRef by viewModel.assistantModelRef.collectAsState()
  val sessionMode by viewModel.assistantSessionMode.collectAsState()
  val agents by viewModel.gatewayAgents.collectAsState()
  val models by viewModel.chatModelCatalog.collectAsState()

  val noRipple = remember { MutableInteractionSource() }
  val accent = MaterialTheme.colorScheme.primary
  val rowColor = MaterialTheme.colorScheme.surfaceContainerHighest

  fun optionModifier(selected: Boolean, onClick: () -> Unit) =
    Modifier
      .fillMaxWidth()
      .background(
        if (selected) accent.copy(alpha = 0.14f) else rowColor,
        RoundedCornerShape(20.dp),
      )
      .clickable(interactionSource = noRipple, indication = null, onClick = onClick)
      .padding(horizontal = 18.dp, vertical = 14.dp)

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surfaceContainerLow)
        .statusBarsPadding()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState()),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        modifier = Modifier.size(44.dp).semantics { contentDescription = "Back" },
        onClick = onBack,
      ) {
        Icon(
          Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(Modifier.size(10.dp))
      Column {
        Text(
          text = "Assistant",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Who answers, with which model",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    SectionLabel("Agent")
    OptionColumn {
      val agentRows =
        buildList {
          add("assistant" to "Assistant")
          agents.forEach { agent -> if (agent.id != "assistant") add(agent.id to (agent.name ?: agent.id)) }
        }
      agentRows.forEachIndexed { index, (id, label) ->
        OptionRow(
          label = label,
          selected = id == agentId,
          description = if (id == "assistant") "Fast phone brain, screen-aware" else null,
          onClick = { viewModel.setAssistantAgent(id) },
        )
        if (index != agentRows.lastIndex) Spacer(Modifier.height(10.dp))
      }
    }

    SectionLabel("Model")
    OptionColumn {
      OptionRow(
        label = "Agent default",
        selected = modelRef.isBlank(),
        description = "Whatever the selected agent is configured with",
        onClick = { viewModel.setAssistantModel("") },
      )
      Spacer(Modifier.height(10.dp))
      models
        .filter { it.available != false }
        .take(60)
        .forEach { model ->
          OptionRow(
            label = model.name,
            supporting = model.id,
            selected = model.id == modelRef,
            onClick = { viewModel.setAssistantModel(model.id) },
          )
          Spacer(Modifier.height(10.dp))
        }
    }

    SectionLabel("Conversation")
    OptionColumn {
      OptionRow(
        label = "Continue one conversation",
        selected = sessionMode != "new",
        description = "Follow-ups share history",
        onClick = { viewModel.setAssistantSessionMode("continue") },
      )
      Spacer(Modifier.height(10.dp))
      OptionRow(
        label = "New conversation each question",
        selected = sessionMode == "new",
        description = "Fresh context every ask",
        onClick = { viewModel.setAssistantSessionMode("new") },
      )
    }

    Spacer(Modifier.height(32.dp))
  }
}

@Composable
private fun OptionColumn(content: @Composable () -> Unit) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
    verticalArrangement = Arrangement.spacedBy(0.dp),
  ) {
    content()
  }
}

@Composable
private fun OptionRow(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  description: String? = null,
  supporting: String? = null,
) {
  val accent = MaterialTheme.colorScheme.primary
  val noRipple = remember { MutableInteractionSource() }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(
          if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHighest,
          RoundedCornerShape(20.dp),
        )
        .clickable(interactionSource = noRipple, indication = null, onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 13.dp)
        .semantics { contentDescription = label },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      )
      if (description != null) {
        Text(
          text = description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (supporting != null) {
        Text(
          text = supporting,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (selected) {
      Icon(
        Icons.Default.Check,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(19.dp),
      )
    }
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 10.dp),
  )
}
