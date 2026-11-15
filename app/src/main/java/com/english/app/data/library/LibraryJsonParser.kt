package com.english.app.data.library

import com.english.app.domain.model.LibraryCategory
import com.english.app.domain.model.LibraryDiagnostic
import com.english.app.domain.model.LibraryItem
import com.english.app.domain.model.LibrarySnapshot
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser

sealed interface LibraryParseResult {
    data class Success(val snapshot: LibrarySnapshot) : LibraryParseResult
    data object Malformed : LibraryParseResult
}

/**
 * 解析远程 library.json：根级结构错误返回 [LibraryParseResult.Malformed]，
 * 单条内容不合法则跳过并计数，不影响整库。
 */
object LibraryJsonParser {
    private val intPattern = Regex("^-?\\d{1,10}$")
    private const val HTTPS_PREFIX = "https://"

    fun parse(json: String): LibraryParseResult {
        val element = try {
            JsonParser.parseString(json)
        } catch (e: JsonParseException) {
            return LibraryParseResult.Malformed
        }
        if (!element.isJsonObject) return LibraryParseResult.Malformed
        val root = element.asJsonObject

        val updatedAt = root.nonBlankString("updated_at") ?: return LibraryParseResult.Malformed
        val count = root.get("count").nonNegativeInt() ?: return LibraryParseResult.Malformed

        val categoriesArray = root.get("categories")
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?: return LibraryParseResult.Malformed
        val categories = categoriesArray.map { parseCategory(it) ?: return LibraryParseResult.Malformed }

        val itemsArray = root.get("items")
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?: return LibraryParseResult.Malformed

        val diagnostics = mutableSetOf<LibraryDiagnostic>()
        if (count != itemsArray.size()) diagnostics += LibraryDiagnostic.COUNT_MISMATCH

        val items = mutableListOf<LibraryItem>()
        val seenIds = mutableSetOf<String>()
        var skipped = 0
        for (element in itemsArray) {
            val item = parseItem(element)
            if (item == null) {
                skipped += 1
                continue
            }
            if (!seenIds.add(item.id)) {
                diagnostics += LibraryDiagnostic.DUPLICATE_ID
                continue
            }
            items += item
        }

        return LibraryParseResult.Success(
            LibrarySnapshot(
                updatedAt = updatedAt,
                count = count,
                categories = categories,
                items = items,
                skippedItemCount = skipped,
                diagnostics = diagnostics,
            ),
        )
    }

    private fun parseCategory(element: JsonElement): LibraryCategory? {
        if (!element.isJsonObject) return null
        val json = element.asJsonObject
        val name = json.nonBlankString("name") ?: return null
        val count = json.get("count").nonNegativeInt() ?: return null
        return LibraryCategory(name = name, count = count)
    }

    private fun parseItem(element: JsonElement): LibraryItem? {
        if (!element.isJsonObject) return null
        val json = element.asJsonObject
        val id = json.nonBlankString("id") ?: return null
        val title = json.nonBlankString("title") ?: return null
        val date = json.nonBlankString("date") ?: return null
        val category = json.nonBlankString("category") ?: return null
        val categoryCn = json.nonBlankString("category_cn") ?: return null
        val sourcePage = json.nonBlankString("source_page") ?: return null
        val mp3Url = json.nonBlankString("mp3_url")?.takeIf { it.isHttps() } ?: return null
        val txtUrl = when (val field = json.optionalUrl("txt_url")) {
            UrlField.Invalid -> return null
            is UrlField.Url -> field.value
        }
        val lrcUrl = when (val field = json.optionalUrl("lrc_url")) {
            UrlField.Invalid -> return null
            is UrlField.Url -> field.value
        }
        return LibraryItem(
            id = id,
            title = title,
            date = date,
            category = category,
            categoryCn = categoryCn,
            sourcePage = sourcePage,
            mp3Url = mp3Url,
            txtUrl = txtUrl,
            lrcUrl = lrcUrl,
        )
    }

    /** 缺省、null 或空白视为缺失；非 https 或非字符串视为该条不合法。 */
    private fun JsonObject.optionalUrl(name: String): UrlField {
        val element = get(name) ?: return UrlField.Url(null)
        if (element.isJsonNull) return UrlField.Url(null)
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isString) return UrlField.Invalid
        val value = element.asString
        if (value.isBlank()) return UrlField.Url(null)
        return value.takeIf { it.isHttps() }?.let { UrlField.Url(it) } ?: UrlField.Invalid
    }

    private sealed interface UrlField {
        data class Url(val value: String?) : UrlField
        data object Invalid : UrlField
    }

    private fun String.isHttps(): Boolean = lowercase().startsWith(HTTPS_PREFIX)

    private fun JsonObject.nonBlankString(name: String): String? {
        val element = get(name) ?: return null
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isString) return null
        return element.asString.takeIf { it.isNotBlank() }
    }

    private fun JsonElement?.nonNegativeInt(): Int? {
        if (this == null || !isJsonPrimitive) return null
        val primitive = asJsonPrimitive
        if (!primitive.isNumber) return null
        val text = primitive.asString
        if (!intPattern.matches(text)) return null
        return text.toIntOrNull()?.takeIf { it >= 0 }
    }
}
