package com.multiagent.cache

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class MCPToolCallRequest(
    val jsonrpc: String = "2.0",
    val id: Int,
    val method: String,
    val params: MCPToolCallParams
)

@Serializable
data class MCPToolCallParams(
    val name: String,
    val arguments: Map<String, JsonElement>
)

@Serializable
data class MCPTool(
    val name: String,
    val description: String,
    val inputSchema: Map<String, JsonElement>
)

object MCPTools {
    fun list(): List<MCPTool> {
        return listOf(
            MCPTool(
                name = "get",
                description = "Get a value from cache by key",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("key", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Cache key"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("key"))
                    }
                )
            ),
            MCPTool(
                name = "set",
                description = "Set a value in cache with optional TTL",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("key", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Cache key"))
                        })
                        put("value", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Value to cache"))
                        })
                        put("ttl", buildJsonObject {
                            put("type", JsonPrimitive("integer"))
                            put("description", JsonPrimitive("Time to live in seconds (optional)"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("key"))
                        add(JsonPrimitive("value"))
                    }
                )
            ),
            MCPTool(
                name = "delete",
                description = "Delete a key from cache",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("key", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Cache key to delete"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("key"))
                    }
                )
            ),
            MCPTool(
                name = "exists",
                description = "Check if a key exists in cache",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("key", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Cache key to check"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("key"))
                    }
                )
            ),
            MCPTool(
                name = "clear",
                description = "Clear all cache entries",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {}
                )
            ),
            MCPTool(
                name = "keys",
                description = "List all cache keys",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {}
                )
            ),
            MCPTool(
                name = "stats",
                description = "Get cache statistics",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {}
                )
            )
        )
    }

    fun call(toolName: String, arguments: Map<String, JsonElement>): Map<String, Any> {
        return when (toolName) {
            "get" -> handleGet(arguments)
            "set" -> handleSet(arguments)
            "delete" -> handleDelete(arguments)
            "exists" -> handleExists(arguments)
            "clear" -> handleClear()
            "keys" -> handleKeys()
            "stats" -> handleStats()
            else -> throw IllegalArgumentException("Unknown tool: $toolName")
        }
    }

    private fun handleGet(args: Map<String, JsonElement>): Map<String, Any> {
        val key = args["key"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing key")
        val value = Cache.get(key)

        return if (value != null) {
            mapOf("success" to true, "value" to value, "found" to true)
        } else {
            mapOf("success" to true, "found" to false)
        }
    }

    private fun handleSet(args: Map<String, JsonElement>): Map<String, Any> {
        val key = args["key"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing key")
        val value = args["value"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing value")
        val ttl = args["ttl"]?.jsonPrimitive?.intOrNull

        Cache.set(key, value, ttl)

        return mapOf(
            "success" to true,
            "message" to "Value cached",
            "key" to key,
            "ttl" to ttl
        )
    }

    private fun handleDelete(args: Map<String, JsonElement>): Map<String, Any> {
        val key = args["key"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing key")
        val deleted = Cache.delete(key)

        return mapOf("success" to true, "deleted" to deleted)
    }

    private fun handleExists(args: Map<String, JsonElement>): Map<String, Any> {
        val key = args["key"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing key")
        val exists = Cache.exists(key)

        return mapOf("success" to true, "exists" to exists)
    }

    private fun handleClear(): Map<String, Any> {
        Cache.clear()
        return mapOf("success" to true, "message" to "Cache cleared")
    }

    private fun handleKeys(): Map<String, Any> {
        val keys = Cache.keys()
        return mapOf("success" to true, "keys" to keys, "count" to keys.size)
    }

    private fun handleStats(): Map<String, Any> {
        return mapOf(
            "success" to true,
            "size" to Cache.size(),
            "keys" to Cache.keys().size
        )
    }
}
