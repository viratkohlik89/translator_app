package com.vibeflow.translator.domain

data class LanguageOption(
    val name: String,
    val nativeLabel: String,
    val code: String
)

object Languages {
    val supported: List<LanguageOption> = listOf(
        LanguageOption("English", "English", "en"),
        LanguageOption("Hindi", "हिन्दी", "hi"),
        LanguageOption("Hinglish", "Roman Hindi", "hi-Latn"),
        LanguageOption("Spanish", "Español", "es"),
        LanguageOption("French", "Français", "fr"),
        LanguageOption("German", "Deutsch", "de"),
        LanguageOption("Portuguese", "Português", "pt"),
        LanguageOption("Italian", "Italiano", "it"),
        LanguageOption("Japanese", "日本語", "ja"),
        LanguageOption("Korean", "한국어", "ko"),
        LanguageOption("Mandarin Chinese", "中文", "zh"),
        LanguageOption("Arabic", "العربية", "ar"),
        LanguageOption("Russian", "Русский", "ru"),
        LanguageOption("Turkish", "Türkçe", "tr"),
        LanguageOption("Indonesian", "Bahasa Indonesia", "id"),
        LanguageOption("Vietnamese", "Tiếng Việt", "vi"),
        LanguageOption("Thai", "ไทย", "th"),
        LanguageOption("Tamil", "தமிழ்", "ta"),
        LanguageOption("Telugu", "తెలుగు", "te"),
        LanguageOption("Bengali", "বাংলা", "bn"),
        LanguageOption("Marathi", "मराठी", "mr"),
        LanguageOption("Gujarati", "ગુજરાતી", "gu"),
        LanguageOption("Punjabi", "ਪੰਜਾਬੀ", "pa"),
        LanguageOption("Kannada", "ಕನ್ನಡ", "kn"),
        LanguageOption("Malayalam", "മലയാളം", "ml"),
        LanguageOption("Urdu", "اردو", "ur")
    )
}
