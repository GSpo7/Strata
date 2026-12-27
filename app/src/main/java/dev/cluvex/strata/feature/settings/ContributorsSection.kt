package dev.cluvex.strata.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.ui.expressive.ExpressiveDialog
import org.json.JSONArray

internal data class AuthorProfile(
    val login: String,
    val name: String,
    val profileUrl: String,
    val avatarAssetPath: String?,
    val contributions: Int,
)

/**
 * Contributor wall for the About page: a pannable/zoomable honeycomb of avatars
 * backed by the bundled JSON roster, with details in an Expressive dialog.
 */
@Composable
fun ContributorsSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val authors = remember(context) { loadContributors(context).shuffled() }
    if (authors.isEmpty()) return

    var selectedLogin by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedProfile = authors.firstOrNull { it.login == selectedLogin }

    Column(
        modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.settings_contributors_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    authors.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            ContributorWallCanvas(
                authors = authors,
                onSelect = { selectedLogin = it.login },
                modifier = Modifier.padding(18.dp),
            )
        }
        Text(
            stringResource(R.string.settings_contributors_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }

    selectedProfile?.let { profile ->
        ContributorDetailsDialog(profile, onDismiss = { selectedLogin = null })
    }
}

@Composable
private fun ContributorDetailsDialog(profile: AuthorProfile, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = profile.name,
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AuthorAvatar(profile = profile, modifier = Modifier.size(104.dp))
                if (profile.name != profile.login) {
                    Text(
                        "@${profile.login}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    stringResource(R.string.settings_contributor_commits, profile.contributions),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(profile.profileUrl))) }
                onDismiss()
            }) { Text(stringResource(R.string.settings_contributor_profile)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        },
    )
}

private fun loadContributors(context: Context): List<AuthorProfile> {
    val payload = runCatching {
        context.assets.open("github_contributors.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrNull() ?: return emptyList()
    return runCatching {
        val array = JSONArray(payload)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val login = item.optString("login").trim()
                if (login.isEmpty()) continue
                add(
                    AuthorProfile(
                        login = login,
                        name = item.optString("name").trim().ifEmpty { login },
                        profileUrl = item.optString("profileUrl").trim().ifEmpty { "https://github.com/$login" },
                        avatarAssetPath = item.optString("avatarAssetPath").trim().ifEmpty { null },
                        contributions = item.optInt("contributions", 0),
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}
