package com.novaai.editor

/**
 * Everything the NOVA tokenizer needs to highlight one language.
 * Styles reference EditorColorScheme type ids so the theme stays dynamic.
 */
data class LanguageDef(
    val name: String,
    val keywords: Set<String> = emptySet(),
    val typeKeywords: Set<String> = emptySet(),
    val literalKeywords: Set<String> = emptySet(),
    val lineComment: String? = null,
    val blockCommentStart: String? = null,
    val blockCommentEnd: String? = null,
    val quotes: List<Char> = listOf('"'),
    val htmlLike: Boolean = false,
    val markdown: Boolean = false,
    /** Operators highlighted as OPERATOR spans. */
    val operators: String = "+-*/%=<>!&|^~?:.",
    /** Whether bare words are identifiers (vs plain text). */
    val hasIdentifiers: Boolean = true,
    /** Keywords are case-insensitive (SQL). */
    val caseInsensitiveKeywords: Boolean = false,
    /** Language supports C-style `\` escapes in strings. */
    val escapesInStrings: Boolean = true,
)

private fun kw(vararg words: String) = words.map { it.lowercase() }.toSet()

object LanguageDefs {

    val KOTLIN = LanguageDef(
        name = "kotlin",
        keywords = kw(
            "val", "var", "fun", "class", "object", "interface", "when", "if", "else", "for", "while", "do",
            "return", "try", "catch", "finally", "throw", "is", "in", "as", "override", "open", "abstract",
            "sealed", "data", "companion", "private", "public", "protected", "internal", "init", "this", "super",
            "package", "import", "suspend", "inline", "noinline", "crossinline", "tailrec", "operator", "infix",
            "const", "lateinit", "by", "get", "set", "typealias", "external", "annotation", "enum", "expect",
            "actual", "reified", "where", "out", "vararg", "yield", "break", "continue", "else",
        ),
        typeKeywords = kw(
            "Int", "Long", "Float", "Double", "Boolean", "String", "Char", "Byte", "Short", "Unit", "Any",
            "Nothing", "List", "Map", "Set", "Array", "MutableList", "MutableMap", "MutableSet", "Pair", "Triple",
        ),
        literalKeywords = kw("true", "false", "null"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\'', '`'),
    )

    val JAVA = LanguageDef(
        name = "java",
        keywords = kw(
            "abstract", "assert", "break", "case", "catch", "class", "const", "continue", "default", "do",
            "else", "enum", "extends", "final", "finally", "for", "goto", "if", "implements", "import",
            "instanceof", "interface", "native", "new", "package", "private", "protected", "public", "return",
            "static", "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient",
            "try", "volatile", "while", "var", "record", "sealed", "permits", "yield",
        ),
        typeKeywords = kw(
            "boolean", "byte", "char", "short", "int", "long", "float", "double", "void",
            "Boolean", "Byte", "Character", "Class", "Double", "Float", "Integer", "Long", "Object", "Short",
            "String", "StringBuilder", "Void", "List", "Map", "Set", "Collection", "Optional", "Exception",
            "RuntimeException", "Throwable",
        ),
        literalKeywords = kw("true", "false", "null"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\''),
    )

    val JAVASCRIPT = LanguageDef(
        name = "javascript",
        keywords = kw(
            "const", "let", "var", "function", "return", "if", "else", "for", "while", "do", "switch", "case",
            "break", "continue", "new", "class", "extends", "super", "this", "typeof", "instanceof", "in", "of",
            "try", "catch", "finally", "throw", "async", "await", "yield", "import", "export", "from", "default",
            "static", "get", "set", "delete", "void", "interface", "type", "enum", "implements", "public",
            "private", "protected", "readonly", "declare", "abstract", "as", "satisfies", "keyof", "infer",
            "namespace", "module",
        ),
        typeKeywords = kw(
            "string", "number", "boolean", "any", "unknown", "never", "object", "bigint", "symbol",
            "Array", "Promise", "Record", "Map", "Set", "Date", "Error", "RegExp", "Symbol", "BigInt", "JSON",
            "console", "Math", "Number", "String", "Boolean", "Object", "Function",
        ),
        literalKeywords = kw("true", "false", "null", "undefined", "NaN", "Infinity"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\'', '`'),
    )

    val TYPESCRIPT = JAVASCRIPT.copy(name = "typescript")

    val PYTHON = LanguageDef(
        name = "python",
        keywords = kw(
            "def", "class", "return", "if", "elif", "else", "for", "while", "break", "continue", "pass",
            "import", "from", "as", "try", "except", "finally", "raise", "with", "lambda", "yield", "global",
            "nonlocal", "assert", "del", "in", "not", "and", "or", "is", "async", "await", "match", "case",
        ),
        typeKeywords = kw(
            "int", "float", "str", "bool", "list", "dict", "tuple", "set", "bytes", "object", "type",
            "range", "enumerate", "len", "print", "super", "self", "None",
        ),
        literalKeywords = kw("True", "False", "None"),
        lineComment = "#",
        quotes = listOf('"', '\''),
    )

    val CPP = LanguageDef(
        name = "cpp",
        keywords = kw(
            "if", "else", "for", "while", "do", "return", "break", "continue", "switch", "case", "default",
            "typedef", "struct", "union", "enum", "class", "namespace", "using", "template", "typename", "new",
            "delete", "this", "public", "private", "protected", "virtual", "override", "final", "const",
            "static", "extern", "inline", "constexpr", "auto", "nullptr", "throw", "try", "catch", "goto",
            "friend", "operator", "explicit", "mutable", "volatile", "register", "sizeof", "alignof", "decltype",
            "concept", "requires", "co_await", "co_return", "co_yield",
        ),
        typeKeywords = kw(
            "int", "char", "float", "double", "void", "bool", "long", "short", "unsigned", "signed", "size_t",
            "int8_t", "int16_t", "int32_t", "int64_t", "uint8_t", "uint16_t", "uint32_t", "uint64_t",
            "string", "vector", "map", "set", "list", "pair", "unique_ptr", "shared_ptr", "optional",
            "auto_ptr", "std", "wchar_t", "char16_t", "char32_t",
        ),
        literalKeywords = kw("true", "false", "nullptr"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\''),
    )

    val GO = LanguageDef(
        name = "go",
        keywords = kw(
            "package", "import", "func", "var", "const", "type", "struct", "interface", "map", "chan", "if",
            "else", "for", "range", "switch", "case", "default", "break", "continue", "return", "go", "defer",
            "select", "fallthrough", "goto",
        ),
        typeKeywords = kw(
            "string", "int", "int8", "int16", "int32", "int64", "uint", "uint8", "uint16", "uint32", "uint64",
            "float32", "float64", "bool", "byte", "rune", "error", "any",
        ),
        literalKeywords = kw("true", "false", "nil", "iota"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\''),
    )

    val RUST = LanguageDef(
        name = "rust",
        keywords = kw(
            "fn", "let", "mut", "const", "static", "struct", "enum", "trait", "impl", "mod", "use", "pub",
            "crate", "self", "super", "if", "else", "match", "for", "while", "loop", "return", "break",
            "continue", "in", "as", "where", "async", "await", "move", "ref", "type", "dyn", "unsafe", "extern",
            "macro_rules", "yield", "become", "box",
        ),
        typeKeywords = kw(
            "i8", "i16", "i32", "i64", "i128", "isize", "u8", "u16", "u32", "u64", "u128", "usize", "f32",
            "f64", "bool", "char", "str", "String", "Vec", "Option", "Result", "Box", "HashMap", "Some",
            "None", "Ok", "Err",
        ),
        literalKeywords = kw("true", "false"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\'', '`'),
    )

    val DART = LanguageDef(
        name = "dart",
        keywords = kw(
            "class", "extends", "implements", "mixin", "with", "abstract", "base", "final", "sealed",
            "interface", "void", "var", "const", "late", "new", "return", "if", "else", "for", "while", "do",
            "switch", "case", "break", "continue", "try", "catch", "finally", "throw", "rethrow", "async",
            "await", "yield", "import", "export", "part", "library", "typedef", "enum", "function", "get",
            "set", "this", "super", "is", "as", "in", "assert", "factory", "operator", "covariant", "required",
            "extension", "external",
        ),
        typeKeywords = kw(
            "int", "double", "num", "bool", "String", "List", "Map", "Set", "Object", "dynamic", "Never",
            "Future", "Stream", "Iterable", "Record",
        ),
        literalKeywords = kw("null", "true", "false"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\''),
    )

    val PHP = LanguageDef(
        name = "php",
        keywords = kw(
            "echo", "print", "if", "else", "elseif", "for", "foreach", "while", "do", "switch", "case",
            "break", "continue", "return", "function", "class", "interface", "trait", "extends", "implements",
            "public", "private", "protected", "static", "abstract", "final", "const", "var", "new", "try",
            "catch", "finally", "throw", "use", "namespace", "require", "include", "require_once",
            "include_once", "global", "isset", "empty", "unset", "array", "list", "and", "or", "xor", "as",
            "instanceof", "clone", "default", "exit", "die", "match", "fn", "yield", "readonly", "enum",
        ),
        typeKeywords = kw(
            "int", "float", "string", "bool", "array", "object", "callable", "iterable", "mixed", "void",
            "null", "false", "true", "self", "parent", "static", "resource", "numeric",
        ),
        literalKeywords = kw("true", "false", "null"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\''),
    )

    val SQL = LanguageDef(
        name = "sql",
        keywords = kw(
            "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE", "CREATE",
            "TABLE", "DROP", "ALTER", "ADD", "COLUMN", "JOIN", "LEFT", "RIGHT", "INNER", "OUTER", "FULL",
            "ON", "GROUP", "BY", "ORDER", "HAVING", "LIMIT", "OFFSET", "UNION", "ALL", "DISTINCT", "AS",
            "AND", "OR", "NOT", "NULL", "IS", "IN", "LIKE", "BETWEEN", "EXISTS", "PRIMARY", "KEY", "FOREIGN",
            "REFERENCES", "INDEX", "VIEW", "PROCEDURE", "FUNCTION", "TRIGGER", "CASE", "WHEN", "THEN",
            "ELSE", "END", "BEGIN", "COMMIT", "ROLLBACK", "TRANSACTION", "COUNT", "SUM", "AVG", "MIN", "MAX",
            "DESC", "ASC", "DEFAULT", "UNIQUE", "CHECK", "CONSTRAINT", "WITH", "RECURSIVE", "CAST", "IF",
            "EXPLAIN", "RETURNING",
        ),
        literalKeywords = kw("TRUE", "FALSE", "NULL"),
        lineComment = "--",
        quotes = listOf('\''),
        caseInsensitiveKeywords = true,
    )

    val JSON = LanguageDef(
        name = "json",
        keywords = emptySet(),
        literalKeywords = kw("true", "false", "null"),
        quotes = listOf('"'),
        hasIdentifiers = false,
        escapesInStrings = true,
        operators = ":,[]{}",
    )

    val YAML = LanguageDef(
        name = "yaml",
        keywords = kw("true", "false", "yes", "no", "on", "off"),
        literalKeywords = kw("null", "~", "None"),
        lineComment = "#",
        quotes = listOf('"', '\''),
        operators = ":,[]{}|-&*!?",
    )

    val TOML = LanguageDef(
        name = "toml",
        literalKeywords = kw("true", "false"),
        lineComment = "#",
        quotes = listOf('"', '\''),
        operators = "=.[]{}",
    )

    val SHELL = LanguageDef(
        name = "shell",
        keywords = kw(
            "if", "then", "else", "elif", "fi", "for", "while", "do", "done", "case", "esac", "function",
            "return", "exit", "echo", "cd", "ls", "export", "local", "readonly", "shift", "source", "test",
            "in", "select", "until", "trap", "set", "unset", "sudo", "curl", "wget", "git", "grep", "sed",
            "awk", "mkdir", "rm", "cp", "mv", "touch", "cat", "chmod", "chown",
        ),
        literalKeywords = kw("true", "false"),
        lineComment = "#",
        quotes = listOf('"', '\''),
        operators = "|&;<>()$*?[]!={}",
    )

    val GROOVY = LanguageDef(
        name = "groovy",
        keywords = kw(
            "def", "class", "if", "else", "for", "while", "return", "new", "this", "super", "import",
            "package", "as", "in", "println", "try", "catch", "finally", "throw", "switch", "case", "break",
            "continue", "void", "static", "final", "public", "private", "protected", "interface", "enum",
            "extends", "implements", "trait", "abstract", "plugins", "dependencies", "repositories",
            "implementation", "api", "android", "project", "tasks", "apply", "buildscript", "allprojects",
            "subprojects", "configure", "afterEvaluate", "testOptions", "buildTypes", "defaultConfig",
            "compileSdk", "minSdk", "targetSdk", "versionCode", "versionName", "namespace", "signingConfigs",
        ),
        literalKeywords = kw("true", "false", "null"),
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\''),
    )

    val CSS = LanguageDef(
        name = "css",
        keywords = emptySet(),
        literalKeywords = kw("inherit", "initial", "unset", "auto", "none", "transparent", "important"),
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        quotes = listOf('"', '\''),
        operators = ":;,{}()[]<>+~*|=",
        hasIdentifiers = true,
    )

    val HTML = LanguageDef(
        name = "html",
        htmlLike = true,
        quotes = listOf('"', '\''),
    )

    val XML = LanguageDef(
        name = "xml",
        htmlLike = true,
        quotes = listOf('"', '\''),
    )

    val MARKDOWN = LanguageDef(
        name = "markdown",
        markdown = true,
        lineComment = null,
        quotes = listOf(),
        operators = "",
        hasIdentifiers = false,
    )

    val PLAIN = LanguageDef(
        name = "plaintext",
        hasIdentifiers = false,
        operators = "",
    )

    /** extension (lowercase, no dot) -> definition */
    val byExtension: Map<String, LanguageDef> = mapOf(
        "kt" to KOTLIN, "kts" to KOTLIN,
        "java" to JAVA,
        "js" to JAVASCRIPT, "mjs" to JAVASCRIPT, "cjs" to JAVASCRIPT, "jsx" to JAVASCRIPT,
        "ts" to TYPESCRIPT, "tsx" to TYPESCRIPT,
        "py" to PYTHON,
        "c" to CPP, "h" to CPP, "cpp" to CPP, "cc" to CPP, "cxx" to CPP, "hpp" to CPP,
        "go" to GO,
        "rs" to RUST,
        "dart" to DART,
        "php" to PHP,
        "sql" to SQL,
        "json" to JSON,
        "yaml" to YAML, "yml" to YAML,
        "toml" to TOML,
        "sh" to SHELL, "bash" to SHELL, "zsh" to SHELL,
        "gradle" to GROOVY, "groovy" to GROOVY,
        "css" to CSS, "scss" to CSS, "less" to CSS,
        "html" to HTML, "htm" to HTML,
        "xml" to XML, "svg" to XML, "plist" to XML,
        "md" to MARKDOWN, "markdown" to MARKDOWN,
        "properties" to PLAIN, "log" to PLAIN, "txt" to PLAIN,
    )
}
