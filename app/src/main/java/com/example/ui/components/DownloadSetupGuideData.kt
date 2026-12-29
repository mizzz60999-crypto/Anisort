package com.example.ui.components

import androidx.annotation.StringRes
import com.example.R

enum class GuideAppTab(@StringRes val labelRes: Int, val badge: String) {
    ONE_DM(R.string.guide_tab_1dm, "Recommended"),
    ADM(R.string.guide_tab_adm, "Fast"),
    OTHERS(R.string.guide_tab_others, "Workarounds")
}

data class SetupGuideStep(
    val number: String,
    val title: String,
    val pathHint: String? = null,
    val description: String,
    val tip: String? = null
)

data class TroubleshootingItem(
    val question: String,
    val answer: String
)

object DownloadSetupGuideContent {

    const val RECOMMENDED_FOLDER_NAME = "Anime"
    const val RECOMMENDED_FOLDER_PATH = "Download/Anime"

    val oneDmSteps = listOf(
        SetupGuideStep(
            number = "01",
            title = "Create a dedicated subfolder",
            pathHint = "Files → Internal Storage → Download → + New folder → Anime",
            description = "Android 11+ blocks background access to the root Download folder, so create a subfolder named Anime inside it (or use 1DM's own folder).",
            tip = "Keep the name short and simple like \"Anime\" so it's easy to spot in pickers."
        ),
        SetupGuideStep(
            number = "02",
            title = "Set 1DM's default download folder",
            pathHint = "1DM → ≡ Menu → Settings → General Settings → Download directory",
            description = "Tap Download directory, browse to Internal Storage/Download/Anime, and confirm with Use this folder → Allow."
        ),
        SetupGuideStep(
            number = "03",
            title = "Turn on 1DM's built-in ad blocker",
            pathHint = "1DM → ≡ Menu → Adblock → Enable Adblock",
            description = "Use 1DM's own browser when grabbing episodes. Its ad blocker cuts out pop-ups and redirects while routing downloads straight to your watched folder.",
            tip = "If a site needs a link from Chrome, tap Share or Copy link and paste it into 1DM's + button."
        ),
        SetupGuideStep(
            number = "04",
            title = "Keep subfolder grouping flexible",
            pathHint = "1DM → Settings → General Settings → Create category subfolder",
            description = "You can leave category subfolders off for a flat Download/Anime folder, or keep them on — AnimeSort scans nested folders inside your watched folder automatically."
        ),
        SetupGuideStep(
            number = "05",
            title = "Avoid moving files while downloading",
            pathHint = "AnimeSort → Auto → Confirm & Auto-Sort",
            description = "Keep AnimeSort in Confirm & Auto-Sort mode so you get a notification before anything moves. Only tap Sort Now once 1DM marks the download 100% finished.",
            tip = "Incomplete .part or .tmp files are skipped safely, but waiting for completion ensures clean metadata and zero broken moves."
        ),
        SetupGuideStep(
            number = "06",
            title = "Connect both folders in AnimeSort",
            pathHint = "AnimeSort → Auto → Watch & Anime chips",
            description = "Scroll down to Connect Your Folders inside this guide, set Watch to Download/Anime, and set Anime to your separate library folder (like Anime Library)."
        )
    )

    val admSteps = listOf(
        SetupGuideStep(
            number = "01",
            title = "Create your incoming subfolder",
            pathHint = "Files → Internal Storage → Download → + New folder → Anime",
            description = "Make a dedicated folder just for incoming downloads so Android lets AnimeSort watch it in the background."
        ),
        SetupGuideStep(
            number = "02",
            title = "Point ADM to that folder",
            pathHint = "ADM → ≡ Menu → Settings → Downloading → Folder for files",
            description = "Tap Folder for files and select Download/Anime. If you sort videos separately, also check Folder for videos inside the same menu.",
            tip = "Turn off \"Ask where to save\" if you want every episode to land in Download/Anime automatically without extra taps."
        ),
        SetupGuideStep(
            number = "03",
            title = "Enable auto-resume & error handling",
            pathHint = "ADM → Settings → Downloading → Smart download",
            description = "ADM handles flaky mobile connections well. Let failed downloads retry and finish completely before tapping Sort Now in AnimeSort."
        ),
        SetupGuideStep(
            number = "04",
            title = "Send download links to ADM",
            pathHint = "ADM Browser  or  Long-press link → Share → ADM",
            description = "Using ADM's built-in browser or sharing links directly to ADM prevents Chrome from dropping episodes into the restricted root Download folder."
        ),
        SetupGuideStep(
            number = "05",
            title = "Connect the same folder in AnimeSort",
            pathHint = "AnimeSort → Auto → Watch & Anime chips",
            description = "Pick Download/Anime as your Watch folder and choose a separate destination folder for your organized Anime Library."
        )
    )

    val otherAppsSteps = listOf(
        SetupGuideStep(
            number = "01",
            title = "Why ordinary Chrome is limited",
            pathHint = "Android 11+ Storage Rules",
            description = "Chrome only lets you switch between internal storage and an SD card — not a custom subfolder. Android blocks other apps from silently watching the root Download folder."
        ),
        SetupGuideStep(
            number = "02",
            title = "Fastest Chrome workflow (no extra app)",
            pathHint = "AnimeSort → Sort → Pick Files  or  Pick Folder",
            description = "You can still use Chrome any time. Open the Sort tab and tap Pick Files to select episodes directly from root Download, or Pick Folder for extracted ZIP batches.",
            tip = "Both buttons stay visible on the Sort tab even when no Watch folder is set."
        ),
        SetupGuideStep(
            number = "03",
            title = "Other apps that work great with Auto-Watch",
            pathHint = "Soul Browser • Seal • FDM • 1DM+ • Kiwi",
            description = "Any browser or downloader that lets you choose a custom save folder (for example Download/Anime or Movies/Anime) works automatically with AnimeSort."
        ),
        SetupGuideStep(
            number = "04",
            title = "Manual move fallback",
            pathHint = "Files app → Move to Download/Anime",
            description = "If you already grabbed several episodes in Chrome, move them into Download/Anime once in your file manager and Auto-Watch will detect them on the next check."
        )
    )

    val troubleshootingItems = listOf(
        TroubleshootingItem(
            question = "Android says \"Can't use this folder\"",
            answer = "That happens when you try to select the top-level Download or Android folder itself. Tap \"Create new folder\" inside Download, name it Anime, open that new subfolder, and then tap \"Use this folder\"."
        ),
        TroubleshootingItem(
            question = "An episode shows up before it finishes",
            answer = "Some downloaders create a full-size video file right away while downloading. Keep Auto-Watch on Confirm & Auto-Sort mode and only tap Sort Now once your downloader finishes."
        ),
        TroubleshootingItem(
            question = "How do I sort ZIP or batch season packs?",
            answer = "Extract the ZIP into any folder first. Then open AnimeSort's Sort tab and tap Pick Folder — it scans all nested subfolders inside without changing your saved Auto-Watch folder."
        ),
        TroubleshootingItem(
            question = "Background scans stop when my phone sleeps",
            answer = "Open Android Settings → Apps → AnimeSort → Battery and select Unrestricted (or turn off battery optimization / background restrictions). Also allow Notifications so confirmation alerts can appear."
        ),
        TroubleshootingItem(
            question = "Will AnimeSort pick the wrong folder or lose files?",
            answer = "No. AnimeSort moves files cleanly into your separate Anime Library folder (never deleting them on failure) and logs every move in the History tab with Undo support."
        ),
        TroubleshootingItem(
            question = "Can Watch and Anime be the exact same folder?",
            answer = "Avoid choosing the same folder for both. Keep Watch for raw incoming downloads (like Download/Anime) and Anime for your organized series folders (like Anime Library)."
        )
    )
}
