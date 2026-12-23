package com.maabhajan.app.ui.strings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.maabhajan.app.data.model.AppLanguage

data class AppStrings(
    val appTitle: String,
    val offlineSubtitle: String,
    val addButton: String,
    val languageToggle: String,
    val statusPaused: String,
    val statusPlaying: String,
    val repeatOne: String,
    val timer: String,
    val timerOff: String,
    val timerEndOfTrack: String,
    val timerTitle: String,
    val minutesShort: String,
    val allBhajans: String,
    val favorites: String,
    val searchHint: String,
    val emptyLibrary: String,
    val emptyFavorites: String,
    val menuFavorite: String,
    val menuUnfavorite: String,
    val menuMoveUp: String,
    val menuMoveDown: String,
    val menuRename: String,
    val menuDelete: String,
    val renameTitle: String,
    val save: String,
    val addSheetTitle: String,
    val searchYouTubeHint: String,
    val saveOffline: String,
    val savedOffline: String,
    val importFromPhone: String,
    val pasteAndSave: String,
    val deleteConfirmTitle: String,
    val deleteConfirmAction: String,
    val cancel: String
)

val HindiStrings = AppStrings(
    appTitle = "अनीता माँ के भजन",
    offlineSubtitle = "ऑफ़लाइन • फ़ोन में सेव",
    addButton = "जोड़ें",
    languageToggle = "EN",
    statusPaused = "ऑफ़लाइन • रुका हुआ",
    statusPlaying = "ऑफ़लाइन • चल रहा है",
    repeatOne = "एक दोहराएं",
    timer = "टाइमर",
    timerOff = "टाइमर बंद करें",
    timerEndOfTrack = "भजन खत्म होने पर",
    timerTitle = "स्लीप टाइमर",
    minutesShort = "मिनट",
    allBhajans = "सभी भजन",
    favorites = "पसंदीदा",
    searchHint = "भजन खोजें...",
    emptyLibrary = "अभी कोई भजन सेव नहीं है। ऊपर '+ जोड़ें' दबाएं।",
    emptyFavorites = "अभी कोई पसंदीदा भजन नहीं है",
    menuFavorite = "पसंदीदा में जोड़ें",
    menuUnfavorite = "पसंदीदा से हटाएं",
    menuMoveUp = "ऊपर ले जाएं",
    menuMoveDown = "नीचे ले जाएं",
    menuRename = "नाम बदलें",
    menuDelete = "हटाएं",
    renameTitle = "भजन का नया नाम",
    save = "सेव करें",
    addSheetTitle = "नया भजन जोड़ें",
    searchYouTubeHint = "यूट्यूब पर भजन खोजें...",
    saveOffline = "सेव करें",
    savedOffline = "सेव हो गया",
    importFromPhone = "फ़ोन से ऑडियो जोड़ें",
    pasteAndSave = "कॉपी किया लिंक सेव करें",
    deleteConfirmTitle = "क्या यह भजन हटाना है?",
    deleteConfirmAction = "हटाएं",
    cancel = "रद्द करें"
)

val EnglishStrings = AppStrings(
    appTitle = "Anita Maa's Bhajans",
    offlineSubtitle = "Offline • Saved on phone",
    addButton = "Add",
    languageToggle = "हिं",
    statusPaused = "OFFLINE • PAUSED",
    statusPlaying = "OFFLINE • PLAYING",
    repeatOne = "Repeat 1",
    timer = "Timer",
    timerOff = "Turn timer off",
    timerEndOfTrack = "End of this bhajan",
    timerTitle = "Sleep Timer",
    minutesShort = "min",
    allBhajans = "All Bhajans",
    favorites = "Favorites",
    searchHint = "Search bhajan...",
    emptyLibrary = "No bhajans saved yet. Tap '+ Add' above.",
    emptyFavorites = "No favorite bhajans yet",
    menuFavorite = "Add to Favorites",
    menuUnfavorite = "Remove from Favorites",
    menuMoveUp = "Move Up",
    menuMoveDown = "Move Down",
    menuRename = "Rename",
    menuDelete = "Delete",
    renameTitle = "Rename Bhajan",
    save = "Save",
    addSheetTitle = "Add Bhajan",
    searchYouTubeHint = "Search bhajan on YouTube...",
    saveOffline = "Save",
    savedOffline = "Saved",
    importFromPhone = "Import audio from phone",
    pasteAndSave = "Save copied link",
    deleteConfirmTitle = "Delete this bhajan?",
    deleteConfirmAction = "Delete",
    cancel = "Cancel"
)

val LocalAppStrings = compositionLocalOf { HindiStrings }

@Composable
fun ProvideAppStrings(language: AppLanguage, content: @Composable () -> Unit) {
    val strings = if (language == AppLanguage.HINDI) HindiStrings else EnglishStrings
    CompositionLocalProvider(LocalAppStrings provides strings, content = content)
}
