package com.example.parser

import com.example.data.LibraryEpisode
import com.example.data.LibrarySeriesFolder
import com.example.data.SeriesRuleEntity

data class BatchRenamePlanItem(
    val seriesFolderName: String,
    val episode: LibraryEpisode,
    val currentRelativePath: String,
    val targetRelativeFolder: String,
    val targetFileName: String
) {
    val targetRelativePath: String
        get() = "$targetRelativeFolder/$targetFileName"
}

object BatchRenamePlanner {

    fun buildPlan(
        folders: List<LibrarySeriesFolder>,
        structure: FolderStructure,
        template: NamingTemplate,
        translateFolderNames: Boolean,
        userAliases: Map<String, String>,
        seriesRules: Map<String, SeriesRuleEntity>
    ): List<BatchRenamePlanItem> {
        val existingNames = folders.map { it.name }
        val plan = mutableListOf<BatchRenamePlanItem>()

        for (folder in folders) {
            val rule = seriesRules[AnimeAliasDictionary.normalizeKey(folder.name)]
            for (ep in folder.episodes) {
                var parsed = AnimeFilenameParser.parse(
                    filename = ep.name,
                    userAliases = userAliases,
                    existingFolders = existingNames,
                    translateFolderNames = translateFolderNames
                )
                if (parsed.category == FileCategory.IGNORED) continue

                // Preserve existing folder identity unless an alias explicitly maps it, and honor per-series rules
                val effectiveTitle = if (rule?.keepOriginalTitle == true) {
                    parsed.rawTitle.ifBlank { folder.name }
                } else {
                    folder.name
                }
                val effectiveSeason = rule?.forcedSeason ?: parsed.season
                parsed = parsed.copy(
                    seriesTitle = effectiveTitle,
                    onlineFolderTitle = null,
                    season = effectiveSeason
                )

                val currentRel = if (ep.subfolderName.isNotBlank()) {
                    "${folder.name}/${ep.subfolderName}/${ep.name}"
                } else {
                    "${folder.name}/${ep.name}"
                }
                val targetFolder = parsed.formatRelativeFolder(structure)
                val targetName = parsed.formatOutputFilename(template)
                val targetRel = "$targetFolder/$targetName"

                if (currentRel != targetRel) {
                    plan += BatchRenamePlanItem(
                        seriesFolderName = folder.name,
                        episode = ep,
                        currentRelativePath = currentRel,
                        targetRelativeFolder = targetFolder,
                        targetFileName = targetName
                    )
                }
            }
        }

        return plan
    }
}
