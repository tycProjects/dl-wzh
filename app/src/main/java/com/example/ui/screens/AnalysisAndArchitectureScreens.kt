package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.NovaProject
import com.example.model.NovaSection
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaSectionHeader
import com.example.ui.components.NovaStatusPill

@Composable
fun AiAnalysisScreen(
    project: NovaProject?,
    onNavigate: (NovaSection) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Product Intelligence",
            subtitle = "Structured requirement analysis & inferred defaults",
            icon = Icons.Filled.Psychology
        )

        val analysis = project?.analysis
        if (project == null || analysis == null || analysis.summary.isBlank()) {
            NovaGlassCard {
                Text(
                    text = "No Requirement Analysis Available Yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Generate an app or load a template in App Builder to inspect its structured product intelligence.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onNavigate(NovaSection.APP_BUILDER) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Go to App Builder")
                }
            }
            return
        }

        NovaGlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
            NovaStatusPill(text = analysis.category.ifBlank { project.category }, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(
                text = analysis.projectName.ifBlank { project.name },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = analysis.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        AnalysisBulletCard("Main Features", analysis.mainFeatures)
        AnalysisBulletCard("Planned Screens", analysis.plannedScreens)
        AnalysisBulletCard("User Roles", analysis.userRoles)
        AnalysisTextCard("Target Audience", analysis.targetAudience)
        AnalysisTextCard("Navigation Structure", analysis.navigationStructure)
        AnalysisTextCard("Data & Storage Requirements", analysis.dataRequirements)
        AnalysisTextCard("API Requirements", analysis.apiRequirements)
        AnalysisTextCard("Authentication Requirements", analysis.authRequirements)
        AnalysisTextCard("UI Design Direction", analysis.uiDirection)
        AnalysisTextCard("Responsive & Accessibility", "${analysis.responsiveRequirements}\n${analysis.accessibilityRequirements}".trim())
        AnalysisTextCard("Security Considerations", analysis.securityConsiderations)
        AnalysisTextCard("Technical Approach", analysis.technicalApproach)
        AnalysisBulletCard("Dependencies", analysis.dependencies)
        AnalysisBulletCard("Potential Limitations", analysis.potentialLimitations)
    }
}

@Composable
fun ArchitecturePlannerScreen(
    project: NovaProject?,
    onNavigate: (NovaSection) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Architecture Planner",
            subtitle = "Project tree, component hierarchy, data flow & deployment plan",
            icon = Icons.Filled.AccountTree
        )

        val arch = project?.architecture
        if (project == null || arch == null || arch.pattern.isBlank()) {
            NovaGlassCard {
                Text(
                    text = "No Architecture Plan Generated Yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Generate an app or select a template to review its full architecture blueprint.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onNavigate(NovaSection.APP_BUILDER) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Open App Builder")
                }
            }
            return
        }

        NovaGlassCard(accentBorder = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) {
            NovaStatusPill(text = arch.pattern, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Project Folder Tree",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = arch.folderTree.ifBlank { project.files.joinToString("\n") { it.path } },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            )
        }

        if (arch.fileResponsibilities.isNotEmpty()) {
            NovaGlassCard {
                Text(
                    text = "File Responsibilities",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(8.dp))
                arch.fileResponsibilities.forEach { (file, resp) ->
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = file,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = resp,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        AnalysisBulletCard("Component Hierarchy", arch.componentHierarchy)
        AnalysisTextCard("Data Flow", arch.dataFlow)
        AnalysisTextCard("State Management Plan", arch.stateManagementPlan)
        AnalysisTextCard("API Integration Plan", arch.apiIntegrationPlan)
        AnalysisTextCard("Authentication Flow", arch.authenticationFlow)
        AnalysisTextCard("Error-Handling Strategy", arch.errorHandlingStrategy)
        AnalysisTextCard("Testing Strategy", arch.testingStrategy)
        AnalysisTextCard("Deployment Considerations", arch.deploymentConsiderations)
    }
}

@Composable
private fun AnalysisTextCard(title: String, body: String) {
    if (body.isBlank()) return
    NovaGlassCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AnalysisBulletCard(title: String, items: List<String>) {
    if (items.isEmpty()) return
    NovaGlassCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        items.forEach { item ->
            Text(
                text = "• $item",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
    }
}
