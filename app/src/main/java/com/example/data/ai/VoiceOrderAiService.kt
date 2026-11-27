package com.example.data.ai

import android.util.Log
import com.example.data.model.Product
import com.example.data.model.SupportedUnit
import com.example.data.model.VoiceParsedAction
import com.example.data.model.VoiceParsedItem
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class VoiceOrderAiService {

    private val voiceOrderSchema = Schema.obj(
        properties = mapOf(
            "action_type" to Schema.enumeration(
                values = listOf(
                    "ADD_ITEMS",
                    "UPDATE_QUANTITY",
                    "REMOVE_ITEM",
                    "DOUBLE_ALL",
                    "REPEAT_LAST_ORDER",
                    "CLEAR_ORDER"
                ),
                description = "Primary intent of the user's Hindi/English/Hinglish voice or text order command"
            ),
            "summary" to Schema.string(
                description = "Short friendly confirmation in Hinglish/English describing what was understood"
            ),
            "products" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "product_name" to Schema.string(
                            description = "Normalized product name spoken by user or matched from catalog"
                        ),
                        "matched_product_id" to Schema.string(
                            description = "Exact ID of matching catalog product if confident, else empty string",
                            nullable = true
                        ),
                        "quantity" to Schema.integer(
                            description = "Numeric quantity requested (default 1 if omitted)"
                        ),
                        "unit" to Schema.string(
                            description = "Unit among Piece, Packet, Box, Carton, Kg, Gram, Litre, Millilitre, Dozen, Bundle"
                        )
                    ),
                    optionalProperties = listOf("matched_product_id")
                ),
                description = "List of products extracted from the command (empty for DOUBLE_ALL, REPEAT_LAST_ORDER, CLEAR_ORDER)"
            )
        )
    )

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = voiceOrderSchema
            }
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = voiceOrderSchema
            }
        )
    }

    suspend fun parseVoiceCommand(
        utterance: String,
        catalog: List<Product>,
        currentDraftNames: List<String>
    ): Result<VoiceParsedAction> {
        return try {
            val catalogContext = catalog.take(60).joinToString("\n") { p ->
                "- id=${p.id} | name=${p.name} | brand=${p.brand} | packing=${p.packingSize} | unit=${p.unit}"
            }
            val draftContext = if (currentDraftNames.isEmpty()) "empty" else currentDraftNames.joinToString(", ")

            val prompt = """
                You are SmartTrade AI's wholesale B2B voice order parser supporting Hindi, English, and Hinglish.
                Analyze the user's command and convert it into structured order actions and product items.

                Catalog Products:
                $catalogContext

                Current Draft Order Items:
                $draftContext

                Command Rules:
                - Examples of ADD_ITEMS: "10 Parle-G, 5 Marigold, 2 Gold Flake aur 20 kilo sugar add karo", "Parle-G ke 50 packet add karo".
                - Examples of UPDATE_QUANTITY: "Is order mein sugar ki quantity 20 kilo se 50 kilo kar do", "Parle-G 30 packet kar do". Return the NEW target quantity.
                - Examples of REMOVE_ITEM: "Parle-G hata do", "Remove sugar".
                - Examples of DOUBLE_ALL: "Saare products ki quantity double kar do", "Double all quantities".
                - Examples of REPEAT_LAST_ORDER: "Last order repeat kar do", "Pichla order repeat karo".
                - Examples of CLEAR_ORDER: "Clear entire list", "Saari list saaf karo".
                - Normalize Hindi/Hinglish units: kilo -> Kg, peti/dabba -> Box, darjan -> Dozen, packet/pouch -> Packet, litre -> Litre, nag/piece -> Piece.
                - Match `matched_product_id` ONLY when confident from the Catalog list above; otherwise leave empty string "".

                User Command: "$utterance"
            """.trimIndent()

            val response = try {
                withTimeout(30_000L) {
                    primaryModel.generateContent(prompt)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (primaryError: Exception) {
                if (shouldRetryWithFallback(primaryError)) {
                    Log.w(TAG, "Primary model busy/unavailable, retrying with gemini-3.5-flash-lite", primaryError)
                    withTimeout(30_000L) {
                        fallbackModel.generateContent(prompt)
                    }
                } else {
                    throw primaryError
                }
            }

            val rawJson = response.text
                ?: return Result.failure(IllegalStateException("AI returned an empty response."))

            val json = JSONObject(rawJson)
            val actionType = json.optString("action_type", "ADD_ITEMS")
            val summary = json.optString("summary", "Processed voice command")
            val arr = json.optJSONArray("products")
            val items = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val name = obj.optString("product_name").trim()
                        if (name.isNotEmpty()) {
                            add(
                                VoiceParsedItem(
                                    rawName = name,
                                    matchedProductId = obj.optString("matched_product_id")
                                        .takeIf { it.isNotBlank() && it != "null" },
                                    quantity = obj.optInt("quantity", 1).coerceAtLeast(1),
                                    unit = SupportedUnit.normalize(obj.optString("unit", "Packet"))
                                )
                            )
                        }
                    }
                }
            }
            Result.success(VoiceParsedAction(actionType = actionType, summary = summary, items = items))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice AI parsing timed out", e)
            Result.failure(Exception("AI voice parsing timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice AI parsing failed", e)
            Result.failure(e)
        }
    }

    private fun shouldRetryWithFallback(error: Exception): Boolean {
        if (error is TimeoutCancellationException) return true
        val msg = error.message.orEmpty().lowercase()
        return msg.contains("high demand") ||
            msg.contains("unavailable") ||
            msg.contains("overloaded") ||
            msg.contains("503") ||
            msg.contains("429") ||
            msg.contains("quota") ||
            msg.contains("resource exhausted") ||
            msg.contains("temporarily")
    }

    fun findSmartMatches(query: String, catalog: List<Product>): List<Product> {
        val tokens = query.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }
        if (tokens.isEmpty()) return emptyList()

        // Common Hinglish phonetic normalizations
        val expandedTokens = tokens.flatMap { t ->
            when (t) {
                "ji", "g" -> listOf(t, "g")
                "parle" -> listOf("parle", "parle-g")
                "marigold", "marie" -> listOf("marie", "marigold")
                "chini", "shakkar", "sugar" -> listOf("sugar", "madhur")
                "tel", "oil" -> listOf("oil", "fortune", "sunflower")
                "namak", "salt" -> listOf("salt", "tata")
                "atta", "aata" -> listOf("atta", "aashirvaad")
                "chai", "tea" -> listOf("tea", "red label")
                "sabun", "soap", "detergent" -> listOf("surf", "detergent", "vim")
                else -> listOf(t)
            }
        }.distinct()

        return catalog.map { product ->
            val haystack = "${product.name} ${product.brand} ${product.category} ${product.sku} ${product.packingSize}".lowercase()
            var score = 0
            if (haystack.contains(query.lowercase())) score += 50
            expandedTokens.forEach { tok ->
                if (product.name.lowercase().contains(tok)) score += 15
                if (product.brand.lowercase().contains(tok)) score += 10
                if (product.sku.lowercase() == tok || product.barcode == tok) score += 40
                if (haystack.contains(tok)) score += 5
            }
            // Edit-distance fuzzy bonus against product name words
            val nameWords = product.name.lowercase().split(Regex("[\\s\\-]+"))
            expandedTokens.forEach { tok ->
                nameWords.forEach { nw ->
                    if (nw.length >= 3 && levenshtein(tok, nw) <= 2) score += 8
                }
            }
            product to score
        }
            .filter { it.second >= 10 }
            .sortedByDescending { it.second }
            .take(5)
            .map { it.first }
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }

    private companion object {
        const val TAG = "VoiceOrderAiService"
    }
}
