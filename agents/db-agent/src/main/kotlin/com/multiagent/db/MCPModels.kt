package com.multiagent.db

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
                name = "query",
                description = "Query data from a database table",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("table", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Table name (users, products, orders)"))
                        })
                        put("id", buildJsonObject {
                            put("type", JsonPrimitive("integer"))
                            put("description", JsonPrimitive("Record ID to query"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("table"))
                    }
                )
            ),
            MCPTool(
                name = "insert",
                description = "Insert a new record into a database table",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("table", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Table name"))
                        })
                        put("data", buildJsonObject {
                            put("type", JsonPrimitive("object"))
                            put("description", JsonPrimitive("Data to insert"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("table"))
                        add(JsonPrimitive("data"))
                    }
                )
            ),
            MCPTool(
                name = "update",
                description = "Update an existing record in a database table",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("table", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Table name"))
                        })
                        put("id", buildJsonObject {
                            put("type", JsonPrimitive("integer"))
                            put("description", JsonPrimitive("Record ID"))
                        })
                        put("data", buildJsonObject {
                            put("type", JsonPrimitive("object"))
                            put("description", JsonPrimitive("Data to update"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("table"))
                        add(JsonPrimitive("id"))
                        add(JsonPrimitive("data"))
                    }
                )
            ),
            MCPTool(
                name = "delete",
                description = "Delete a record from a database table",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("table", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Table name"))
                        })
                        put("id", buildJsonObject {
                            put("type", JsonPrimitive("integer"))
                            put("description", JsonPrimitive("Record ID"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("table"))
                        add(JsonPrimitive("id"))
                    }
                )
            )
        )
    }

    fun call(toolName: String, arguments: Map<String, JsonElement>): Map<String, Any> {
        return when (toolName) {
            "query" -> handleQuery(arguments)
            "insert" -> handleInsert(arguments)
            "update" -> handleUpdate(arguments)
            "delete" -> handleDelete(arguments)
            else -> throw IllegalArgumentException("Unknown tool: $toolName")
        }
    }

    private fun handleQuery(args: Map<String, JsonElement>): Map<String, Any> {
        val table = args["table"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing table")
        val id = args["id"]?.jsonPrimitive?.intOrNull

        return org.jetbrains.exposed.sql.transactions.transaction {
            when (table) {
                "users" -> {
                    val query = if (id != null) {
                        Users.select { Users.id eq id }
                    } else {
                        Users.selectAll()
                    }

                    val results = query.map {
                        mapOf(
                            "id" to it[Users.id],
                            "name" to it[Users.name],
                            "email" to it[Users.email],
                            "status" to it[Users.status]
                        )
                    }

                    mapOf("success" to true, "data" to results)
                }
                "products" -> {
                    val query = if (id != null) {
                        Products.select { Products.id eq id }
                    } else {
                        Products.selectAll()
                    }

                    val results = query.map {
                        mapOf(
                            "id" to it[Products.id],
                            "name" to it[Products.name],
                            "price" to it[Products.price],
                            "stock" to it[Products.stock]
                        )
                    }

                    mapOf("success" to true, "data" to results)
                }
                "orders" -> {
                    val query = if (id != null) {
                        Orders.select { Orders.id eq id }
                    } else {
                        Orders.selectAll()
                    }

                    val results = query.map {
                        mapOf(
                            "id" to it[Orders.id],
                            "userId" to it[Orders.userId],
                            "productId" to it[Orders.productId],
                            "quantity" to it[Orders.quantity],
                            "total" to it[Orders.total]
                        )
                    }

                    mapOf("success" to true, "data" to results)
                }
                else -> throw IllegalArgumentException("Unknown table: $table")
            }
        }
    }

    private fun handleInsert(args: Map<String, JsonElement>): Map<String, Any> {
        val table = args["table"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing table")
        val data = args["data"]?.jsonObject ?: throw IllegalArgumentException("Missing data")

        return org.jetbrains.exposed.sql.transactions.transaction {
            when (table) {
                "users" -> {
                    Users.insert {
                        it[id] = data["id"]?.jsonPrimitive?.int ?: throw IllegalArgumentException("Missing id")
                        it[name] = data["name"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing name")
                        it[email] = data["email"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing email")
                        it[status] = data["status"]?.jsonPrimitive?.content ?: "active"
                    }
                    mapOf("success" to true, "message" to "User inserted")
                }
                "orders" -> {
                    val insertedId = Orders.insert {
                        it[userId] = data["userId"]?.jsonPrimitive?.int ?: throw IllegalArgumentException("Missing userId")
                        it[productId] = data["productId"]?.jsonPrimitive?.int ?: throw IllegalArgumentException("Missing productId")
                        it[quantity] = data["quantity"]?.jsonPrimitive?.int ?: throw IllegalArgumentException("Missing quantity")
                        it[total] = data["total"]?.jsonPrimitive?.double ?: throw IllegalArgumentException("Missing total")
                    } get Orders.id

                    mapOf("success" to true, "id" to insertedId, "message" to "Order inserted")
                }
                else -> throw IllegalArgumentException("Insert not supported for table: $table")
            }
        }
    }

    private fun handleUpdate(args: Map<String, JsonElement>): Map<String, Any> {
        val table = args["table"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing table")
        val id = args["id"]?.jsonPrimitive?.int ?: throw IllegalArgumentException("Missing id")
        val data = args["data"]?.jsonObject ?: throw IllegalArgumentException("Missing data")

        return org.jetbrains.exposed.sql.transactions.transaction {
            when (table) {
                "users" -> {
                    Users.update({ Users.id eq id }) {
                        data["name"]?.jsonPrimitive?.content?.let { v -> it[name] = v }
                        data["email"]?.jsonPrimitive?.content?.let { v -> it[email] = v }
                        data["status"]?.jsonPrimitive?.content?.let { v -> it[status] = v }
                    }
                    mapOf("success" to true, "message" to "User updated")
                }
                else -> throw IllegalArgumentException("Update not supported for table: $table")
            }
        }
    }

    private fun handleDelete(args: Map<String, JsonElement>): Map<String, Any> {
        val table = args["table"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing table")
        val id = args["id"]?.jsonPrimitive?.int ?: throw IllegalArgumentException("Missing id")

        return org.jetbrains.exposed.sql.transactions.transaction {
            when (table) {
                "orders" -> {
                    Orders.deleteWhere { Orders.id eq id }
                    mapOf("success" to true, "message" to "Order deleted")
                }
                else -> throw IllegalArgumentException("Delete not supported for table: $table")
            }
        }
    }
}
