package com.novaai.editor

import io.github.rosemoe.sora.lang.Language

/** Maps file extensions to NOVA languages. */
object LanguageRegistry {

    fun forFile(fileName: String): Language {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val def = LanguageDefs.byExtension[ext] ?: LanguageDefs.PLAIN
        return NovaLanguage(def)
    }

    fun defForFile(fileName: String): LanguageDef {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return LanguageDefs.byExtension[ext] ?: LanguageDefs.PLAIN
    }

    val supportedExtensions: List<String> = LanguageDefs.byExtension.keys.sorted()
}
